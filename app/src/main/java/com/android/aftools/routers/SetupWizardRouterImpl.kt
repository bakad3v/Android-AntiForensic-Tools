package com.android.aftools.routers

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
        navController.navigateFromWizard { navigate(R.id.settingsGraph) }
    }

    override fun openDataDestructionSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.DATA_DESTRUCTION_ROUTE) }
    }

    override fun openPermissionSettings(navController: NavController) {
        // The Magisk confirmation also offers to open permissions when root is unavailable.
        when (navController.currentDestination?.id) {
            WizardR.id.setupWizardFragment, WizardR.id.setupMagiskConfirmationFragment ->
                navController.navigate(SettingsNavigationTarget.PERMISSIONS_ROUTE)
        }
    }

    override fun openTriggerSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.TRIGGERS_ROUTE) }
    }

    override fun openPermanentSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.PERMANENT_ROUTE) }
    }

    override fun openNotificationSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.NOTIFICATIONS_ROUTE) }
    }

    override fun openMultiuserSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.MULTIUSER_ROUTE) }
    }

    override fun openMagiskSettings(navController: NavController) {
        navController.navigateFromWizard { navigate(SettingsNavigationTarget.MAGISK_ROUTE) }
    }

    private inline fun NavController.navigateFromWizard(open: NavController.() -> Unit) {
        // Ignore repeated clicks after leaving the wizard so one Back returns to it.
        if (currentDestination?.id == WizardR.id.setupWizardFragment) {
            open()
        }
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
