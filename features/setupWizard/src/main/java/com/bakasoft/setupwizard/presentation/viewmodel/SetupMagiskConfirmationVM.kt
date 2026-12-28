package com.bakasoft.setupwizard.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bakasoft.setupwizard.domain.usecases.GetRootStateUseCase
import com.bakasoft.setupwizard.domain.usecases.SetupMagiskAutomaticallyUseCase
import com.bakasoft.setupwizard.presentation.actions.ConfirmationFragmentsActions
import com.bakasoft.setupwizard.presentation.states.MagiskAutomaticProtectionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SetupMagiskConfirmationVM @Inject constructor(
    private val setupMagiskAutomaticallyUseCase: SetupMagiskAutomaticallyUseCase,
    private val getRootStateUseCase: GetRootStateUseCase,
    private val _actionsChannel: Channel<ConfirmationFragmentsActions>,
    ): ViewModel() {

    val actionsFlow = _actionsChannel.receiveAsFlow()

    val availableProtectionState = getRootStateUseCase().map {
        MagiskAutomaticProtectionState.Data(it)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(),
        MagiskAutomaticProtectionState.Loading
    )

    fun navigateBack() {
        viewModelScope.launch {
            _actionsChannel.send(ConfirmationFragmentsActions.NAVIGATE_BACK)
        }
    }

    fun setupProtection() {
        viewModelScope.launch {
            val state = availableProtectionState.value
            if (state is MagiskAutomaticProtectionState.Data) {
                setupMagiskAutomaticallyUseCase(state.isRoot)
            }
            _actionsChannel.send(ConfirmationFragmentsActions.NAVIGATE_BACK)
        }
    }
}