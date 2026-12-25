package com.openstore.manager.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openstore.manager.core.theme.DeveloperTypography
import com.openstore.manager.core.theme.LocalSemanticColors
import com.openstore.manager.ui.components.ByteFormatters
import com.openstore.manager.ui.components.DevCard
import com.openstore.manager.ui.components.KeyValueRow
import com.openstore.manager.ui.components.SectionHeader
import com.openstore.manager.ui.components.ShizukuStatusBanner
import com.openstore.manager.ui.components.StatusPill
import com.openstore.manager.ui.components.TelemetryProgressBar
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenShizukuGuide: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val t = state.telemetry
    val semantic = LocalSemanticColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DASHBOARD",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${t.manufacturer} ${t.model}".trim().ifEmpty { "Device Telemetry" },
                        style = DeveloperTypography.monoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    viewModel.refreshShizuku()
                    viewModel.refreshNow()
                }) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh telemetry",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        item {
            ShizukuStatusBanner(
                status = state.shizukuStatus,
                onRequestPermission = viewModel::requestShizukuPermission,
                onRefresh = viewModel::refreshShizuku,
                onOpenShizukuGuide = onOpenShizukuGuide
            )
        }

        // RAM Telemetry Card
        item {
            val ramPct = (t.ramUsedFraction * 100f).roundToInt()
            val ramColor = when {
                ramPct >= 88 -> semantic.danger
                ramPct >= 75 -> MaterialTheme.colorScheme.primary
                else -> semantic.safe
            }
            DevCard {
                SectionHeader(
                    title = "Memory (RAM)",
                    trailing = {
                        StatusPill(
                            label = "$ramPct% USED",
                            containerColor = ramColor.copy(alpha = 0.16f),
                            contentColor = ramColor
                        )
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                TelemetryProgressBar(fraction = t.ramUsedFraction, accentColor = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricMini("USED", ByteFormatters.formatBytes(t.ramUsedBytes))
                    MetricMini("FREE", ByteFormatters.formatBytes(t.ramFreeBytes))
                    MetricMini("TOTAL", ByteFormatters.formatBytes(t.ramTotalBytes))
                }
            }
        }

        // Storage Telemetry Card
        item {
            val storagePct = (t.storageUsedFraction * 100f).roundToInt()
            DevCard {
                SectionHeader(
                    title = "Internal Storage",
                    trailing = {
                        StatusPill(
                            label = "$storagePct% USED",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                TelemetryProgressBar(fraction = t.storageUsedFraction, accentColor = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricMini("USED", ByteFormatters.formatBytes(t.storageUsedBytes))
                    MetricMini("FREE", ByteFormatters.formatBytes(t.storageFreeBytes))
                    MetricMini("TOTAL", ByteFormatters.formatBytes(t.storageTotalBytes))
                }
            }
        }

        // Battery Health Card
        item {
            val healthGood = t.batteryHealthLabel.equals("Good", ignoreCase = true)
            DevCard {
                SectionHeader(
                    title = "Battery Health",
                    trailing = {
                        StatusPill(
                            label = "${t.batteryLevelPercent}% · ${t.batteryChargingState.uppercase(Locale.US)}",
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                TelemetryProgressBar(
                    fraction = t.batteryLevelPercent / 100f,
                    accentColor = if (t.batteryLevelPercent <= 20) semantic.danger else semantic.safe
                )
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Health Status", t.batteryHealthLabel)
                KeyValueRow("Temperature", String.format(Locale.US, "%.1f °C", t.batteryTempCelsius))
                KeyValueRow("Voltage", "${t.batteryVoltageMv} mV")
                KeyValueRow(
                    "Cycle Count",
                    t.batteryCycleCount?.let { "$it cycles" } ?: "Not exposed by ROM/kernel"
                )
                if (!healthGood && t.batteryHealthLabel != "Unknown") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Battery health reports '${t.batteryHealthLabel}'. Check thermal or cell wear.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.danger
                    )
                }
            }
        }

        // Device Specs Card
        item {
            DevCard {
                SectionHeader(title = "Device Specifications")
                Spacer(modifier = Modifier.height(6.dp))
                KeyValueRow("Manufacturer", t.manufacturer.ifBlank { "—" })
                KeyValueRow("Model", t.model.ifBlank { "—" })
                KeyValueRow("SoC / CPU ABI", t.socOrAbi.ifBlank { "—" })
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                KeyValueRow("OS Version", "${t.androidVersion} (API ${t.apiLevel})")
                KeyValueRow("Security Patch", t.securityPatch.ifBlank { "—" })
                KeyValueRow("Kernel", t.kernelVersion.ifBlank { "—" })
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = DeveloperTypography.monoMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
