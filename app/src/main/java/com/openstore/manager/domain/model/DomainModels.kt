package com.openstore.manager.domain.model

import kotlinx.serialization.Serializable

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("AMOLED Dark")
}

enum class FossCategory(
    val displayName: String,
    val requiresReplacementBeforeRemoval: Boolean,
    val androidRole: String? = null
) {
    DIALER("Dialer / Phone", true, "android.app.role.DIALER"),
    SMS("SMS / Messaging", true, "android.app.role.SMS"),
    CONTACTS("Contacts", true, null),
    KEYBOARDS("Keyboards", true, null),
    FILE_MANAGER("File Manager", false, null),
    MUSIC_PLAYER("Music Player", false, null),
    YOUTUBE_MEDIA("YouTube / Media", false, null),
    BROWSER("Browser", false, "android.app.role.BROWSER"),
    GALLERY("Gallery", false, null),
    NOTES("Notes", false, null)
}

data class FossAppEntry(
    val id: String,
    val name: String,
    val category: FossCategory,
    val packageName: String,
    val githubOwner: String,
    val githubRepo: String,
    val shortDescription: String,
    val license: String,
    val iconGlyph: String,
    val stockEquivalents: List<String>,
    val requiredPermissions: List<String> = emptyList(),
    val specialAppOps: Map<String, String> = emptyMap(),
    val preferredAssetRegex: String = ".*\\.apk$"
) {
    val repoSlug: String get() = "$githubOwner/$githubRepo"
    val githubUrl: String get() = "https://github.com/$githubOwner/$githubRepo"
}

data class ReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val publishedAt: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String? = null,
    val htmlUrl: String = ""
)

@Serializable
data class ReplacedPackageRecord(
    val stockPackageName: String,
    val replacementPackageName: String,
    val replacementAppName: String,
    val categoryName: String,
    val disabledOnly: Boolean,
    val timestampEpochMs: Long
)

enum class PrivateDnsMode(val settingValue: String, val label: String) {
    OFF("off", "Off"),
    OPPORTUNISTIC("opportunistic", "Automatic"),
    HOSTNAME("hostname", "Private DNS")
}

data class DnsPreset(
    val id: String,
    val name: String,
    val hostname: String?,
    val mode: PrivateDnsMode,
    val blocksAds: Boolean,
    val blocksMalware: Boolean,
    val description: String
)

object DnsPresets {
    val CLOUDFLARE = DnsPreset(
        id = "cloudflare",
        name = "Cloudflare DNS",
        hostname = "one.one.one.one",
        mode = PrivateDnsMode.HOSTNAME,
        blocksAds = false,
        blocksMalware = false,
        description = "Low-latency privacy-first DNS over TLS (1.1.1.1)."
    )
    val OPENDNS = DnsPreset(
        id = "opendns",
        name = "OpenDNS",
        hostname = "dns.opendns.com",
        mode = PrivateDnsMode.HOSTNAME,
        blocksAds = false,
        blocksMalware = true,
        description = "Cisco OpenDNS with phishing and malware domain filtering."
    )
    val ADGUARD = DnsPreset(
        id = "adguard",
        name = "AdGuard DNS",
        hostname = "dns.adguard-dns.com",
        mode = PrivateDnsMode.HOSTNAME,
        blocksAds = true,
        blocksMalware = true,
        description = "System-wide DNS ad, tracker, and telemetry blocking."
    )
    val QUAD9 = DnsPreset(
        id = "quad9",
        name = "Quad9",
        hostname = "dns.quad9.net",
        mode = PrivateDnsMode.HOSTNAME,
        blocksAds = false,
        blocksMalware = true,
        description = "Swiss non-profit security DNS with threat intelligence blocking."
    )
    val CONTROL_D_ADS = DnsPreset(
        id = "controld_ads",
        name = "Control D (Ads)",
        hostname = "p2.freedns.controld.com",
        mode = PrivateDnsMode.HOSTNAME,
        blocksAds = true,
        blocksMalware = true,
        description = "Free DNS-over-TLS ad & tracker filter by Control D."
    )
    val AUTOMATIC = DnsPreset(
        id = "auto",
        name = "Automatic (Opportunistic)",
        hostname = null,
        mode = PrivateDnsMode.OPPORTUNISTIC,
        blocksAds = false,
        blocksMalware = false,
        description = "Android default automatic Private DNS discovery."
    )
    val OFF = DnsPreset(
        id = "off",
        name = "Off (ISP / DHCP)",
        hostname = null,
        mode = PrivateDnsMode.OFF,
        blocksAds = false,
        blocksMalware = false,
        description = "Disable Private DNS and use network default resolvers."
    )

