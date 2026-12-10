package com.bakasoft.setupwizard.domain.usecases

import com.bakasoft.setupwizard.domain.entities.FileDeletionTargets
import com.bakasoft.setupwizard.domain.entities.SettingsElementState
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.NOT_NEEDED
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.OK
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.RECOMMENDED
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.REQUIRED
import com.bakasoft.setupwizard.domain.entities.WizardElement
import com.sonozaki.entities.Permissions
import com.sonozaki.entities.Settings

internal fun evaluateWizardActions(
    settings: Settings,
    permissions: Permissions,
    sdkInt: Int,
    profilesSelected: Boolean,
    rootCommandNotEmpty: Boolean,
    fileTargets: FileDeletionTargets
): Map<WizardElement, SettingsElementState> {
    val profiles = actionState(profilesSelected, settings.deleteProfiles, permissions.isRoot || permissions.isOwner)
    val wipe = actionState(settings.wipe, settings.wipe, permissions.canWipeDevice(sdkInt))

    // Recommend profiles or wipe when the only ready actions are file deletion or root commands.
    val fallbackReadyState = if (profiles == OK || wipe == OK) OK else RECOMMENDED
    val root = actionState(rootCommandNotEmpty, settings.runRoot, permissions.isRoot, fallbackReadyState)
    val files = actionState(
        selected = fileTargets != FileDeletionTargets.NONE,
        enabled = settings.deleteFiles,
        hasPermission = fileTargets == FileDeletionTargets.HAS_ACCESS,
        readyState = fallbackReadyState
    )

    return buildMap {
        put(WizardElement.PROFILE_DELETION, profiles)
        put(WizardElement.DEVICE_WIPE, wipe)
        put(WizardElement.ROOT_COMMANDS, root)
        put(WizardElement.FILE_DELETION, files)
        val hasReadyAction = values.any { it == OK || it == RECOMMENDED }
        put(WizardElement.DESTRUCTION_ACTION_REQUIRED, if (hasReadyAction) NOT_NEEDED else REQUIRED)
    }
}

private fun actionState(
    selected: Boolean,
    enabled: Boolean,
    hasPermission: Boolean,
    readyState: SettingsElementState = OK
): SettingsElementState = when {
    // Saved but disabled targets and enabled but incomplete actions both need attention.
    (selected && !enabled) || (enabled && (!selected || !hasPermission)) -> REQUIRED
    enabled -> readyState
    else -> NOT_NEEDED
}
