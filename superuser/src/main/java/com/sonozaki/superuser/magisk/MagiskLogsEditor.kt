package com.sonozaki.superuser.magisk

import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.annotation.Keep
import java.io.File

private const val PER_USER_UID_RANGE = 100_000
private const val LOG_UID_PREDICATE = "fromUid = ?"
private const val LOG_EXISTS_QUERY = "SELECT EXISTS(SELECT 1 FROM logs WHERE $LOG_UID_PREDICATE)"
private const val LOGS_DELETION_QUERY = "DELETE FROM logs WHERE $LOG_UID_PREDICATE"
private const val SECURE_DELETE_QUERY = "PRAGMA secure_delete = ON;"
private const val TRUNCATE_WAL_QUERY = "PRAGMA wal_checkpoint(TRUNCATE);"
private const val CHECKPOINT_TIMEOUT_MILLIS = 5_000
private const val CHECKPOINT_TRUNCATED = "0|0|0"
private const val CHECKPOINT_NO_WAL = "0|-1|-1"

private fun logDatabaseArgument(userId: Int): String =
    "/data/user_de/$userId/com.topjohnwu.magisk/databases/sulogs.db".asShellArgument()

private fun selectLogDatabases(uid: Int, suCommand: String): String {
    val userId = uid / PER_USER_UID_RANGE
    val currentDatabase = logDatabaseArgument(userId)
    if (userId == 0) return "set -- $currentDatabase"

    val readMode = magiskSqliteCommand("SELECT value FROM settings WHERE key = 'multiuser_mode';", suCommand)
    // Magisk uses per-user mode on devices with a headless system user.
    return """
        set -- $currentDatabase
        if headless=${'$'}(/system/bin/getprop ro.fw.mu.headless_system_user) && [ "${'$'}headless" != 'true' ] &&
            mode=${'$'}($readMode 2>/dev/null) && [ "${'$'}mode" = 'value=1' ]; then
            set -- "${'$'}@" ${logDatabaseArgument(0)}
        fi
    """.trimIndent()
}

internal fun magiskReadLogsCommand(apkPath: String, uid: Int, suCommand: String): String {
    val query = LOG_EXISTS_QUERY.replace("?", uid.toString()).asShellArgument()
    val fallback = "/system/bin/app_process /system/bin ${MagiskLogsReader::class.java.name} $uid \"${'$'}@\""
    val readLogs = """
        for database in "${'$'}@"; do
            [ -f "${'$'}database" ] || continue
            command -v sqlite3 >/dev/null 2>&1 || exec $fallback
            result=${'$'}(sqlite3 -batch -readonly -init /dev/null "${'$'}database" $query) || exec $fallback
            case "${'$'}result" in
                1) echo 1; exit 0 ;;
                0) ;;
                *) exec $fallback ;;
            esac
        done
        echo 0
    """.trimIndent()
    return magiskLogsCommand(apkPath, uid, suCommand, readLogs)
}

internal fun magiskClearLogsCommand(apkPath: String, uid: Int, suCommand: String): String {
    val deletion = LOGS_DELETION_QUERY.replace("?", uid.toString())
    val query = "$deletion; $TRUNCATE_WAL_QUERY".asShellArgument()
    val secureDelete = SECURE_DELETE_QUERY.asShellArgument()
    val fallback = "/system/bin/app_process /system/bin ${MagiskLogsRemover::class.java.name} $uid \"${'$'}@\""
    // Overwrite the deleted row content and keep the checkpoint result for the success check.
    val clearLogs = """
        for database in "${'$'}@"; do
            [ -f "${'$'}database" ] || continue
            command -v sqlite3 >/dev/null 2>&1 || exec $fallback
            result=${'$'}(sqlite3 -batch -bail -init /dev/null -cmd '.timeout $CHECKPOINT_TIMEOUT_MILLIS' \
                -cmd '.output /dev/null' -cmd $secureDelete -cmd '.output stdout' \
                "${'$'}database" $query) || exec $fallback
            case "${'$'}result" in
                '$CHECKPOINT_TRUNCATED'|'$CHECKPOINT_NO_WAL') ;;
                *) exec $fallback ;;
            esac
        done
        echo 0
    """.trimIndent()
    return magiskLogsCommand(apkPath, uid, suCommand, clearLogs)
}

// Android can hide the Magisk data directory in the requesting app's mount namespace.
private fun magiskLogsCommand(apkPath: String, uid: Int, suCommand: String, script: String): String {
    val command = selectLogDatabases(uid, suCommand) + "\n" + script
    return "CLASSPATH=${apkPath.asShellArgument()} ${suCommand.asShellArgument()} --mount-master -p -c ${command.asShellArgument()}"
}

/** Runs in app_process under the root shell so Android SQLite can read the Magisk journal. */
@Keep
internal object MagiskLogsReader {
    @JvmStatic
    fun main(args: Array<String>) {
        val uid = args.first().toInt()
        val hasLogs = args.drop(1).any { path ->
            val database = File(path)
            database.isFile && containsLogs(database, uid)
        }
        println(if (hasLogs) 1 else 0)
    }

    private fun containsLogs(database: File, uid: Int): Boolean = SQLiteDatabase.openDatabase(
        database.path,
        null,
        SQLiteDatabase.OPEN_READONLY,
        // The default handler can delete a corrupt database even when opened read-only.
        DatabaseErrorHandler { },
    ).use { db ->
        db.rawQuery(
            LOG_EXISTS_QUERY,
            arrayOf(uid.toString()),
        ).use { cursor ->
            cursor.moveToFirst() && cursor.getInt(0) == 1
        }
    }
}

/** Runs in app_process under the root shell so Android SQLite can read the Magisk journal. */
@Keep
internal object MagiskLogsRemover {
    @JvmStatic
    fun main(args: Array<String>) {
        val uid = args.first().toInt()
        // A busy reader in one profile should not prevent cleanup in another profile.
        val busyDatabases = args.drop(1).filterNot { clearLogs(File(it), uid) }
        if (busyDatabases.isNotEmpty()) {
            val message = "Could not truncate the Magisk log WAL in ${busyDatabases.joinToString()}"
            // The root command reports its standard output to the caller on failure.
            println(message)
            error(message)
        }
    }

    private fun clearLogs(database: File, uid: Int): Boolean {
        if (!database.isFile) return true
        return SQLiteDatabase.openDatabase(
            database.path,
            null,
            SQLiteDatabase.OPEN_READWRITE,
            // Preserve the database if opening it reports corruption.
            DatabaseErrorHandler { },
        ).use { db ->
            // Pin secure_delete and the DELETE to the same pooled SQLite connection.
            db.beginTransactionNonExclusive()
            try {
                db.compileStatement(SECURE_DELETE_QUERY).use { it.simpleQueryForLong() }
                db.delete("logs", LOG_UID_PREDICATE, arrayOf(uid.toString()))
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            // A checkpoint requires a committed transaction and can report a busy reader.
            db.compileStatement(TRUNCATE_WAL_QUERY).use { checkpoint ->
                checkpoint.simpleQueryForLong() == 0L
            }
        }
    }
}
