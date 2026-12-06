package com.sonozaki.settings.presentation.fragments

import android.os.Bundle
import android.view.View
import android.view.WindowManager.LayoutParams
import android.view.inputmethod.EditorInfo
import androidx.core.os.bundleOf
import androidx.core.text.HtmlCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.fragment.findNavController
import com.sonozaki.activitystate.ActivityState
import com.sonozaki.activitystate.ActivityStateHolder
import com.sonozaki.dialogs.DigitInBoundsValidator
import com.sonozaki.entities.PasswordLengthTriggerSettings
import com.sonozaki.settings.R
import com.sonozaki.settings.databinding.PasswordLengthEditorFragmentBinding

class PasswordLengthEditorFragment : Fragment(R.layout.password_length_editor_fragment) {
    private var previousSoftInputMode: Int? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireActivity() as? ActivityStateHolder)
            ?.setActivityState(ActivityState.NoActionBarNoDrawerActivityState)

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

        ViewCompat.setOnApplyWindowInsetsListener(view) { root, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            // The activity already reserves space at the bottom for the system bars.
            root.updatePadding(
                left = bars.left,
                bottom = (keyboard.bottom - bars.bottom).coerceAtLeast(0)
            )
            insets
        }
        view.doOnAttach { ViewCompat.requestApplyInsets(it) }
    }

    override fun onStart() {
        super.onStart()
        val window = requireActivity().window
        val mode = window.attributes.softInputMode
        previousSoftInputMode = mode
        val resizeMode = (mode and LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or
            LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        window.attributes = window.attributes.apply { softInputMode = resizeMode }
    }

    override fun onStop() {
        previousSoftInputMode?.let { mode ->
            val window = requireActivity().window
            window.attributes = window.attributes.apply { softInputMode = mode }
        }
        previousSoftInputMode = null
        super.onStop()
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

    private fun closeEditor() {
        val controller = findNavController()
        if (controller.currentDestination?.id != R.id.passwordLengthEditorFragment) return

        ViewCompat.getWindowInsetsController(requireView())?.hide(WindowInsetsCompat.Type.ime())
        controller.popBackStack()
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
