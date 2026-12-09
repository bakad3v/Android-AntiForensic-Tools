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
        openSettings(navController, SettingsNavigationTarget.DATA_DESTRUCTION)
    }

    override fun openPermissionSettings(navController: NavController) {
        openSettingsPage(navController, SettingsNavigationTarget.PERMISSIONS_ROUTE)
    }

    override fun openTriggerSettings(navController: NavController) {
        openSettingsPage(navController, SettingsNavigationTarget.TRIGGERS_ROUTE)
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

    private fun openSettingsPage(navController: NavController, route: String) {
        // Use the in-app route to open the page directly and keep the wizard on the back stack.
        if (navController.currentDestination?.id == WizardR.id.setupWizardFragment) {
            navController.navigate(route)
        }
    }

    private fun openSettings(navController: NavController, target: String) {
        navController.navigate(
            R.id.settingsGraph,
            bundleOf(SettingsNavigationTarget.ARGUMENT_NAME to target)
        )
    }

    override fun openProfiles(navController: NavController) {
        navController.navigate(R.id.profilesFragment)
    }

    override fun openFiles(navController: NavController) {
        navController.navigate(R.id.setupFilesFragment)
    }

    override fun openRoot(navController: NavController) {
        navController.navigate(R.id.rootFragment)
    }
}
