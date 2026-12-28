package com.bakasoft.setupwizard.presentation.states

import com.bakasoft.setupwizard.domain.entities.AvailableProtection

sealed class MagiskAutomaticProtectionState {
    data object Loading: MagiskAutomaticProtectionState()
    data class Data(val isRoot: Boolean): MagiskAutomaticProtectionState()
}