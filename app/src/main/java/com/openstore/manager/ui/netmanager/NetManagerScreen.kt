package com.openstore.manager.ui.netmanager

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openstore.manager.core.theme.DeveloperTypography
import com.openstore.manager.core.theme.LocalSemanticColors
import com.openstore.manager.domain.model.AdBlockMode
import com.openstore.manager.domain.model.DnsPresets
import com.openstore.manager.domain.model.PrivateDnsMode
import com.openstore.manager.ui.components.ByteFormatters
import com.openstore.manager.ui.components.DevCard
import com.openstore.manager.ui.components.KeyValueRow
import com.openstore.manager.ui.components.SectionHeader
import com.openstore.manager.ui.components.ShizukuStatusBanner
import com.openstore.manager.ui.components.StatusPill

@Composable
fun NetManagerScreen(
    viewModel: NetManagerViewModel,
    onOpenShizukuGuide: () -> Unit,
    onToggleLocalVpn: (Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val net = state.telemetry
    val semantic = LocalSemanticColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "NET MANAGER",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "LIVE TELEMETRY · PRIVATE DNS (DoT) · AD SHIELD",
                    style = DeveloperTypography.monoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!state.shizukuStatus.isReady) {
            item {
                ShizukuStatusBanner(
                    status = state.shizukuStatus,
                    onRequestPermission = viewModel::requestShizukuPermission,
                    onRefresh = viewModel::refreshShizuku,
                    onOpenShizukuGuide = onOpenShizukuGuide
                )
            }
        }

        if (!state.statusMessage.isNullOrBlank()) {
            item {
                DevCard(borderColor = if (state.isError) semantic.danger else semantic.safe) {
                    Text(
                        text = state.statusMessage!!,
                        style = DeveloperTypography.monoSmall,
                        color = if (state.isError) semantic.danger else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Live Network Telemetry Card
        item {
            DevCard {
                SectionHeader(
                    title = "Live Network Telemetry",
                    trailing = {
                        StatusPill(
                            label = net.transportType.uppercase(),
                            containerColor = if (net.isConnected) semantic.safe.copy(alpha = 0.16f) else semantic.danger.copy(alpha = 0.16f),
                            contentColor = if (net.isConnected) semantic.safe else semantic.danger
                        )
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "DOWNLOAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ByteFormatters.formatSpeed(net.downloadBytesPerSec),
                            style = DeveloperTypography.monoLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "UPLOAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ByteFormatters.formatSpeed(net.uploadBytesPerSec),
                            style = DeveloperTypography.monoLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Active DNS", net.activeDnsLabel)
                KeyValueRow(
                    "Latency (${net.pingTarget})",
                    net.lastPingMs?.let { "$it ms" } ?: "Tap Ping Test"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = viewModel::runPingTest,
                    enabled = !state.isPinging,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isPinging) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Measuring Latency...")
                    } else {
                        Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run Latency Ping Test")
                    }
                }
            }
        }

        // AdBlocker Shield Card
        item {
            val shieldActive = when (state.adBlockMode) {
                AdBlockMode.PRIVATE_DNS -> net.activeDnsHostname == DnsPresets.ADGUARD.hostname ||
                    net.activeDnsHostname == DnsPresets.CONTROL_D_ADS.hostname
                AdBlockMode.LOCAL_VPN -> state.localVpnState.isRunning
            }
            DevCard(borderColor = if (shieldActive) semantic.safe else MaterialTheme.colorScheme.outline) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = if (shieldActive) semantic.safe else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "System AdBlocker Shield",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (shieldActive) {
                                    when (state.adBlockMode) {
                                        AdBlockMode.PRIVATE_DNS -> "ACTIVE · DoT (${net.activeDnsHostname ?: "dns.adguard-dns.com"})"
                                        AdBlockMode.LOCAL_VPN -> state.localVpnState.statusNote
                                    }
                                } else {
                                    "INACTIVE · Select mode and toggle on"
                                },
                                style = DeveloperTypography.monoSmall,
                                color = if (shieldActive) semantic.safe else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = shieldActive,
                        onCheckedChange = { enable ->
                            when (state.adBlockMode) {
                                AdBlockMode.PRIVATE_DNS -> viewModel.togglePrivateDnsAdBlocker(enable)
                                AdBlockMode.LOCAL_VPN -> onToggleLocalVpn(enable)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdBlockMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.adBlockMode == mode,
                            onClick = { viewModel.selectAdBlockMode(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelLarge) },
                            shape = RoundedCornerShape(8.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        // One-Click Private DNS Switcher Header
        item {
            SectionHeader(
                title = "One-Click Private DNS Switcher",
                subtitle = "Writes settings global private_dns_mode/specifier via Shizuku"
            )
        }

        items(DnsPresets.ALL, key = { it.id }) { preset ->
            val isActive = when (preset.mode) {
                PrivateDnsMode.HOSTNAME -> net.privateDnsMode == PrivateDnsMode.HOSTNAME &&
                    net.activeDnsHostname.equals(preset.hostname, ignoreCase = true)
                PrivateDnsMode.OPPORTUNISTIC -> net.privateDnsMode == PrivateDnsMode.OPPORTUNISTIC
                PrivateDnsMode.OFF -> net.privateDnsMode == PrivateDnsMode.OFF
            }
            DevCard(
                borderColor = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (preset.blocksAds) {
                                Spacer(modifier = Modifier.width(6.dp))
                                StatusPill(
                                    label = "ADBLOCK",
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        if (preset.hostname != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = preset.hostname,
                                style = DeveloperTypography.monoSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    if (isActive) {
                        StatusPill(
                            label = "ACTIVE",
                            containerColor = semantic.safe.copy(alpha = 0.16f),
                            contentColor = semantic.safe
                        )
                    } else {
                        OutlinedButton(
                            onClick = { viewModel.applyDnsPreset(preset) },
                            enabled = !state.isApplyingDns,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text("Apply", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}
