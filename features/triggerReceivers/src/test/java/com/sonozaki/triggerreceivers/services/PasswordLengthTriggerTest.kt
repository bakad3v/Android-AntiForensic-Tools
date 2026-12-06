package com.sonozaki.triggerreceivers.services

import com.sonozaki.entities.PasswordLengthTriggerSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordLengthTriggerTest {
    private val trigger = PasswordLengthTrigger()

    @Test
    fun matchesThresholdWithVisibleMaskedAndMixedSnapshots() {
        enable(length = 4)

        listOf("pass", "****", "••••", "●●●●", "∙∙∙∙", "***s").forEach { snapshot ->
            assertFalse(update(snapshot))
            assertTrue(update(""))
        }
    }

    @Test
    fun ignoresShorterEntriesAndMatchesLongerEntriesOnlyWhenCleared() {
        enable(length = 4)

        assertFalse(update("***"))
        assertFalse(update(""))

        assertFalse(update("****"))
        assertFalse(update("*****"))
        assertTrue(update(""))
    }

    @Test
    fun minimumThresholdRejectsShorterEntriesAndMatchesAtTheThreshold() {
        val minimum = PasswordLengthTriggerSettings.LENGTH_RANGE.first
        enable(length = minimum)

        assertFalse(update("*".repeat(minimum - 1)))
        assertFalse(update(""))
        assertFalse(update("*".repeat(minimum)))
        assertTrue(update(""))
        assertFalse(update(""))
    }

    @Test
    fun maximumThresholdRejectsShorterEntriesAndMatchesAtAndAboveTheThreshold() {
        val maximum = PasswordLengthTriggerSettings.LENGTH_RANGE.last
        enable(length = maximum)

        assertFalse(update("*".repeat(maximum - 1)))
        assertFalse(update(""))
        assertFalse(update("*".repeat(maximum)))
        assertTrue(update(""))
        assertFalse(update("*".repeat(maximum + 1)))
        assertTrue(update(""))
    }

    @Test
    fun usesTheLengthAfterDeletions() {
        enable(length = 4)

        assertFalse(update("****"))
        assertFalse(update("***"))
        assertFalse(update(""))

        assertFalse(update("*****"))
        assertFalse(update("****"))
        assertTrue(update(""))
    }

    @Test
    fun matchesOnlyOnceWhenSystemUIReportsDuplicateTextAndSelectionSnapshots() {
        enable(length = 4)

        assertFalse(update("****"))
        assertFalse(update("***s"))
        assertTrue(update(""))
        assertFalse(update(""))
    }

    @Test
    fun ignoresEmptyEntriesAndUnconfiguredOrDisabledSettings() {
        assertFalse(update("****"))
        assertFalse(update(""))

        trigger.configure(PasswordLengthTriggerSettings(length = 4, enabled = false))
        assertFalse(update("****"))
        assertFalse(update(""))

        trigger.configure(PasswordLengthTriggerSettings(enabled = true))
        assertFalse(update("****"))
        assertFalse(update(""))

        enable(length = 4)
        assertFalse(update(""))
    }

    @Test
    fun doesNotReuseInputAfterConfigurationChanges() {
        enable(length = 4)
        assertFalse(update("****"))

        trigger.configure(PasswordLengthTriggerSettings(length = 4, enabled = false))
        enable(length = 4)
        assertFalse(update(""))

        assertFalse(update("*****"))
        enable(length = 5)
        assertFalse(update(""))
        assertFalse(update("*****"))
        assertTrue(update(""))
    }

    @Test
    fun doesNotReuseInputAfterTheLockScreenSessionEnds() {
        enable(length = 4)
        assertFalse(update("****"))

        trigger.reset()
        assertFalse(update(""))
        assertFalse(update("****"))
        assertTrue(update(""))
    }

    private fun enable(length: Int) {
        trigger.configure(PasswordLengthTriggerSettings(length = length, enabled = true))
    }

    private fun update(snapshot: String): Boolean = trigger.update(snapshot.length)
}
