package com.bakasoft.setupwizard.domain.usecases

import android.os.Build
import com.bakasoft.setupwizard.domain.entities.PermissionsState
import com.sonozaki.entities.BruteforceDetectingMethod
import com.sonozaki.entities.Permissions

// Device Admin can wipe before Android 14 when the backend selects it. Shizuku takes
// precedence over Device Admin, and the Shizuku path cannot wipe without device-owner access.
internal fun Permissions.canWipeDevice(sdkInt: Int): Boolean =
    isRoot || isOwner || (isAdmin && !isShizuku && sdkInt < Build.VERSION_CODES.UPSIDE_DOWN_CAKE)

internal fun Permissions.canRunSelectedActions(
    rootCommand: Boolean,
    deleteProfiles: Boolean,
    wipe: Boolean,
    sdkInt: Int
): Boolean =
    (!rootCommand || isRoot) && (!deleteProfiles || isOwner || isRoot) && (!wipe || canWipeDevice(sdkInt))

internal fun evaluateWizardPermissions(
    permissions: Permissions,
    protectionFixAvailable: Boolean,
    canRunSelectedActions: Boolean,
    bruteForceMethod: BruteforceDetectingMethod
): PermissionsState = with(permissions) {
    // Only the admin detection mode requires admin rights in addition to the selected actions.
    when {
        !canRunSelectedActions || (bruteForceMethod == BruteforceDetectingMethod.ADMIN && !isAdmin) ->
            PermissionsState.NOT_ENOUGH
        isRoot -> PermissionsState.PERFECT
        protectionFixAvailable || (isShizuku && isOwner) -> PermissionsState.PROBABLY_ENOUGH
        isAdmin || isShizuku || isOwner -> PermissionsState.PROBABLY_NOT_ENOUGH
        else -> PermissionsState.NOT_ENOUGH
    }
}
