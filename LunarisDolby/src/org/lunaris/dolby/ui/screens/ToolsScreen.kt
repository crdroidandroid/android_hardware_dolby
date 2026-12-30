/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.data.AppProfileManager
import org.lunaris.dolby.data.BluetoothProfileManager
import org.lunaris.dolby.data.DeviceStateManager
import org.lunaris.dolby.data.ProfileChangeHistoryManager
import org.lunaris.dolby.data.ScheduledProfileManager
import org.lunaris.dolby.data.SleepTimerManager
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.GridWidth
import org.lunaris.dolby.ui.kit.LocalPaneWidth
import org.lunaris.dolby.ui.kit.MorphShape
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.Pill
import org.lunaris.dolby.ui.kit.formatTime
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.rememberHaptics

/** A page that is opened from the tools screen. The search on the home screen lists them too. */
class ToolEntry(
    val route: String,
    val title: Int,
    val description: Int,
    val icon: ImageVector,
    val shape: RoundedPolygon,
    val accent: Accent,
    val keywords: String
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val toolEntries: List<ToolEntry> by lazy {
    listOf(
        ToolEntry(
            Screen.CustomPresets.route, R.string.custom_presets_title,
            R.string.custom_presets_home_desc, Icons.Rounded.Bookmarks,
            MaterialShapes.Cookie9Sided, Accent.Primary, "preset save"
        ),
        ToolEntry(
            Screen.AppProfiles.route, R.string.app_profiles_title,
            R.string.tool_app_profiles_desc, Icons.Rounded.Apps,
            MaterialShapes.Clover4Leaf, Accent.Tertiary, "app per-app"
        ),
        ToolEntry(
            Screen.Schedules.route, R.string.scheduled_profiles_title,
            R.string.scheduled_profiles_home_desc, Icons.Rounded.Schedule,
            MaterialShapes.Sunny, Accent.Secondary, "time clock night"
        ),
        ToolEntry(
            Screen.DeviceMemory.route, R.string.device_memory_manage_title,
            R.string.device_state_memory_summary, Icons.Rounded.Headphones,
            MaterialShapes.Cookie6Sided, Accent.Secondary, "memory snapshot headphone"
        ),
        ToolEntry(
            Screen.BluetoothRules.route, R.string.bt_rules_title,
            R.string.bt_rules_desc, Icons.Rounded.Bluetooth,
            MaterialShapes.Gem, Accent.Primary, "bt headset"
        ),
        ToolEntry(
            Screen.Automation.route, R.string.automation_settings_title,
            R.string.automation_settings_desc, Icons.Rounded.AutoAwesome,
            MaterialShapes.SoftBurst, Accent.Tertiary, "sleep timer battery call media amoled"
        ),
        ToolEntry(
            Screen.ImportExport.route, R.string.preset_import_export,
            R.string.tool_import_export_desc, Icons.Rounded.SwapVert,
            MaterialShapes.Cookie4Sided, Accent.Primary, "backup restore share code"
        ),
        ToolEntry(
            Screen.History.route, R.string.profile_history_title,
            R.string.profile_history_desc, Icons.Rounded.History,
            MaterialShapes.Pentagon, Accent.Secondary, "log"
        )
    )
}

/** Colours of a tile: most use a container colour, two carry the strong accent. */
private class TileColors(val container: Color, val content: Color, val shape: Color)

@Composable
private fun ToolEntry.colors(): TileColors {
    val c = MaterialTheme.colorScheme
    return when (route) {
        Screen.CustomPresets.route -> TileColors(c.primary, c.onPrimary, c.primaryContainer)
        Screen.Automation.route -> TileColors(c.tertiary, c.onTertiary, c.tertiaryContainer)
        Screen.AppProfiles.route, Screen.BluetoothRules.route ->
            TileColors(accent.container, accent.onContainer, accent.color)
        Screen.DeviceMemory.route, Screen.Schedules.route ->
            TileColors(c.secondaryContainer, c.onSecondaryContainer, c.secondary)
        else -> TileColors(c.surfaceBright, c.onSurface, c.primary)
    }
}

/** What the tiles say about the present state, by route. Tools without an entry show nothing. */
private fun toolStatus(context: Context): Map<String, String> {
    val prefs = context.getSharedPreferences("dolby_prefs", Context.MODE_PRIVATE)
    val off = context.getString(R.string.dolby_off)
    fun saved(count: Int) =
        context.resources.getQuantityString(R.plurals.tool_saved, count, count)
    fun rules(count: Int) =
        context.resources.getQuantityString(R.plurals.tool_rules, count, count)
    fun time(ms: Long) = Calendar.getInstance().apply { timeInMillis = ms }
        .let { formatTime(context, it.get(Calendar.HOUR_OF_DAY), it.get(Calendar.MINUTE)) }

    val schedules = ScheduledProfileManager(context)
    val memoryOn = prefs.getBoolean(DolbyConstants.PREF_DEVICE_STATE_MEMORY, false)
    val presets = context.getSharedPreferences(
        DolbyConstants.PREF_FILE_CUSTOM_PRESETS, Context.MODE_PRIVATE
    )
    return buildMap {
        put(Screen.CustomPresets.route, saved(presets.all.size))
        put(
            Screen.AppProfiles.route,
            if (!prefs.getBoolean(PREF_APP_MONITORING, false)) off
            else rules(AppProfileManager(context).getAppsWithProfiles().size)
        )
        put(
            Screen.Schedules.route,
            if (schedules.isEnabled()) rules(schedules.getRules().count { it.enabled }) else off
        )
        put(
            Screen.DeviceMemory.route,
            if (memoryOn) saved(DeviceStateManager(context).getAllDeviceKeys().size) else off
        )
        put(Screen.BluetoothRules.route, rules(BluetoothProfileManager(context).getRules().size))
        SleepTimerManager(context).getActiveTimer()?.let {
            put(
                Screen.Automation.route,
                "${context.getString(R.string.sleep_timer_title)} \u00b7 ${time(it.endTimeMs)}"
            )
        }
        ProfileChangeHistoryManager(context).getHistory().firstOrNull()?.let {
            put(Screen.History.route, time(it.timestamp))
        }
    }
}

/** Number of columns a tile takes. */
private fun span(route: String, columns: Int): Int = when (route) {
    Screen.CustomPresets.route, Screen.Automation.route -> 2
    Screen.ImportExport.route, Screen.History.route -> if (columns == 2) 1 else 2
    else -> 1
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolsScreen(onOpen: (String) -> Unit) {
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val status by produceState(emptyMap<String, String>(), owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            value = withContext(Dispatchers.IO) { toolStatus(context) }
        }
    }
    val columns = if (LocalPaneWidth.current >= 680.dp) 4 else 2
    PageScaffold(
        maxWidth = GridWidth,
        title = stringResource(R.string.nav_tools),
        subtitle = stringResource(R.string.hub_tools_desc)
    ) { inner ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(inner, maxWidth = GridWidth),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                toolEntries,
                key = { it.route },
                span = { GridItemSpan(span(it.route, columns)) }
            ) { tool ->
                ToolTile(
                    tool = tool,
                    status = status[tool.route],
                    wide = span(tool.route, columns) == 2,
                    height = if (columns == 4) 208.dp else 184.dp
                ) {
                    haptics.click()
                    onOpen(tool.route)
                }
            }
        }
    }
}

