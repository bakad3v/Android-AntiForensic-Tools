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

    override suspend fun setLength(length: Int, enableTrigger: Boolean) {
        require(length in PasswordLengthTriggerSettings.LENGTH_RANGE) {
            "Password length must be in ${PasswordLengthTriggerSettings.LENGTH_RANGE}"
        }
        context.passwordLengthTriggerDataStore.updateData {
            // Saving from the enable dialog must commit the length and switch state together.
            it.copy(length = length, enabled = enableTrigger || it.enabled)
        }
    }

    override suspend fun setEnabled(enabled: Boolean) {
        context.passwordLengthTriggerDataStore.updateData {
            // Validate and enable in the same update so both fields come from one configuration.
            check(!enabled || it.length != null) { "Set a password length before enabling the trigger" }
            it.copy(enabled = enabled)
        }
    }

    private companion object {
        private const val DATASTORE_NAME = "password_length_trigger_settings.json"
    }
}
