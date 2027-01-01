package com.sonozaki.superuser.commandsRunner

data class CommandResult(val output: List<String>, val error: List<String>, val isSuccess: Boolean)

internal fun CommandResult.readMagiskBoolean(prefix: String = ""): Boolean? {
    if (!isSuccess) return null
    val value = output.singleOrNull()?.trim() ?: return null
    if (!value.startsWith(prefix)) return null
    return when (value.removePrefix(prefix)) {
        "0" -> false
        "1" -> true
        else -> null
    }
}
