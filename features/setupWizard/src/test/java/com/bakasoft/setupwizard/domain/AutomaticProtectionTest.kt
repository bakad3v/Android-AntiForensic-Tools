package com.bakasoft.setupwizard.domain

import com.bakasoft.setupwizard.domain.usecases.GetAvailableProtectionUseCase
import com.bakasoft.setupwizard.domain.usecases.SetupProtectionAutomaticallyUseCase
import com.sonozaki.entities.Permissions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AutomaticProtectionTest {
    @Test
    fun automaticProtectionStillAppliesAllAvailableOptions() = runBlocking {
        val repository = FakeWizardRepository().apply {
            permissions.value = Permissions(isRoot = true, isOwner = true)
        }
        val available = GetAvailableProtectionUseCase(repository)().first()

        SetupProtectionAutomaticallyUseCase(repository)(available)

        assertEquals(
            setOf("self-destruction", "app hiding", "logs", "safe boot", "multiuser", "trim"),
            repository.appliedProtection
        )
    }
}
