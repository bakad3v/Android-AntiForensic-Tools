package com.sonozaki.password.repository

import android.content.Context
import com.sonozaki.bedatastore.datastore.encryptedDataStore
import com.sonozaki.encrypteddatastore.BaseSerializer
import com.sonozaki.encrypteddatastore.encryption.EncryptionAlias
import com.sonozaki.entities.isValidDuressPassword
import com.sonozaki.password.dataMigration.DuressPasswordMigration
import com.sonozaki.password.dataMigration.PasswordHashMigration
import com.sonozaki.password.entities.PasswordHash
import com.sonozaki.password.entities.PasswordStatus
import com.sonozaki.password.security.PasswordHasher
import com.sonozaki.resources.DEFAULT_DISPATCHER
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Named


class PasswordManagerImpl @Inject constructor(
  @ApplicationContext private val context: Context,
  passwordStatusSerializer: BaseSerializer<PasswordStatus>,
  passwordHashMigration: PasswordHashMigration,
  duressPasswordMigration: DuressPasswordMigration,
  private val passwordHasher: PasswordHasher,
  private val passwordOperationGate: PasswordOperationGate,
  @Named(DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher
) : PasswordManager {
  private val Context.passwordPrefs by encryptedDataStore(
    PREFERENCES_NAME,
    passwordStatusSerializer,
    produceMigrations = {
      // Older installs must hash the legacy app password before the duress migration can copy it.
      listOf(passwordHashMigration, duressPasswordMigration)
    },
    alias = EncryptionAlias.PASSWORD.name,
    isDBA = true
  )

  override val passwordStatus = context.passwordPrefs.data.map { preferences ->
    preferences.passwordSet && preferences.passwordHash != null
  }

  override val duressPasswordStatus = context.passwordPrefs.data.map { preferences ->
    preferences.duressPasswordHash != null
  }

  override suspend fun setPassword(password: CharArray) {
    // Changing the app password must leave the duress hash and migration state intact.
    storePassword(password) { copy(passwordHash = it, passwordSet = true) }
  }

  override suspend fun setDuressPassword(password: CharArray) {
    // Apply the editor's rule to every caller and clear rejected input before throwing.
    if (!isValidDuressPassword(password)) {
      password.clear()
      throw IllegalArgumentException("Duress password is blank or outside the supported length range")
    }
    storePassword(password) { copy(duressPasswordHash = it) }
  }

  private suspend fun storePassword(
    password: CharArray,
    update: PasswordStatus.(PasswordHash) -> PasswordStatus
  ) {
    try {
      passwordOperationGate.runExclusive {
        val passwordHash = withContext(defaultDispatcher) {
          passwordHasher.hash(password)
        }
        context.passwordPrefs.updateData {
          it.update(passwordHash)
        }
      }
    } finally {
      password.clear()
    }
  }

  override suspend fun checkPassword(password: CharArray): Boolean =
    verifyPassword(password, PasswordStatus::passwordHash)

  override suspend fun checkDuressPassword(password: CharArray): Boolean =
    verifyPassword(password, PasswordStatus::duressPasswordHash)

  private suspend fun verifyPassword(
    password: CharArray,
    getHash: (PasswordStatus) -> PasswordHash?
  ): Boolean {
    return try {
      passwordOperationGate.runExclusive {
        val passwordHash = getHash(context.passwordPrefs.data.first())
        passwordHash != null && withContext(defaultDispatcher) {
          passwordHasher.verify(password, passwordHash)
        }
      }
    } finally {
      password.clear()
    }
  }

  private fun CharArray.clear() {
    fill('\u0000')
  }

  companion object {
    private const val PREFERENCES_NAME = "password_preferences_v2"
  }
}
