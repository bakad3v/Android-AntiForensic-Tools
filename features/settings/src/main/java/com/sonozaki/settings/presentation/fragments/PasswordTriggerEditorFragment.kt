package com.sonozaki.settings.presentation.fragments

import android.os.Bundle
import android.view.View
import android.view.WindowManager.LayoutParams
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.sonozaki.activitystate.ActivityState
import com.sonozaki.activitystate.ActivityStateHolder

abstract class PasswordTriggerEditorFragment(
    @LayoutRes layoutId: Int,
    @IdRes private val destinationId: Int
) : Fragment(layoutId) {
    private var previousSoftInputMode: Int? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireActivity() as? ActivityStateHolder)
            ?.setActivityState(ActivityState.NoActionBarNoDrawerActivityState)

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
        // Keep the editor's action buttons above the keyboard and restore the host's mode on exit.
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

    protected fun closeEditor() {
        val controller = findNavController()
        if (controller.currentDestination?.id != destinationId) return

        ViewCompat.getWindowInsetsController(requireView())?.hide(WindowInsetsCompat.Type.ime())
        controller.popBackStack()
    }
}
