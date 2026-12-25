package com.openstore.manager.data.vpn

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LocalVpnState(
    val isRunning: Boolean = false,
    val upstreamDns: String = "94.140.14.14",
    val statusNote: String = "Stopped"
)

/**
 * Lightweight local DNS-routing VpnService stub for users who prefer local VPN-based adblocking
 * over Private DNS (AdGuard DoT). Establishes a minimal TUN interface pointing DNS to AdGuard IPv4.
 */
class LocalDnsVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.openstore.manager.vpn.START"
        const val ACTION_STOP = "com.openstore.manager.vpn.STOP"

        private val _state = MutableStateFlow(LocalVpnState())
        val state: StateFlow<LocalVpnState> = _state.asStateFlow()
    }

    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopTunnel()
            ACTION_START, null -> startTunnel()
        }
        return START_STICKY
    }

    private fun startTunnel() {
        if (vpnInterface != null) return
        runCatching {
            val builder = Builder()
                .setSession("OpenStore Local DNS Shield")
                .addAddress("10.88.0.2", 32)
                .addDnsServer("94.140.14.14")
                .addDnsServer("94.140.15.15")
                .addRoute("94.140.14.14", 32)
                .addRoute("94.140.15.15", 32)
            vpnInterface = builder.establish()
            if (vpnInterface != null) {
                _state.value = LocalVpnState(
                    isRunning = true,
                    upstreamDns = "94.140.14.14 (AdGuard DNS)",
                    statusNote = "Active · Local DNS Tunnel"
                )
            } else {
                _state.value = LocalVpnState(
                    isRunning = false,
                    statusNote = "VPN permission not granted"
                )
            }
        }.onFailure { err ->
            _state.value = LocalVpnState(
                isRunning = false,
                statusNote = "VPN error: ${err.message ?: "Unavailable"}"
            )
        }
    }

    private fun stopTunnel() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        _state.value = LocalVpnState(isRunning = false, statusNote = "Stopped")
        stopSelf()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }
}
