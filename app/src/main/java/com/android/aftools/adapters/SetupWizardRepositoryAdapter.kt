package com.android.aftools.adapters

import android.content.Context
import com.bakasoft.appupdater.repository.AppUpdateRepository
import com.bakad3v.dialogs.repository.DialogsRepository
import com.bakasoft.network.RequestResult
import com.bakasoft.setupwizard.domain.entities.FileDeletionTargets
import com.bakasoft.setupwizard.domain.repository.SetupWizardRepository
import com.sonozaki.data.files.repository.FilesRepository
import com.sonozaki.data.profiles.repository.ProfilesRepository
import com.sonozaki.data.settings.repositories.BruteforceRepository
import com.sonozaki.data.settings.repositories.ButtonSettingsRepository
import com.sonozaki.data.settings.repositories.DeviceProtectionSettingsRepository
import com.sonozaki.data.settings.repositories.PasswordLengthTriggerRepository
import com.sonozaki.data.settings.repositories.PermissionsRepository
import com.sonozaki.data.settings.repositories.SettingsRepository
import com.sonozaki.data.settings.repositories.UsbSettingsRepository
import com.sonozaki.entities.AppLatestVersion
import com.sonozaki.entities.BruteforceSettings
import com.sonozaki.entities.ButtonSettings
import com.sonozaki.entities.DeviceProtectionSettings
import com.sonozaki.entities.MultiuserUIProtection
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.Settings
import com.sonozaki.entities.UsbSettings
import com.sonozaki.password.repository.PasswordManager
import com.sonozaki.resources.IO_DISPATCHER
import com.sonozaki.root.repository.RootRepository
import com.sonozaki.superuser.superuser.SuperUserManager
import com.sonozaki.utils.TopLevelFunctions.isTestOnlyApp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Named

class SetupWizardRepositoryAdapter @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val filesRepository: FilesRepository,
    private val profilesRepository: ProfilesRepository,
    private val usbSettingsRepository: UsbSettingsRepository,
    private val buttonSettingsRepository: ButtonSettingsRepository,
    private val bruteforceRepository: BruteforceRepository,
    private val permissionsRepository: PermissionsRepository,
    private val deviceProtectionSettingsRepository: DeviceProtectionSettingsRepository,
    private val appUpdateRepository: AppUpdateRepository,
    private val superUserManager: SuperUserManager,
    private val rootRepository: RootRepository,
    private val passwordLengthTriggerRepository: PasswordLengthTriggerRepository,
    private val dialogsRepository: DialogsRepository,
    private val passwordManager: PasswordManager,
    @ApplicationContext private val context: Context,
    @Named(IO_DISPATCHER) private val ioDispatcher: CoroutineDispatcher
): SetupWizardRepository {
    override val permissions: Flow<Permissions>
        get() = permissionsRepository.permissions
    override val settings: Flow<Settings>
        get() = settingsRepository.settings
    override val duressPasswordConfigured
        get() = passwordManager.duressPasswordStatus
    override val passwordLengthTriggerSettings
        get() = passwordLengthTriggerRepository.settings
    override val fileDeletionTargets: Flow<FileDeletionTargets> = filesRepository.getFiles().map { files ->
        if (files.list.isEmpty()) return@map FileDeletionTargets.NONE

        // The picker persists read/write access for each saved file or tree URI. Read the current
        // grants whenever the wizard collects the list, including after returning from settings.
        val grantedUris = context.contentResolver.persistedUriPermissions.mapNotNullTo(mutableSetOf()) {
            if (it.isReadPermission && it.isWritePermission) it.uri.toString() else null
        }
        if (files.list.all { it.uri in grantedUris }) FileDeletionTargets.HAS_ACCESS
        else FileDeletionTargets.MISSING_ACCESS
    }.flowOn(ioDispatcher)
    override val profilesSelected: Flow<Boolean>
        // Saved selections remain relevant when the device profile list cannot be loaded.
        get() = profilesRepository.getProfilesToDelete().map { it.isNotEmpty() }
    override val usbSettings: Flow<UsbSettings>
        get() = usbSettingsRepository.usbSettings
    override val buttonSettings: Flow<ButtonSettings>
        get() = buttonSettingsRepository.buttonSettings
    override val bruteforceSettings: Flow<BruteforceSettings>
        get() = bruteforceRepository.bruteforceSettings
    override val deviceProtectionSettings: Flow<DeviceProtectionSettings>
        get() = deviceProtectionSettingsRepository.deviceProtectionSettings
    override val appLatestData: Flow<AppLatestVersion?>
        get() = appUpdateRepository.appUpdateDataFlow.map {
            when(it) {
                is RequestResult.Error -> null
                is RequestResult.Data<AppLatestVersion> -> it.data
            }
        }

    override val isTestOnly: Boolean
        get() = context.isTestOnlyApp()

    override val rootCommandNotEmpty = rootRepository.getRootCommand().map { it.isNotBlank() }

    override val adminBruteforceWarningDisabled =
        dialogsRepository.adminBruteforceWarningDisabled

    override suspend fun checkUpdates() {
        appUpdateRepository.checkUpdates()
    }

    override suspend fun refreshProfiles() {
        profilesRepository.refreshDeviceProfiles()
    }

    override suspend fun setAdminBruteforceWarningDisabled(disabled: Boolean) {
        dialogsRepository.setAdminBruteforceWarningDisabled(disabled)
    }

    override suspend fun getLogsStatus(): Boolean =
        superUserManager.getSuperUser().getLogsStatus()

    override suspend fun getSafeBootStatus(): Boolean =
        superUserManager.getSuperUser().getSafeBootStatus()

    override suspend fun getMagiskLogsStatus(): Boolean =
        superUserManager.getSuperUser().getMagiskLogsStatus()

    override suspend fun getMagiskNotificationsStatus(): Boolean =
        superUserManager.getSuperUser().getMagiskNotificationsStatus()

    override suspend fun hasMagiskLogs(): Boolean =
        superUserManager.getSuperUser().checkMagickLogsExistence()

    override suspend fun setSelfDestruction() {
        settingsRepository.setRemoveItself(true)
    }

    override suspend fun setAppHiding() {
        settingsRepository.setHide(true)
    }

    override suspend fun disableLogs() {
        superUserManager.getSuperUser().changeLogsStatus(false)

    }

    override suspend fun disableSafeBoot() {
        superUserManager.getSuperUser().setSafeBootStatus(true)
    }

    override suspend fun setupMultiuser() {
        deviceProtectionSettingsRepository.changeMultiuserUIProtection(MultiuserUIProtection.ON_SCREEN_OFF)
    }

    override suspend fun activateTrim() {
        settingsRepository.setTRIM(true)
    }

}
