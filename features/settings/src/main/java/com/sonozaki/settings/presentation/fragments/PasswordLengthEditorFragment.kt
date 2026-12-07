package com.sonozaki.settings.presentation.fragments

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.os.bundleOf
import androidx.core.text.HtmlCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import com.sonozaki.dialogs.DigitInBoundsValidator
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.settings.R
import com.sonozaki.settings.databinding.PasswordLengthEditorFragmentBinding

class PasswordLengthEditorFragment : PasswordTriggerEditorFragment(
    R.layout.password_length_editor_fragment,
    R.id.passwordLengthEditorFragment
) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val binding = PasswordLengthEditorFragmentBinding.bind(view)
        val range = PasswordLengthTriggerSettings.LENGTH_RANGE
        binding.passwordLengthGuidance.text = HtmlCompat.fromHtml(
            getString(R.string.password_length_trigger_description, range.first, range.last),
            HtmlCompat.FROM_HTML_MODE_LEGACY
        )
        if (savedInstanceState == null) {
            binding.minimumLengthInput.setText(requireArguments().getString(CURRENT_LENGTH))
        }

        binding.confirmPasswordLength.setOnClickListener { submit(binding) }
        binding.cancelPasswordLength.setOnClickListener { closeEditor() }
        binding.minimumLengthInput.doAfterTextChanged {
            binding.minimumLengthLayout.error = null
        }
        binding.minimumLengthInput.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_DONE) return@setOnEditorActionListener false
            submit(binding)
            true
        }
    }

    private fun submit(binding: PasswordLengthEditorFragmentBinding) {
        if (!binding.confirmPasswordLength.isEnabled) return

        val value = binding.minimumLengthInput.text.toString()
        val range = PasswordLengthTriggerSettings.LENGTH_RANGE
        val validation = DigitInBoundsValidator(value, range.first, range.last).validate()
        if (!validation.isSuccess) {
            binding.minimumLengthLayout.error = getString(requireNotNull(validation.message))
            return
        }
        // Only a valid submission sends a result to the settings screen.
        binding.confirmPasswordLength.isEnabled = false
        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(
                LENGTH to value.toInt(),
                ENABLE_ON_SAVE to requireArguments().getBoolean(ENABLE_ON_SAVE)
            )
        )
        closeEditor()
    }

    companion object {
        private const val REQUEST_KEY = "password_length_editor"
        private const val CURRENT_LENGTH = "current_length"
        private const val LENGTH = "length"
        private const val ENABLE_ON_SAVE = "enable_on_save"

        fun arguments(currentLength: Int?, enableOnSave: Boolean): Bundle =
            bundleOf(CURRENT_LENGTH to currentLength?.toString().orEmpty(), ENABLE_ON_SAVE to enableOnSave)

        fun listenForResult(
            fragmentManager: FragmentManager,
            lifecycleOwner: LifecycleOwner,
            onResult: (Int, Boolean) -> Unit
        ) {
            fragmentManager.setFragmentResultListener(REQUEST_KEY, lifecycleOwner) { _, result ->
                onResult(result.getInt(LENGTH), result.getBoolean(ENABLE_ON_SAVE))
            }
        }
    }
}
