package com.sonozaki.password.security

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PasswordHasherInstrumentedTest {
    @Test
    fun hash_usesSignalArgon2BackendForEachPassword() {
        val passwordHasher = PasswordHasher()
        val appPassword = "correct horse battery staple".toCharArray()
        val duressPassword = "separate duress password".toCharArray()
        val appHash = passwordHasher.hash(appPassword)
        val duressHash = passwordHasher.hash(duressPassword)

        assertTrue(passwordHasher.verify(appPassword, appHash))
        assertTrue(passwordHasher.verify(duressPassword, duressHash))
        assertFalse(passwordHasher.verify(duressPassword, appHash))
        assertFalse(passwordHasher.verify(appPassword, duressHash))
    }
}
