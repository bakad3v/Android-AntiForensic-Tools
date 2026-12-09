package com.bakasoft.setupwizard.domain.entities

enum class TriggerStatus {
    UNSUPPORTED,
    DISABLED,
    MISCONFIGURED,
    LEGACY_BRUTE_FORCE,
    LEGACY_POWER,
    USB_REBOOT,
    ENABLED;

    internal val suitable: Boolean
        get() = this == ENABLED || this == LEGACY_POWER

    internal fun wizardState(hasSuitableTrigger: Boolean): SettingsElementState = when (this) {
        UNSUPPORTED -> SettingsElementState.NOT_NEEDED
        MISCONFIGURED, LEGACY_BRUTE_FORCE -> SettingsElementState.REQUIRED
        LEGACY_POWER, USB_REBOOT -> SettingsElementState.RECOMMENDED
        ENABLED -> SettingsElementState.OK
        DISABLED -> if (hasSuitableTrigger) SettingsElementState.NOT_NEEDED else SettingsElementState.REQUIRED
    }
}
