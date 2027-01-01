package com.bakasoft.setupwizard.domain.usecases

import android.os.Build
import com.bakasoft.setupwizard.domain.entities.AppState
import com.bakasoft.setupwizard.domain.entities.DataSelected
import com.bakasoft.setupwizard.domain.entities.FileDeletionTargets
import com.bakasoft.setupwizard.domain.entities.PermissionsState
import com.bakasoft.setupwizard.domain.entities.SettingsElementState
import com.bakasoft.setupwizard.domain.entities.SetupWizardState
import com.bakasoft.setupwizard.domain.entities.WizardElement
import com.bakasoft.setupwizard.domain.repository.SetupWizardRepository
import com.sonozaki.entities.AppLatestVersion
import com.sonozaki.entities.DeviceProtectionSettings
import com.sonozaki.entities.MultiuserUIProtection
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.Settings
import com.sonozaki.superuser.superuser.SuperUserException
import com.sonozaki.utils.isDuressPasswordTriggerSupported
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import java.util.EnumMap
import javax.inject.Inject

class GetWizardStateUseCase @Inject constructor(
    private val repository: SetupWizardRepository
) {
    operator fun invoke(sdkInt: Int = Build.VERSION.SDK_INT): Flow<SetupWizardState.Data> {
        val triggers = combine(
            repository.usbSettings,
            repository.buttonSettings,
            repository.bruteforceSettings,
            repository.passwordLengthTriggerSettings,
            repository.duressPasswordConfigured,
            ::TriggerConfiguration
        )
        val selected = combine(
            repository.fileDeletionTargets,
            repository.profilesSelected,
            repository.rootCommandNotEmpty,
            ::SelectedActions
        )
        val protection = combine(
            repository.deviceProtectionSettings,
            // combine waits for every source. Show local settings while the version is unknown.
            repository.appLatestData.onStart { emit(null) },
            repository.adminBruteforceWarningDisabled,
            ::ProtectionChecks
        )

        return combine(repository.settings, repository.permissions, triggers, selected, protection) {
            settings, permissions, triggerConfiguration, selectedActions, protectionChecks ->
            val (fileTargets, profilesSelected, rootCommandNotEmpty) = selectedActions
            val (deviceProtectionSettings, appLatestData, adminBruteforceWarningDisabled) = protectionChecks
            val testOnlyNeeded = permissions.isAdmin && settings.removeItself
            val appVersionState = getAppVersionState(appLatestData, testOnlyNeeded)

            val accessibilityServiceState = getAccessibilityServiceState(settings)

            // Trigger status reflects detection readiness. The permissions row checks the selected actions.
            val (triggerStatuses, hasSuitableTrigger) = evaluateWizardTriggers(
                configuration = triggerConfiguration,
                settings = settings,
                permissions = permissions,
                duressSupported = isDuressPasswordTriggerSupported(sdkInt)
            )

            val actionStates = evaluateWizardActions(
                settings, permissions, sdkInt, profilesSelected, rootCommandNotEmpty, fileTargets
            )
            // The protection recommendations still follow the highest-priority saved selection.
            val selectedData = getSelectedData(
                profilesSelected, settings, fileTargets != FileDeletionTargets.NONE, rootCommandNotEmpty
            )

            val enableSelfDestructionState = getEnableSelfDestructionState(selectedData, settings)

            val appHidingState = getAppHidingState(selectedData, permissions, settings)

            val disableSafeBootState = getDisableSafeBootState()

            val disableMagiskLogsState = getMagiskState(repository::getMagiskLogsStatus)

            val disableMagiskNotificationsState = getMagiskState(repository::getMagiskNotificationsStatus)

            val magiskLogsExistenceState = getMagiskState(repository::hasMagiskLogs)

            val disableLogsState = getDisableLogsState(selectedData)

            val disableMultiuserUIState = getDisableMultiuserUIState(selectedData, profilesSelected, deviceProtectionSettings.multiuserUIProtection)

            val activateTrimState = getActivateTrimState(selectedData, settings)

            val protectionFixAvailable = getProtectionAvailable(permissions, selectedData, sdkInt)

            val superUserPermissions = evaluateWizardPermissions(
                permissions,
                protectionFixAvailable,
                permissions.canRunSelectedActions(rootCommandNotEmpty, profilesSelected, settings.wipe, sdkInt),
                triggerConfiguration.bruteForce.detectingMethod
            )
            val superUserPermissionsState = when(superUserPermissions) {
                PermissionsState.PERFECT -> SettingsElementState.OK
                PermissionsState.PROBABLY_NOT_ENOUGH, PermissionsState.PROBABLY_ENOUGH -> SettingsElementState.RECOMMENDED
                PermissionsState.NOT_ENOUGH -> SettingsElementState.REQUIRED
            }
            val dataMap = EnumMap<WizardElement, SettingsElementState>(WizardElement::class.java).apply {
                put(WizardElement.CORRECT_APP_VERSION, appVersionState)
                put(WizardElement.ACCESSIBILITY_SERVICE, accessibilityServiceState)
                put(WizardElement.SUPERUSER_PERMISSIONS, superUserPermissionsState)
                triggerStatuses.forEach { (element, status) ->
                    put(element, status.wizardState(hasSuitableTrigger))
                }
                putAll(actionStates)
                put(WizardElement.ENABLE_SELF_DESTRUCTION, enableSelfDestructionState)
                put(WizardElement.ENABLE_HIDING, appHidingState)
                put(WizardElement.DISABLE_SAFE_BOOT, disableSafeBootState)
                put(WizardElement.DISABLE_LOGS, disableLogsState)
                put(WizardElement.SETUP_MULTIUSER, disableMultiuserUIState)
                put(WizardElement.ACTIVATE_TRIM, activateTrimState)
                put(WizardElement.DISABLE_MAGISK_LOGS, disableMagiskLogsState)
                put(WizardElement.DISABLE_MAGISK_NOTIFICATIONS, disableMagiskNotificationsState)
                put(WizardElement.CLEAR_MAGISK_LOGS, magiskLogsExistenceState)
            }

            val appState = if (dataMap.containsValue(SettingsElementState.REQUIRED)) {
                AppState.BAD
            } else if (dataMap.containsValue(SettingsElementState.RECOMMENDED)) {
                AppState.WITH_WARNINGS
            } else {
                AppState.NICE
            }

            SetupWizardState.Data(
                dataMap = dataMap,
                state = appState,
                dataSelected = selectedData,
                protectionFixActive = protectionFixAvailable,
                triggerStatuses = triggerStatuses,
                permissionsState = superUserPermissions,
                showAdminBruteforceTestOnlyWarning = permissions.isAdmin
                        && settings.removeItself
                        && !repository.isTestOnly
                        && !adminBruteforceWarningDisabled,
                isRoot = permissions.isRoot)
        }
    }

    private fun getActivateTrimState(
        selectedData: DataSelected,
        settings: Settings
    ): SettingsElementState = when (selectedData) {
        DataSelected.WIPE, DataSelected.NONE -> if (settings.trim) {
            SettingsElementState.OK
        } else {
            SettingsElementState.NOT_NEEDED
        }
        DataSelected.ROOT -> if (settings.trim) {
            SettingsElementState.OK
        } else {
            SettingsElementState.UNKNOW
        }
        DataSelected.FILES, DataSelected.PROFILES ->
            if (settings.trim) {
                SettingsElementState.OK
            } else {
                SettingsElementState.REQUIRED
            }
    }

    private fun getDisableMultiuserUIState(
        selectedData: DataSelected,
        profilesSelected: Boolean,
        multiuserUiProtection: MultiuserUIProtection
    ): SettingsElementState = if(profilesSelected) {
        when (multiuserUiProtection) {
            MultiuserUIProtection.NEVER ->
                SettingsElementState.REQUIRED
            MultiuserUIProtection.ON_REBOOT, MultiuserUIProtection.ON_SCREEN_OFF ->
                SettingsElementState.OK
        }
    } else {
        if (selectedData == DataSelected.ROOT) {
            when (multiuserUiProtection) {

                MultiuserUIProtection.NEVER ->
                    SettingsElementState.UNKNOW

                MultiuserUIProtection.ON_REBOOT, MultiuserUIProtection.ON_SCREEN_OFF ->
                    SettingsElementState.OK
            }
        } else {
            when (multiuserUiProtection) {
                MultiuserUIProtection.NEVER ->
                    SettingsElementState.NOT_NEEDED
                MultiuserUIProtection.ON_REBOOT, MultiuserUIProtection.ON_SCREEN_OFF ->
                    SettingsElementState.OK
            }
        }
    }

    private suspend fun getDisableLogsState(selectedData: DataSelected): SettingsElementState =
        when (selectedData) {
            DataSelected.WIPE, DataSelected.NONE ->try {
                if (repository.getLogsStatus()
                ) {
                    SettingsElementState.NOT_NEEDED
                } else {
                    SettingsElementState.OK
                }
            } catch (e: SuperUserException) {
                SettingsElementState.NOT_NEEDED
            }
            DataSelected.ROOT -> try {
                if (repository.getLogsStatus()
                ) {
                    SettingsElementState.UNKNOW
                } else {
                    SettingsElementState.OK
                }
            } catch (e: SuperUserException) {
                SettingsElementState.UNKNOW
            }
            DataSelected.FILES, DataSelected.PROFILES -> try {
                if (repository.getLogsStatus()
                ) {
                    SettingsElementState.REQUIRED
                } else {
                    SettingsElementState.OK
                }
            } catch (e: SuperUserException) {
                SettingsElementState.RECOMMENDED
            }
        }

    private fun getProtectionAvailable(permissions: Permissions, selected: DataSelected, sdkInt: Int): Boolean {
        return when(selected) {
            DataSelected.ROOT -> permissions.isRoot
            DataSelected.PROFILES, DataSelected.FILES -> permissions.isRoot || (permissions.isShizuku && permissions.isOwner)
            // Shizuku can apply some protection settings even when it cannot wipe the device.
            DataSelected.WIPE -> permissions.isShizuku || permissions.canWipeDevice(sdkInt)
            DataSelected.NONE -> false
        }
    }

    private suspend fun getDisableSafeBootState(): SettingsElementState =
        try {
            if (repository.getSafeBootStatus()) {
                SettingsElementState.OK
            } else {
                SettingsElementState.REQUIRED
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SettingsElementState.RECOMMENDED
        }

    private suspend fun getMagiskState(readStatus: suspend () -> Boolean): SettingsElementState =
        try {
            if (readStatus()) {
                SettingsElementState.REQUIRED
            } else {
                SettingsElementState.OK
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SettingsElementState.UNKNOW
        }

    private fun getAppHidingState(
        selectedData: DataSelected,
        permissions: Permissions,
        settings: Settings
    ): SettingsElementState = when (selectedData) {
        DataSelected.WIPE, DataSelected.NONE -> if (settings.hideItself) {
            SettingsElementState.OK
        } else {
            SettingsElementState.NOT_NEEDED
        }
        DataSelected.ROOT -> if (settings.hideItself) {
            SettingsElementState.OK
        } else {
            SettingsElementState.UNKNOW
        }
        DataSelected.FILES, DataSelected.PROFILES -> if (!permissions.isRoot) {
            if (settings.hideItself) {
                SettingsElementState.OK
            } else {
                SettingsElementState.REQUIRED
            }
        } else {
            SettingsElementState.NOT_NEEDED
        }
    }

    private fun getEnableSelfDestructionState(
        selectedData: DataSelected,
        settings: Settings
    ): SettingsElementState = when (selectedData) {
        DataSelected.WIPE, DataSelected.NONE -> if (settings.removeItself) {
            SettingsElementState.OK
        } else {
            SettingsElementState.NOT_NEEDED
        }
        DataSelected.ROOT -> if (settings.removeItself) {
            SettingsElementState.OK
        } else {
            SettingsElementState.UNKNOW
        }
        DataSelected.FILES, DataSelected.PROFILES -> if (settings.removeItself) {
            SettingsElementState.OK
        } else {
            SettingsElementState.REQUIRED
        }
    }

    private fun getSelectedData(
        profilesSelected: Boolean,
        settings: Settings,
        filesSelected: Boolean,
        rootCommandNotEmpty: Boolean
    ): DataSelected = if (profilesSelected) {
        DataSelected.PROFILES
    } else if (settings.wipe) {
        DataSelected.WIPE
    } else if (filesSelected) {
        DataSelected.FILES
    } else if (rootCommandNotEmpty) {
        DataSelected.ROOT
    } else {
        DataSelected.NONE
    }

    private fun getAccessibilityServiceState(settings: Settings): SettingsElementState = if (settings.serviceWorking) {
        SettingsElementState.OK
    } else {
        SettingsElementState.REQUIRED
    }

    private fun getAppVersionState(
        appLatestData: AppLatestVersion?,
        testOnlyNeeded: Boolean
    ): SettingsElementState = if (testOnlyNeeded && !repository.isTestOnly) {
        SettingsElementState.REQUIRED
    } else if (appLatestData == null) {
            SettingsElementState.UNKNOW
    }else if (appLatestData.newVersion || !repository.isTestOnly) {
        SettingsElementState.RECOMMENDED
    } else {
        SettingsElementState.OK
    }

    private data class SelectedActions(
        val fileTargets: FileDeletionTargets,
        val profilesSelected: Boolean,
        val rootCommandNotEmpty: Boolean
    )

    private data class ProtectionChecks(
        val deviceProtectionSettings: DeviceProtectionSettings,
        val appLatestData: AppLatestVersion?,
        val adminBruteforceWarningDisabled: Boolean
    )
}
