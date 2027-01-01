package com.bakasoft.setupwizard.domain.entities

import java.util.EnumMap

sealed class SetupWizardState {
    data object Loading: SetupWizardState()
    data class Data(val dataMap: EnumMap<WizardElement, SettingsElementState>, val state: AppState,
                    val dataSelected: DataSelected, val protectionFixActive: Boolean,
        val triggerStatuses: Map<WizardElement, TriggerStatus>,
        val permissionsState: PermissionsState,
        val showAdminBruteforceTestOnlyWarning: Boolean, val isRoot: Boolean): SetupWizardState()
}

enum class DataSelected {
    PROFILES, FILES, WIPE, ROOT, NONE
}

enum class AppState {
    NICE, WITH_WARNINGS, BAD
}

enum class WizardElement {
    CORRECT_APP_VERSION, ACCESSIBILITY_SERVICE, SUPERUSER_PERMISSIONS, TRIGGER_ON_USB,
    TRIGGER_ON_PASSWORD, TRIGGER_ON_PASSWORD_LENGTH, TRIGGER_ON_CLICKS, TRIGGER_ON_BRUTEFORCE,
    PROFILE_DELETION, DEVICE_WIPE, ROOT_COMMANDS, FILE_DELETION, DESTRUCTION_ACTION_REQUIRED,
    ENABLE_SELF_DESTRUCTION, ENABLE_HIDING, DISABLE_LOGS, DISABLE_SAFE_BOOT, SETUP_MULTIUSER, ACTIVATE_TRIM,
    DISABLE_MAGISK_LOGS, DISABLE_MAGISK_NOTIFICATIONS, CLEAR_MAGISK_LOGS
}
