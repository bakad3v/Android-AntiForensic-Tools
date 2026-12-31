package com.sonozaki.settings.presentation.fragments

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import com.google.android.material.color.MaterialColors
import com.sonozaki.settings.R
import com.sonozaki.settings.databinding.MagiskSettingsFragmentBinding
import com.sonozaki.settings.presentation.viewmodel.MagiskSettingsState
import com.sonozaki.settings.presentation.viewmodel.MagiskSettingsVM
import com.sonozaki.settings.presentation.views.SettingsItemSwitchView
import com.sonozaki.utils.TopLevelFunctions.launchLifecycleAwareCoroutine
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MagiskSettingsFragment : AbstractSettingsFragment() {
    override val viewModel: MagiskSettingsVM by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = MagiskSettingsFragmentBinding.inflate(inflater, container, false).root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupActivity(R.string.magisk_settings)
        listenDialogs()
        val binding = MagiskSettingsFragmentBinding.bind(view)
        // These switches reflect Magisk and share the child IDs of the settings row layout.
        binding.magiskLogs.isSaveFromParentEnabled = false
        binding.magiskNotifications.isSaveFromParentEnabled = false
        render(binding, viewModel.state.value)
        viewLifecycleOwner.launchLifecycleAwareCoroutine {
            viewModel.state.collect { render(binding, it) }
        }
    }

    private fun listenDialogs() {
        listenQuestionDialog(MagiskSettingsVM.CLEAR_LOGS_DIALOG, viewModel::clearLogs)
        listenQuestionDialog(MagiskSettingsVM.DISABLE_LOGS_DIALOG) {
            viewModel.changeLogsStatus(false)
        }
        listenQuestionDialog(MagiskSettingsVM.DISABLE_NOTIFICATIONS_DIALOG) {
            viewModel.changeNotificationsStatus(false)
        }
        listenQuestionDialog(MagiskSettingsVM.ENABLE_LOGS_DIALOG) {
            viewModel.changeLogsStatus(true)
        }
        listenQuestionDialog(MagiskSettingsVM.ENABLE_NOTIFICATIONS_DIALOG) {
            viewModel.changeNotificationsStatus(true)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun render(binding: MagiskSettingsFragmentBinding, state: MagiskSettingsState) =
        with(binding) {
            settingsUnavailable.isVisible = !state.isLoading &&
                (state.logsEnabled == null || state.notificationsEnabled == null)
            magiskLogs.renderSwitch(state.logsEnabled, state.isLoading) {
                if (it) {
                    viewModel.showEnableMagiskLogsDialog()
                } else {
                    viewModel.showDisableMagiskLogsDialog()
                }
            }
            magiskNotifications.renderSwitch(
                state.notificationsEnabled, state.isLoading
            ) { if (it) {
                viewModel.showEnableMagiskNotificationsDialog()
            } else {
                viewModel.showDisableMagiskNotificationsDialog()
            }
            }
            val canClearLogs = !state.isLoading && state.hasLogs == true
            clearMagiskLogs.setText(
                when {
                    state.isLoading -> R.string.magisk_checking_logs
                    canClearLogs -> R.string.magisk_clear_app_logs
                    state.hasLogs == false -> R.string.magisk_no_app_logs
                    else -> R.string.magisk_logs_unavailable
                }
            )
            val textColor = if (canClearLogs) {
                com.google.android.material.R.attr.colorError
            } else {
                com.google.android.material.R.attr.colorOnSurface
            }
            clearMagiskLogs.setTextColor(MaterialColors.getColor(clearMagiskLogs, textColor))
            if (canClearLogs) {
                clearMagiskLogs.setOnClickListener {
                    viewModel.showClearMagiskLogsDialog()
                }
            } else {
                clearMagiskLogs.setOnClickListener(null)
            }
            clearMagiskLogs.isClickable = canClearLogs
            clearMagiskLogs.isFocusable = canClearLogs
        }

    private fun SettingsItemSwitchView.renderSwitch(
        status: Boolean?,
        isLoading: Boolean,
        callback: (Boolean) -> Unit
    ) {
        setSwitchEnabled(!isLoading && status != null)
        setCheckedProgrammatically(status == true) { _, _ ->
            renderSwitch(status, isLoading, callback)
            status?.let { callback(!it) }
        }
    }
}
