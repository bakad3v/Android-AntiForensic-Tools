package com.android.aftools.adapters

import com.sonozaki.data.settings.repositories.BruteforceRepository
import com.sonozaki.data.settings.repositories.ButtonSettingsRepository
import com.sonozaki.data.settings.repositories.DeviceProtectionSettingsRepository
import com.sonozaki.data.settings.repositories.NotificationSettingsRepository
import com.sonozaki.data.settings.repositories.PasswordLengthTriggerRepository
import com.sonozaki.data.settings.repositories.PermissionsRepository
import com.sonozaki.data.settings.repositories.SettingsRepository
import com.sonozaki.data.settings.repositories.UsbSettingsRepository
import com.sonozaki.entities.BruteforceDetectingMethod
import com.sonozaki.entities.BruteforceSettings
import com.sonozaki.entities.ButtonSettings
import com.sonozaki.entities.DeviceProtectionSettings
import com.sonozaki.entities.MultiuserUIProtection
import com.sonozaki.entities.NotificationSettings
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.PowerButtonTriggerOptions
import com.sonozaki.entities.Settings
import com.sonozaki.entities.Theme
import com.sonozaki.entities.UsbSettings
import com.sonozaki.entities.VolumeButtonTriggerOptions
import com.sonozaki.password.repository.PasswordManager
import com.sonozaki.settings.domain.repository.SettingsScreenRepository
import com.sonozaki.settings.domain.repository.SettingsScreenRepository.DuressPasswordSaveResult
import com.sonozaki.utils.isDuressPasswordTriggerSupported
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject

