package com.sonozaki.data.settings.repositories

import com.sonozaki.entities.PasswordLengthTriggerSettings
import kotlinx.coroutines.flow.Flow

interface PasswordLengthTriggerRepository {
    val settings: Flow<PasswordLengthTriggerSettings>

    suspend fun setLength(length: Int, enableTrigger: Boolean = false)

    suspend fun setEnabled(enabled: Boolean)
}
