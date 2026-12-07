package com.sonozaki.password.dataMigration

import androidx.datastore.core.DataMigration
import com.sonozaki.data.settings.repositories.SettingsRepository
import com.sonozaki.password.entities.PasswordStatus
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class DuressPasswordMigration internal constructor(
    private val isLegacyTriggerEnabled: suspend () -> Boolean
) : DataMigration<PasswordStatus> {
    @Inject
    constructor(settingsRepository: SettingsRepository) : this(
        { settingsRepository.settings.first().runOnDuressPassword }
    )

    override suspend fun shouldMigrate(currentData: PasswordStatus): Boolean {
        return !currentData.duressPasswordMigrated
    }

    override suspend fun migrate(currentData: PasswordStatus): PasswordStatus {
        val appPasswordHash = currentData.passwordHash
        val duressPasswordHash = currentData.duressPasswordHash
        val shouldCopyAppHash = duressPasswordHash == null && currentData.passwordSet &&
            appPasswordHash != null && isLegacyTriggerEnabled()

        // Copy the old trigger's salted hash so that it survives app password changes. Mark even
        // unconfigured installs so enabling the trigger later cannot copy a new app password.
        return currentData.copy(
            duressPasswordHash = if (shouldCopyAppHash) appPasswordHash else duressPasswordHash,
            duressPasswordMigrated = true
        )
    }

    override suspend fun cleanUp() = Unit
}
