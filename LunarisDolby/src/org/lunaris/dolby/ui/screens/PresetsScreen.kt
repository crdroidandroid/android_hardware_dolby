/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lunaris.dolby.R
import org.lunaris.dolby.domain.models.CustomDolbyPresetSummary
import org.lunaris.dolby.domain.models.CustomPresetUiState
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.ErrorState
import org.lunaris.dolby.ui.kit.GridWidth
import org.lunaris.dolby.ui.kit.LoadingState
import org.lunaris.dolby.ui.kit.LocalBottomSpace
import org.lunaris.dolby.ui.kit.MessageState
import org.lunaris.dolby.ui.kit.NameDialog
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.label
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.profileName
import org.lunaris.dolby.ui.kit.rememberProfiles
import org.lunaris.dolby.ui.viewmodel.CustomPresetViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PresetsScreen(viewModel: CustomPresetViewModel, onApplied: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var saving by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var applied by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { viewModel.loadPresets() }
    PageScaffold(
        maxWidth = GridWidth,
        title = stringResource(R.string.custom_presets_title),
        onBack = onBack,
        floatingActionButton = {
            AddButton(stringResource(R.string.custom_presets_save_current)) { saving = true }
        }
    ) { inner ->
        when (val current = state) {
            is CustomPresetUiState.Loading -> LoadingState(Modifier.padding(inner))
            is CustomPresetUiState.Error ->
                ErrorState(current.message, viewModel::loadPresets, Modifier.padding(inner))
            is CustomPresetUiState.Success -> if (current.presets.isEmpty()) {
                MessageState(
                    Icons.Rounded.Bookmarks,
                    stringResource(R.string.custom_presets_empty),
                    Modifier.padding(inner),
                    description = stringResource(R.string.custom_presets_desc)
                )
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Adaptive(300.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = pagePadding(inner, maxWidth = GridWidth, extraBottom = 80.dp),
                    verticalItemSpacing = 12.dp,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(current.presets, key = { it.name }) { preset ->
                        PresetCard(
                            preset = preset,
                            applied = applied == preset.name,
                            onApply = {
                                viewModel.applyPreset(preset.name) {
                                    applied = preset.name
                                    onApplied()
                                }
                            },
                            onDelete = { deleting = preset.name },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
    if (saving) {
        NameDialog(
            icon = Icons.Rounded.Save,
            title = stringResource(R.string.custom_presets_save_title),
            text = stringResource(R.string.custom_presets_save_desc),
            label = stringResource(R.string.dolby_geq_preset_name),
            confirmLabel = stringResource(R.string.save),
            onConfirm = viewModel::savePreset,
            onDismiss = { saving = false }
        )
    }
    deleting?.let { name ->
        ConfirmDialog(
            icon = Icons.Rounded.Delete,
            title = stringResource(R.string.custom_presets_delete_title),
            text = stringResource(R.string.custom_presets_delete_message, name),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = { viewModel.deletePreset(name) },
            onDismiss = { deleting = null },
            destructive = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PresetCard(
    preset: CustomDolbyPresetSummary,
    applied: Boolean,
    onApply: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = rememberProfiles().firstOrNull { it.id == preset.savedFromProfile }
    DolbyCard(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapedIcon(
                profile?.icon ?: Icons.Rounded.Bookmarks,
                shape = profile?.shape ?: MaterialShapes.Cookie9Sided,
                size = 52.dp
            )
            Column(Modifier.weight(1f)) {
                Text(preset.name, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    stringResource(
                        R.string.custom_presets_summary,
                        profileName(preset.savedFromProfile),
                        stringResource(R.string.eq_band_count, preset.bandMode.bandCount)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        ActionRow(
            stringResource(
                if (applied) R.string.custom_presets_applied else R.string.custom_presets_apply
            ),
            if (applied) Icons.Rounded.Check else Icons.Rounded.PlayArrow,
            onApply,
            onDelete
        )
    }
}

/** The main button of a page, placed above the gesture bar. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddButton(label: String, onClick: () -> Unit) {
    MediumExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(Icons.Rounded.Add, label, Modifier.size(28.dp)) },
        text = { Text(label) },
        modifier = Modifier.padding(bottom = LocalBottomSpace.current),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    )
}