/** A coloured tile. Its shape turns and grows while the tile is pressed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ToolTile(
    tool: ToolEntry,
    status: String?,
    wide: Boolean,
    height: Dp,
    onClick: () -> Unit
) {
    val colors = tool.colors()
    val motion = MaterialTheme.motionScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 1f else 0f, motion.fastSpatialSpec(), label = "press"
    )
    val corner by animateDpAsState(
        if (pressed) 20.dp else 36.dp, motion.fastSpatialSpec(), label = "corner"
    )
    val outline = remember(tool.shape) { Morph(tool.shape, tool.shape) }
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(height),
        // The spring overshoots, and a negative corner is not allowed.
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = colors.container,
        contentColor = colors.content,
        interactionSource = interaction
    ) {
        Box {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = if (wide) 24.dp else 32.dp, y = (-32).dp)
                    .requiredSize(if (wide) 184.dp else 136.dp)
                    .scale(1f + press * 0.12f)
                    .clip(MorphShape(outline, 0f, press * 30f))
                    .background(colors.shape.copy(alpha = 0.16f))
            )
            if (wide) {
                Icon(
                    tool.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 28.dp, end = 36.dp)
                        .size(64.dp),
                    tint = colors.content.copy(alpha = 0.9f)
                )
            } else {
                Icon(
                    tool.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(20.dp)
                        .size(36.dp)
                )
            }
            status?.let {
                Pill(
                    text = it,
                    modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
                    container = colors.content.copy(alpha = 0.12f),
                    content = colors.content
                )
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp)
                    .fillMaxWidth(if (wide) 0.8f else 1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    stringResource(tool.title),
                    style = if (wide) {
                        MaterialTheme.typography.headlineSmallEmphasized
                    } else {
                        MaterialTheme.typography.titleMediumEmphasized
                    },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (wide) {
                    Text(
                        stringResource(tool.description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.content.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
