package com.sonozaki.password.repository

import kotlinx.coroutines.flow.Flow

/** Repository for storing and verifying independent salted password hashes. */
interface PasswordManager {
  suspend fun setPassword(password: CharArray)
  suspend fun checkPassword(password: CharArray): Boolean
  suspend fun setDuressPassword(password: CharArray)
  suspend fun checkDuressPassword(password: CharArray): Boolean

  /**
   * Is password set?
   */
  val passwordStatus: Flow<Boolean>
  val duressPasswordStatus: Flow<Boolean>
}
