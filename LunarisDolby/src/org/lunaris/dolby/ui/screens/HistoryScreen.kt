/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import org.lunaris.dolby.R
import org.lunaris.dolby.data.ProfileChangeHistoryManager
import org.lunaris.dolby.domain.models.ProfileChangeSource
import org.lunaris.dolby.domain.models.ProfileHistoryEntry
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.MessageState
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.SectionTitle
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.label
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.profileName

private val ProfileChangeSource.icon: ImageVector
    get() = when (this) {
        ProfileChangeSource.MANUAL -> Icons.Rounded.TouchApp
        ProfileChangeSource.SCHEDULE -> Icons.Rounded.Schedule
        ProfileChangeSource.APP -> Icons.Rounded.Apps
        ProfileChangeSource.DEVICE -> Icons.Rounded.Headphones
        ProfileChangeSource.BLUETOOTH -> Icons.Rounded.Bluetooth
        ProfileChangeSource.MEDIA -> Icons.Rounded.PlayCircle
        ProfileChangeSource.AUTOMATION -> Icons.Rounded.AutoAwesome
        ProfileChangeSource.CALL -> Icons.Rounded.Call
        ProfileChangeSource.SLEEP_TIMER -> Icons.Rounded.Bedtime
        ProfileChangeSource.FOCUS -> Icons.Rounded.DoNotDisturbOn
        ProfileChangeSource.WIDGET -> Icons.Rounded.Widgets
        ProfileChangeSource.QS_TILE -> Icons.Rounded.ToggleOn
    }

private val ProfileChangeSource.label: Int
    get() = when (this) {
        ProfileChangeSource.MANUAL -> R.string.source_manual
        ProfileChangeSource.SCHEDULE -> R.string.source_schedule
        ProfileChangeSource.APP -> R.string.source_app
        ProfileChangeSource.DEVICE -> R.string.source_device
        ProfileChangeSource.BLUETOOTH -> R.string.source_bluetooth
        ProfileChangeSource.MEDIA -> R.string.source_media
        ProfileChangeSource.AUTOMATION -> R.string.source_automation
        ProfileChangeSource.CALL -> R.string.source_call
        ProfileChangeSource.SLEEP_TIMER -> R.string.source_sleep_timer
        ProfileChangeSource.FOCUS -> R.string.source_focus
        ProfileChangeSource.WIDGET -> R.string.source_widget
        ProfileChangeSource.QS_TILE -> R.string.source_qs_tile
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember { ProfileChangeHistoryManager(context) }
    var history by remember { mutableStateOf(manager.getHistory()) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    val days = remember(history) {
        val zone = ZoneId.systemDefault()
        history.sortedByDescending { it.timestamp }
            .groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
            .toList()
    }
    PageScaffold(
        title = stringResource(R.string.profile_history_title),
        onBack = onBack,
        actions = {
            if (history.isNotEmpty()) {
                ActionIcon(
                    Icons.Rounded.DeleteSweep,
                    stringResource(R.string.a11y_clear_history),
                    { clearing = true },
                    Modifier.padding(end = 8.dp)
                )
            }
        }
    ) { inner ->
        if (history.isEmpty()) {
            MessageState(
                Icons.Rounded.History,
                stringResource(R.string.profile_history_empty),
                Modifier.padding(inner),
                description = stringResource(R.string.profile_history_desc)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = pagePadding(inner),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                days.forEach { (day, entries) ->
                    item(key = day.toString()) {
                        SectionTitle(
                            DateUtils.getRelativeTimeSpanString(
                                entries.first().timestamp,
                                System.currentTimeMillis(),
                                DateUtils.DAY_IN_MILLIS
                            ).toString()
                        )
                    }
                    itemsIndexed(entries) { index, entry -> HistoryRow(entry, index, entries.size) }
                }
            }
        }
    }
    if (clearing) {
        ConfirmDialog(
            icon = Icons.Rounded.DeleteSweep,
            title = stringResource(R.string.a11y_clear_history),
            text = stringResource(R.string.profile_history_clear_message),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = {
                manager.clearHistory()
                history = manager.getHistory()
            },
            onDismiss = { clearing = false },
            destructive = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryRow(entry: ProfileHistoryEntry, index: Int, count: Int) {
    val context = LocalContext.current
    val manual = entry.source == ProfileChangeSource.MANUAL
    val source = stringResource(entry.source.label)
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        onClick = {},
        enabled = true,
        leadingContent = {
            ShapedIcon(entry.source.icon, shape = MaterialShapes.Cookie6Sided, active = !manual)
        },
        trailingContent = {
            Text(
                DateFormat.getTimeFormat(context).format(Date(entry.timestamp)),
                style = MaterialTheme.typography.labelLargeEmphasized
            )
        },
        supportingContent = {
            Text(if (entry.detail.isBlank()) source else "$source  ·  ${entry.detail}")
        },
        verticalAlignment = Alignment.CenterVertically,
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceBright
        )
    ) {
        Text(profileName(entry.profileId), style = MaterialTheme.typography.titleMedium)
    }
}
