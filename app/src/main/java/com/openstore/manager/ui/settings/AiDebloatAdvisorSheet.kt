package com.openstore.manager.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.openstore.manager.core.theme.DeveloperTypography
import com.openstore.manager.core.theme.LocalSemanticColors
import com.openstore.manager.domain.model.DebloatRisk
import com.openstore.manager.domain.model.DebloatVerdict
import com.openstore.manager.ui.components.DevCard
import com.openstore.manager.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiDebloatAdvisorSheet(
    modelDisplayName: String,
    packageQuery: String,
    installedSystemPackages: List<String>,
    isAnalyzing: Boolean,
    verdict: DebloatVerdict?,
    error: String?,
    onQueryChange: (String) -> Unit,
    onAnalyze: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI SAFE-DEBLOAT ADVISOR",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "MODEL: $modelDisplayName · BOOTLOOP GUARD LOCKED",
                        style = DeveloperTypography.monoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Psychology,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedTextField(
                value = packageQuery,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("OEM / System Package Name") },
                placeholder = { Text("e.g. com.samsung.android.bixby.agent") },
                shape = RoundedCornerShape(10.dp)
            )

            Button(
                onClick = { onAnalyze(packageQuery) },
                enabled = !isAnalyzing && packageQuery.isNotBlank(),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analyzing Package Safety...")
                } else {
                    Text("Analyze Debloat Risk")
                }
            }

            if (!error.isNullOrBlank()) {
                DevCard(borderColor = semantic.danger) {
                    Text(
                        text = error,
                        style = DeveloperTypography.monoSmall,
                        color = semantic.danger
                    )
                }
            }

            if (verdict != null) {
                val (riskColor, riskBg) = when (verdict.risk) {
                    DebloatRisk.SAFE_TO_REPLACE, DebloatRisk.SAFE_TO_DISABLE ->
                        semantic.safe to semantic.safe.copy(alpha = 0.16f)
                    DebloatRisk.CAUTION ->
                        semantic.warning to semantic.warning.copy(alpha = 0.18f)
                    DebloatRisk.CRITICAL_BOOTLOOP_RISK ->
                        semantic.danger to semantic.danger.copy(alpha = 0.18f)
                }

                DevCard(borderColor = riskColor) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = verdict.packageName,
                            style = DeveloperTypography.monoMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            label = verdict.risk.label.uppercase(),
                            containerColor = riskBg,
                            contentColor = riskColor
                        )
                    }
                    if (verdict.lockedByGuard) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = semantic.danger,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "HARDCODED BOOTLOOP GUARD — CANNOT BE OVERRIDDEN",
                                style = DeveloperTypography.monoSmall,
                                color = semantic.danger
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = verdict.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Recommendation: ${verdict.recommendation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (verdict.dependencies.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Dependencies: ${verdict.dependencies.joinToString(", ")}",
                            style = DeveloperTypography.monoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (installedSystemPackages.isNotEmpty()) {
                Text(
                    text = "DETECTED SYSTEM PACKAGES (TAP TO ANALYZE)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(bottom = 24.dp)
                ) {
                    installedSystemPackages.take(18).forEach { pkg ->
                        SuggestionChip(
                            onClick = { onAnalyze(pkg) },
                            label = {
                                Text(
                                    text = pkg,
                                    style = DeveloperTypography.monoSmall
                                )
                            },
                            shape = RoundedCornerShape(6.dp)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
