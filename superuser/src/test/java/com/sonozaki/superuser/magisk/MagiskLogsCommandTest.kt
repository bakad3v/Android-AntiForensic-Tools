package com.sonozaki.superuser.magisk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MagiskLogsCommandTest {
    @Test
    fun usesMagiskBesideTheSelectedSuForSqliteQueries() {
        val query = "SELECT value FROM settings WHERE key = 'multiuser_mode';"
        val quotedQuery = "'SELECT value FROM settings WHERE key = '\\''multiuser_mode'\\'';'"

        assertEquals("'magisk' --sqlite $quotedQuery", magiskSqliteCommand(query, "su"))
        assertEquals(
            "'/debug_ramdisk/magisk' --sqlite $quotedQuery",
            magiskSqliteCommand(query, "/debug_ramdisk/su")
        )
    }

    @Test
    fun usesTheSelectedSuForBothLogCommands() {
        val apkPath = "/data/app/test's apk/base.apk"
        val quotedApkPath = "'/data/app/test'\\''s apk/base.apk'"

        for (suCommand in listOf("su", "/debug_ramdisk/su")) {
            val expectedLauncher = "CLASSPATH=$quotedApkPath '$suCommand' --mount-master -p"

            assertEquals(
                expectedLauncher,
                magiskReadLogsCommand(apkPath, 110001, suCommand)
                    .substringBefore(" -c '", missingDelimiterValue = "")
            )
            assertEquals(
                expectedLauncher,
                magiskClearLogsCommand(apkPath, 110001, suCommand)
                    .substringBefore(" -c '", missingDelimiterValue = "")
            )
        }
    }

    @Test
    fun ownerUsesOneDatabaseWithoutCheckingTheMultiuserMode() {
        val apkPath = "/data/app/test/base.apk"
        val databasePath = Regex("""/data/user_de/\d+/com\.topjohnwu\.magisk/databases/sulogs\.db""")
        val expectedPaths = listOf("/data/user_de/0/com.topjohnwu.magisk/databases/sulogs.db")
        val commands = listOf(
            magiskReadLogsCommand(apkPath, 10_001, "su"),
            magiskClearLogsCommand(apkPath, 10_001, "su")
        )

        for (command in commands) {
            assertEquals(expectedPaths, databasePath.findAll(command).map { it.value }.toList())
            assertTrue("--sqlite" !in command)
        }
    }

    @Test
    fun secondaryUserAddsOwnerDatabaseOnlyAfterConfirmingOwnerManagedMode() {
        val apkPath = "/data/app/test/base.apk"
        val uid = 1_010_001
        val commands = listOf(
            magiskReadLogsCommand(apkPath, uid, "/debug_ramdisk/su"),
            magiskClearLogsCommand(apkPath, uid, "/debug_ramdisk/su")
        )
        val expectedSelection = """
            set -- '/data/user_de/10/com.topjohnwu.magisk/databases/sulogs.db'
            if headless=${'$'}(/system/bin/getprop ro.fw.mu.headless_system_user) && [ "${'$'}headless" != 'true' ] &&
                mode=${'$'}('/debug_ramdisk/magisk' --sqlite 'SELECT value FROM settings WHERE key = '\''multiuser_mode'\'';' 2>/dev/null) && [ "${'$'}mode" = 'value=1' ]; then
                set -- "${'$'}@" '/data/user_de/0/com.topjohnwu.magisk/databases/sulogs.db'
            fi
        """.trimIndent()

        for (command in commands) {
            val script = command.substringAfter(" -c '").dropLast(1).replace("'\\''", "'")
            assertTrue(script.startsWith(expectedSelection))
            assertTrue("fromUid = $uid" in script)
            assertTrue(" $uid \"${'$'}@\"" in script)
        }
    }
}
