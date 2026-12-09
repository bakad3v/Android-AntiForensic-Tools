package com.bakasoft.setupwizard.domain.usecases

import com.bakasoft.setupwizard.domain.entities.TriggerStatus
import com.bakasoft.setupwizard.domain.entities.WizardElement
import com.sonozaki.entities.BruteforceDetectingMethod
import com.sonozaki.entities.BruteforceSettings
import com.sonozaki.entities.ButtonSettings
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.PowerButtonTriggerOptions
import com.sonozaki.entities.Settings
import com.sonozaki.entities.UsbSettings
import com.sonozaki.entities.VolumeButtonTriggerOptions

internal data class TriggerConfiguration(
    val usb: UsbSettings,
    val buttons: ButtonSettings,
    val bruteForce: BruteforceSettings,
    val passwordLength: PasswordLengthTriggerSettings,
    val duressPasswordConfigured: Boolean
)

internal fun evaluateWizardTriggers(
    configuration: TriggerConfiguration,
    settings: Settings,
    permissions: Permissions,
    duressSupported: Boolean
): Pair<Map<WizardElement, TriggerStatus>, Boolean> {
    // The service handles accessibility-based triggers. Admin detection uses its own receiver.
    val accessibilityServiceWorking = settings.serviceWorking
    val duress = when {
        !duressSupported -> TriggerStatus.UNSUPPORTED
        !settings.runOnDuressPassword -> TriggerStatus.DISABLED
        !configuration.duressPasswordConfigured || !accessibilityServiceWorking -> TriggerStatus.MISCONFIGURED
        else -> TriggerStatus.ENABLED
    }
    val configuredLength = configuration.passwordLength.length
    val passwordLength = when {
        !configuration.passwordLength.enabled -> TriggerStatus.DISABLED
        configuredLength == null || configuredLength !in PasswordLengthTriggerSettings.LENGTH_RANGE ||
            !accessibilityServiceWorking -> TriggerStatus.MISCONFIGURED
        else -> TriggerStatus.ENABLED
    }
    val usb = when (configuration.usb) {
        UsbSettings.DO_NOTHING -> TriggerStatus.DISABLED
        UsbSettings.RUN_ON_CONNECTION ->
            if (accessibilityServiceWorking) TriggerStatus.ENABLED else TriggerStatus.MISCONFIGURED
        UsbSettings.REBOOT_ON_CONNECTION ->
            if (accessibilityServiceWorking && (permissions.isRoot || permissions.isOwner)) {
                TriggerStatus.USB_REBOOT
            } else {
                TriggerStatus.MISCONFIGURED
            }
    }
    val bruteForce = when (configuration.bruteForce.detectingMethod) {
        BruteforceDetectingMethod.NONE -> TriggerStatus.DISABLED
        BruteforceDetectingMethod.ADMIN ->
            if (permissions.isAdmin && configuration.bruteForce.allowedAttempts > 0) {
                TriggerStatus.ENABLED
            } else {
                TriggerStatus.MISCONFIGURED
            }
        BruteforceDetectingMethod.ACCESSIBILITY_SERVICE ->
            if (accessibilityServiceWorking && configuration.bruteForce.allowedAttempts > 0) {
                TriggerStatus.LEGACY_BRUTE_FORCE
            } else {
                TriggerStatus.MISCONFIGURED
            }
    }

    val buttons = configuration.buttons
    val power = when (buttons.triggerOnButton) {
        PowerButtonTriggerOptions.IGNORE -> TriggerStatus.DISABLED
        PowerButtonTriggerOptions.DEPRECATED_WAY ->
            if (accessibilityServiceWorking && buttons.allowedClicks > 0 && buttons.latencyUsualMode > 0) {
                TriggerStatus.LEGACY_POWER
            } else {
                TriggerStatus.MISCONFIGURED
            }
        PowerButtonTriggerOptions.SUPERUSER_WAY ->
            if (accessibilityServiceWorking && permissions.isRoot &&
                buttons.allowedClicks > 0 && buttons.latencyRootMode > 0
            ) {
                TriggerStatus.ENABLED
            } else {
                TriggerStatus.MISCONFIGURED
            }
    }
    val volume = when {
        buttons.triggerOnVolumeButton == VolumeButtonTriggerOptions.IGNORE -> TriggerStatus.DISABLED
        !accessibilityServiceWorking || buttons.volumeButtonAllowedClicks <= 0 ||
            buttons.latencyVolumeButton <= 0 -> TriggerStatus.MISCONFIGURED
        else -> TriggerStatus.ENABLED
    }
    val buttonClicks = when {
        power == TriggerStatus.MISCONFIGURED || volume == TriggerStatus.MISCONFIGURED -> TriggerStatus.MISCONFIGURED
        power == TriggerStatus.LEGACY_POWER -> TriggerStatus.LEGACY_POWER
        power == TriggerStatus.ENABLED || volume == TriggerStatus.ENABLED -> TriggerStatus.ENABLED
        else -> TriggerStatus.DISABLED
    }

    // One healthy button trigger can count even if the other button needs attention.
    val hasSuitableTrigger = listOf(duress, passwordLength, usb, bruteForce, power, volume).any { it.suitable }
    val statuses = mapOf(
        WizardElement.TRIGGER_ON_PASSWORD to duress,
        WizardElement.TRIGGER_ON_PASSWORD_LENGTH to passwordLength,
        WizardElement.TRIGGER_ON_USB to usb,
        WizardElement.TRIGGER_ON_BRUTEFORCE to bruteForce,
        WizardElement.TRIGGER_ON_CLICKS to buttonClicks
    )
    return statuses to hasSuitableTrigger
}
