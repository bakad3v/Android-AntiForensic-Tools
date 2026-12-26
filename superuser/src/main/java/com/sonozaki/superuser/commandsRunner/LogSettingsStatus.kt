package com.sonozaki.superuser.commandsRunner

import com.sonozaki.superuser.R
import com.sonozaki.superuser.superuser.SuperUserException
import com.sonozaki.utils.UIText

internal const val LOG_TAG_PROPERTY = "persist.log.tag"

internal class LogSettingsStatus(private val runCommand: suspend (String) -> CommandResult) {
    suspend fun areEnabled(): Boolean {
        val result = runCommand("getprop $LOG_TAG_PROPERTY")
        if (!result.isSuccess) {
            throw SuperUserException("Data not found", UIText.StringResource(R.string.data_not_found))
        }

        // Android leaves this property blank when no persistent global log level is set.
        val priority = result.output.firstOrNull()?.trim()?.firstOrNull()?.uppercaseChar()
        return priority != SILENT_PRIORITY
    }

    suspend fun checkDisabled() {
        if (!areEnabled()) return

        val message = if (isLSPosedDetected()) {
            R.string.logs_not_disabled_with_lsposed
        } else {
            R.string.logs_not_disabled
        }
        throw SuperUserException("Android did not retain the logging setting", UIText.StringResource(message))
    }

    private suspend fun isLSPosedDetected(): Boolean {
        // A running daemon is also visible when the shell cannot read Magisk's module directory.
        return try {
            val result = runCommand(DETECT_LSPOSED)
            result.isSuccess && result.output.any { it.trim() == LSPOSED_MARKER }
        } catch (_: SuperUserException) {
            false
        }
    }

    companion object {
        private const val SILENT_PRIORITY = 'S'
        private const val LSPOSED_MARKER = "LSPosed"
        private const val DETECT_LSPOSED =
            "if [ -f /data/adb/modules/zygisk_lsposed/module.prop ] || " +
                "[ -f /data/adb/modules/riru_lsposed/module.prop ] || " +
                "pidof lspd >/dev/null 2>&1; then echo $LSPOSED_MARKER; fi"
    }
}
