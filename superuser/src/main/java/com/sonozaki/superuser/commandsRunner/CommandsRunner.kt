package com.sonozaki.superuser.commandsRunner

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.provider.Settings
import com.anggrayudi.storage.extension.toBoolean
import com.anggrayudi.storage.extension.toInt
import com.sonozaki.entities.ProfileDomain
import com.sonozaki.superuser.R
import com.sonozaki.superuser.magisk.magiskClearLogsCommand
import com.sonozaki.superuser.magisk.magiskReadLogsCommand
import com.sonozaki.superuser.mapper.ProfilesMapper
import com.sonozaki.superuser.superuser.SuperUser
import com.sonozaki.superuser.superuser.SuperUserException
import com.sonozaki.utils.UIText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okio.BufferedSource
import okio.buffer
import okio.sink
import java.io.File

abstract class CommandsRunner(private val context: Context,
    private val coroutineDispatcher: CoroutineDispatcher,
    private val profilesMapper: ProfilesMapper,
    private val userManager: UserManager,
    private val deviceAdmin: ComponentName): SuperUser {
    abstract suspend fun runCommand(command: String): CommandResult

    override suspend fun activateDeviceAdmin() = withContext(coroutineDispatcher) {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        if (dpm.isAdminActive(deviceAdmin)) {
            return@withContext
        }

        // The foreground user may differ from the user running this app (e.g. a work profile).
        val userId = profilesMapper.mapUserHandleToProfile(Process.myUserHandle()).id
        val result = runCommand("dpm set-active-admin --user $userId ${deviceAdmin.flattenToString()}")
        if (!result.isSuccess || !dpm.isAdminActive(deviceAdmin)) {
            val reason = if (result.isSuccess) {
                "Device admin receiver is still inactive after activation"
            } else {
                (result.error + result.output).filter { it.isNotBlank() }
                    .joinToString("\n")
                    .ifBlank { "Device admin activation command failed" }
            }
            throw SuperUserException(
                reason,
                UIText.StringResource(R.string.unknow_admin_error, reason)
            )
        }
    }

    protected suspend fun checkAdminApp(packageName: String) {
        if (packageName == context.packageName) {
            for (profile in getProfiles()) {
                try {
                    runCommand("dpm remove-active-admin --user ${profile.id} ${context.packageName}/${deviceAdmin.shortClassName}")
                } catch (_: SuperUserException) {
                }
            }
        }
    }

    override suspend fun uninstallApp(packageName: String) {
        checkAdminApp(packageName)
        runCommand("pm uninstall $packageName")
    }

    override suspend fun hideApp(packageName: String) {
        checkAdminApp(packageName)
        runCommand("pm disable $packageName")
    }

    override suspend fun clearAppData(packageName: String) {
        checkAdminApp(packageName)
        runCommand("pm clear $packageName")
    }

    override suspend fun removeProfile(id: Int) {
        runCommand("pm remove-user $id")
    }

    override suspend fun stopLogd() {
        runCommand("stop logd")
    }

    override suspend fun setMultiuserUI(status: Boolean) {
        runCommand("setprop fw.show_multiuserui ${status.toInt()}")
    }

    override suspend fun setUsersLimit(limit: Int) {
        runCommand("setprop fw.max_users $limit")
    }

    override suspend fun getUserLimit(): Int? {
        return Regex("\\d+").find(runCommand("pm get-max-users").output[0])?.value?.toInt()
    }

    override suspend fun removeAccessibilityServiceDialog() {
        val userId = profilesMapper
            .mapUserHandleToProfile(Process.myUserHandle())
            .id

        runCommand(
            "cmd appops set --user $userId " +
                    "${context.packageName} ACCESS_RESTRICTED_SETTINGS allow"
        )
        if (userId != 0) {
            try {
                runCommand(
                "cmd appops set --user 0 " +
                        "${context.packageName} ACCESS_RESTRICTED_SETTINGS allow"
                )
            } catch (_: Exception) {
            }
        }
    }

    override suspend fun setSafeBootStatus(status: Boolean) {
        runCommand("settings put global safe_boot_disallowed ${status.toInt()}")
    }

    override suspend fun setUserSwitcherStatus(status: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)
            throw SuperUserException(
                ANDROID_VERSION_INCORRECT.format(Build.VERSION_CODES.Q),
                UIText.StringResource(
                    R.string.wrong_android_version,
                    Build.VERSION_CODES.Q.toString()
                )
            )
        runCommand("settings put global user_switcher_enabled ${status.toInt()}")
    }

    override suspend fun getUserSwitcherStatus(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)
            throw SuperUserException(
                ANDROID_VERSION_INCORRECT.format(Build.VERSION_CODES.Q),
                UIText.StringResource(
                    R.string.wrong_android_version,
                    Build.VERSION_CODES.Q.toString()
                )
            )
        return try {
            runCommand("settings get global user_switcher_enabled").output[0].toInt()
                .toBoolean()
        } catch (e: NumberFormatException) {
            throw SuperUserException(
                NUMBER_NOT_RECOGNISED, UIText.StringResource(
                    com.sonozaki.resources.R.string.number_not_found
                )
            )
        }
    }

    override suspend fun setSwitchUserRestriction(status: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
            throw SuperUserException(
                ANDROID_VERSION_INCORRECT.format(Build.VERSION_CODES.P),
                UIText.StringResource(
                    R.string.wrong_android_version,
                    Build.VERSION_CODES.P.toString()
                )
            )
        runCommand("pm set-user-restriction ${UserManager.DISALLOW_USER_SWITCH} ${status.toInt()}")
    }

    override suspend fun getSwitchUserRestriction(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
            throw SuperUserException(
                ANDROID_VERSION_INCORRECT.format(Build.VERSION_CODES.P),
                UIText.StringResource(
                    R.string.wrong_android_version,
                    Build.VERSION_CODES.P.toString()
                )
            )
        return try {
            runCommand("dumpsys user | grep \"${UserManager.DISALLOW_USER_SWITCH}\"").output[0].endsWith(
                UserManager.DISALLOW_USER_SWITCH
            )
        } catch (e: SuperUserException) {
            false
        }
    }

    override suspend fun reboot() {
        runCommand("reboot")
    }

    override suspend fun openProfile(userId: Int) {
        runCommand("am switch-user $userId")
    }

    override suspend fun stopProfile(userId: Int, isCurrent: Boolean): Boolean {
        if (userId == 0) {
            throw SuperUserException(
                PRIMARY_USER_LOGOUT,
                UIText.StringResource(R.string.cant_logout_from_primary_user)
            )
        }
        if (isCurrent) {
            runCommand("am switch-user 0")
            return runCommand("am stop-user -w $userId").isSuccess
        }
        return runCommand("am stop-user -w $userId").isSuccess
    }

    override suspend fun installTestOnlyApp(length: Long, data: BufferedSource): Boolean =
        withContext(coroutineDispatcher) {
            val apkFile = File(context.filesDir, "base.apk")
            data.use { src -> apkFile.sink().buffer().use { it.writeAll(src); it.flush() } }
            try {
                return@withContext runCommand("pm install -t -r ${apkFile.absolutePath}").isSuccess
            } catch (e: SuperUserException) {
                return@withContext runCommand("cat \"${apkFile.absolutePath}\" | pm install -t -r -S $length").isSuccess
            }
        }

    override suspend fun getLogsStatus(): Boolean {
        val resultData = runCommand("getprop persist.log.tag").output
        if (resultData.isEmpty()) {
            throw SuperUserException(
                DATA_NOT_FOUND,
                UIText.StringResource(R.string.data_not_found)
            )
        }
        return !resultData.first().startsWith("S")
    }

    override suspend fun getDeveloperSettingsStatus(): Boolean {
        return try {
            runCommand("settings get global ${Settings.Global.DEVELOPMENT_SETTINGS_ENABLED}").output.first().toInt().toBoolean()
        } catch (e: NumberFormatException) {
            throw SuperUserException(
                NUMBER_NOT_RECOGNISED,
                UIText.StringResource(com.sonozaki.resources.R.string.number_not_found)
            )
        }
    }

    override suspend fun changeLogsStatus(enable: Boolean) {
        if (enable) {
            runCommand("setprop persist.log.tag \"\"")
        } else {
            runCommand("setprop persist.logd.logpersistd \"\"")
            runCommand("setprop persist.logd.logpersistd.buffer \"\"")
            runCommand("setprop logd.logpersistd \"\"")
            runCommand("setprop logd.logpersistd.buffer \"\"")
            runCommand("setprop persist.log.tag Settings")
            runCommand("setprop persist.logd.size 65536")
        }
    }

    override suspend fun changeDeveloperSettingsStatus(unlock: Boolean) {
        runCommand("settings put global ${Settings.Global.DEVELOPMENT_SETTINGS_ENABLED} ${unlock.toInt()}")
    }

    override suspend fun getMagiskLogsStatus(): Boolean = getMagiskPolicyFlag("logging")

    override suspend fun getMagiskNotificationsStatus(): Boolean = getMagiskPolicyFlag("notification")

    private suspend fun getMagiskPolicyFlag(column: String): Boolean {
        val uid = Process.myUid()
        // Magisk keys owner-managed policies by app ID rather than the profile's full UID.
        val query = """
            SELECT COALESCE((SELECT $column <> 0 FROM policies
            WHERE uid = CASE (SELECT value FROM settings WHERE key = 'multiuser_mode')
                WHEN 1 THEN ${uid % 100000} ELSE $uid END
            AND (until = 0 OR until > strftime('%s', 'now'))), 0) AS enabled;
        """.trimIndent().replace('\n', ' ')
        return runCommand("magisk --sqlite \"$query\"").requireMagiskBoolean("enabled=")
    }

    private suspend fun changeMagiskPolicyFlag(column: String, value: Boolean) {
        val uid = Process.myUid()
        // Magisk keys owner-managed policies by app ID rather than the profile's full UID.
        val query = """
            UPDATE policies
            SET $column = ${value.toInt()}
            WHERE uid = CASE
                WHEN (SELECT value FROM settings WHERE key = 'multiuser_mode') = 1
            THEN ${uid % 100000}
            ELSE $uid
            END;
        """.trimIndent().replace('\n', ' ')
        runCommand("magisk --sqlite \"$query\"")
    }

    override suspend fun changeMagiskLogsStatus(value: Boolean) {
        changeMagiskPolicyFlag("logging", value)
    }

    override suspend fun changeMagiskNotificationsStatus(value: Boolean) {
        changeMagiskPolicyFlag("notification", value)
    }

    override suspend fun checkMagickLogsExistence(): Boolean {
        return runCommand(
            magiskReadLogsCommand(context.applicationInfo.sourceDir, Process.myUid())
        ).requireMagiskBoolean()
    }

    private fun CommandResult.requireMagiskBoolean(prefix: String = ""): Boolean =
        readMagiskBoolean(prefix) ?: throw SuperUserException(
            "Could not read Magisk status",
            UIText.StringResource(R.string.magisk_status_read_error)
        )

    override suspend fun deleteMagiskLogs() {
        runCommand(
            magiskClearLogsCommand(context.applicationInfo.sourceDir, Process.myUid())
        )
    }

    override suspend fun enableDisplayPassword() {
        runCommand("settings put secure show_password_touch 1")
        runCommand("settings put secure show_password_physical 1")
        runCommand("settings put system show_password 1")
    }

    override suspend fun getSafeBootStatus(): Boolean {
        val result = runCommand("settings get global safe_boot_disallowed").output[0]
        if (result.endsWith("null")) {
            return false
        }
        try {
            return result.toInt().toBoolean()
        } catch (e: NumberFormatException) {
            throw SuperUserException(
                NUMBER_NOT_RECOGNISED,
                UIText.StringResource(com.sonozaki.resources.R.string.number_not_found)
            )
        }
    }


    override suspend fun getMultiuserUIStatus(): Boolean =
        try {
            runCommand("getprop fw.show_multiuserui").output[0].toInt().toBoolean()
        } catch (e: NumberFormatException) {
            throw SuperUserException(
                NUMBER_NOT_RECOGNISED, UIText.StringResource(
                    com.sonozaki.resources.R.string.number_not_found
                )
            )
        }

    override suspend fun wipe() {
        // Target the app's user even if another user is currently in the foreground.
        val userId = profilesMapper.mapUserHandleToProfile(Process.myUserHandle()).id
        if (userManager.isSystemUser) {
            try {
                runCommand("am broadcast --user $userId -a android.intent.action.MASTER_CLEAR -n android/com.android.server.MasterClearReceiver")
            } catch (e: SuperUserException) {
                runCommand("recovery --wipe_data")
            }
        } else {
            runCommand("am broadcast --user $userId -a android.intent.action.MASTER_CLEAR -n android/com.android.server.MasterClearReceiver")
        }
    }

    override suspend fun getProfiles(): List<ProfileDomain> {
        val result = runCommand("pm list users")
        return result.output.drop(1).filter { it.isNotBlank() }.map { profilesMapper.mapRootOutputToProfile(it) }
    }

    override suspend fun runTrim() {
        runCommand("sm fstrim &")
    }

    override suspend fun removeNotification(packageName: String, id: Int) {
        runCommand("service call notification 2 s16 $packageName i32 $id")
    }

    companion object {
        const val ANDROID_VERSION_INCORRECT =
            "Wrong android version, SDK version %s or higher required"
        private const val PRIMARY_USER_LOGOUT = "You can't logout from primary user"
        private const val NUMBER_NOT_RECOGNISED = "Number not recognised"

        private const val DATA_NOT_FOUND = "Data not found"
    }
}
