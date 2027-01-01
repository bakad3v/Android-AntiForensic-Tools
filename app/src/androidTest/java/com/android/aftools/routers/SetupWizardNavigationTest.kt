package com.android.aftools.routers

import androidx.core.net.toUri
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.Navigator
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.aftools.R
import com.bakasoft.setupwizard.R as WizardR
import com.sonozaki.settings.R as SettingsR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupWizardNavigationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val router = SetupWizardRouterImpl()

    @Test
    fun formerSettingsUrisDoNotResolveInTheNavigationGraph() = onMain {
        val graph = createController().graph

        assertFalse(graph.hasDeepLink("aftools-settings://permissions".toUri()))
        assertFalse(graph.hasDeepLink("aftools-settings://triggers".toUri()))
    }

    @Test
    fun directTriggerSettingsReturnsToTheSameWizardAfterTheNestedEditor() = onMain {
        val controller = createController()
        controller.navigate(WizardR.id.wizardGraph)
        val wizard = controller.currentBackStackEntry

        router.openTriggerSettings(controller)
        router.openTriggerSettings(controller)
        assertEquals(SettingsR.id.triggerSettingsFragment, controller.currentDestination?.id)
        assertSame(wizard, controller.previousBackStackEntry)

        controller.navigate(SettingsR.id.action_triggerSettingsFragment_to_passwordLengthEditorFragment)
        assertTrue(controller.popBackStack())
        assertEquals(SettingsR.id.triggerSettingsFragment, controller.currentDestination?.id)
        assertTrue(controller.navigateUp())
        assertSame(wizard, controller.currentBackStackEntry)
    }

    @Test
    fun directPermissionSettingsReturnsToTheWizardAfterBackStackRestoration() = onMain {
        val controller = createController()
        controller.navigate(WizardR.id.wizardGraph)
        val wizardEntryId = controller.currentBackStackEntry?.id
        router.openPermissionSettings(controller)

        val restored = createController(controller)

        assertEquals(SettingsR.id.permissionSettingsFragment, restored.currentDestination?.id)
        assertTrue(restored.popBackStack())
        assertEquals(WizardR.id.setupWizardFragment, restored.currentDestination?.id)
        assertEquals(wizardEntryId, restored.currentBackStackEntry?.id)
    }

    @Test
    fun normalSettingsIsTheParentOfBothSettingsPages() = onMain {
        val controller = createController()
        controller.navigate(SettingsR.id.settingsGraph)
        val settings = controller.currentBackStackEntry

        controller.navigate(SettingsR.id.action_settingsFragment_to_triggerSettingsFragment)
        controller.navigate(SettingsR.id.action_triggerSettingsFragment_to_duressPasswordEditorFragment)
        assertTrue(controller.navigateUp())
        assertEquals(SettingsR.id.triggerSettingsFragment, controller.currentDestination?.id)
        assertTrue(controller.popBackStack())
        assertSame(settings, controller.currentBackStackEntry)

        controller.navigate(SettingsR.id.action_settingsFragment_to_permissionSettingsFragment)
        assertTrue(controller.navigateUp())
        assertSame(settings, controller.currentBackStackEntry)
    }

    @Test
    fun automaticProtectionConfirmationStillOpensFromTheWizard() = onMain {
        val controller = createController()
        controller.navigate(WizardR.id.wizardGraph)

        controller.navigate(WizardR.id.action_setupWizardFragment_to_setupProtectionConfirmationFragment)

        assertEquals(WizardR.id.setupProtectionConfirmationFragment, controller.currentDestination?.id)
    }

    @Test
    fun permissionSettingsReturnDirectlyToMagiskConfirmation() = onMain {
        val controller = createController()
        controller.navigate(WizardR.id.wizardGraph)
        controller.navigate(WizardR.id.action_setupWizardFragment_to_setupMagiskConfirmationFragment)
        val confirmation = controller.currentBackStackEntry

        router.openPermissionSettings(controller)
        router.openPermissionSettings(controller)
        assertEquals(SettingsR.id.permissionSettingsFragment, controller.currentDestination?.id)
        assertSame(confirmation, controller.previousBackStackEntry)
        assertTrue(controller.navigateUp())
        assertSame(confirmation, controller.currentBackStackEntry)
    }

    @Test
    fun wizardDestinationsReturnDirectlyToTheSameWizard() = onMain {
        val controller = createController()
        controller.navigate(WizardR.id.wizardGraph)
        val wizard = controller.currentBackStackEntry

        // Check the actual destination and the next Back entry for each wizard action.
        val destinations = listOf(
            SettingsR.id.settingsFragment to router::openSettings,
            SettingsR.id.permanentSettingsFragment to router::openPermanentSettings,
            SettingsR.id.notificationSettingsFragment to router::openNotificationSettings,
            SettingsR.id.multiuserSettingsFragment to router::openMultiuserSettings,
            SettingsR.id.permissionSettingsFragment to router::openPermissionSettings,
            SettingsR.id.magiskSettingsFragment to router::openMagiskSettings,
            SettingsR.id.triggerSettingsFragment to router::openTriggerSettings,
            R.id.profilesFragment to router::openProfiles,
            SettingsR.id.dataDestructionSettingsFragment to router::openDataDestructionSettings,
            R.id.rootFragment to router::openRoot,
            R.id.setupFilesFragment to router::openFiles
        )
        for ((destination, open) in destinations) {
            open(controller)
            open(controller)
            assertEquals(destination, controller.currentDestination?.id)
            assertSame(wizard, controller.previousBackStackEntry)
            assertTrue(controller.popBackStack())
            assertSame(wizard, controller.currentBackStackEntry)

            open(controller)
            assertTrue(controller.navigateUp())
            assertSame(wizard, controller.currentBackStackEntry)
        }
    }

    private fun createController(previous: NavController? = null): NavController =
        NavController(instrumentation.targetContext).apply {
            navigatorProvider.addNavigator(FragmentDestinationNavigator())
            restoreState(previous?.saveState())
            setGraph(R.navigation.navgraph)
        }

    private fun onMain(block: () -> Unit) {
        instrumentation.runOnMainSync { block() }
    }

    // Exercise the real graph and router without creating screens that need device permissions.
    @Navigator.Name("fragment")
    private class FragmentDestinationNavigator : Navigator<NavDestination>() {
        override fun createDestination() = NavDestination(this)
    }
}
