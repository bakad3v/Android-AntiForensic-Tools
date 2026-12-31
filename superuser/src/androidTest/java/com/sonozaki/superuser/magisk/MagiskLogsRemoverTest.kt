package com.sonozaki.superuser.magisk

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
