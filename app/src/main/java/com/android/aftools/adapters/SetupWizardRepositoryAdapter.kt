package com.android.aftools.adapters

import android.content.Context
import com.bakasoft.appupdater.repository.AppUpdateRepository
import com.bakad3v.dialogs.repository.DialogsRepository
import com.bakasoft.network.RequestResult
import com.bakasoft.setupwizard.domain.repository.SetupWizardRepository
import com.sonozaki.data.files.repository.FilesRepository
import com.sonozaki.data.profiles.repository.ProfilesRepository
import com.sonozaki.data.settings.repositories.BruteforceRepository
import com.sonozaki.data.settings.repositories.ButtonSettingsRepository
import com.sonozaki.data.settings.repositories.DeviceProtectionSettingsRepository
import com.sonozaki.data.settings.repositories.NotificationSettingsRepository
import com.sonozaki.data.settings.repositories.PermissionsRepository
import com.sonozaki.data.settings.repositories.SettingsRepository
import com.sonozaki.data.settings.repositories.UsbSettingsRepository
import com.sonozaki.entities.AppLatestVersion
import com.sonozaki.entities.BruteforceDetectingMethod
import com.sonozaki.entities.BruteforceSettings
import com.sonozaki.entities.ButtonSettings
import com.sonozaki.entities.DeviceProtectionSettings
import com.sonozaki.entities.MultiuserUIProtection
import com.sonozaki.entities.NotificationSettings
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.PowerButtonTriggerOptions
import com.sonozaki.entities.Settings
import com.sonozaki.entities.UsbSettings
import com.sonozaki.entities.VolumeButtonTriggerOptions
import com.sonozaki.password.repository.PasswordManager
import com.sonozaki.root.repository.RootRepository
import com.sonozaki.superuser.superuser.SuperUserManager
import com.sonozaki.utils.TopLevelFunctions.isTestOnlyApp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject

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
    private val notificationSettingsRepository: NotificationSettingsRepository,
    private val dialogsRepository: DialogsRepository,
    private val passwordManager: PasswordManager,
    @ApplicationContext private val context: Context
): SetupWizardRepository {
    override val permissions: Flow<Permissions>
        get() = permissionsRepository.permissions
    override val settings: Flow<Settings>
        get() = combine(settingsRepository.settings, passwordManager.duressPasswordStatus) { settings, configured ->
            // A legacy enabled flag without a credential cannot make the trigger ready.
            settings.copy(runOnDuressPassword = settings.runOnDuressPassword && configured)
        }
    override val filesSelected: Flow<Boolean>
        get() = filesRepository.getFiles().map { it.list.isNotEmpty() }
    override val profilesSelected: Flow<Boolean>
        get() = profilesRepository.getProfiles().map { it?.any { it.toDelete } == true }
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

    override val listeningNotifications = notificationSettingsRepository.notificationSettings.map {
        it == NotificationSettings.ENABLED
    }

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

    override suspend fun setTriggerOnUsb() {
       usbSettingsRepository.setUsbSettings(UsbSettings.RUN_ON_CONNECTION)
    }

    override suspend fun setTriggerOnVolumeButtonClicks() {
        buttonSettingsRepository.setTriggerOnVolumeButtonStatus(VolumeButtonTriggerOptions.ON_VOLUME_UP)
    }

    override suspend fun setTriggerOnPowerButtonClicks() {
        buttonSettingsRepository.setTriggerOnButtonStatus(PowerButtonTriggerOptions.SUPERUSER_WAY)
    }

    override suspend fun setTriggerOnBruteforce() {
        bruteforceRepository.setBruteforceStatus(BruteforceDetectingMethod.ADMIN)
    }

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
