package com.bakasoft.setupwizard.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bakasoft.setupwizard.R
import com.bakasoft.setupwizard.domain.usecases.GetRootStateUseCase
import com.bakasoft.setupwizard.domain.usecases.SetupMagiskAutomaticallyUseCase
import com.bakasoft.setupwizard.presentation.actions.ConfirmationFragmentsActions
import com.bakasoft.setupwizard.presentation.states.MagiskAutomaticProtectionState
import com.sonozaki.dialogs.DialogActions
import com.sonozaki.superuser.superuser.SuperUserException
import com.sonozaki.utils.UIText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SetupMagiskConfirmationVM @Inject constructor(
    private val setupMagiskAutomaticallyUseCase: SetupMagiskAutomaticallyUseCase,
    getRootStateUseCase: GetRootStateUseCase,
    private val actionsChannel: Channel<ConfirmationFragmentsActions>,
    private val dialogActionsChannel: Channel<DialogActions>,
) : ViewModel() {
    private val isApplying = MutableStateFlow(false)

    val actionsFlow = actionsChannel.receiveAsFlow()
    val dialogActionsFlow = dialogActionsChannel.receiveAsFlow()

    val availableProtectionState = combine(getRootStateUseCase(), isApplying) { isRoot, applying ->
        MagiskAutomaticProtectionState.Data(isRoot, applying)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(),
        MagiskAutomaticProtectionState.Loading
    )

    fun setupProtection() {
        val state = availableProtectionState.value
        if (state !is MagiskAutomaticProtectionState.Data || !state.isRoot) return
        if (!isApplying.compareAndSet(expect = false, update = true)) return

        viewModelScope.launch {
            try {
                setupMagiskAutomaticallyUseCase()
                actionsChannel.send(ConfirmationFragmentsActions.NAVIGATE_BACK)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = (e as? SuperUserException)?.messageForLogs
                    ?: UIText.StringResource(R.string.magisk_setup_failed_message)
                dialogActionsChannel.send(
                    DialogActions.ShowInfoDialog(
                        UIText.StringResource(R.string.magisk_setup_failed_title),
                        message,
                    )
                )
            } finally {
                isApplying.value = false
            }
        }
    }
}
