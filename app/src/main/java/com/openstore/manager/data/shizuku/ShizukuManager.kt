package com.openstore.manager.data.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.openstore.manager.BuildConfig
import com.openstore.manager.core.safety.BootloopGuard
import com.openstore.manager.core.safety.CommandSanitizer
import com.openstore.manager.domain.model.FossCategory
import com.openstore.manager.domain.model.PrivateDnsMode
import com.openstore.manager.shizuku.IShellUserService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.File

/**
 * Coordinates Shizuku binder lifecycle, permission requests, UserService binding,
 * and strictly parameterized ADB-level (UID 2000) operations.
 */
class ShizukuManager(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE_SHIZUKU = 4096
    }

    private val _status = MutableStateFlow<ShizukuStatus>(ShizukuStatus.NotRunning)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var shellService: IShellUserService? = null

    private var listenersRegistered = false

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                val service = IShellUserService.Stub.asInterface(binder)
                shellService = service
                val uid = runCatching { service.uid }.getOrElse { runCatching { Shizuku.getUid() }.getOrDefault(2000) }
                val version = runCatching { Shizuku.getVersion() }.getOrDefault(0)
                _status.value = ShizukuStatus.Connected(
                    uid = uid,
                    serverVersion = version,
                    userServiceBound = true
                )
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
            refreshStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        _status.value = ShizukuStatus.BinderDead
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE_SHIZUKU) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                refreshStatus()
            } else {
                _status.value = ShizukuStatus.PermissionRequired
            }
        }
    }

    fun initialize() {
        if (listenersRegistered) return
        listenersRegistered = true
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun release() {
        if (!listenersRegistered) return
        listenersRegistered = false
        runCatching { Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true) }
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        shellService = null
    }

    fun refreshStatus() {
        if (!isShizukuAppInstalled()) {
            shellService = null
            _status.value = ShizukuStatus.NotInstalled
            return
        }

        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            shellService = null
            _status.value = ShizukuStatus.NotRunning
            return
        }

        val granted = runCatching {
            !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!granted) {
            shellService = null
            _status.value = ShizukuStatus.PermissionRequired
            return
        }

        val uid = runCatching { Shizuku.getUid() }.getOrDefault(2000)
        val version = runCatching { Shizuku.getVersion() }.getOrDefault(0)
        val bound = shellService?.asBinder()?.pingBinder() == true
        _status.value = ShizukuStatus.Connected(
            uid = uid,
            serverVersion = version,
            userServiceBound = bound
        )

        if (!bound) {
            bindUserServiceSafe()
        }
    }

    fun requestPermission(): Boolean {
        return runCatching {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                    refreshStatus()
                    true
                } else {
                    Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
                    true
                }
            } else {
                refreshStatus()
                false
            }
        }.getOrDefault(false)
    }

    private fun bindUserServiceSafe() {
        runCatching {
            Shizuku.bindUserService(userServiceArgs, userServiceConnection)
        }
    }

    private fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    private suspend fun execute(argv: Array<String>, timeoutMs: Long = 30_000L): ShellResult =
        withContext(Dispatchers.IO) {
            val service = shellService
            if (service == null || !service.asBinder().pingBinder()) {
                refreshStatus()
                return@withContext ShellResult.failure(
                    "Shizuku service is not connected. Start Shizuku and authorize OpenStore Manager."
                )
            }
            try {
                val raw = service.exec(argv, timeoutMs)
                parseServiceOutput(raw)
            } catch (t: Throwable) {
                shellService = null
                _status.value = ShizukuStatus.BinderDead
                ShellResult.failure("Shizuku IPC error: ${t.message ?: t.javaClass.simpleName}")
            }
        }

    suspend fun installApk(apkFile: File): ShellResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return@withContext ShellResult.failure("APK file is missing or empty.")
        }
        val service = shellService
        if (service == null || !service.asBinder().pingBinder()) {
            refreshStatus()
            return@withContext ShellResult.failure("Shizuku service is not connected for silent install.")
        }
        try {
            val argv = CommandSanitizer.buildInstallFromStdinCommand(apkFile.length())
            ParcelFileDescriptor.open(apkFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                val raw = service.execWithInput(argv, pfd, 120_000L)
                parseServiceOutput(raw)
            }
        } catch (t: Throwable) {
            ShellResult.failure("Silent install IPC failed: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    suspend fun grantPermission(packageName: String, permission: String): ShellResult {
        val argv = runCatching {
            CommandSanitizer.buildGrantPermissionCommand(packageName, permission)
        }.getOrElse { return ShellResult.failure(it.message ?: "Invalid permission arguments") }
        return execute(argv)
    }

    suspend fun setAppOp(packageName: String, op: String, mode: String): ShellResult {
        val argv = runCatching {
            CommandSanitizer.buildAppOpCommand(packageName, op, mode)
        }.getOrElse { return ShellResult.failure(it.message ?: "Invalid appop arguments") }
        return execute(argv)
    }

    suspend fun addRoleHolder(role: String, packageName: String): ShellResult {
        val argv = runCatching {
            CommandSanitizer.buildAddRoleHolderCommand(role, packageName)
        }.getOrElse { return ShellResult.failure(it.message ?: "Invalid role arguments") }
        return execute(argv)
    }

    suspend fun removeOrDisableStockPackage(
        stockPackageName: String,
        disableOnly: Boolean,
        category: FossCategory?,
        replacementPackageName: String?,
        isReplacementVerifiedInstalled: Boolean
    ): ShellResult {
        val guard = BootloopGuard.checkRemovalSafety(
            stockPackageName = stockPackageName,
            category = category,
            replacementPackageName = replacementPackageName,
            isReplacementVerifiedInstalled = isReplacementVerifiedInstalled
        )
        if (guard is BootloopGuard.GuardDecision.Blocked) {
            return ShellResult.failure(guard.reason)
        }
        val argv = runCatching {
            if (disableOnly) {
                CommandSanitizer.buildDisableForUser0Command(stockPackageName)
            } else {
                CommandSanitizer.buildUninstallForUser0Command(stockPackageName)
            }
        }.getOrElse { return ShellResult.failure(it.message ?: "Invalid stock package name") }
        return execute(argv)
    }

    suspend fun restoreStockPackage(stockPackageName: String): ShellResult {
        val installArgv = runCatching {
            CommandSanitizer.buildInstallExistingForUser0Command(stockPackageName)
        }.getOrElse { return ShellResult.failure(it.message ?: "Invalid package name") }
        val enableArgv = CommandSanitizer.buildEnableForUser0Command(stockPackageName)

        val installRes = execute(installArgv)
        val enableRes = execute(enableArgv)
        return if (installRes.isSuccess || enableRes.isSuccess) {
            ShellResult(
                exitCode = 0,
                stdout = listOf(installRes.stdout.trim(), enableRes.stdout.trim())
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
                    .ifEmpty { "Restored $stockPackageName for user 0" },
                stderr = ""
            )
        } else {
            ShellResult.failure(
                listOf(installRes.summary, enableRes.summary).joinToString(" | ")
            )
        }
    }

    suspend fun setPrivateDns(mode: PrivateDnsMode, hostname: String?): ShellResult {
        if (mode == PrivateDnsMode.HOSTNAME) {
            if (hostname.isNullOrBlank() || !CommandSanitizer.isValidDnsHostname(hostname)) {
                return ShellResult.failure("Invalid Private DNS hostname: '$hostname'")
            }
            val hostRes = execute(CommandSanitizer.buildSetPrivateDnsSpecifierCommand(hostname))
            if (!hostRes.isSuccess) return hostRes
            return execute(CommandSanitizer.buildSetPrivateDnsModeCommand(PrivateDnsMode.HOSTNAME))
        } else {
            val modeRes = execute(CommandSanitizer.buildSetPrivateDnsModeCommand(mode))
            if (modeRes.isSuccess) {
                execute(CommandSanitizer.buildDeletePrivateDnsSpecifierCommand())
            }
            return modeRes
        }
    }

    suspend fun getPrivateDnsSettings(): Pair<PrivateDnsMode, String?>? {
        val modeRes = execute(CommandSanitizer.buildGetPrivateDnsModeCommand(), timeoutMs = 8_000L)
        if (!modeRes.isSuccess) return null
        val modeValue = modeRes.stdout.trim().lowercase()
        val mode = when (modeValue) {
            "off" -> PrivateDnsMode.OFF
            "hostname" -> PrivateDnsMode.HOSTNAME
            else -> PrivateDnsMode.OPPORTUNISTIC
        }
        val specRes = execute(CommandSanitizer.buildGetPrivateDnsSpecifierCommand(), timeoutMs = 8_000L)
        val spec = specRes.stdout.trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        return mode to spec
    }

    suspend fun getBatteryCycleCount(): Int? {
        val res = execute(CommandSanitizer.buildDumpsysBatteryCommand(), timeoutMs = 5_000L)
        if (!res.isSuccess) return null
        val match = Regex("cycle\\s*count\\s*:\\s*(\\d+)", RegexOption.IGNORE_CASE)
            .find(res.stdout)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun parseServiceOutput(raw: Array<String>?): ShellResult {
        if (raw == null || raw.size < 3) {
            return ShellResult.failure("Malformed response from Shizuku UserService")
        }
        val code = raw[0].toIntOrNull() ?: -1
        return ShellResult(exitCode = code, stdout = raw[1], stderr = raw[2])
    }
}
