package com.openstore.manager.ui.openstore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.openstore.manager.core.theme.DeveloperTypography
import com.openstore.manager.core.theme.LocalSemanticColors
import com.openstore.manager.domain.usecase.ReplacePipelineState
import com.openstore.manager.domain.usecase.StepStatus
import com.openstore.manager.ui.components.DevCard
import com.openstore.manager.ui.components.StatusPill
import com.openstore.manager.ui.components.TelemetryProgressBar
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplacePipelineSheet(
    state: ReplacePipelineState,
    onDismiss: () -> Unit,
    onManualInstallApk: (File) -> Unit,
    onRequestRoleManually: (String) -> Unit,
    onOverrideVirusTotalWarning: () -> Unit
) {
    val semantic = LocalSemanticColors.current

    ModalBottomSheet(
        onDismissRequest = { if (state.isFinished) onDismiss() },
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "REPLACE PIPELINE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = state.app.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                StatusPill(
                    label = when {
                        !state.isFinished -> "RUNNING"
                        state.isSuccess -> "COMPLETE"
                        state.blockedByVirusTotalThreat -> "VT BLOCKED"
                        else -> "HALTED"
                    },
                    containerColor = when {
                        !state.isFinished -> MaterialTheme.colorScheme.primary
                        state.isSuccess -> semantic.safe.copy(alpha = 0.16f)
                        else -> semantic.danger.copy(alpha = 0.16f)
                    },
                    contentColor = when {
                        !state.isFinished -> MaterialTheme.colorScheme.onPrimary
                        state.isSuccess -> semantic.safe
                        else -> semantic.danger
                    }
                )
            }

            if (state.downloadProgress in 0.01f..0.99f) {
                TelemetryProgressBar(fraction = state.downloadProgress)
            }

            if (!state.computedSha256.isNullOrBlank()) {
                DevCard {
                    Text(
                        text = "APK SHA-256",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.computedSha256,
                        style = DeveloperTypography.monoSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            state.steps.forEach { step ->
                DevCard(
                    borderColor = when (step.status) {
                        StepStatus.RUNNING -> MaterialTheme.colorScheme.primary
                        StepStatus.SUCCESS -> semantic.safe.copy(alpha = 0.5f)
                        StepStatus.FAILED -> semantic.danger
                        StepStatus.WARNING -> semantic.warning
                        else -> MaterialTheme.colorScheme.outline
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (step.status) {
                            StepStatus.RUNNING -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )

                            StepStatus.SUCCESS -> Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = semantic.safe,
                                modifier = Modifier.size(18.dp)
                            )

                            StepStatus.FAILED -> Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = semantic.danger,
                                modifier = Modifier.size(18.dp)
                            )

                            StepStatus.WARNING -> Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = semantic.warning,
                                modifier = Modifier.size(18.dp)
                            )

                            StepStatus.SKIPPED -> Icon(
                                imageVector = Icons.Outlined.RemoveCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )

                            StepStatus.PENDING -> Icon(
                                imageVector = Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "0${step.number} · ${step.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (step.detail.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = step.detail,
                                    style = DeveloperTypography.monoSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (state.finalMessage.isNotBlank()) {
                Text(
                    text = state.finalMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.isSuccess) semantic.safe else MaterialTheme.colorScheme.onSurface
                )
            }

            // Action fallbacks
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.blockedByVirusTotalThreat) {
                    OutlinedButton(
                        onClick = onOverrideVirusTotalWarning,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, semantic.danger),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Install Anyway (Risky)", color = semantic.danger)
                    }
                }
                if (state.requiresManualInstallFallback && state.downloadedApkFile != null) {
                    Button(
                        onClick = { onManualInstallApk(state.downloadedApkFile) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Install via System Prompt")
                    }
                }
                if (!state.roleToPromptManually.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onRequestRoleManually(state.roleToPromptManually) },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Set Default Role", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                if (state.isFinished) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}
