package com.sonozaki.triggerreceivers.services

import com.sonozaki.entities.PasswordLengthTriggerSettings
import javax.inject.Inject

/** Evaluates password field snapshots using only their length. */
class PasswordLengthTrigger @Inject constructor() {
    private var minimumLength: Int? = null
    private var previousLength = 0

    fun configure(settings: PasswordLengthTriggerSettings) {
        val newMinimumLength = settings.length.takeIf { settings.enabled }
        if (newMinimumLength != minimumLength) {
            reset()
            minimumLength = newMinimumLength
        }
    }

    fun update(length: Int): Boolean {
        val minimumLength = minimumLength ?: return false

        // Check the final length so edits made before the field clears count toward the result.
        val matched = length == 0 && previousLength >= minimumLength
        previousLength = length
        return matched
    }

    fun reset() {
        previousLength = 0
    }
}
