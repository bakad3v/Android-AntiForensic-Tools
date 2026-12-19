package com.bakasoft.setupwizard.domain

import com.bakasoft.setupwizard.domain.entities.AppState
import com.bakasoft.setupwizard.domain.entities.PermissionsState
import com.bakasoft.setupwizard.domain.entities.SettingsElementState
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.NOT_NEEDED
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.OK
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.RECOMMENDED
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.REQUIRED
import com.bakasoft.setupwizard.domain.entities.SetupWizardState
import com.bakasoft.setupwizard.domain.entities.TriggerStatus
import com.bakasoft.setupwizard.domain.entities.WizardElement
import com.bakasoft.setupwizard.domain.entities.WizardElement.TRIGGER_ON_BRUTEFORCE
import com.bakasoft.setupwizard.domain.entities.WizardElement.TRIGGER_ON_CLICKS
import com.bakasoft.setupwizard.domain.entities.WizardElement.TRIGGER_ON_PASSWORD
import com.bakasoft.setupwizard.domain.entities.WizardElement.TRIGGER_ON_PASSWORD_LENGTH
import com.bakasoft.setupwizard.domain.entities.WizardElement.TRIGGER_ON_USB
import com.bakasoft.setupwizard.domain.usecases.GetWizardStateUseCase
import com.sonozaki.entities.AppLatestVersion
import com.sonozaki.entities.BruteforceDetectingMethod
import com.sonozaki.entities.BruteforceSettings
import com.sonozaki.entities.ButtonSettings
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.PowerButtonTriggerOptions
import com.sonozaki.entities.UsbSettings
import com.sonozaki.entities.VolumeButtonTriggerOptions
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GetWizardStateUseCaseTest {
    @Test
    fun wizardLoadsBeforeVersionCheckAndUpdatesWhenItFinishes() = runBlocking {
        val repository = FakeWizardRepository()
        val versions = withTimeout(5_000) {
            GetWizardStateUseCase(repository)(sdkInt = 35)
                .map { it.dataMap.getValue(WizardElement.CORRECT_APP_VERSION) }
                .distinctUntilChanged()
                .onEach {
                    if (it == SettingsElementState.UNKNOW) {
                        repository.appLatestData.emit(AppLatestVersion("", "", false, true, "2.0.4"))
                    }
                }
                .take(2)
                .toList()
        }
        assertEquals(listOf(SettingsElementState.UNKNOW, OK), versions)
    }

    @Test
    fun triggerStatesFollowTheWizardRules() = runBlocking {
        checkTriggers("none", REQUIRED, REQUIRED, REQUIRED, REQUIRED, REQUIRED)
        checkTriggers("password length", NOT_NEEDED, OK, NOT_NEEDED, NOT_NEEDED, NOT_NEEDED) {
            passwordLengthTriggerSettings.value = validLength
        }
        checkTriggers("volume", NOT_NEEDED, NOT_NEEDED, OK, NOT_NEEDED, NOT_NEEDED) {
            buttonSettings.value = volume
        }
        checkTriggers("legacy power", NOT_NEEDED, NOT_NEEDED, RECOMMENDED, NOT_NEEDED, NOT_NEEDED) {
            buttonSettings.value = legacyPower
        }
        checkTriggers("power and volume", NOT_NEEDED, NOT_NEEDED, RECOMMENDED, NOT_NEEDED, NOT_NEEDED) {
            buttonSettings.value = volume.copy(triggerOnButton = PowerButtonTriggerOptions.DEPRECATED_WAY)
        }
        checkTriggers("legacy power and invalid volume", NOT_NEEDED, NOT_NEEDED, REQUIRED, NOT_NEEDED, NOT_NEEDED) {
            buttonSettings.value = volume.copy(
                triggerOnButton = PowerButtonTriggerOptions.DEPRECATED_WAY,
                volumeButtonAllowedClicks = 0
            )
        }
        checkTriggers("USB reboot without reboot rights", REQUIRED, REQUIRED, REQUIRED, REQUIRED, REQUIRED) {
            permissions.value = Permissions(isAdmin = true)
            usbSettings.value = UsbSettings.REBOOT_ON_CONNECTION
        }
        checkTriggers("USB reboot", REQUIRED, REQUIRED, REQUIRED, RECOMMENDED, REQUIRED) {
            usbSettings.value = UsbSettings.REBOOT_ON_CONNECTION
        }
        checkTriggers("legacy brute force", REQUIRED, REQUIRED, REQUIRED, REQUIRED, REQUIRED) {
            bruteforceSettings.value = legacyBruteForce
        }
        checkTriggers("USB reboot and legacy brute force", REQUIRED, REQUIRED, REQUIRED, RECOMMENDED, REQUIRED) {
            usbSettings.value = UsbSettings.REBOOT_ON_CONNECTION
            bruteforceSettings.value = legacyBruteForce
        }
        checkTriggers("USB actions and legacy brute force", NOT_NEEDED, NOT_NEEDED, NOT_NEEDED, OK, REQUIRED) {
            usbSettings.value = UsbSettings.RUN_ON_CONNECTION
            bruteforceSettings.value = legacyBruteForce
        }
        checkTriggers("length and USB reboot", NOT_NEEDED, OK, NOT_NEEDED, RECOMMENDED, NOT_NEEDED) {
            passwordLengthTriggerSettings.value = validLength
            usbSettings.value = UsbSettings.REBOOT_ON_CONNECTION
        }
        checkTriggers("admin detection without admin", REQUIRED, REQUIRED, REQUIRED, REQUIRED, REQUIRED) {
            permissions.value = Permissions(isRoot = true)
            bruteforceSettings.value = adminBruteForce
        }
        checkTriggers("admin detection with admin", NOT_NEEDED, NOT_NEEDED, NOT_NEEDED, NOT_NEEDED, OK) {
            permissions.value = Permissions(isAdmin = true)
            bruteforceSettings.value = adminBruteForce
            settings.value = settings.value.copy(serviceWorking = false)
        }
        checkTriggers("length and missing duress credential", REQUIRED, OK, NOT_NEEDED, NOT_NEEDED, NOT_NEEDED) {
            passwordLengthTriggerSettings.value = validLength
            settings.value = settings.value.copy(runOnDuressPassword = true)
        }
        checkTriggers("duress with credential", OK, NOT_NEEDED, NOT_NEEDED, NOT_NEEDED, NOT_NEEDED) {
            settings.value = settings.value.copy(runOnDuressPassword = true)
            duressPasswordConfigured.value = true
        }
    }

    @Test
    fun unsupportedDuressIgnoresTheSavedConfigurationAtTheVersionCutoff() = runBlocking {
        val repository = FakeWizardRepository().apply {
            settings.value = settings.value.copy(runOnDuressPassword = true)
            duressPasswordConfigured.value = true
        }

        assertEquals(OK, repository.wizardState(sdkInt = 36).dataMap[TRIGGER_ON_PASSWORD])
        val unsupported = repository.wizardState(sdkInt = 37)
        assertEquals(NOT_NEEDED, unsupported.dataMap[TRIGGER_ON_PASSWORD])
        assertEquals(TriggerStatus.UNSUPPORTED, unsupported.triggerStatuses[TRIGGER_ON_PASSWORD])
        assertEquals(REQUIRED, unsupported.dataMap[TRIGGER_ON_PASSWORD_LENGTH])

        repository.passwordLengthTriggerSettings.value = validLength
        assertEquals(OK, repository.wizardState(sdkInt = 37).dataMap[TRIGGER_ON_PASSWORD_LENGTH])
    }

    @Test
    fun lengthChangesDistinguishDisabledInvalidAndUsableSettings() = runBlocking {
        val repository = FakeWizardRepository()
        assertEquals(TriggerStatus.DISABLED, repository.wizardState().triggerStatuses[TRIGGER_ON_PASSWORD_LENGTH])

        for (invalidLength in listOf(null, 3, 257)) {
            repository.passwordLengthTriggerSettings.value = PasswordLengthTriggerSettings(invalidLength, enabled = true)
            val state = repository.wizardState()
            assertEquals(TriggerStatus.MISCONFIGURED, state.triggerStatuses[TRIGGER_ON_PASSWORD_LENGTH])
            assertEquals(REQUIRED, state.dataMap[TRIGGER_ON_USB])
        }

        for (validLength in listOf(4, 256)) {
            repository.passwordLengthTriggerSettings.value = PasswordLengthTriggerSettings(validLength, enabled = true)
            assertEquals(OK, repository.wizardState().dataMap[TRIGGER_ON_PASSWORD_LENGTH])
        }
        repository.passwordLengthTriggerSettings.value = validLength.copy(enabled = false)
        assertEquals(REQUIRED, repository.wizardState().dataMap[TRIGGER_ON_PASSWORD_LENGTH])
    }

    @Test
    fun anOpenWizardReevaluatesTheMinimumAfterLengthChangesAndPermissionRevocation() = runBlocking {
        val repository = FakeWizardRepository()

        val states = withTimeout(5_000) {
            GetWizardStateUseCase(repository)(sdkInt = 35)
                .map { it.dataMap.getValue(TRIGGER_ON_PASSWORD_LENGTH) to it.dataMap.getValue(TRIGGER_ON_USB) }
                .distinctUntilChanged()
                .onEach { (lengthState, usbState) ->
                    when (lengthState to usbState) {
                        REQUIRED to REQUIRED -> {
                            if (!repository.passwordLengthTriggerSettings.value.enabled) {
                                repository.passwordLengthTriggerSettings.value = validLength
                            }
                        }
                        OK to NOT_NEEDED -> repository.settings.value = repository.settings.value.copy(serviceWorking = false)
                    }
                }
                .take(3)
                .toList()
        }

        assertEquals(listOf(REQUIRED to REQUIRED, OK to NOT_NEEDED, REQUIRED to REQUIRED), states)
    }

    @Test
    fun losingRootMarksTheCombinedRowRequiredWhileVolumeStillCounts() = runBlocking {
        val repository = FakeWizardRepository().apply {
            buttonSettings.value = volume.copy(triggerOnButton = PowerButtonTriggerOptions.SUPERUSER_WAY)
        }
        assertEquals(OK, repository.wizardState().dataMap[TRIGGER_ON_CLICKS])

        repository.permissions.value = Permissions()
        val withVolume = repository.wizardState()
        assertEquals(REQUIRED, withVolume.dataMap[TRIGGER_ON_CLICKS])
        assertEquals(TriggerStatus.MISCONFIGURED, withVolume.triggerStatuses[TRIGGER_ON_CLICKS])
        assertEquals(NOT_NEEDED, withVolume.dataMap[TRIGGER_ON_USB])

        repository.buttonSettings.value = repository.buttonSettings.value.copy(triggerOnVolumeButton = VolumeButtonTriggerOptions.IGNORE)
        assertEquals(REQUIRED, repository.wizardState().dataMap[TRIGGER_ON_USB])
    }

    @Test
    fun missingAccessibilityTakesPrecedenceOverModeRecommendations() = runBlocking {
        val repository = FakeWizardRepository().apply {
            passwordLengthTriggerSettings.value = validLength
            buttonSettings.value = legacyPower
            usbSettings.value = UsbSettings.REBOOT_ON_CONNECTION
            settings.value = settings.value.copy(serviceWorking = false)
        }
        val state = repository.wizardState()
        assertEquals(REQUIRED, state.dataMap[TRIGGER_ON_PASSWORD_LENGTH])
        assertEquals(REQUIRED, state.dataMap[TRIGGER_ON_CLICKS])
        assertEquals(REQUIRED, state.dataMap[TRIGGER_ON_USB])
        assertEquals(REQUIRED, state.dataMap[WizardElement.ACCESSIBILITY_SERVICE])
    }

    @Test
    fun losingRootForASelectedCommandLeavesIndependentTriggersReady() = runBlocking {
        val repository = FakeWizardRepository().apply {
            passwordLengthTriggerSettings.value = validLength
            rootCommandNotEmpty.value = true
            settings.value = settings.value.copy(runRoot = true)
            bruteforceSettings.value = adminBruteForce
            permissions.value = Permissions(isRoot = true, isAdmin = true)
        }
        assertEquals(PermissionsState.PERFECT, repository.wizardState().permissionsState)

        repository.permissions.value = Permissions(isAdmin = true)
        val state = repository.wizardState()
        assertEquals(PermissionsState.NOT_ENOUGH, state.permissionsState)
        assertEquals(REQUIRED, state.dataMap[WizardElement.SUPERUSER_PERMISSIONS])
        assertEquals(OK, state.dataMap[TRIGGER_ON_PASSWORD_LENGTH])
        assertEquals(OK, state.dataMap[TRIGGER_ON_BRUTEFORCE])
        assertEquals(NOT_NEEDED, state.dataMap[TRIGGER_ON_USB])
    }

    @Test
    fun onlyAdminBruteForceRequiresAdminRightsEvenWithRoot() = runBlocking {
        val repository = FakeWizardRepository()
        assertEquals(PermissionsState.PERFECT, repository.wizardState().permissionsState)
        repository.bruteforceSettings.value = legacyBruteForce
        assertEquals(PermissionsState.PERFECT, repository.wizardState().permissionsState)
        assertEquals(REQUIRED, repository.wizardState().dataMap[TRIGGER_ON_BRUTEFORCE])

        repository.bruteforceSettings.value = adminBruteForce
        assertEquals(PermissionsState.NOT_ENOUGH, repository.wizardState().permissionsState)
        repository.permissions.value = Permissions(isRoot = true, isAdmin = true)
        assertEquals(PermissionsState.PERFECT, repository.wizardState().permissionsState)
        assertEquals(OK, repository.wizardState().dataMap[TRIGGER_ON_BRUTEFORCE])
        repository.permissions.value = Permissions(isRoot = true)
        assertEquals(PermissionsState.NOT_ENOUGH, repository.wizardState().permissionsState)
        assertEquals(REQUIRED, repository.wizardState().dataMap[TRIGGER_ON_BRUTEFORCE])
    }

    @Test
    fun nonRootPermissionsKeepTheirRatingWithoutUnnecessaryAdminRights() = runBlocking {
        val repository = FakeWizardRepository().apply {
            permissions.value = Permissions(isOwner = true, isShizuku = true)
            settings.value = settings.value.copy(wipe = true)
        }
        assertEquals(PermissionsState.PROBABLY_ENOUGH, repository.wizardState().permissionsState)
        repository.permissions.value = repository.permissions.value.copy(isAdmin = true)
        assertEquals(PermissionsState.PROBABLY_ENOUGH, repository.wizardState().permissionsState)
    }

    @Test
    fun selectedActionsRetainTheirPermissionsAndWipeKeepsItsAndroid13Cutoff() = runBlocking {
        val repository = FakeWizardRepository().apply {
            permissions.value = Permissions(isAdmin = true)
            settings.value = settings.value.copy(wipe = true)
        }
        assertEquals(PermissionsState.PROBABLY_ENOUGH, repository.wizardState(sdkInt = 33).permissionsState)
        assertEquals(PermissionsState.NOT_ENOUGH, repository.wizardState(sdkInt = 34).permissionsState)

        repository.settings.value = repository.settings.value.copy(wipe = false)
        repository.profilesSelected.value = true
        assertEquals(PermissionsState.NOT_ENOUGH, repository.wizardState().permissionsState)
        repository.profilesSelected.value = false
        repository.rootCommandNotEmpty.value = true
        assertEquals(PermissionsState.NOT_ENOUGH, repository.wizardState().permissionsState)
    }

    @Test
    fun shizukuAloneDoesNotGrantWipePermission() = runBlocking {
        val repository = FakeWizardRepository().apply {
            permissions.value = Permissions(isShizuku = true)
            settings.value = settings.value.copy(wipe = true)
        }

        val state = repository.wizardState()
        assertEquals(PermissionsState.NOT_ENOUGH, state.permissionsState)
        assertTrue(state.protectionFixActive)
    }

    @Test
    fun grantedAdminRightsStillRequireTestOnlyForSelfRemoval() = runBlocking {
        val repository = FakeWizardRepository().apply {
            isTestOnly = false
            permissions.value = Permissions(isAdmin = true, isRoot = true)
            settings.value = settings.value.copy(removeItself = true)
        }
        val withAdmin = repository.wizardState()
        assertEquals(REQUIRED, withAdmin.dataMap[WizardElement.CORRECT_APP_VERSION])
        assertTrue(withAdmin.showAdminBruteforceTestOnlyWarning)
        repository.permissions.value = Permissions(isRoot = true)
        assertFalse(repository.wizardState().showAdminBruteforceTestOnlyWarning)
    }

    @Test
    fun overallWizardStateUsesRequiredBeforeRecommendedAndIgnoresUnusedTriggers() = runBlocking {
        val repository = FakeWizardRepository().apply {
            settings.value = settings.value.copy(wipe = true)
            passwordLengthTriggerSettings.value = validLength
        }
        assertEquals(AppState.NICE, repository.wizardState().state)

        repository.buttonSettings.value = legacyPower
        assertEquals(AppState.WITH_WARNINGS, repository.wizardState().state)

        repository.bruteforceSettings.value = legacyBruteForce
        assertEquals(AppState.BAD, repository.wizardState().state)
    }

    private suspend fun checkTriggers(
        scenario: String,
        duress: SettingsElementState,
        length: SettingsElementState,
        clicks: SettingsElementState,
        usb: SettingsElementState,
        bruteForce: SettingsElementState,
        configure: FakeWizardRepository.() -> Unit = {}
    ) {
        val dataMap = FakeWizardRepository().apply(configure).wizardState().dataMap
        assertEquals("$scenario (duress)", duress, dataMap[TRIGGER_ON_PASSWORD])
        assertEquals("$scenario (length)", length, dataMap[TRIGGER_ON_PASSWORD_LENGTH])
        assertEquals("$scenario (clicks)", clicks, dataMap[TRIGGER_ON_CLICKS])
        assertEquals("$scenario (USB)", usb, dataMap[TRIGGER_ON_USB])
        assertEquals("$scenario (brute force)", bruteForce, dataMap[TRIGGER_ON_BRUTEFORCE])
    }

    private suspend fun FakeWizardRepository.wizardState(sdkInt: Int = 35): SetupWizardState.Data =
        GetWizardStateUseCase(this)(sdkInt).first()

    private val validLength = PasswordLengthTriggerSettings(length = 12, enabled = true)
    private val volume = ButtonSettings(triggerOnVolumeButton = VolumeButtonTriggerOptions.ON_VOLUME_UP)
    private val legacyPower = ButtonSettings(triggerOnButton = PowerButtonTriggerOptions.DEPRECATED_WAY)
    private val legacyBruteForce = BruteforceSettings(detectingMethod = BruteforceDetectingMethod.ACCESSIBILITY_SERVICE)
    private val adminBruteForce = BruteforceSettings(detectingMethod = BruteforceDetectingMethod.ADMIN)
}
