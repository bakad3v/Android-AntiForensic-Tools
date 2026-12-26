package com.sonozaki.superuser.commandsRunner

import com.sonozaki.superuser.R
import com.sonozaki.superuser.superuser.SuperUserException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class LogSettingsStatusTest {
    @Test
    fun `blank property output is a valid enabled status`() = runBlocking {
        for (output in listOf(emptyList(), listOf(""))) {
            val status = LogSettingsStatus { CommandResult(output, emptyList(), true) }

            assertTrue(status.areEnabled())
        }
    }

    @Test
    fun `a silent level does not require checking for LSPosed`() = runBlocking {
        val commands = mutableListOf<String>()
        val status = LogSettingsStatus { command ->
            commands += command
            CommandResult(listOf("Settings"), emptyList(), true)
        }

        status.checkDisabled()

        assertEquals(listOf("getprop persist.log.tag"), commands)
    }

    @Test
    fun `a failed change reports LSPosed when it is detected`() {
        val status = LogSettingsStatus { command ->
            val output = if (command.startsWith("getprop ")) emptyList() else listOf("LSPosed")
            CommandResult(output, emptyList(), true)
        }

        val error = assertThrows(SuperUserException::class.java) {
            runBlocking { status.checkDisabled() }
        }

        assertEquals(R.string.logs_not_disabled_with_lsposed, error.messageForLogs.id)
    }

    @Test
    fun `a failed change reports the generic error when no LSPosed is detected`() {
        val status = LogSettingsStatus { CommandResult(emptyList(), emptyList(), true) }

        val error = assertThrows(SuperUserException::class.java) {
            runBlocking { status.checkDisabled() }
        }

        assertEquals(R.string.logs_not_disabled, error.messageForLogs.id)
    }

    @Test
    fun `a read error is not attributed to LSPosed`() {
        val commands = mutableListOf<String>()
        val status = LogSettingsStatus { command ->
            commands += command
            CommandResult(emptyList(), emptyList(), false)
        }

        val error = assertThrows(SuperUserException::class.java) {
            runBlocking { status.checkDisabled() }
        }

        assertEquals(R.string.data_not_found, error.messageForLogs.id)
        assertEquals(listOf("getprop persist.log.tag"), commands)
    }
}
