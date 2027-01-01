package com.bakasoft.setupwizard.domain

import com.bakasoft.setupwizard.domain.entities.FileDeletionTargets
import com.bakasoft.setupwizard.domain.repository.SetupWizardRepository
import com.sonozaki.entities.AppLatestVersion
import com.sonozaki.entities.BruteforceSettings
import com.sonozaki.entities.ButtonSettings
import com.sonozaki.entities.DeviceProtectionSettings
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.Settings
import com.sonozaki.entities.UsbSettings
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeWizardRepository : SetupWizardRepository {
    override val settings = MutableStateFlow(Settings(serviceWorking = true))
    override val permissions = MutableStateFlow(Permissions(isRoot = true))
    override val fileDeletionTargets = MutableStateFlow(FileDeletionTargets.NONE)
    override val profilesSelected = MutableStateFlow(false)
    override val usbSettings = MutableStateFlow(UsbSettings.DO_NOTHING)
    override val buttonSettings = MutableStateFlow(ButtonSettings())
    override val bruteforceSettings = MutableStateFlow(BruteforceSettings())
    override val passwordLengthTriggerSettings = MutableStateFlow(PasswordLengthTriggerSettings())
    override val duressPasswordConfigured = MutableStateFlow(false)
    override val deviceProtectionSettings = MutableStateFlow(DeviceProtectionSettings())
    override val appLatestData = MutableStateFlow<AppLatestVersion?>(null)
    override val rootCommandNotEmpty = MutableStateFlow(false)
    override val adminBruteforceWarningDisabled = MutableStateFlow(false)
    override var isTestOnly = true

    override suspend fun checkUpdates() = Unit
    override suspend fun refreshProfiles() = Unit
    override suspend fun setAdminBruteforceWarningDisabled(disabled: Boolean) {
        adminBruteforceWarningDisabled.value = disabled
    }

    val appliedProtection = mutableSetOf<String>()
    override suspend fun getLogsStatus() = false
    override suspend fun getSafeBootStatus() = true
    override suspend fun getMagiskLogsStatus() = false
    override suspend fun getMagiskNotificationsStatus() = false
    override suspend fun hasMagiskLogs() = false
    override suspend fun setSelfDestruction() { appliedProtection.add("self-destruction") }
    override suspend fun setAppHiding() { appliedProtection.add("app hiding") }
    override suspend fun disableLogs() { appliedProtection.add("logs") }
    override suspend fun disableSafeBoot() { appliedProtection.add("safe boot") }
    override suspend fun setupMultiuser() { appliedProtection.add("multiuser") }
    override suspend fun activateTrim() { appliedProtection.add("trim") }
}
