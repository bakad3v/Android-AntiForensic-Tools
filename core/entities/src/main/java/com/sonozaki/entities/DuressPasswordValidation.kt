package com.sonozaki.entities

// Reuse the trigger's length bounds and require at least one non-whitespace character.
fun isValidDuressPassword(password: CharArray): Boolean =
    password.size in PasswordLengthTriggerSettings.LENGTH_RANGE && password.any { !it.isWhitespace() }
