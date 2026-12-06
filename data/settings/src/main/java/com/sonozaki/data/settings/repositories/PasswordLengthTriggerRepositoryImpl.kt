package com.sonozaki.data.settings.repositories

import android.content.Context
import com.sonozaki.bedatastore.datastore.encryptedDataStore
import com.sonozaki.encrypteddatastore.BaseSerializer
import com.sonozaki.encrypteddatastore.encryption.EncryptionAlias
import com.sonozaki.entities.PasswordLengthTriggerSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class PasswordLengthTriggerRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    serializer: BaseSerializer<PasswordLengthTriggerSettings>
) : PasswordLengthTriggerRepository {
    private val Context.passwordLengthTriggerDataStore by encryptedDataStore(
        DATASTORE_NAME,
        serializer,
        alias = EncryptionAlias.DATASTORE.name,
        isDBA = true
    )

    override val settings = context.passwordLengthTriggerDataStore.data

    override suspend fun setLength(length: Int) {
        require(length > 0) { "Password length must be positive" }
        context.passwordLengthTriggerDataStore.updateData { it.copy(length = length) }
    }

    override suspend fun setEnabled(enabled: Boolean) {
        context.passwordLengthTriggerDataStore.updateData {
            // Validate and enable in the same update so both fields come from one configuration.
            check(!enabled || (it.length ?: 0) > 0) { "Set a password length before enabling the trigger" }
            it.copy(enabled = enabled)
        }
    }

    private companion object {
        private const val DATASTORE_NAME = "password_length_trigger_settings.json"
    }
}
