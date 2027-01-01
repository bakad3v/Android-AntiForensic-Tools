package com.sonozaki.superuser.magisk

import java.io.File

internal fun magiskSqliteCommand(query: String, suCommand: String): String {
    // Magisk places the su applet next to its executable in /debug_ramdisk.
    val executable = File(suCommand).parentFile?.resolve("magisk")?.path ?: "magisk"
    return "${executable.asShellArgument()} --sqlite ${query.asShellArgument()}"
}

internal fun String.asShellArgument() = "'${replace("'", "'\\''")}'"
