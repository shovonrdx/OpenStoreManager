package com.openstore.manager.ui.openstore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openstore.manager.core.theme.DeveloperTypography
import com.openstore.manager.core.theme.LocalSemanticColors
import com.openstore.manager.domain.model.FossCategory
import com.openstore.manager.ui.components.DevCard
import com.openstore.manager.ui.components.ShizukuStatusBanner
import com.openstore.manager.ui.components.StatusPill
import java.io.File

@Composable
fun OpenStoreScreen(
    viewModel: OpenStoreViewModel,
    onOpenShizukuGuide: () -> Unit,
    onManualInstallApk: (File) -> Unit,
    onRequestRoleManually: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current

    Column(modifier = Modifier.fillMaxSize()) {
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
                            text = "OPENSTORE",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "CURATED GITHUB RELEASES · OFFA/ANDROID-FOSS",
                            style = DeveloperTypography.monoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = viewModel::refreshVisibleReleases) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh GitHub releases",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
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

            if (!state.bannerMessage.isNullOrBlank()) {
                item {
                    DevCard(borderColor = MaterialTheme.colorScheme.primary) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.bannerMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = viewModel::clearBanner, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::updateSearchQuery,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search FOSS apps, repos, categories...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                )
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(FossCategory.entries) { category ->
                        val selected = state.selectedCategory == category && state.searchQuery.isBlank()
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectCategory(category) },
                            label = {
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.labelLarge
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

            items(state.apps, key = { it.entry.id }) { card ->
                FossAppCard(
                    card = card,
                    safeColor = semantic.safe,
                    onReplace = { viewModel.startReplacePipeline(card) },
                    onRestoreStock = { record -> viewModel.restoreStockPackage(record) }
                )
            }
        }
    }

    val activePipeline = state.activePipeline
    if (activePipeline != null) {
        val matchingCard = state.apps.firstOrNull { it.entry.id == activePipeline.app.id }
        ReplacePipelineSheet(
            state = activePipeline,
            onDismiss = viewModel::dismissPipeline,
            onManualInstallApk = onManualInstallApk,
            onRequestRoleManually = onRequestRoleManually,
            onOverrideVirusTotalWarning = {
                if (matchingCard != null) {
                    viewModel.startReplacePipeline(matchingCard, bypassVirusTotalWarning = true)
                }
            }
        )
    }
}

@Composable
private fun FossAppCard(
    card: OpenStoreAppCardState,
    safeColor: androidx.compose.ui.graphics.Color,
    onReplace: () -> Unit,
    onRestoreStock: (com.openstore.manager.domain.model.ReplacedPackageRecord) -> Unit
) {
    DevCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // High-contrast geometric monogram app icon
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = card.entry.iconGlyph,
                    style = DeveloperTypography.monoMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = card.entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(
                        label = card.entry.license,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "github.com/${card.entry.repoSlug}",
                    style = DeveloperTypography.monoSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                label = when {
                    card.releaseInfo != null -> card.releaseInfo.tagName
                    card.isLoadingRelease -> "SYNC..."
                    else -> "GITHUB"
                },
                containerColor = if (card.isFossInstalled) safeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (card.isFossInstalled) safeColor else MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = card.entry.shortDescription,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))
        val stockLine = when {
            card.detectedStockPackage != null -> "Detected OEM stock: ${card.detectedStockPackage}"
            card.replacedRecord != null -> "Stock replaced: ${card.replacedRecord.stockPackageName}"
            else -> "Stock target: ${card.entry.stockEquivalents.firstOrNull() ?: "None"} (not installed)"
        }
        Text(
            text = stockLine,
            style = DeveloperTypography.monoSmall,
            color = if (card.detectedStockPackage != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (!card.releaseError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = card.releaseError,
                style = DeveloperTypography.monoSmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onReplace,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = when {
                        card.detectedStockPackage != null -> "Replace"
                        card.isFossInstalled -> "Update FOSS"
                        else -> "Install FOSS"
                    }
                )
            }
            if (card.replacedRecord != null) {
                OutlinedButton(
                    onClick = { onRestoreStock(card.replacedRecord) },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restore", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
