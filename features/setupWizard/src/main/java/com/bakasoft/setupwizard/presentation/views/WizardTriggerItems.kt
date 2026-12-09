package com.bakasoft.setupwizard.presentation.views

import androidx.annotation.StringRes
import com.bakasoft.setupwizard.R
import com.bakasoft.setupwizard.databinding.WizardScreenBinding
import com.bakasoft.setupwizard.domain.entities.SetupWizardState
import com.bakasoft.setupwizard.domain.entities.TriggerStatus
import com.bakasoft.setupwizard.domain.entities.WizardElement

internal fun WizardScreenBinding.renderTriggerItems(state: SetupWizardState.Data) {
    // Use the trigger status for the text. A required row may simply be disabled.
    fun WizardItem.render(element: WizardElement, @StringRes label: Int) {
        val status = state.triggerStatuses.getValue(element)
        setState(state.dataMap.getValue(element))
        setAvailable(status != TriggerStatus.UNSUPPORTED)
        setText(
            when (status) {
                TriggerStatus.UNSUPPORTED -> context.getString(R.string.duress_password_trigger_unsupported)
                TriggerStatus.MISCONFIGURED -> context.getString(R.string.trigger_check_configuration, context.getString(label))
                TriggerStatus.LEGACY_BRUTE_FORCE -> context.getString(R.string.legacy_bruteforce_detection)
                TriggerStatus.LEGACY_POWER -> context.getString(R.string.legacy_way_of_click_detection)
                TriggerStatus.USB_REBOOT -> context.getString(R.string.reboot_on_usb_selected)
                TriggerStatus.ENABLED, TriggerStatus.DISABLED -> context.getString(label)
            }
        )
    }

    triggerOnDuressPassword.render(WizardElement.TRIGGER_ON_PASSWORD, R.string.trigger_on_duress_password)
    triggerOnPasswordLength.render(WizardElement.TRIGGER_ON_PASSWORD_LENGTH, R.string.trigger_on_password_length)
    triggerOnUsbConnection.render(WizardElement.TRIGGER_ON_USB, R.string.trigger_on_usb_connection)
    triggerOnButton.render(WizardElement.TRIGGER_ON_CLICKS, R.string.trigger_on_button)
    triggerOnBruteforce.render(WizardElement.TRIGGER_ON_BRUTEFORCE, R.string.trigger_on_bruteforce)
}
