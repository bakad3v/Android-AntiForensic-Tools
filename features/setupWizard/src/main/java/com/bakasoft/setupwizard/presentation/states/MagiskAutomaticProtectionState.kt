package com.bakasoft.setupwizard.presentation.states

sealed class MagiskAutomaticProtectionState {
    data object Loading : MagiskAutomaticProtectionState()
    data class Data(val isRoot: Boolean, val isApplying: Boolean) : MagiskAutomaticProtectionState()
}
