package com.sonozaki.superuser.magisk

import android.database.sqlite.SQLiteDatabase
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
    fun removesOnlyRowsForTheRequestedUidFromSelectedDatabases() {
        val profileDatabase = createDatabase("profile.db", OTHER_UID)
        val ownerDatabase = createDatabase("owner.db", OWNER_UID)

        MagiskLogsRemover.main(arrayOf(APP_UID.toString(), profileDatabase.path, ownerDatabase.path))

        assertEquals(listOf(OTHER_UID), readUids(profileDatabase))
        assertEquals(listOf(OWNER_UID), readUids(ownerDatabase))
    }

    @Test
    fun skipsMissingProfileDatabase() {
        val missingDatabase = File(temporaryFolder.root, "missing.db")

        MagiskLogsRemover.main(arrayOf(APP_UID.toString(), missingDatabase.path))

        assertFalse(missingDatabase.exists())
    }

    @Test
    fun clearsDeletedLogFromWalAndDatabasePages() {
        val file = File(temporaryFolder.root, "wal.db")
        val wal = File("${file.path}-wal")
        val deletedLog = "magisk-test-deleted-log"
        val flags = SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING

        // Keep a connection open so closing the remover alone cannot clean up the WAL.
        SQLiteDatabase.openDatabase(file.path, null, flags).use { database ->
            database.execSQL("CREATE TABLE logs (fromUid INTEGER NOT NULL, command TEXT NOT NULL)")
            database.execSQL("INSERT INTO logs VALUES (?, ?)", arrayOf<Any>(APP_UID, deletedLog))
            database.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { checkpoint ->
                assertTrue(checkpoint.moveToFirst())
                assertEquals(0, checkpoint.getInt(0))
            }
            database.execSQL("INSERT INTO logs VALUES (?, ?)", arrayOf<Any>(OTHER_UID, "keep this log"))
            assertTrue(file.readText(Charsets.ISO_8859_1).contains(deletedLog))
            assertTrue(wal.readText(Charsets.ISO_8859_1).contains(deletedLog))

            MagiskLogsRemover.main(arrayOf(APP_UID.toString(), file.path))

            assertEquals(0L, wal.length())
            assertFalse(file.readText(Charsets.ISO_8859_1).contains(deletedLog))
            assertEquals(listOf(OTHER_UID), readUids(file))
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM)
    fun stillClearsOtherSelectedDatabaseWhenACheckpointIsBusy() {
        val profileDatabase = createDatabase("busy-profile.db", OTHER_UID)
        val ownerDatabase = createDatabase("available-owner.db", OWNER_UID)
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING

        SQLiteDatabase.openDatabase(profileDatabase.path, null, flags).use { reader ->
            reader.beginTransactionReadOnly()
            try {
                // Reading before the delete keeps the original database pages pinned.
                reader.rawQuery("SELECT fromUid FROM logs", null).use { cursor ->
                    assertTrue(cursor.moveToFirst())
                }
                assertThrows(IllegalStateException::class.java) {
                    MagiskLogsRemover.main(
                        arrayOf(APP_UID.toString(), profileDatabase.path, ownerDatabase.path)
                    )
                }
                assertEquals(listOf(OWNER_UID), readUids(ownerDatabase))
            } finally {
                reader.endTransaction()
            }
        }
    }

    private fun createDatabase(name: String, otherUid: Int): File {
        val file = File(temporaryFolder.root, name)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
            database.execSQL("CREATE TABLE logs (fromUid INTEGER NOT NULL)")
            database.execSQL("INSERT INTO logs VALUES (?), (?), (?)", arrayOf(APP_UID, APP_UID, otherUid))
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
        private const val OWNER_UID = 10001
    }
}