class SettingsAdapter @Inject constructor(
    private val usbSettingsRepository: UsbSettingsRepository,
    private val settingsRepository: SettingsRepository,
    private val buttonSettingsRepository: ButtonSettingsRepository,
    private val bruteforceRepository: BruteforceRepository,
    private val permissionsRepository: PermissionsRepository,
    private val deviceProtectionSettingsRepository: DeviceProtectionSettingsRepository,
    private val notificationSettingsRepository: NotificationSettingsRepository,
    private val passwordLengthTriggerRepository: PasswordLengthTriggerRepository,
    private val passwordManager: PasswordManager
) : SettingsScreenRepository {
    // Keep switch changes ordered with saves that write the credential and setting separately.
    private val duressSettingsMutex = Mutex()

    override val settings: Flow<Settings>
        get() = settingsRepository.settings
    override val permissions: Flow<Permissions>
        get() = permissionsRepository.permissions
    override val usbSettings: Flow<UsbSettings>
        get() = usbSettingsRepository.usbSettings
    override val bruteForceSettings: Flow<BruteforceSettings>
        get() = bruteforceRepository.bruteforceSettings
    override val buttonSettings: Flow<ButtonSettings>
        get() = buttonSettingsRepository.buttonSettings
    override val deviceProtectionSettings: Flow<DeviceProtectionSettings>
        get() = deviceProtectionSettingsRepository.deviceProtectionSettings

    override val notificationSettings: Flow<NotificationSettings>
        get() = notificationSettingsRepository.notificationSettings

    override val passwordLengthTriggerSettings: Flow<PasswordLengthTriggerSettings>
        get() = passwordLengthTriggerRepository.settings

    override val duressPasswordConfigured: Flow<Boolean>
        get() = passwordManager.duressPasswordStatus

    override suspend fun setPasswordLengthTriggerLength(length: Int, enableTrigger: Boolean) {
        passwordLengthTriggerRepository.setLength(length, enableTrigger)
    }

    override suspend fun setPasswordLengthTriggerEnabled(enabled: Boolean) {
        passwordLengthTriggerRepository.setEnabled(enabled)
    }

    override suspend fun setTheme(theme: Theme) {
        settingsRepository.setTheme(theme)
    }

    override suspend fun setDeleteApps(new: Boolean) {
        settingsRepository.setDeleteApps(new)
    }

    override suspend fun setDeleteFiles(new: Boolean) {
        settingsRepository.setDeleteFiles(new)
    }

    override suspend fun setTRIM(new: Boolean) {
        settingsRepository.setTRIM(new)
    }

    override suspend fun setWipe(new: Boolean) {
        settingsRepository.setWipe(new)
    }

    override suspend fun setOwnerStatus(active: Boolean) {
        permissionsRepository.setOwnerStatus(active)
    }

    override suspend fun setRootStatus(status: Boolean) {
        permissionsRepository.setRootStatus(status)
    }

    override suspend fun setUsbSettings(settings: UsbSettings) {
        usbSettingsRepository.setUsbSettings(settings)
    }

    override suspend fun setBruteforceLimit(limit: Int) {
        bruteforceRepository.setBruteforceLimit(limit)
    }

    override suspend fun setBruteforceStatus(status: BruteforceDetectingMethod) {
        bruteforceRepository.setBruteforceStatus(status)
    }

    override suspend fun setRunRoot(new: Boolean) {
        settingsRepository.setRunRoot(new)
    }

    override suspend fun sendBroadcast(status: Boolean) {
        settingsRepository.sendBroadcast(status)
    }

    override suspend fun setRemoveItself(new: Boolean) {
        settingsRepository.setRemoveItself(new)
    }

    override suspend fun setLogdOnStart(new: Boolean) {
        settingsRepository.setLogdOnStart(new)
    }

    override suspend fun setLogdOnBoot(new: Boolean) {
        settingsRepository.setLogdOnBoot(new)
    }

    override suspend fun setHide(status: Boolean) {
        settingsRepository.setHide(status)
    }

    override suspend fun setClearData(status: Boolean) {
        settingsRepository.setClearData(status)
    }

    override suspend fun setClearItself(status: Boolean) {
        settingsRepository.setClearItself(status)
    }

    override suspend fun setRunOnDuressPassword(status: Boolean) {
        duressSettingsMutex.withLock {
            if (!status || (isDuressPasswordTriggerSupported() && duressPasswordConfigured.first())) {
                settingsRepository.setRunOnDuressPassword(status)
            }
        }
    }

    override suspend fun setDuressPassword(
        password: CharArray,
        enableTrigger: Boolean
    ): DuressPasswordSaveResult {
        try {
            return duressSettingsMutex.withLock {
                // An upgrade with no app password to copy can leave a stale enabled flag.
                // Keep the first credential save from activating that flag.
                if (!duressPasswordConfigured.first()) {
                    settingsRepository.setRunOnDuressPassword(false)
                }
                passwordManager.setDuressPassword(password)
                if (!enableTrigger) return@withLock DuressPasswordSaveResult.SAVED

                // The password is already saved. Report activation separately if the service
                // stopped during the save or reading or writing its setting failed.
                try {
                    if (!isDuressPasswordTriggerSupported() || !settingsRepository.settings.first().serviceWorking) {
                        DuressPasswordSaveResult.TRIGGER_NOT_ENABLED
                    } else {
                        settingsRepository.setRunOnDuressPassword(true)
                        DuressPasswordSaveResult.SAVED
                    }
                } catch (_: IOException) {
                    DuressPasswordSaveResult.TRIGGER_NOT_ENABLED
                }
            }
        } finally {
            password.fill('\u0000')
        }
    }

    override suspend fun updateLatency(latency: Int) {
        buttonSettingsRepository.updateLatency(latency)
    }

    override suspend fun updateRootLatency(latency: Int) {
        buttonSettingsRepository.updateRootLatency(latency)
    }

    override suspend fun updateAllowedClicks(allowedClicks: Int) {
        buttonSettingsRepository.updateAllowedClicks(allowedClicks)
    }

    override suspend fun setTriggerOnButtonStatus(status: PowerButtonTriggerOptions) {
        buttonSettingsRepository.setTriggerOnButtonStatus(status)
    }

    override suspend fun setTriggerOnVolumeButtonStatus(status: VolumeButtonTriggerOptions) {
        buttonSettingsRepository.setTriggerOnVolumeButtonStatus(status)
    }

    override suspend fun setTriggerOnVolumeButtonLatency(latency: Int) {
        buttonSettingsRepository.updateVolumeLatency(latency)
    }

    override suspend fun setVolumeButtonAllowedClicks(clicks: Int) {
        buttonSettingsRepository.updateAllowedVolumeButtonClicks(clicks)
    }

    override suspend fun changeRebootDelay(delay: Int) {
        deviceProtectionSettingsRepository.changeRebootDelay(delay)
    }

    override suspend fun changeMultiuserUIProtection(multiuserUIProtection: MultiuserUIProtection) {
        deviceProtectionSettingsRepository.changeMultiuserUIProtection(multiuserUIProtection)
    }

    override suspend fun changeRebootOnLockStatus(status: Boolean) {
        deviceProtectionSettingsRepository.changeRebootOnLockStatus(status)
    }

    override suspend fun setScreenshotsStatus(status: Boolean) {
        settingsRepository.setScreenshotsStatus(status)
    }
}
