package com.sonozaki.settings.presentation.fragments

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.OnBackPressedCallback
import androidx.core.os.bundleOf
import androidx.core.text.HtmlCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import com.sonozaki.entities.PasswordLengthTriggerSettings.Companion.LENGTH_RANGE
import com.sonozaki.settings.R
import com.sonozaki.settings.databinding.DuressPasswordEditorFragmentBinding
import com.sonozaki.settings.presentation.viewmodel.DuressPasswordEditorVM
import com.sonozaki.settings.presentation.viewmodel.DuressPasswordEditorVM.State
import com.sonozaki.utils.TopLevelFunctions.launchLifecycleAwareCoroutine
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class DuressPasswordEditorFragment : PasswordTriggerEditorFragment(
    R.layout.duress_password_editor_fragment,
    R.id.duressPasswordEditorFragment
) {
    private val viewModel: DuressPasswordEditorVM by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = DuressPasswordEditorFragmentBinding.bind(view)
        val enableOnSave = requireArguments().getBoolean(ENABLE_ON_SAVE)
        val saveInProgressBackHandler = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                // Keep the editor alive until its credential and setting writes finish.
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, saveInProgressBackHandler)

        fun submit() {
            viewModel.save(enableOnSave)
            saveInProgressBackHandler.isEnabled = viewModel.state.value == State.SAVING
        }

        binding.duressPasswordGuidance.text = HtmlCompat.fromHtml(
            getString(R.string.duress_password_trigger_description),
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )
        val draft = viewModel.draftText
        binding.duressPasswordInput.text?.append(draft)
        binding.duressPasswordInput.setSelection(draft.length)
        binding.duressPasswordInput.doAfterTextChanged { text ->
            viewModel.updateDraft(text ?: "")
        }
        binding.duressPasswordInput.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_DONE) return@setOnEditorActionListener false
            submit()
            true
        }
        binding.confirmDuressPassword.setText(
            if (enableOnSave) R.string.duress_password_save_and_enable else R.string.duress_password_save
        )
        binding.confirmDuressPassword.setOnClickListener { submit() }
        binding.cancelDuressPassword.setOnClickListener {
            if (viewModel.state.value != State.SAVING) closeEditor()
        }

        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.state.collect { state ->
                val saving = state == State.SAVING
                // Keep the result visible until acknowledged without allowing another password write.
                val editing = !saving && !state.passwordSaved
                binding.duressPasswordLayout.isEnabled = !saving
                binding.duressPasswordInput.isEnabled = editing
                binding.confirmDuressPassword.isEnabled = editing
                binding.cancelDuressPassword.isEnabled = !saving
                binding.cancelDuressPassword.setText(
                    if (state.passwordSaved) android.R.string.ok else android.R.string.cancel
                )
                saveInProgressBackHandler.isEnabled = saving
                if (state.passwordSaved) binding.duressPasswordInput.text?.clear()
                binding.duressPasswordLayout.error = when (state) {
                    State.INVALID_PASSWORD -> getString(
                        R.string.duress_password_required,
                        LENGTH_RANGE.first,
                        LENGTH_RANGE.last
                    )
                    State.SAVE_FAILED -> getString(R.string.duress_password_save_failed)
                    State.SAVED_WITHOUT_ENABLING -> getString(R.string.duress_password_saved_trigger_not_enabled)
                    else -> null
                }
                if (state == State.SAVED) closeEditor()
            }
        }
    }

    companion object {
        private const val ENABLE_ON_SAVE = "enable_on_save"

        fun arguments(enableOnSave: Boolean): Bundle = bundleOf(ENABLE_ON_SAVE to enableOnSave)
    }
}
