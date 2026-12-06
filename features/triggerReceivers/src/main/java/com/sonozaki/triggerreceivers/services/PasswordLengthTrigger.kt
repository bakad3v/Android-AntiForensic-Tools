package com.sonozaki.triggerreceivers.services

import com.sonozaki.entities.PasswordLengthTriggerSettings
import javax.inject.Inject

/** Evaluates password field snapshots using only their length. */
class PasswordLengthTrigger @Inject constructor() {
    private var targetLength: Int? = null
    private var previousLength = 0

    fun configure(settings: PasswordLengthTriggerSettings) {
        val newTargetLength = settings.length.takeIf { settings.enabled }
        if (newTargetLength != targetLength) {
            reset()
            targetLength = newTargetLength
        }
    }

    fun update(length: Int): Boolean {
        if (targetLength == null) return false

        // Like LockScreenPasswordBuffer, use a cleared field as the end of the entry. Checking
        // while typing would also match passwords that only pass through the configured length.
        val matched = length == 0 && previousLength > 0 && previousLength == targetLength
        previousLength = length
        return matched
    }

    fun reset() {
        previousLength = 0
    }
}