    val ALL: List<DnsPreset> = listOf(
        CLOUDFLARE,
        OPENDNS,
        ADGUARD,
        QUAD9,
        AUTOMATIC,
        OFF
    )
}

enum class AdBlockMode(val label: String) {
    PRIVATE_DNS("Private DNS (AdGuard)"),
    LOCAL_VPN("Local DNS VPN")
}

enum class GeminiModelOption(
    val modelId: String,
    val displayName: String,
    val badge: String
) {
    GEMINI_HELIUM("gemini-helium", "Gemini Helium", "DEFAULT / FAST"),
    GEMINI_4_NEON("gemini-4-neon", "Gemini 4 Neon", "FRONTIER"),
    GEMINI_4_CARBON("gemini-4-carbon", "Gemini 4 Carbon", "DEEP AUDIT"),
    GEMINI_3_5_FLASH_LITE("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "ULTRA-LIGHT")
}

enum class DebloatRisk(val label: String) {
    SAFE_TO_REPLACE("Safe to Replace"),
    SAFE_TO_DISABLE("Safe to Disable"),
    CAUTION("Caution"),
    CRITICAL_BOOTLOOP_RISK("Critical (Bootloop Risk)")
}

data class DebloatVerdict(
    val packageName: String,
    val risk: DebloatRisk,
    val summary: String,
    val recommendation: String,
    val dependencies: List<String> = emptyList(),
    val lockedByGuard: Boolean = false
)

data class VirusTotalReport(
    val sha256: String,
    val malicious: Int,
    val suspicious: Int,
    val harmless: Int,
    val undetected: Int,
    val foundInDatabase: Boolean,
    val permalink: String = "https://www.virustotal.com/gui/file/$sha256"
) {
    val totalEngines: Int get() = malicious + suspicious + harmless + undetected
    val hasThreat: Boolean get() = malicious > 0 || suspicious > 0
}

data class DeviceTelemetry(
    val ramUsedBytes: Long = 0L,
    val ramTotalBytes: Long = 1L,
    val storageUsedBytes: Long = 0L,
    val storageTotalBytes: Long = 1L,
    val batteryLevelPercent: Int = 0,
    val batteryTempCelsius: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val batteryChargingState: String = "Unknown",
    val batteryHealthLabel: String = "Unknown",
    val batteryCycleCount: Int? = null,
    val manufacturer: String = "",
    val model: String = "",
    val socOrAbi: String = "",
    val androidVersion: String = "",
    val apiLevel: Int = 0,
    val securityPatch: String = "",
    val kernelVersion: String = ""
) {
    val ramFreeBytes: Long get() = (ramTotalBytes - ramUsedBytes).coerceAtLeast(0L)
    val ramUsedFraction: Float get() = if (ramTotalBytes > 0) (ramUsedBytes.toFloat() / ramTotalBytes).coerceIn(0f, 1f) else 0f
    val storageFreeBytes: Long get() = (storageTotalBytes - storageUsedBytes).coerceAtLeast(0L)
    val storageUsedFraction: Float get() = if (storageTotalBytes > 0) (storageUsedBytes.toFloat() / storageTotalBytes).coerceIn(0f, 1f) else 0f
}

data class NetworkTelemetry(
    val transportType: String = "Offline",
    val isConnected: Boolean = false,
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val activeDnsLabel: String = "System Default",
    val activeDnsHostname: String? = null,
    val privateDnsMode: PrivateDnsMode = PrivateDnsMode.OPPORTUNISTIC,
    val lastPingMs: Long? = null,
    val pingTarget: String = "1.1.1.1"
)
