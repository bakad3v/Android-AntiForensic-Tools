package com.bakasoft.setupwizard.domain.repository

import com.bakasoft.setupwizard.domain.entities.FileDeletionTargets
import com.sonozaki.entities.AppLatestVersion
import com.sonozaki.entities.BruteforceSettings
import com.sonozaki.entities.ButtonSettings
import com.sonozaki.entities.DeviceProtectionSettings
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.Settings
import com.sonozaki.entities.UsbSettings
import kotlinx.coroutines.flow.Flow

interface SetupWizardRepository {
    val permissions: Flow<Permissions>
    val settings: Flow<Settings>
    val fileDeletionTargets: Flow<FileDeletionTargets>
    val profilesSelected: Flow<Boolean>
    val usbSettings: Flow<UsbSettings>
    val buttonSettings: Flow<ButtonSettings>
    val bruteforceSettings: Flow<BruteforceSettings>
    val deviceProtectionSettings: Flow<DeviceProtectionSettings>
    val appLatestData: Flow<AppLatestVersion?>
    val rootCommandNotEmpty: Flow<Boolean>
    val adminBruteforceWarningDisabled: Flow<Boolean>

    val passwordLengthTriggerSettings: Flow<PasswordLengthTriggerSettings>
    val duressPasswordConfigured: Flow<Boolean>

    val isTestOnly: Boolean

    suspend fun checkUpdates()
    suspend fun refreshProfiles()
    suspend fun setAdminBruteforceWarningDisabled(disabled: Boolean)

    suspend fun getLogsStatus(): Boolean
    suspend fun getSafeBootStatus(): Boolean
    suspend fun getMagiskLogsStatus(): Boolean
    suspend fun getMagiskNotificationsStatus(): Boolean
    suspend fun hasMagiskLogs(): Boolean

    suspend fun setSelfDestruction()
    suspend fun setAppHiding()
    suspend fun disableLogs()
    suspend fun disableSafeBoot()
    suspend fun setupMultiuser()
    suspend fun activateTrim()
}
