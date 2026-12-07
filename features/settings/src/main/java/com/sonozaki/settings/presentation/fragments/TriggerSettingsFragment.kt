package com.sonozaki.settings.presentation.fragments

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.PopupMenu
import androidx.core.text.HtmlCompat
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.sonozaki.dialogs.InputDigitDialog
import com.sonozaki.entities.BruteforceDetectingMethod
import com.sonozaki.entities.PowerButtonTriggerOptions
import com.sonozaki.entities.UsbSettings
import com.sonozaki.entities.VolumeButtonTriggerOptions
import com.sonozaki.settings.R
import com.sonozaki.settings.databinding.TriggerSettingsFragmentBinding
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.BRUTEFORCE_DIALOG_ACCESSIBILITY
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.BRUTEFORCE_DIALOG_ADMIN
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.EDIT_CLICK_NUMBER_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.EDIT_CLICK_NUMBER_VOLUME_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.EDIT_LATENCY_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.EDIT_ROOT_LATENCY_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.EDIT_VOLUME_LATENCY_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.MAX_PASSWORD_ATTEMPTS_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.REBOOT_ON_USB_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.RUN_ON_PASSWORD_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.RUN_ON_USB_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.TRIGGER_ON_BUTTON_LEGACY_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.TRIGGER_ON_BUTTON_SUPERUSER_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.TRIGGER_ON_VOLUME_DOWN_DIALOG
import com.sonozaki.settings.presentation.viewmodel.TriggerSettingsVM.Companion.TRIGGER_ON_VOLUME_UP_DIALOG
import com.sonozaki.utils.TopLevelFunctions.launchLifecycleAwareCoroutine
import com.sonozaki.utils.isDuressPasswordTriggerSupported
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class TriggerSettingsFragment: AbstractSettingsFragment() {
    override val viewModel: TriggerSettingsVM by viewModels()
    private var _binding: TriggerSettingsFragmentBinding? = null
    private val binding
        get() = _binding ?: throw RuntimeException("TriggerSettingsFragmentBinding == null")

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding =
            TriggerSettingsFragmentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupActivity(R.string.triggers_settings)
        setupUsbMenu()
        setupBruteforceProtectionMenu()
        setupPowerButtonMenu()
        setupVolumeButtonMenu()
        listenDialogResults()
        setupHelp()
        setupButtonsAndSwitches()
    }

    private fun setupHelp() {
        binding.helpDuress.setText(HtmlCompat.fromHtml(
            requireContext().getString(R.string.password_faq), HtmlCompat.FROM_HTML_MODE_LEGACY))
        if (!isDuressPasswordTriggerSupported()) {
            // Changing password visibility cannot enable this trigger on unsupported versions.
            binding.helpDuress.setButtonVisible(false)
            return
        }

        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.permissionsState.collect { permissions ->
                val buttonText = if (permissions.isRoot || permissions.isShizuku) {
                    R.string.show_password_characters
                } else {
                    R.string.open_privacy_settings
                }
                binding.helpDuress.setButtonText(getString(buttonText))
            }
        }

        binding.helpDuress.setButtonOnClickListener {
            val permissions = viewModel.permissionsState.value
            if (permissions.isRoot || permissions.isShizuku) {
                viewModel.enableDisplayPassword()
                return@setButtonOnClickListener
            }

            val intents = listOf(
                Intent(Settings.ACTION_PRIVACY_SETTINGS),
                Intent(Settings.ACTION_SECURITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )

            val intent = intents.firstOrNull { it.resolveActivity(requireContext().packageManager) != null }
                ?: Intent(Settings.ACTION_SETTINGS)

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            requireContext().startActivity(intent)
        }
    }

    private val duressPasswordSwitchListener = object : CompoundButton.OnCheckedChangeListener {
        override fun onCheckedChanged(button: CompoundButton, checked: Boolean) {
            // A prompt or an unfinished save leaves the displayed switch at its current setting.
            binding.runOnPasswordItem.setCheckedProgrammatically(
                viewModel.duressPasswordTriggerEnabled.value,
                this
            )
            if (checked) {
                viewModel.requestDuressPasswordTriggerEnable()
            } else {
                viewModel.setRunOnDuressPassword(false)
            }
        }
    }

    private val passwordLengthSwitchListener = object : CompoundButton.OnCheckedChangeListener {
        override fun onCheckedChanged(button: CompoundButton, checked: Boolean) {
            // Keep showing the persisted state while the editor is open or a write is pending.
            binding.passwordLengthTriggerSwitch.setCheckedProgrammatically(
                viewModel.passwordLengthTriggerState.value.enabled,
                this
            )
            viewModel.setPasswordLengthTriggerEnabled(checked)
        }
    }

    private fun setupButtonsAndSwitches() {
        setupDuressPasswordTrigger()
        setupPasswordLengthTrigger()
        listenSettings()
        listenButtonSettings()
        listenBruteforceProtectionSettings()
        listenUsbSettings()
        setupClickableElements()
    }

    private fun setupDuressPasswordTrigger() {
        binding.runOnPasswordItem.setSwitchEnabled(false)
        binding.editDuressPassword.isVisible = isDuressPasswordTriggerSupported()
        binding.editDuressPassword.setOnClickListener { openDuressPasswordEditor(enableOnSave = false) }
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.duressPasswordRequired.collect {
                openDuressPasswordEditor(enableOnSave = true)
            }
        }
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.duressPasswordTriggerEnabled.collect { enabled ->
                binding.runOnPasswordItem.setCheckedProgrammatically(enabled, duressPasswordSwitchListener)
            }
        }
    }

    private fun openDuressPasswordEditor(enableOnSave: Boolean) {
        if (!isDuressPasswordTriggerSupported()) return
        val controller = findNavController()
        if (controller.currentDestination?.id == R.id.triggerSettingsFragment) {
            controller.navigate(
                R.id.action_triggerSettingsFragment_to_duressPasswordEditorFragment,
                DuressPasswordEditorFragment.arguments(enableOnSave)
            )
        }
    }

    private fun setupPasswordLengthTrigger() {
        binding.passwordLengthTriggerSwitch.setSwitchEnabled(false)
        binding.passwordLengthTriggerLength.setOnClickListener {
            openPasswordLengthEditor(enableOnSave = false)
        }
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.passwordLengthRequired.collect {
                openPasswordLengthEditor(enableOnSave = true)
            }
        }
        PasswordLengthEditorFragment.listenForResult(parentFragmentManager, viewLifecycleOwner) { length, enableOnSave ->
            viewModel.setPasswordLengthTriggerLength(length, enableOnSave)
        }
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.passwordLengthTriggerState.collect { settings ->
                with(binding) {
                    passwordLengthTriggerLength.setDigit(settings.length?.toString().orEmpty())
                    passwordLengthTriggerSwitch.setCheckedProgrammatically(settings.enabled, passwordLengthSwitchListener)
                }
            }
        }
    }

    private fun openPasswordLengthEditor(enableOnSave: Boolean) {
        val controller = findNavController()
        if (controller.currentDestination?.id == R.id.triggerSettingsFragment) {
            controller.navigate(
                R.id.action_triggerSettingsFragment_to_passwordLengthEditorFragment,
                PasswordLengthEditorFragment.arguments(
                    viewModel.passwordLengthTriggerState.value.length,
                    enableOnSave
                )
            )
        }
    }

    private fun setupClickableElements() {
        with(binding) {
            latency.setOnClickListener {
                viewModel.editButtonLatencyDialog()
            }
            rootLatency.setOnClickListener {
                viewModel.editButtonRootLatencyDialog()
            }
            clicksNumber.setOnClickListener {
                viewModel.editClicksNumberDialog()
            }
            clicksNumberVolume.setOnClickListener {
                viewModel.editClicksNumberVolumeDialog()
            }
            latencyVolume.setOnClickListener {
                viewModel.editVolumeButtonLatencyDialog()
            }
            allowedAttempts.setOnClickListener {
                viewModel.editMaxPasswordAttemptsDialog()
            }
        }
    }

    private fun listenUsbSettings() {
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.usbSettingState.collect {
                val textId = when(it) {
                    UsbSettings.DO_NOTHING -> R.string.do_nothing
                    UsbSettings.RUN_ON_CONNECTION -> R.string.destroy_data
                    UsbSettings.REBOOT_ON_CONNECTION -> R.string.reboot
                }
                binding.usbMenu.setText(requireContext().getString(textId))
            }
        }
    }

    private fun bruteforceMenuSettingsToString(status: BruteforceDetectingMethod): String {
        val id = when(status) {
            BruteforceDetectingMethod.NONE -> R.string.no
            BruteforceDetectingMethod.ADMIN -> R.string.with_admin_rights
            BruteforceDetectingMethod.ACCESSIBILITY_SERVICE -> R.string.with_accessibility_service
        }
        return requireContext().getString(id)
    }

    private fun listenBruteforceProtectionSettings() {
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.bruteforceProtectionState.collect {
                with(binding) {
                    allowedAttempts.setDigit(it.allowedAttempts.toString())
                    bruteforceItem.setText(bruteforceMenuSettingsToString(it.detectingMethod))
                }
            }
        }
    }

    private fun listenSettings() {
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.settingsState.collect {
                with(binding) {
                    runOnPasswordItem.setSwitchEnabled(it.serviceWorking && isDuressPasswordTriggerSupported())
                    passwordLengthTriggerSwitch.setSwitchEnabled(it.serviceWorking)
                    powerButtonItem.isClickable = it.serviceWorking
                    volumeButtonItem.isClickable = it.serviceWorking
                    usbMenu.isClickable = it.serviceWorking
                }
            }
        }
    }

    private fun getPowerButtonSettingsDescription(triggerOptions: PowerButtonTriggerOptions): String {
        val id = when(triggerOptions) {
            PowerButtonTriggerOptions.IGNORE -> R.string.do_nothing
            PowerButtonTriggerOptions.DEPRECATED_WAY -> R.string.run_on_power_clicks_legacy
            PowerButtonTriggerOptions.SUPERUSER_WAY -> R.string.run_on_power_clicks_superuser
        }
        return requireContext().getString(id)
    }

    private fun getVolumeButtonSettingsDescription(volumeButtonTriggerOptions: VolumeButtonTriggerOptions): String {
        val id = when(volumeButtonTriggerOptions) {
            VolumeButtonTriggerOptions.IGNORE -> R.string.do_nothing
            VolumeButtonTriggerOptions.ON_VOLUME_UP -> R.string.run_on_volume_up
            VolumeButtonTriggerOptions.ON_VOLUME_DOWN -> R.string.run_on_volume_down
        }
        return requireContext().getString(id)
    }

    private fun listenButtonSettings() {
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.buttonsSettingsState.collect {
                with(binding) {
                    rootLatency.setDigit(it.latencyRootMode.toString())
                    latency.setDigit(it.latencyUsualMode.toString())
                    clicksNumber.setDigit(it.allowedClicks.toString())
                    latencyVolume.setDigit(it.latencyVolumeButton.toString())
                    clicksNumberVolume.setDigit(it.volumeButtonAllowedClicks.toString())
                    powerButtonItem.setText(getPowerButtonSettingsDescription(it.triggerOnButton))
                    volumeButtonItem.setText(getVolumeButtonSettingsDescription(it.triggerOnVolumeButton))
                }
            }
        }
    }

    private fun setupVolumeButtonMenu() {
        binding.volumeButtonItem.setOnClickListener {
            changeVolumeButtonClicksMenu()
        }
    }

    private fun setupPowerButtonMenu() {
        binding.powerButtonItem.setOnClickListener {
            changePowerButtonClicksMenu()
        }
    }

    private fun setupUsbMenu() {
        binding.usbMenu.setOnClickListener {
            showUsbMenu()
        }
    }

    private fun changeVolumeButtonClicksMenu() {
        val popup = PopupMenu(context, binding.volumeButtonItem.menu)
        popup.menuInflater.inflate(R.menu.volume_button_menu, popup.menu)
        popup.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.do_nothing_volume -> {
                    viewModel.setTriggerOnVolumeButton(VolumeButtonTriggerOptions.IGNORE)
                }
                R.id.on_volume_up -> {
                    viewModel.showSetTriggerOnVolumeUpButtonDialog()
                }

                R.id.on_volume_down -> {
                    viewModel.showSetTriggerOnVolumeDownButtonDialog()
                }
                else -> throw RuntimeException("Wrong multiuser UI setting")
            }
            return@setOnMenuItemClickListener true
        }
        popup.show()
    }

    /**
     * Changing power button menu trigger reaction
     */
    private fun changePowerButtonClicksMenu() {
        val popup = PopupMenu(context, binding.powerButtonItem.menu)
        popup.menuInflater.inflate(R.menu.power_button_menu, popup.menu)
        popup.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.do_nothing_power -> {
                    viewModel.setTriggerOnButton(PowerButtonTriggerOptions.IGNORE)
                }
                R.id.on_power_clicks_legacy -> {
                    viewModel.showSetTriggerOnPowerButtonLegacyDialog()
                }

                R.id.on_power_clicks_superuser-> {
                    viewModel.showSetTriggerOnButtonSuperuserDialog()
                }
                else -> throw RuntimeException("Wrong multiuser UI setting")
            }
            return@setOnMenuItemClickListener true
        }
        popup.show()
    }

    /**
     * Changing USB settings
     */
    private fun showUsbMenu() {
        val popup = PopupMenu(context, binding.usbMenu.menu)
        popup.menuInflater.inflate(R.menu.usb_menu, popup.menu)
        popup.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.do_nothing -> {
                    viewModel.setDoNothingOnUsbConnection()
                }

                R.id.run_on_connection -> {
                    viewModel.showRunOnUSBConnectionDialog()
                }

                R.id.reboot_on_connection -> {
                    viewModel.showRebootOnUSBDialog()
                }

                else -> throw RuntimeException("Wrong menu item")
            }
            return@setOnMenuItemClickListener true
        }
        popup.show()
    }

    fun setupBruteforceProtectionMenu() {
        binding.bruteforceItem.setOnClickListener {
            changeBruteforceProtectionMenu()
        }
    }

    private fun changeBruteforceProtectionMenu() {
        val popup = PopupMenu(context, binding.bruteforceItem.menu)
        popup.menuInflater.inflate(R.menu.bruteforce_menu, popup.menu)
        popup.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.no -> {
                    viewModel.setBruteforceProtection(BruteforceDetectingMethod.NONE)
                }

                R.id.with_admin_rights -> {
                    viewModel.showBruteforceDialogAdmin()
                }

                else -> throw RuntimeException("Wrong menu item")
            }
            return@setOnMenuItemClickListener true
        }
        popup.show()
    }

    /**
     * Listening for dialog result
     */
    private fun listenDialogResults() {
        listenQuestionDialog(
            TRIGGER_ON_BUTTON_SUPERUSER_DIALOG
        ) { viewModel.setTriggerOnButton(PowerButtonTriggerOptions.SUPERUSER_WAY) }
        listenQuestionDialog(
            TRIGGER_ON_VOLUME_UP_DIALOG
        ) { viewModel.setTriggerOnVolumeButton(VolumeButtonTriggerOptions.ON_VOLUME_UP) }

        listenQuestionDialog(
            TRIGGER_ON_VOLUME_DOWN_DIALOG
        ) { viewModel.setTriggerOnVolumeButton(VolumeButtonTriggerOptions.ON_VOLUME_DOWN) }

        listenQuestionDialog(
            TRIGGER_ON_BUTTON_LEGACY_DIALOG
        ) {
            viewModel.setTriggerOnButton(PowerButtonTriggerOptions.DEPRECATED_WAY)
        }
        listenQuestionDialog(
            RUN_ON_USB_DIALOG,
        ) {
            viewModel.setRunOnUsbConnection()
        }
        listenQuestionDialog(
            BRUTEFORCE_DIALOG_ADMIN,
        ) {
            viewModel.setBruteforceProtection(BruteforceDetectingMethod.ADMIN)
        }
        listenQuestionDialog(BRUTEFORCE_DIALOG_ACCESSIBILITY) {
            viewModel.setBruteforceProtection(BruteforceDetectingMethod.ACCESSIBILITY_SERVICE)
        }
        InputDigitDialog.setupListener(
            parentFragmentManager,
            viewLifecycleOwner,
            MAX_PASSWORD_ATTEMPTS_DIALOG
        ) { limit ->
            viewModel.setBruteForceLimit(limit)
        }
        InputDigitDialog.setupListener(
            parentFragmentManager,
            viewLifecycleOwner,
            EDIT_LATENCY_DIALOG
        ) {
                latency ->
            viewModel.setLatency(latency)
        }
        InputDigitDialog.setupListener(
            parentFragmentManager,
            viewLifecycleOwner,
            EDIT_VOLUME_LATENCY_DIALOG
        ) {
                latency ->
            viewModel.setVolumeLatency(latency)
        }
        InputDigitDialog.setupListener(
            parentFragmentManager,
            viewLifecycleOwner,
            EDIT_ROOT_LATENCY_DIALOG
        ) {
                latency ->
            viewModel.setRootLatency(latency)
        }
        InputDigitDialog.setupListener(
            parentFragmentManager,
            viewLifecycleOwner,
            EDIT_CLICK_NUMBER_DIALOG
        ) {
                clicks ->
            viewModel.setClicksNumber(clicks)
        }
        InputDigitDialog.setupListener(
            parentFragmentManager,
            viewLifecycleOwner,
            EDIT_CLICK_NUMBER_VOLUME_DIALOG
        ) {
            viewModel.setClicksNumberVolume(it)
        }
        listenQuestionDialog(
            RUN_ON_PASSWORD_DIALOG,
        ) {
            viewModel.setRunOnDuressPassword(true)
        }
        listenQuestionDialog(
            REBOOT_ON_USB_DIALOG
        ) {
            viewModel.setRebootOnUSB()
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
