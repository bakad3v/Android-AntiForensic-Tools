package com.sonozaki.utils

import android.os.Build

// Keep one system version cutoff for the trigger, settings, and setup wizard.
fun isDuressPasswordTriggerSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean =
    sdkInt < ANDROID_17_API_LEVEL

// The project compiles against API 35, which has no VERSION_CODES constant for Android 17.
private const val ANDROID_17_API_LEVEL = 37
