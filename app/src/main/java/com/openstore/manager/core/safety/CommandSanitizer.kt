package com.openstore.manager.core.safety

import com.openstore.manager.domain.model.PrivateDnsMode

/**
 * Strict input validator and parameterized command builder.
 * Every Shizuku shell command is constructed as a typed Array<String>
 * passed directly to ProcessBuilder — zero raw shell string concatenation.
 */
object CommandSanitizer {

    private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    private val PERMISSION_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    private val APPOP_REGEX = Regex("^[A-Z][A-Z0-9_]{2,64}$")
    private val APPOP_MODES = setOf("allow", "deny", "ignore", "default", "foreground")
    private val ROLE_REGEX = Regex("^android\\.app\\.role\\.[A-Z0-9_]+$")
    private val DNS_HOSTNAME_REGEX = Regex(
        "^(?=.{1,253}$)(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\\.)+[a-zA-Z]{2,63}$"
    )

    fun isValidPackageName(value: String): Boolean {
        if (value.length > 255) return false
        return PACKAGE_NAME_REGEX.matches(value)
    }

    fun isValidPermission(value: String): Boolean {
        if (value.length > 255) return false
        return PERMISSION_REGEX.matches(value)
    }

    fun isValidAppOp(op: String, mode: String): Boolean {
        return APPOP_REGEX.matches(op) && mode in APPOP_MODES
    }

    fun isValidRole(role: String): Boolean {
        return ROLE_REGEX.matches(role)
    }

    fun isValidDnsHostname(hostname: String): Boolean {
        return DNS_HOSTNAME_REGEX.matches(hostname)
    }

    fun requirePackageName(packageName: String): String {
        require(isValidPackageName(packageName)) {
            "Rejected unsafe package name: '$packageName'"
        }
        return packageName
    }

    fun buildInstallFromStdinCommand(apkSizeBytes: Long): Array<String> {
        require(apkSizeBytes > 0L) { "APK size must be positive" }
        return arrayOf("pm", "install", "-r", "-S", apkSizeBytes.toString())
    }

    fun buildGrantPermissionCommand(packageName: String, permission: String): Array<String> {
        val pkg = requirePackageName(packageName)
        require(isValidPermission(permission)) { "Rejected unsafe permission: '$permission'" }
        return arrayOf("pm", "grant", pkg, permission)
    }

    fun buildAppOpCommand(packageName: String, op: String, mode: String): Array<String> {
        val pkg = requirePackageName(packageName)
        require(isValidAppOp(op, mode)) { "Rejected unsafe appop: op='$op', mode='$mode'" }
        return arrayOf("appops", "set", pkg, op, mode)
    }

    fun buildAddRoleHolderCommand(role: String, packageName: String): Array<String> {
        require(isValidRole(role)) { "Rejected unsafe role: '$role'" }
        val pkg = requirePackageName(packageName)
        return arrayOf("cmd", "role", "add-role-holder", "--user", "0", role, pkg)
    }

    fun buildDisableForUser0Command(packageName: String): Array<String> {
        val pkg = requirePackageName(packageName)
        return arrayOf("pm", "disable-user", "--user", "0", pkg)
    }

    fun buildUninstallForUser0Command(packageName: String): Array<String> {
        val pkg = requirePackageName(packageName)
        return arrayOf("pm", "uninstall", "-k", "--user", "0", pkg)
    }

    fun buildInstallExistingForUser0Command(packageName: String): Array<String> {
        val pkg = requirePackageName(packageName)
        return arrayOf("cmd", "package", "install-existing", "--user", "0", pkg)
    }

    fun buildEnableForUser0Command(packageName: String): Array<String> {
        val pkg = requirePackageName(packageName)
        return arrayOf("pm", "enable", "--user", "0", pkg)
    }

    fun buildSetPrivateDnsModeCommand(mode: PrivateDnsMode): Array<String> {
        return arrayOf("settings", "put", "global", "private_dns_mode", mode.settingValue)
    }

    fun buildSetPrivateDnsSpecifierCommand(hostname: String): Array<String> {
        require(isValidDnsHostname(hostname)) { "Rejected unsafe DNS hostname: '$hostname'" }
        return arrayOf("settings", "put", "global", "private_dns_specifier", hostname)
    }

    fun buildDeletePrivateDnsSpecifierCommand(): Array<String> {
        return arrayOf("settings", "delete", "global", "private_dns_specifier")
    }

    fun buildGetPrivateDnsModeCommand(): Array<String> {
        return arrayOf("settings", "get", "global", "private_dns_mode")
    }

    fun buildGetPrivateDnsSpecifierCommand(): Array<String> {
        return arrayOf("settings", "get", "global", "private_dns_specifier")
    }

    fun buildDumpsysBatteryCommand(): Array<String> {
        return arrayOf("dumpsys", "battery")
    }

    fun buildListPackagesCommand(): Array<String> {
        return arrayOf("pm", "list", "packages", "--user", "0")
    }
}
