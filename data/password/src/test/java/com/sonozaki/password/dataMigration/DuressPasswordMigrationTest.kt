package com.sonozaki.password.dataMigration

import com.sonozaki.password.entities.PasswordStatus
import com.sonozaki.password.security.FakeArgon2Backend
import com.sonozaki.password.security.PasswordHasher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuressPasswordMigrationTest {
    private val hasher = PasswordHasher(FakeArgon2Backend())
    private val appPassword = "original app password"
    private val appPasswordHash = hasher.hash(appPassword.toCharArray())
    private val legacyStatus = PasswordStatus(passwordHash = appPasswordHash, passwordSet = true)

    @Test
    fun migrate_enabledLegacyTriggerCopiesAppHashOnce() = runTest {
        val migration = DuressPasswordMigration { true }
        val legacyData = Json.encodeToString(PasswordStatus.serializer(), legacyStatus)
        val storedStatus = Json.decodeFromString(PasswordStatus.serializer(), legacyData)
        assertTrue(migration.shouldMigrate(storedStatus))

        val migratedStatus = migration.migrate(storedStatus)

        assertEquals(appPasswordHash, migratedStatus.passwordHash)
        assertEquals(appPasswordHash, migratedStatus.duressPasswordHash)
        assertTrue(hasher.verify(appPassword.toCharArray(), requireNotNull(migratedStatus.duressPasswordHash)))
        assertFalse(migration.shouldMigrate(migratedStatus))
    }

    @Test
    fun migrate_disabledLegacyTriggerStaysUnconfigured() = runTest {
        val migration = DuressPasswordMigration { false }

        val migratedStatus = migration.migrate(legacyStatus)

        assertNull(migratedStatus.duressPasswordHash)
        assertFalse(migration.shouldMigrate(migratedStatus))
    }

    @Test
    fun migrate_missingAppHashStaysUnconfigured() = runTest {
        val migration = DuressPasswordMigration { true }

        val migratedStatus = migration.migrate(PasswordStatus(passwordSet = true))

        assertNull(migratedStatus.duressPasswordHash)
        assertFalse(migration.shouldMigrate(migratedStatus))
    }

    @Test
    fun migrate_keepsPreviouslyConfiguredDuressHash() = runTest {
        val migration = DuressPasswordMigration { error("Settings lookup is unnecessary") }
        val duressPassword = "separate duress password"
        val duressHash = hasher.hash(duressPassword.toCharArray())
        val configuredStatus = legacyStatus.copy(duressPasswordHash = duressHash)

        val migratedStatus = migration.migrate(configuredStatus)

        val migratedDuressHash = requireNotNull(migratedStatus.duressPasswordHash)
        assertEquals(duressHash, migratedDuressHash)
        assertTrue(hasher.verify(duressPassword.toCharArray(), migratedDuressHash))
        assertFalse(hasher.verify(appPassword.toCharArray(), migratedDuressHash))
        assertFalse(hasher.verify(duressPassword.toCharArray(), requireNotNull(migratedStatus.passwordHash)))
        assertFalse(migration.shouldMigrate(migratedStatus))
    }
}
