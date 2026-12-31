package com.sonozaki.superuser.commandsRunner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MagiskStatusTest {
    @Test
    fun readsNamedMagiskAndPlainSqliteResults() {
        assertEquals(true, result(" enabled=1 ").readMagiskBoolean("enabled="))
        assertEquals(false, result("enabled=0").readMagiskBoolean("enabled="))
        assertEquals(true, result("1").readMagiskBoolean())
        assertEquals(false, result("0").readMagiskBoolean())
    }

    @Test
    fun rejectsMissingMalformedAndFailedResults() {
        assertNull(result().readMagiskBoolean())
        assertNull(result("").readMagiskBoolean("enabled="))
        assertNull(result("enabled=11").readMagiskBoolean("enabled="))
        assertNull(result("other=1").readMagiskBoolean("enabled="))
        assertNull(result("1").readMagiskBoolean("enabled="))
        assertNull(result("1", "0").readMagiskBoolean())
        assertNull(result("1", success = false).readMagiskBoolean())
    }

    private fun result(vararg output: String, success: Boolean = true) =
        CommandResult(output.toList(), emptyList(), success)
}
