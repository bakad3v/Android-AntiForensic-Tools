package com.android.aftools.routers

import androidx.core.os.bundleOf
import androidx.navigation.NavController
import com.android.aftools.R
import com.bakasoft.setupwizard.R as WizardR
import com.bakasoft.setupwizard.domain.routers.SetupWizardRouter
import com.sonozaki.settings.navigation.SettingsNavigationTarget
import javax.inject.Inject

class SetupWizardRouterImpl @Inject constructor(): SetupWizardRouter {
    override fun openUpdateCenter(navController: NavController) {
        navController.navigate(R.id.appUpdaterFragment)
    }

    override fun openSettings(navController: NavController) {
        openSettings(navController, SettingsNavigationTarget.ROOT)
    }

    override fun openDataDestructionSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.DATA_DESTRUCTION_ROUTE) }
    }

    override fun openPermissionSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.PERMISSIONS_ROUTE) }
    }

    override fun openTriggerSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.TRIGGERS_ROUTE) }
    }

    override fun openPermanentSettings(navController: NavController) {
        openSettings(navController, SettingsNavigationTarget.PERMANENT)
    }

    override fun openNotificationSettings(navController: NavController) {
        openSettings(navController, SettingsNavigationTarget.NOTIFICATIONS)
    }

    override fun openMultiuserSettings(navController: NavController) {
        openSettings(navController, SettingsNavigationTarget.MULTIUSER)
    }

    private inline fun NavController.navigateFromWizard(open: NavController.() -> Unit) {
        // Ignore repeated clicks after leaving the wizard so one Back returns to it.
        if (currentDestination?.id == WizardR.id.setupWizardFragment) {
            open()
        }
    }

    private fun openSettings(navController: NavController, target: String) {
        navController.navigate(
            R.id.settingsGraph,
            bundleOf(SettingsNavigationTarget.ARGUMENT_NAME to target)
        )
    }

    override fun openProfiles(navController: NavController) {
        navController.navigateFromWizard { navigate(R.id.profilesFragment) }
    }

    override fun openFiles(navController: NavController) {
        navController.navigateFromWizard { navigate(R.id.setupFilesFragment) }
    }

    override fun openRoot(navController: NavController) {
        navController.navigateFromWizard { navigate(R.id.rootFragment) }
    }
}
