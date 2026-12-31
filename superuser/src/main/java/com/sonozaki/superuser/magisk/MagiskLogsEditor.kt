package com.sonozaki.superuser.magisk

import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.annotation.Keep
import java.io.File

private const val LOG_UID_PREDICATE = "fromUid = ?"
private const val LOG_EXISTS_QUERY = "SELECT EXISTS(SELECT 1 FROM logs WHERE $LOG_UID_PREDICATE)"
private const val LOGS_DELETION_QUERY = "DELETE FROM logs WHERE $LOG_UID_PREDICATE"

private fun logDatabases(uid: Int): List<File> {
    val currentUser = uid / 100000
    // The owner can manage root access for apps in other profiles.
    val users = if (currentUser == 0) listOf(0) else listOf(currentUser, 0)
    return users.map { File("/data/user_de/$it/com.topjohnwu.magisk/databases/sulogs.db") }
}

internal fun magiskReadLogsCommand(apkPath: String, uid: Int): String {
    val databases = logDatabases(uid).joinToString(" ") { it.path.asShellArgument() }
    val query = LOG_EXISTS_QUERY.replace("?", uid.toString()).asShellArgument()
    val fallback = "/system/bin/app_process /system/bin ${MagiskLogsReader::class.java.name} $uid"
    val readLogs = """
        command -v sqlite3 >/dev/null 2>&1 || exec $fallback
        for database in $databases; do
            [ -f "${'$'}database" ] || continue
            result=${'$'}(sqlite3 -batch -readonly -init /dev/null "${'$'}database" $query) || exec $fallback
            case "${'$'}result" in
                1) echo 1; exit 0 ;;
                0) ;;
                *) exec $fallback ;;
            esac
        done
        echo 0
    """.trimIndent()
    // Android can hide the Magisk data directory in the requesting app's mount namespace.
    return "CLASSPATH=${apkPath.asShellArgument()} magisk su --mount-master -p -c ${readLogs.asShellArgument()}"
}

internal fun magiskClearLogsCommand(apkPath: String, uid: Int): String {
    val databases = logDatabases(uid).joinToString(" ") { it.path.asShellArgument() }
    val query = LOGS_DELETION_QUERY.replace("?", uid.toString()).asShellArgument()
    val fallback = "/system/bin/app_process /system/bin ${MagiskLogsRemover::class.java.name} $uid"
    val clearLogs = """
        command -v sqlite3 >/dev/null 2>&1 || exec $fallback
        for database in $databases; do
            [ -f "${'$'}database" ] || continue
           sqlite3 "${'$'}database" $query || exec $fallback
        done
        echo 0
    """.trimIndent()
    // Android can hide the Magisk data directory in the requesting app's mount namespace.
    return "CLASSPATH=${apkPath.asShellArgument()} magisk su --mount-master -p -c ${clearLogs.asShellArgument()}"
}

private fun String.asShellArgument() = "'${replace("'", "'\\''")}'"

/** Runs in app_process under the root shell so Android SQLite can read the Magisk journal. */
@Keep
internal object MagiskLogsReader {
    @JvmStatic
    fun main(args: Array<String>) {
        val uid = args.single().toInt()
        val hasLogs = logDatabases(uid).any { database ->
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
        val uid = args.single().toInt()
        clearLogs(logDatabases(uid), uid)
    }

    internal fun clearLogs(databases: List<File>, uid: Int) {
        val selectionArgs = arrayOf(uid.toString())
        for (database in databases) {
            if (!database.isFile) continue
            SQLiteDatabase.openDatabase(
                database.path,
                null,
                SQLiteDatabase.OPEN_READWRITE,
                // Preserve the database if opening it reports corruption.
                DatabaseErrorHandler { },
            ).use { db ->
                db.delete("logs", LOG_UID_PREDICATE, selectionArgs)
            }
        }
    }
}
