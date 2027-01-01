package com.sonozaki.settings.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonozaki.entities.isValidDuressPassword
import com.sonozaki.settings.domain.repository.SettingsScreenRepository
import com.sonozaki.settings.domain.repository.SettingsScreenRepository.DuressPasswordSaveResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.nio.CharBuffer
import javax.inject.Inject

@HiltViewModel
class DuressPasswordEditorVM @Inject constructor(
    private val repository: SettingsScreenRepository
) : ViewModel() {
    private val _state = MutableStateFlow(State.EDITING)
    val state = _state.asStateFlow()

    // Keep the draft across view recreation without writing the password into saved instance state.
    private var draft = CharArray(0)
    val draftText: CharSequence get() = CharBuffer.wrap(draft).asReadOnlyBuffer()

    fun updateDraft(text: CharSequence) {
        if (_state.value == State.SAVING || _state.value.passwordSaved) return
        eraseDraft()
        draft = CharArray(text.length) { index -> text[index] }
        _state.value = State.EDITING
    }

    fun save(enableOnSave: Boolean) {
        if (_state.value == State.SAVING || _state.value.passwordSaved) return
        // Show an inline error before attempting to save an invalid credential.
        if (!isValidDuressPassword(draft)) {
            _state.value = State.INVALID_PASSWORD
            return
        }

        _state.value = State.SAVING
        viewModelScope.launch {
            val password = draft.copyOf()
            try {
                val result = repository.setDuressPassword(password, enableOnSave)
                // A failed activation still leaves a saved password, so clear the draft in both cases.
                eraseDraft()
                _state.value = when (result) {
                    DuressPasswordSaveResult.SAVED -> State.SAVED
                    DuressPasswordSaveResult.TRIGGER_NOT_ENABLED -> State.SAVED_WITHOUT_ENABLING
                }
            } catch (_: IOException) {
                _state.value = State.SAVE_FAILED
            } finally {
                password.fill(Char.MIN_VALUE)
            }
        }
    }

    override fun onCleared() {
        eraseDraft()
        super.onCleared()
    }

    private fun eraseDraft() {
        draft.fill(Char.MIN_VALUE)
        draft = CharArray(0)
    }

    enum class State(val passwordSaved: Boolean = false) {
        EDITING,
        INVALID_PASSWORD,
        SAVING,
        SAVE_FAILED,
        SAVED(true),
        SAVED_WITHOUT_ENABLING(true)
    }
}
