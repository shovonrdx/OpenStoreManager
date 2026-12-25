package com.openstore.manager.data.shizuku

sealed class ShizukuStatus {
    data object NotInstalled : ShizukuStatus()
    data object NotRunning : ShizukuStatus()
    data object PermissionRequired : ShizukuStatus()
    data object BinderDead : ShizukuStatus()
    data class Connected(
        val uid: Int,
        val serverVersion: Int,
        val userServiceBound: Boolean
    ) : ShizukuStatus()

    val isReady: Boolean
        get() = this is Connected && userServiceBound

    val badgeLabel: String
        get() = when (this) {
            is Connected -> if (userServiceBound) "CONNECTED · UID $uid" else "BINDING · UID $uid"
            PermissionRequired -> "AUTH REQUIRED"
            NotRunning -> "DISCONNECTED"
            NotInstalled -> "NOT INSTALLED"
            BinderDead -> "BINDER LOST"
        }
}

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
) {
    val isSuccess: Boolean get() = exitCode == 0

    val summary: String
        get() = listOf(stdout.trim(), stderr.trim())
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .ifEmpty { "Exit code $exitCode" }

    companion object {
        fun failure(message: String, exitCode: Int = -1): ShellResult =
            ShellResult(exitCode = exitCode, stdout = "", stderr = message)
    }
}
