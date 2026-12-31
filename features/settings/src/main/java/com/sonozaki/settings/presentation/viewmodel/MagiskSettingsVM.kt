package com.sonozaki.settings.presentation.viewmodel

import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import com.sonozaki.dialogs.DialogActions
import com.sonozaki.settings.R
import com.sonozaki.settings.domain.usecases.permissions.GetPermissionsUseCase
import com.sonozaki.settings.domain.usecases.settings.GetSettingsUseCase
import com.sonozaki.superuser.root.Root
import com.sonozaki.superuser.superuser.SuperUserException
import com.sonozaki.superuser.superuser.SuperUserManager
import com.sonozaki.utils.UIText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MagiskSettingsState(
    val isLoading: Boolean = true,
    val logsEnabled: Boolean? = null,
    val notificationsEnabled: Boolean? = null,
    val hasLogs: Boolean? = null,
)

@HiltViewModel
class MagiskSettingsVM @Inject constructor(
    getPermissionsUseCase: GetPermissionsUseCase,
    getSettingsUseCase: GetSettingsUseCase,
    settingsActionChannel: Channel<DialogActions>,
    private val superUserManager: SuperUserManager,
) : AbstractSettingsVM(settingsActionChannel, getSettingsUseCase, getPermissionsUseCase) {
    private val _state = MutableStateFlow(MagiskSettingsState())
    val state = _state.asStateFlow()
    private var refreshJob: Job? = null

    fun refresh() {
        refreshJob?.cancel()
        _state.update { it.copy(isLoading = true) }
        refreshJob = viewModelScope.launch {
            val root = readStatus { superUserManager.getSuperUser() } as? Root
            val logsEnabled = root?.let { readStatus(it::getMagiskLogsStatus) }
            val notificationsEnabled = root?.let { readStatus(it::getMagiskNotificationsStatus) }
            val hasLogs = root?.let { readStatus(it::checkMagickLogsExistence) }
            _state.update {
                MagiskSettingsState(
                    isLoading = false,
                    logsEnabled = logsEnabled,
                    notificationsEnabled = notificationsEnabled,
                    hasLogs = hasLogs,
                )
            }
        }
    }

    private suspend fun showMagiskErrorDialog(e: Exception) {
        val message = if (e is SuperUserException) {
            e.messageForLogs
        } else {
            UIText.StringResource(R.string.unknown_error, e.stackTraceToString())
        }
        showInfoDialogSuspend(
            UIText.StringResource(R.string.failed_to_update_magisk_settings),
            message
        )
    }

    fun changeLogsStatus(enable: Boolean) {
        viewModelScope.launch {
            try {
                val root = superUserManager.getSuperUser() as Root
                root.changeMagiskLogsStatus(enable)
                refresh()
            } catch (e: Exception) {
                showMagiskErrorDialog(e)
            }
        }
    }

    fun changeNotificationsStatus(enable: Boolean) {
        viewModelScope.launch {
            try {
                val root = superUserManager.getSuperUser() as Root
                root.changeMagiskNotificationsStatus(enable)
                refresh()
            } catch (e: Exception) {
                showMagiskErrorDialog(e)
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            try {
                val root = superUserManager.getSuperUser() as Root
                root.deleteMagiskLogs()
                refresh()
            } catch (e: Exception) {
                showMagiskErrorDialog(e)
            }
        }
    }

    private suspend fun <T> readStatus(read: suspend () -> T): T? = try {
        read()
    } catch (_: SuperUserException) {
        null
    }

    fun showClearMagiskLogsDialog() {
        showQuestionDialog(
            UIText.StringResource(R.string.clear_magisk_logs),
            UIText.StringResource(R.string.magisk_clear_logs_confirmation),
            CLEAR_LOGS_DIALOG,
        )
    }

    fun showDisableMagiskLogsDialog() {
        showQuestionDialog(
            UIText.StringResource(R.string.disable_magisk_logs),
            UIText.StringResource(R.string.magisk_disable_logs_confirmation),
            DISABLE_LOGS_DIALOG,
        )
    }

    fun showDisableMagiskNotificationsDialog() {
        showQuestionDialog(
            UIText.StringResource(R.string.disable_magisk_notifications),
            UIText.StringResource(R.string.magisk_disable_notifications_confirmation),
            DISABLE_NOTIFICATIONS_DIALOG,
        )
    }

    fun showEnableMagiskLogsDialog() {
        showQuestionDialog(
            UIText.StringResource(R.string.enable_magisk_logs),
            UIText.StringResource(R.string.magisk_enable_logs_confirmation),
            ENABLE_LOGS_DIALOG,
        )
    }

    fun showEnableMagiskNotificationsDialog() {
        showQuestionDialog(
            UIText.StringResource(R.string.enable_magisk_notifications),
            UIText.StringResource(R.string.magisk_enable_notifications_confirmation),
            ENABLE_NOTIFICATIONS_DIALOG,
        )
    }

    fun magiskLaunchIntent() = superUserManager.magiskLaunchIntent()

    fun showMagiskLaunchError() {
        showInfoDialog(
            UIText.StringResource(R.string.magisk_settings),
            UIText.StringResource(R.string.magisk_launch_error),
        )
    }

    companion object {
        const val CLEAR_LOGS_DIALOG = "clear_logs_dialog"
        const val DISABLE_LOGS_DIALOG = "disable_logs_dialog"
        const val ENABLE_LOGS_DIALOG = "enable_logs_dialog"
        const val ENABLE_NOTIFICATIONS_DIALOG = "enable_notifications_dialog"
        const val DISABLE_NOTIFICATIONS_DIALOG = "disable_notifications_dialog"
    }
}
