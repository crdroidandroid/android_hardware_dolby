/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.domain.models.DeviceMemoryUiState
import org.lunaris.dolby.domain.models.DeviceSnapshotSummary
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.EffectCard
import org.lunaris.dolby.ui.kit.ErrorState
import org.lunaris.dolby.ui.kit.LoadingState
import org.lunaris.dolby.ui.kit.MessageState
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.Pill
import org.lunaris.dolby.ui.kit.SectionTitle
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.label
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.profileName
import org.lunaris.dolby.ui.viewmodel.DeviceMemoryViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DeviceMemoryScreen(viewModel: DeviceMemoryViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dolby_prefs", Context.MODE_PRIVATE) }
    val state by viewModel.uiState.collectAsState()
    var enabled by remember {
        mutableStateOf(prefs.getBoolean(DolbyConstants.PREF_DEVICE_STATE_MEMORY, false))
    }
    var clearAll by rememberSaveable { mutableStateOf(false) }
    var restoring by remember { mutableStateOf<DeviceSnapshotSummary?>(null) }
    var deleting by remember { mutableStateOf<DeviceSnapshotSummary?>(null) }
    LaunchedEffect(Unit) { viewModel.loadSnapshots() }
    PageScaffold(
        title = stringResource(R.string.device_memory_manage_title),
        onBack = onBack,
        actions = {
            if ((state as? DeviceMemoryUiState.Success)?.snapshots?.isNotEmpty() == true) {
                ActionIcon(
                    Icons.Rounded.DeleteSweep,
                    stringResource(R.string.device_memory_clear_all),
                    { clearAll = true },
                    Modifier.padding(end = 8.dp)
                )
            }
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(inner),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "switch") {
                EffectCard(
                    icon = Icons.Rounded.Headphones,
                    shape = MaterialShapes.Cookie6Sided,
                    accent = Accent.Secondary,
                    title = stringResource(R.string.device_state_memory_title),
                    summary = stringResource(R.string.device_state_memory_summary),
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        prefs.edit { putBoolean(DolbyConstants.PREF_DEVICE_STATE_MEMORY, it) }
                        viewModel.loadSnapshots()
                    }
                )
            }
            if (enabled) item(key = "priority") { PriorityCard() }
            when (val current = state) {
                is DeviceMemoryUiState.Loading -> item(key = "loading") {
                    LoadingState(Modifier.fillMaxWidth().height(240.dp))
                }
                is DeviceMemoryUiState.Error -> item(key = "error") {
                    ErrorState(
                        current.message, viewModel::loadSnapshots,
                        Modifier.fillMaxWidth().height(320.dp)
                    )
                }
                is DeviceMemoryUiState.Success -> if (current.snapshots.isEmpty()) {
                    item(key = "empty") {
                        MessageState(
                            Icons.Rounded.DevicesOther,
                            stringResource(R.string.device_memory_empty),
                            Modifier.fillMaxWidth().height(320.dp),
                            description = stringResource(
                                if (enabled) {
                                    R.string.device_memory_empty_desc
                                } else {
                                    R.string.device_memory_disabled_hint
                                }
                            )
                        )
                    }
                } else {
                    item(key = "title") {
                        SectionTitle(
                            stringResource(R.string.device_memory_manage_title),
                            description = stringResource(R.string.device_memory_manage_desc)
                        )
                    }
                    items(current.snapshots, key = { it.deviceKey }) { device ->
                        DeviceCard(
                            device, { restoring = device }, { deleting = device },
                            Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
    restoring?.let { device ->
        ConfirmDialog(
            icon = Icons.Rounded.SettingsBackupRestore,
            title = stringResource(R.string.device_memory_restore_title),
            text = stringResource(R.string.device_memory_restore_message, device.displayName),
            confirmLabel = stringResource(R.string.device_memory_restore_now),
            onConfirm = { viewModel.restoreSnapshot(device.deviceKey) },
            onDismiss = { restoring = null }
        )
    }
    deleting?.let { device ->
        ConfirmDialog(
            icon = Icons.Rounded.Delete,
            title = stringResource(R.string.device_memory_delete_title),
            text = stringResource(R.string.device_memory_delete_message, device.displayName),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = { viewModel.deleteSnapshot(device.deviceKey) },
            onDismiss = { deleting = null },
            destructive = true
        )
    }
    if (clearAll) {
        ConfirmDialog(
            icon = Icons.Rounded.DeleteSweep,
            title = stringResource(R.string.device_memory_clear_all),
            text = stringResource(R.string.device_memory_clear_all_message),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = viewModel::clearAllSnapshots,
            onDismiss = { clearAll = false },
            destructive = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeviceCard(
    device: DeviceSnapshotSummary,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = when {
        device.deviceKey == "builtin_speaker" -> Icons.Rounded.Speaker
        device.deviceKey.startsWith("bt_") -> Icons.Rounded.Bluetooth
        else -> Icons.Rounded.Headphones
    }
    DolbyCard(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapedIcon(
                icon,
                shape = MaterialShapes.Cookie7Sided,
                active = device.isCurrentDevice,
                size = 52.dp
            )
            Column(Modifier.weight(1f)) {
                Text(device.displayName, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    stringResource(
                        R.string.device_memory_snapshot_summary,
                        profileName(device.profile),
                        stringResource(
                            if (device.dolbyEnabled) R.string.a11y_switch_on
                            else R.string.a11y_switch_off
                        )
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (device.isCurrentDevice) {
                Pill(stringResource(R.string.device_memory_current_device))
            }
        }
        ActionRow(
            stringResource(R.string.device_memory_restore_now),
            Icons.Rounded.SettingsBackupRestore,
            onRestore,
            onDelete
        )
    }
}

/** A main button that fills the row, and a round delete button next to it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActionRow(label: String, icon: ImageVector, onAction: () -> Unit, onDelete: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = onAction,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.weight(1f).height(48.dp)
        ) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        FilledTonalIconButton(
            onClick = onDelete,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        ) { Icon(Icons.Rounded.Delete, stringResource(R.string.a11y_delete)) }
    }
}
