package com.bakasoft.setupwizard.presentation.fragment

import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.text.HtmlCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.bakasoft.setupwizard.R
import com.bakasoft.setupwizard.databinding.ConfirmationFragmentBinding
import com.bakasoft.setupwizard.domain.routers.SetupWizardRouter
import com.bakasoft.setupwizard.presentation.actions.ConfirmationFragmentsActions
import com.bakasoft.setupwizard.presentation.states.MagiskAutomaticProtectionState
import com.bakasoft.setupwizard.presentation.viewmodel.SetupMagiskConfirmationVM
import com.sonozaki.activitystate.ActivityState
import com.sonozaki.activitystate.ActivityStateHolder
import com.sonozaki.dialogs.DialogLauncher
import com.sonozaki.utils.TopLevelFunctions.launchLifecycleAwareCoroutine
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SetupMagiskConfirmationFragment: Fragment() {
    private val binding: ConfirmationFragmentBinding get() = _binding?: throw RuntimeException("DialogFragmentBinding == null")
    private var _binding: ConfirmationFragmentBinding? = null
    private val viewModel: SetupMagiskConfirmationVM by viewModels()

    @Inject
    lateinit var setupWizardRouter: SetupWizardRouter

    private val isCurrentDestination: Boolean
        get() = findNavController().currentDestination?.id == R.id.setupMagiskConfirmationFragment

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding =
            ConfirmationFragmentBinding.inflate(inflater,container,false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupButtons()
        render(viewModel.availableProtectionState.value)
        listenState()
        listenActions()
        setMainActivityState()
    }

    private fun setMainActivityState() {
        val activity = requireActivity()
        if (activity is ActivityStateHolder) {
            activity.setActivityState(ActivityState.NormalActivityState(requireContext().getString(R.string.apply_settings)))
        }
    }

    private fun listenActions() {
        val dialogLauncher = DialogLauncher(parentFragmentManager, requireContext())
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.dialogActionsFlow.collect { action ->
                if (isCurrentDestination) dialogLauncher.launchDialogFromAction(action)
            }
        }
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.actionsFlow.collect {
                when (it) {
                    ConfirmationFragmentsActions.NAVIGATE_BACK -> closeConfirmation()
                }
            }
        }
    }

    private fun closeConfirmation() {
        if (isCurrentDestination) findNavController().popBackStack()
    }

    private fun listenState() {
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.availableProtectionState.collect(::render)
        }
    }

    private fun render(state: MagiskAutomaticProtectionState) {
        val data = state as? MagiskAutomaticProtectionState.Data
        val applying = data?.isApplying == true
        val loading = data == null || applying
        with(binding) {
            displayLoading.isVisible = loading
            dataLayout.isVisible = !loading
            okBtn.isEnabled = !loading
            okBtn.setText(
                if (data?.isRoot == false) R.string.magisk_setup_open_permissions
                else com.sonozaki.dialogs.R.string.ok
            )
            cancelBtn.isEnabled = !applying
            if (data != null && !applying) displayText(data.isRoot)
        }
    }

    private fun displayText(isRoot: Boolean) {
        with(binding) {
            if (!isRoot) {
                text.setText(com.sonozaki.resources.R.string.no_root_rights)
                return
            }
            text.movementMethod = LinkMovementMethod.getInstance()
            text.text = HtmlCompat.fromHtml(buildString {
                appendLine(requireContext().getString(R.string.do_ypu_want_this_app_to))
                appendLine(requireContext().getString(R.string.disable_magisk_logs_html))
                appendLine(requireContext().getString(R.string.disable_magisk_notifications_html))
                appendLine(requireContext().getString(R.string.clear_magisk_logs_html))
                appendLine(requireContext().getString(R.string.magisk_settings_explnation))
            }, HtmlCompat.FROM_HTML_MODE_LEGACY)
        }
    }

    private fun setupButtons() {
        with(binding) {
            okBtn.setOnClickListener {
                val state = viewModel.availableProtectionState.value
                if (state is MagiskAutomaticProtectionState.Data && !state.isApplying && isCurrentDestination) {
                    if (state.isRoot) viewModel.setupProtection()
                    else setupWizardRouter.openPermissionSettings(findNavController())
                }
            }
            cancelBtn.setOnClickListener {
                closeConfirmation()
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
