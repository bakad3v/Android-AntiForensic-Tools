package com.bakasoft.setupwizard.domain

import com.bakasoft.setupwizard.domain.entities.AppState
import com.bakasoft.setupwizard.domain.entities.DataSelected
import com.bakasoft.setupwizard.domain.entities.FileDeletionTargets
import com.bakasoft.setupwizard.domain.entities.SettingsElementState
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.NOT_NEEDED
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.OK
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.RECOMMENDED
import com.bakasoft.setupwizard.domain.entities.SettingsElementState.REQUIRED
import com.bakasoft.setupwizard.domain.entities.SetupWizardState
import com.bakasoft.setupwizard.domain.entities.WizardElement
import com.bakasoft.setupwizard.domain.entities.WizardElement.DESTRUCTION_ACTION_REQUIRED
import com.bakasoft.setupwizard.domain.entities.WizardElement.DEVICE_WIPE
import com.bakasoft.setupwizard.domain.entities.WizardElement.FILE_DELETION
import com.bakasoft.setupwizard.domain.entities.WizardElement.PROFILE_DELETION
import com.bakasoft.setupwizard.domain.entities.WizardElement.ROOT_COMMANDS
import com.bakasoft.setupwizard.domain.usecases.GetWizardStateUseCase
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.entities.Permissions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class GetWizardActionStateTest {
    private val repository = FakeWizardRepository().apply {
        passwordLengthTriggerSettings.value = PasswordLengthTriggerSettings(length = 12, enabled = true)
    }
    private val wizardState = GetWizardStateUseCase(repository)(sdkInt = 35)

    @Test
    fun unusedActionsLeaveOnlyTheSectionRequirement() = runBlocking {
        val state = wizardState.first()

        assertActions(state, NOT_NEEDED, NOT_NEEDED, NOT_NEEDED, NOT_NEEDED, REQUIRED)
        assertEquals(OK, state.dataMap[WizardElement.TRIGGER_ON_PASSWORD_LENGTH])
        assertEquals(AppState.BAD, state.state)
    }

    @Test
    fun savedButDisabledActionsStayRequiredAlongsideReadyWipe() = runBlocking {
        repository.profilesSelected.value = true
        repository.rootCommandNotEmpty.value = true
        repository.fileDeletionTargets.value = FileDeletionTargets.HAS_ACCESS
        repository.settings.value = repository.settings.value.copy(wipe = true)

        val state = wizardState.first()

        assertActions(state, REQUIRED, OK, REQUIRED, REQUIRED, NOT_NEEDED)
        assertEquals(AppState.BAD, state.state)
    }

    @Test
    fun enabledActionsWithoutTargetsOrCommandAreRequired() = runBlocking {
        repository.settings.value = repository.settings.value.copy(
            deleteProfiles = true, runRoot = true, deleteFiles = true
        )

        assertActions(wizardState.first(), REQUIRED, NOT_NEEDED, REQUIRED, REQUIRED, REQUIRED)
    }

    @Test
    fun ownerCanDeleteProfilesButOnlyRootCanRunRootCommands() = runBlocking {
        repository.profilesSelected.value = true
        repository.rootCommandNotEmpty.value = true
        repository.fileDeletionTargets.value = FileDeletionTargets.HAS_ACCESS
        repository.settings.value = repository.settings.value.copy(
            deleteProfiles = true, runRoot = true, deleteFiles = true
        )
        repository.permissions.value = Permissions(isOwner = true)

        assertActions(wizardState.first(), OK, NOT_NEEDED, REQUIRED, OK, NOT_NEEDED)

        repository.permissions.value = Permissions(isRoot = true)
        assertActions(wizardState.first(), OK, NOT_NEEDED, OK, OK, NOT_NEEDED)

        repository.permissions.value = Permissions(isShizuku = true)
        assertActions(wizardState.first(), REQUIRED, NOT_NEEDED, REQUIRED, RECOMMENDED, NOT_NEEDED)
    }

    @Test
    fun wipeRequiresRootOwnerOrLegacyAdmin() = runBlocking {
        repository.settings.value = repository.settings.value.copy(wipe = true)
        for ((permissions, sdk, expected) in listOf(
            Triple(Permissions(isRoot = true), 35, OK),
            Triple(Permissions(isOwner = true), 35, OK),
            Triple(Permissions(isAdmin = true), 33, OK),
            Triple(Permissions(isAdmin = true, isShizuku = true), 33, REQUIRED),
            Triple(Permissions(isAdmin = true), 34, REQUIRED),
            Triple(Permissions(isShizuku = true), 35, REQUIRED)
        )) {
            repository.permissions.value = permissions
            val state = GetWizardStateUseCase(repository)(sdk).first()

            assertEquals("$permissions on API $sdk", expected, state.dataMap[DEVICE_WIPE])
            assertEquals(if (expected == OK) NOT_NEEDED else REQUIRED, state.dataMap[DESTRUCTION_ACTION_REQUIRED])
        }
    }

    @Test
    fun returningToWizardReadsCurrentSettingsForEachAction() = runBlocking {
        assertActions(wizardState.first(), NOT_NEEDED, NOT_NEEDED, NOT_NEEDED, NOT_NEEDED, REQUIRED)

        // Recollect the same flow after changes, as the wizard does after leaving a settings page.
        repository.rootCommandNotEmpty.value = true
        repository.settings.value = repository.settings.value.copy(runRoot = true)
        val withRootCommand = wizardState.first()
        assertActions(withRootCommand, NOT_NEEDED, NOT_NEEDED, RECOMMENDED, NOT_NEEDED, NOT_NEEDED)
        assertEquals(AppState.WITH_WARNINGS, withRootCommand.state)
        assertEquals(DataSelected.ROOT, withRootCommand.dataSelected)

        repository.fileDeletionTargets.value = FileDeletionTargets.HAS_ACCESS
        repository.settings.value = repository.settings.value.copy(deleteFiles = true)
        val withFiles = wizardState.first()
        assertActions(withFiles, NOT_NEEDED, NOT_NEEDED, RECOMMENDED, RECOMMENDED, NOT_NEEDED)
        assertEquals(DataSelected.FILES, withFiles.dataSelected)

        repository.settings.value = repository.settings.value.copy(wipe = true)
        val withWipe = wizardState.first()
        assertActions(withWipe, NOT_NEEDED, OK, OK, OK, NOT_NEEDED)
        assertEquals(DataSelected.WIPE, withWipe.dataSelected)

        repository.profilesSelected.value = true
        repository.settings.value = repository.settings.value.copy(deleteProfiles = true)
        val withProfiles = wizardState.first()
        assertActions(withProfiles, OK, OK, OK, OK, NOT_NEEDED)
        assertEquals(DataSelected.PROFILES, withProfiles.dataSelected)

        repository.fileDeletionTargets.value = FileDeletionTargets.MISSING_ACCESS
        assertActions(wizardState.first(), OK, OK, OK, REQUIRED, NOT_NEEDED)
    }

    private fun assertActions(
        state: SetupWizardState.Data,
        profiles: SettingsElementState,
        wipe: SettingsElementState,
        root: SettingsElementState,
        files: SettingsElementState,
        section: SettingsElementState
    ) {
        val expected = mapOf(
            PROFILE_DELETION to profiles,
            DEVICE_WIPE to wipe,
            ROOT_COMMANDS to root,
            FILE_DELETION to files,
            DESTRUCTION_ACTION_REQUIRED to section
        )
        assertEquals(expected, state.dataMap.filterKeys { it in expected })
    }
}
