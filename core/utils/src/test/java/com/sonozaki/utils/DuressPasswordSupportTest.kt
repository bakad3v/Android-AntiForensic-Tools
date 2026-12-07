package com.sonozaki.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuressPasswordSupportTest {
    @Test
    fun supportsAndroid16AndEarlier() {
        assertTrue(isDuressPasswordTriggerSupported(sdkInt = 35))
        assertTrue(isDuressPasswordTriggerSupported(sdkInt = 36))
    }

    @Test
    fun excludesAndroid17AndLater() {
        assertFalse(isDuressPasswordTriggerSupported(sdkInt = 37))
        assertFalse(isDuressPasswordTriggerSupported(sdkInt = 38))
    }
}
