package com.openstore.manager.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openstore.manager.core.theme.DeveloperTypography
import com.openstore.manager.core.theme.LocalSemanticColors
import com.openstore.manager.domain.model.GeminiModelOption
import com.openstore.manager.domain.model.ThemeMode
import com.openstore.manager.ui.components.DevCard
import com.openstore.manager.ui.components.SectionHeader
import com.openstore.manager.ui.components.ShizukuStatusBanner
import com.openstore.manager.ui.components.StatusPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenShizukuGuide: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences
    val semantic = LocalSemanticColors.current

    var showVtKey by remember { mutableStateOf(false) }
    var showGeminiKey by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "SETTINGS",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "KEYSTORE VAULT · AI SAFETY ADVISOR · SHIZUKU · BACKUPS",
                    style = DeveloperTypography.monoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // VirusTotal v3 API Key Card
        item {
            DevCard {
                SectionHeader(
                    title = "VirusTotal v3 Security Scanner",
                    subtitle = "Encrypted at rest with Android Keystore AES-256-GCM"
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.virusTotalKeyInput,
                    onValueChange = viewModel::updateVirusTotalKeyInput,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("VirusTotal v3 API Key") },
                    leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showVtKey = !showVtKey }) {
                            Icon(
                                imageVector = if (showVtKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    visualTransformation = if (showVtKey) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = viewModel::saveVirusTotalKey,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Key", color = MaterialTheme.colorScheme.onSurface)
                    }
                    Button(
                        onClick = viewModel::testVirusTotalKey,
                        enabled = !state.isTestingVtKey,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (state.isTestingVtKey) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Test Key")
                        }
                    }
                }
                if (!state.vtTestStatus.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.vtTestStatus!!,
                        style = DeveloperTypography.monoSmall,
                        color = if (state.vtTestIsError) semantic.danger else semantic.safe
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Scan APKs Before Install",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Check SHA-256 against VirusTotal v3 and block threats.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.autoScanVirusTotal,
                        onCheckedChange = viewModel::setAutoScanVirusTotal,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        // Gemini API Key & AI Safe-Debloat Advisor Card
        item {
            DevCard {
                SectionHeader(
                    title = "Gemini AI Safe-Debloat Advisor",
                    subtitle = "Interactions API v1 · Protected by hardcoded BootloopGuard"
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.geminiKeyInput,
                    onValueChange = viewModel::updateGeminiKeyInput,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Gemini API Key") },
                    leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                            Icon(
                                imageVector = if (showGeminiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle visibility"
                            )
                        }
                    },
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = viewModel::saveGeminiKey,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Key", color = MaterialTheme.colorScheme.onSurface)
                    }
                    Button(
                        onClick = viewModel::openAiAdvisor,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Advisor")
                    }
                }
                if (!state.geminiSavedNotice.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.geminiSavedNotice!!,
                        style = DeveloperTypography.monoSmall,
                        color = semantic.safe
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "MODEL SELECTOR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GeminiModelOption.entries.forEach { option ->
                        FilterChip(
                            selected = prefs.selectedGeminiModel == option,
                            onClick = { viewModel.selectGeminiModel(option) },
                            label = {
                                Text(
                                    text = "${option.displayName} (${option.badge})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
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

        // Shizuku Controls
        item {
            ShizukuStatusBanner(
                status = state.shizukuStatus,
                onRequestPermission = viewModel::requestShizukuPermission,
                onRefresh = viewModel::refreshShizuku,
                onOpenShizukuGuide = onOpenShizukuGuide
            )
        }

        // App Preferences (Theme + Safety Mode)
        item {
            DevCard {
                SectionHeader(title = "Appearance & Safety Preferences")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "THEME MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = prefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelLarge) },
                            shape = RoundedCornerShape(8.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Disable Instead of Uninstall (--user 0)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Recommended safety switch: uses pm disable-user instead of pm uninstall -k --user 0.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.disableInsteadOfUninstall,
                        onCheckedChange = viewModel::setDisableInsteadOfUninstall,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        // Restore Backup List
        item {
            DevCard {
                SectionHeader(
                    title = "Restore Backup List",
                    subtitle = "Previously replaced OEM packages for --user 0",
                    trailing = {
                        StatusPill(
                            label = "${prefs.replacedPackages.size} SAVED",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                )
                if (!state.restoreStatusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.restoreStatusMessage!!,
                        style = DeveloperTypography.monoSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (prefs.replacedPackages.isEmpty()) {
                    Text(
                        text = "No stock OEM packages have been disabled or removed yet. Any app replaced via OpenStore will appear here for one-tap restore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    prefs.replacedPackages.forEachIndexed { idx, record ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = record.stockPackageName,
                                    style = DeveloperTypography.monoMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Replaced by ${record.replacementAppName} · ${if (record.disabledOnly) "Disabled" else "Uninstalled (--user 0)"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.restoreBackupPackage(record) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Restore", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showAiAdvisorSheet) {
        AiDebloatAdvisorSheet(
            modelDisplayName = prefs.selectedGeminiModel.displayName,
            packageQuery = state.aiPackageQuery,
            installedSystemPackages = state.installedSystemPackages,
            isAnalyzing = state.isAnalyzingPackage,
            verdict = state.aiVerdict,
            error = state.aiError,
            onQueryChange = viewModel::updateAiPackageQuery,
            onAnalyze = viewModel::analyzePackage,
            onDismiss = viewModel::closeAiAdvisor
        )
    }
}
