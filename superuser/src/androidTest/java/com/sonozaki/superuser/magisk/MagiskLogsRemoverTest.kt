package com.sonozaki.superuser.magisk

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MagiskLogsRemoverTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder(
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
    )

    @Test
    fun removesOnlyRowsForTheRequestedUid() {
        val database = createDatabase("logs.db")

        MagiskLogsRemover.clearLogs(listOf(database), APP_UID)

        assertEquals(listOf(OTHER_UID), readUids(database))
    }

    @Test
    fun skipsMissingProfileDatabaseAndProcessesOwnerDatabase() {
        val missingDatabase = File(temporaryFolder.root, "missing.db")
        val ownerDatabase = createDatabase("owner.db")

        MagiskLogsRemover.clearLogs(listOf(missingDatabase, ownerDatabase), APP_UID)

        assertEquals(listOf(OTHER_UID), readUids(ownerDatabase))
    }

    private fun createDatabase(name: String): File {
        val file = File(temporaryFolder.root, name)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
            database.execSQL("CREATE TABLE logs (fromUid INTEGER NOT NULL)")
            database.execSQL("INSERT INTO logs VALUES (?), (?), (?)", arrayOf(APP_UID, APP_UID, OTHER_UID))
        }
        return file
    }

    private fun readUids(file: File): List<Int> =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
            database.rawQuery("SELECT fromUid FROM logs ORDER BY fromUid", null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.getInt(0))
                }
            }
        }

    companion object {
        private const val APP_UID = 110001
        private const val OTHER_UID = 110002
    }
}
