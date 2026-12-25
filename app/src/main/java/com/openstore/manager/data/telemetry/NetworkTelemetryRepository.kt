package com.openstore.manager.data.telemetry

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import com.openstore.manager.data.shizuku.ShizukuManager
import com.openstore.manager.domain.model.NetworkTelemetry
import com.openstore.manager.domain.model.PrivateDnsMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

class NetworkTelemetryRepository(
    private val context: Context,
    private val shizukuManager: ShizukuManager
) {
    private var lastRxBytes: Long = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    private var lastTxBytes: Long = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    private var lastSampleTimeMs: Long = System.currentTimeMillis()

    suspend fun sampleTelemetry(lastPingMs: Long? = null): NetworkTelemetry = withContext(Dispatchers.IO) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }

        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val connected = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

        val now = System.currentTimeMillis()
        val rxNow = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val txNow = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        val deltaSec = ((now - lastSampleTimeMs).coerceAtLeast(250L)) / 1000.0
        val rxSpeed = ((rxNow - lastRxBytes).coerceAtLeast(0L) / deltaSec).toLong()
        val txSpeed = ((txNow - lastTxBytes).coerceAtLeast(0L) / deltaSec).toLong()
        lastRxBytes = rxNow
        lastTxBytes = txNow
        lastSampleTimeMs = now

        val linkPrivateDns = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.privateDnsServerName
        } else {
            null
        }
        val shizukuDns = if (shizukuManager.status.value.isReady) {
            shizukuManager.getPrivateDnsSettings()
        } else {
            null
        }

        val mode = shizukuDns?.first ?: if (!linkPrivateDns.isNullOrBlank()) {
            PrivateDnsMode.HOSTNAME
        } else {
            PrivateDnsMode.OPPORTUNISTIC
        }
        val host = shizukuDns?.second ?: linkPrivateDns

        val dnsLabel = when (mode) {
            PrivateDnsMode.HOSTNAME -> host ?: "Private DNS"
            PrivateDnsMode.OFF -> {
                val servers = linkProps?.dnsServers?.take(2)?.mapNotNull { it.hostAddress }.orEmpty()
                if (servers.isNotEmpty()) "Off (${servers.joinToString(", ")})" else "Off (ISP DHCP)"
            }
            PrivateDnsMode.OPPORTUNISTIC -> {
                val servers = linkProps?.dnsServers?.take(2)?.mapNotNull { it.hostAddress }.orEmpty()
                if (servers.isNotEmpty()) "Auto (${servers.joinToString(", ")})" else "Automatic"
            }
        }

        NetworkTelemetry(
            transportType = transport,
            isConnected = connected,
            downloadBytesPerSec = rxSpeed,
            uploadBytesPerSec = txSpeed,
            activeDnsLabel = dnsLabel,
            activeDnsHostname = host,
            privateDnsMode = mode,
            lastPingMs = lastPingMs
        )
    }

    /**
     * Measures TCP connect round-trip latency to Cloudflare (1.1.1.1:443) or Quad9 (9.9.9.9:443).
     * Works reliably on non-rooted Android devices where raw ICMP sockets are restricted.
     */
    suspend fun runLatencyPing(host: String = "1.1.1.1", port: Int = 443, samples: Int = 3): Result<Long> =
        withContext(Dispatchers.IO) {
            val measurements = mutableListOf<Long>()
            repeat(samples) {
                val startNs = System.nanoTime()
                val ok = runCatching {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(host, port), 2_500)
                    }
                    true
                }.getOrDefault(false)
                if (ok) {
                    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                    measurements += elapsedMs.coerceAtLeast(1L)
                }
            }
            if (measurements.isEmpty()) {
                Result.failure(IllegalStateException("Ping to $host timed out or network is offline."))
            } else {
                Result.success(measurements.sorted()[measurements.size / 2])
            }
        }
}
