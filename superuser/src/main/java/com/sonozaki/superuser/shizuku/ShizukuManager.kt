package com.sonozaki.superuser.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.UserManager
import com.anggrayudi.storage.extension.toInt
import com.sonozaki.entities.ShizukuState
import com.sonozaki.resources.IO_DISPATCHER
import com.sonozaki.superuser.IRemoteShell
import com.sonozaki.superuser.R
import com.sonozaki.superuser.ShellResult
import com.sonozaki.superuser.commandsRunner.CommandResult
import com.sonozaki.superuser.commandsRunner.CommandsRunner
import com.sonozaki.superuser.domain.usecases.GetPermissionsFlowUseCase
import com.sonozaki.superuser.domain.usecases.SetShizukuPermissionUseCase
import com.sonozaki.superuser.mapper.CommandResultMapper
import com.sonozaki.superuser.mapper.ProfilesMapper
import com.sonozaki.superuser.superuser.SuperUserException
import com.sonozaki.utils.UIText
import com.topjohnwu.superuser.Shell
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.BufferedSource
import rikka.shizuku.Shizuku
import rikka.shizuku.shared.BuildConfig
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class ShizukuManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @Named(IO_DISPATCHER) private val coroutineDispatcher: CoroutineDispatcher,
    private val coroutineScope: CoroutineScope,
    private val _shizukuStateFlow: MutableStateFlow<ShizukuState>,
    private val getPermissionsFlowUseCase: GetPermissionsFlowUseCase,
    private val setShizukuPermissionUseCase: SetShizukuPermissionUseCase,
    private val deviceAdmin: ComponentName,
    private val userManager: UserManager,
    private val profilesMapper: ProfilesMapper,
    private val commandResultMapper: CommandResultMapper
): CommandsRunner(context, coroutineDispatcher, profilesMapper, userManager, deviceAdmin) {

    val shizukuStateFlow = _shizukuStateFlow.asStateFlow()
    var reload: Boolean = true

    init {
        //listen for shizuku permission infinitely
        coroutineScope.launch(coroutineDispatcher) {
            getPermissionsFlowUseCase().collect {
                if (it.isShizuku) {
                    start()
                } else {
                    stop()
                }
            }
        }
    }

    private var userService: IRemoteShell? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context, ShizukuShell::class.java))
            .daemon(false)
            .processNameSuffix("my_service")
            .debuggable(BuildConfig.DEBUG)
            .version(
                context.run {
                    packageManager.getPackageInfo(packageName, 0).versionCode
                }
            )
            .tag(context.packageName)
    }


    override suspend fun runCommand(command: String): CommandResult {
        return commandResultMapper.mapShizukuResultToCommandResult(runAdbCommand(command))
    }

    /**
     * Wait until shizuku service stops loading, run command if possible
     */
    private suspend fun runAdbCommand(command: String) = withContext(coroutineDispatcher) {
        val nextState = shizukuStateFlow.first {
            it != ShizukuState.LOADING
        }
        if (nextState == ShizukuState.INITIALIZED) {
            val result = userService?.executeNow(command)
            result ?: ShellResult(3)
        } else { //if service is dead return error
            ShellResult(3)
        }
    }

    /**
     * Run adb command if possible without waiting
     */
    private suspend fun runAdbCommandImmediately(command: String): ShellResult = withContext(coroutineDispatcher) {
        if (shizukuStateFlow.value == ShizukuState.INITIALIZED) {
            val result = userService?.executeNow(command)
            if (result == null) {
                throw SuperUserException(SHIZUKU_NOT_INITIALIZED, UIText.StringResource(R.string.shizuku_not_initialized))
            } else if (!result.isSuccessful) {
                throw SuperUserException(SHIZUKU_COMMAND_FAILED, UIText.StringResource(R.string.shizuku_failure, result.errorOutput))
            } else {
                result
            }
        } else { //if service is dead or shizuku inactive return error
            throw SuperUserException(SHIZUKU_NOT_INITIALIZED, UIText.StringResource(R.string.shizuku_not_initialized))
        }
    }

    /**
     * Runs a shell command and streams [data] to its standard input. This is required for commands
     * that cannot read files from the app's private data directory when the user service runs as
     * the Android shell user.
     */
    private suspend fun runAdbCommandWithInput(
        command: String,
        data: BufferedSource
    ): ShellResult = data.use { source ->
        withContext(coroutineDispatcher) {
            if (shizukuStateFlow.value != ShizukuState.INITIALIZED) {
                throw SuperUserException(
                    SHIZUKU_NOT_INITIALIZED,
                    UIText.StringResource(R.string.shizuku_not_initialized)
                )
            }

            val service = userService
                ?: throw SuperUserException(
                    SHIZUKU_NOT_INITIALIZED,
                    UIText.StringResource(R.string.shizuku_not_initialized)
                )

            val processId = service.execute(command)
            try {
                val input = service.processInput(processId)
                    ?: throw SuperUserException(
                        SHIZUKU_COMMAND_FAILED,
                        UIText.StringResource(R.string.shizuku_failure, "Unable to open process input")
                    )
                val result = async { service.waitForProcess(processId) }
                var transferFailure: Exception? = null

                try {
                    ParcelFileDescriptor.AutoCloseOutputStream(input).use { output ->
                        source.inputStream().copyTo(output)
                    }
                } catch (e: Exception) {
                    transferFailure = e
                }

                result.await().also {
                    if (!it.isSuccessful) {
                        throw SuperUserException(
                            SHIZUKU_COMMAND_FAILED,
                            UIText.StringResource(R.string.shizuku_failure, it.errorOutput)
                        )
                    }
                    transferFailure?.let { throw it }
                }
            } catch (e: Exception) {
                runCatching { service.destroyProcess(processId) }
                throw e
            }
        }
    }

    fun checkShizukuInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", PackageManager.GET_ACTIVITIES)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun requestShizukuPermission() {
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != SHIZUKU_PERMISSION_REQUEST_ID) {
                    coroutineScope.launch {
                        setShizukuPermissionUseCase(false)
                    }
                }
                when (grantResult == PackageManager.PERMISSION_GRANTED) {
                    true -> {
                        coroutineScope.launch {
                            setShizukuPermissionUseCase(true)
                        }
                    }
                    else -> {
                        coroutineScope.launch {
                            setShizukuPermissionUseCase(false)
                        }
                    }
                }
                Shizuku.removeRequestPermissionResultListener(this)
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        try {
            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_ID)
        } catch (e: IllegalStateException) {
            _shizukuStateFlow.value = ShizukuState.DEAD
        }
    }

    /**
     * Bind shizuku user service, listen for shizuku connection state and change shizuku state accordingly
     */
    private suspend fun start() {
        reload = true
        object : ServiceConnection {
            override fun onServiceConnected(componentName: ComponentName?, binder: IBinder?) {
                if (binder == null || !binder.pingBinder()) {
                    _shizukuStateFlow.value = ShizukuState.DEAD
                    return
                }
                userService = IRemoteShell.Stub.asInterface(binder)
                _shizukuStateFlow.value = ShizukuState.INITIALIZED
            }

            override fun onServiceDisconnected(componentName: ComponentName?) {
                userService = null
                _shizukuStateFlow.value = ShizukuState.DEAD
            }
        }.also {
            _shizukuStateFlow.value = ShizukuState.LOADING
            while(reload) {
                try {
                    Shizuku.bindUserService(userServiceArgs, it)
                    reload = false
                } catch (e: IllegalStateException) {
                    _shizukuStateFlow.value = ShizukuState.DEAD
                } catch (e: SecurityException) {
                    _shizukuStateFlow.value = ShizukuState.DEAD
                    coroutineScope.launch {
                        setShizukuPermissionUseCase(false)
                    }
                }
                delay(2000)
            }
        }
    }

    /**
     * Unbind shizuku user service
     */
    fun stop() {
        runCatching {
            reload = false
            // With true flag it does not remove connection from cache
            Shizuku.unbindUserService(userServiceArgs, null, false)
            Shizuku.unbindUserService(userServiceArgs, null, true)
            userService = null
            _shizukuStateFlow.value = ShizukuState.DEAD
        }
    }

    override suspend fun executeRootCommand(command: String): Shell.Result {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override fun getPowerButtonClicks(callback: (Boolean) -> Unit): () -> Unit {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun installTestOnlyApp(
        length: Long,
        data: BufferedSource
    ): Boolean {
        if (length <= 0) {
            data.close()
            throw IllegalArgumentException("APK length must be positive")
        }
        return runAdbCommandWithInput("pm install -t -r -S $length", data).isSuccessful
    }

    override suspend fun stopLogd() {
        throw SuperUserException(NO_ROOT_RIGHTS, UIText.StringResource(com.sonozaki.resources.R.string.no_root_rights))
    }

    override suspend fun setMultiuserUI(status: Boolean) {
        throw SuperUserException(NO_ROOT_RIGHTS, UIText.StringResource(com.sonozaki.resources.R.string.no_root_rights))
    }

    override suspend fun getMultiuserUIStatus(): Boolean {
        throw SuperUserException(NO_ROOT_RIGHTS, UIText.StringResource(com.sonozaki.resources.R.string.no_root_rights))
    }

    override suspend fun setUsersLimit(limit: Int) {
        throw SuperUserException(NO_ROOT_RIGHTS, UIText.StringResource(com.sonozaki.resources.R.string.no_root_rights))
    }

    override suspend fun hideApp(packageName: String) {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun clearAppData(packageName: String) {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun runTrim() {
        runAdbCommandImmediately("sm fstrim &")
    }

    override suspend fun wipe() {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun removeProfile(id: Int) {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun getSwitchUserRestriction(): Boolean {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun setSwitchUserRestriction(status: Boolean) {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun removeNotification(packageName: String, id: Int) {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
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
        runAdbCommandImmediately("settings put global user_switcher_enabled ${status.toInt()}")
    }

    override suspend fun uninstallApp(packageName: String) {
        checkAdminApp(packageName)
        runAdbCommandImmediately("pm uninstall $packageName")
    }

    override suspend fun changeMagiskLogsStatus(value: Boolean) {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun changeMagiskNotificationsStatus(value: Boolean) {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun deleteMagiskLogs() {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun getMagiskLogsStatus(): Boolean {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun getMagiskNotificationsStatus(): Boolean {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    override suspend fun checkMagickLogsExistence(): Boolean {
        throw SuperUserException(NOT_ENOUGH_RIGHTS, UIText.StringResource(R.string.not_enough_rights))
    }

    companion object {
        private const val SHIZUKU_PERMISSION_REQUEST_ID = 18
        private const val NOT_ENOUGH_RIGHTS = "App doesn't have necessary rights"
        private const val NO_ROOT_RIGHTS = "App doesn't have root rights"
        private const val SHIZUKU_NOT_INITIALIZED = "Shizuku is not initialized"
        private const val SHIZUKU_COMMAND_FAILED = "Shizuku command failure"

    }
}
