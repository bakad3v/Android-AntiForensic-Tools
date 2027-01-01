package com.android.aftools.adapters

import com.sonozaki.data.settings.repositories.SettingsRepository
import com.sonozaki.entities.Settings
import com.sonozaki.password.repository.PasswordManager
import com.sonozaki.settings.domain.repository.SettingsScreenRepository.DuressPasswordSaveResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class SettingsAdapterDuressPasswordTest {
    @Test
    fun reportsActivationFailureAfterSavingThePassword() = runTest {
        val settings = SettingsFake(failActivation = true)
        val passwords = PasswordManagerFake()

        val result = adapter(settings, passwords).setDuressPassword(
            "test password".toCharArray(),
            enableTrigger = true
        )

        assertEquals(DuressPasswordSaveResult.TRIGGER_NOT_ENABLED, result)
        assertTrue(passwords.duressPasswordStatus.value)
        assertFalse(settings.enabled)
    }

    @Test
    fun savesThePasswordWithoutEnablingWhenTheServiceStopsDuringTheSave() = runTest {
        val settings = SettingsFake()
        val passwords = PasswordManagerFake { settings.serviceWorking.value = false }

        val result = adapter(settings, passwords).setDuressPassword(
            "test password".toCharArray(),
            enableTrigger = true
        )

        assertEquals(DuressPasswordSaveResult.TRIGGER_NOT_ENABLED, result)
        assertTrue(passwords.duressPasswordStatus.value)
        assertFalse(settings.enabled)
    }

    @Test
    fun reportsSuccessWhenThePasswordAndActivationAreBothSaved() = runTest {
        val settings = SettingsFake()
        val passwords = PasswordManagerFake()

        val result = adapter(settings, passwords).setDuressPassword(
            "test password".toCharArray(),
            enableTrigger = true
        )

        assertEquals(DuressPasswordSaveResult.SAVED, result)
        assertTrue(passwords.duressPasswordStatus.value)
        assertTrue(settings.enabled)
    }

    private fun adapter(settings: SettingsRepository, passwords: PasswordManager) = SettingsAdapter(
        usbSettingsRepository = unused(),
        settingsRepository = settings,
        buttonSettingsRepository = unused(),
        bruteforceRepository = unused(),
        permissionsRepository = unused(),
        deviceProtectionSettingsRepository = unused(),
        notificationSettingsRepository = unused(),
        passwordLengthTriggerRepository = unused(),
        passwordManager = passwords
    )

    private class SettingsFake(private val failActivation: Boolean = false) :
        SettingsRepository by unused<SettingsRepository>() {
        val serviceWorking = MutableStateFlow(true)
        override val settings = serviceWorking.map { Settings(serviceWorking = it) }
        var enabled = false
            private set

        override suspend fun setRunOnDuressPassword(status: Boolean) {
            if (status && failActivation) throw IOException("Settings write failed")
            enabled = status
        }
    }

    private class PasswordManagerFake(private val onSave: () -> Unit = {}) :
        PasswordManager by unused<PasswordManager>() {
        override val duressPasswordStatus = MutableStateFlow(false)

        override suspend fun setDuressPassword(password: CharArray) {
            duressPasswordStatus.value = true
            onSave()
        }
    }

    private companion object {
        private inline fun <reified T : Any> unused(): T {
            val type = T::class.java
            return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
                error("Unexpected call to ${type.simpleName}.${method.name}")
            } as T
        }
    }
}
