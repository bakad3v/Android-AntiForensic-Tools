package com.android.aftools

import com.sonozaki.data.files.entities.FilesList
import com.sonozaki.data.logs.entities.LogList
import com.sonozaki.data.profiles.entities.IntList
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PersistentListCompatibilityTest {
    // Use fixed JSON from the existing schema so a change to both the reader
    // and writer cannot silently break data saved by earlier app versions.
    @Test
    fun profileIdsKeepOrderAndDuplicates() {
        val stored = """{"list":[12,10,12]}"""
        val profiles = Json.decodeFromString(IntList.serializer(), stored)
        assertEquals(listOf(12, 10, 12), profiles.list)
        assertEquals(stored, Json.encodeToString(IntList.serializer(), profiles))
    }

    @Test
    fun fileEntriesKeepTheirArrayFormat() {
        val stored = """{"list":[{"size":5,"name":"a","priority":1,"uri":"content://test/a","fileType":"IMAGE","sizeFormatted":"5 B"}]}"""
        val files = Json.decodeFromString(FilesList.serializer(), stored)
        assertEquals("a", files.list.single().name)
        assertEquals(stored, Json.encodeToString(FilesList.serializer(), files))
    }

    @Test
    fun logEntriesKeepTheirDefaultId() {
        val stored = """{"list":[{"date":10,"day":1,"entry":"test"}]}"""
        val logs = Json.decodeFromString(LogList.serializer(), stored)
        assertEquals(0, logs.list.single().id)
        assertEquals(stored, Json.encodeToString(LogList.serializer(), logs))
    }

    @Test
    fun emptyAndOmittedListsAreEquivalent() {
        assertEquals(IntList(), Json.decodeFromString(IntList.serializer(), """{"list":[]}"""))
        assertEquals(IntList(), Json.decodeFromString(IntList.serializer(), "{}"))
    }
}
