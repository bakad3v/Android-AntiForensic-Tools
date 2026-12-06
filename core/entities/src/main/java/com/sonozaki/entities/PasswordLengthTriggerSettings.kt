package com.sonozaki.entities

import kotlinx.serialization.Serializable

@Serializable
data class PasswordLengthTriggerSettings(
    val length: Int? = null,
    val enabled: Boolean = false
) {
    companion object {
        val LENGTH_RANGE = 4..256
    }
}
