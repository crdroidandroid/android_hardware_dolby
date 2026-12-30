/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.data.AppInfo
import org.lunaris.dolby.data.AppProfileManager
import org.lunaris.dolby.data.MediaContentRulesManager
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.Choice
import org.lunaris.dolby.ui.kit.ChoiceGroup
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.EffectCard
import org.lunaris.dolby.ui.kit.GridWidth
import org.lunaris.dolby.ui.kit.Labelled
import org.lunaris.dolby.ui.kit.ListRow
import org.lunaris.dolby.ui.kit.LoadingState
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.ProfileChoice
import org.lunaris.dolby.ui.kit.SearchField
import org.lunaris.dolby.ui.kit.SectionTitle
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.SwitchRow
import org.lunaris.dolby.ui.kit.ValueSlider
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.label
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.viewmodel.AutomationSettingsUiState
import org.lunaris.dolby.ui.viewmodel.AutomationSettingsViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AutomationScreen(viewModel: AutomationSettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var addingApp by rememberSaveable { mutableStateOf(false) }
    PageScaffold(
        maxWidth = GridWidth,
        title = stringResource(R.string.automation_settings_title),
        onBack = onBack
    ) { inner ->
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(360.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(inner, maxWidth = GridWidth),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "sleep") { SleepTimerCard(state, viewModel) }
            item(key = "media") { MediaCard(state, viewModel) { addingApp = true } }
            item(key = "features") {
                SwitchGroup(
                    stringResource(R.string.automation_features_title),
                    listOf(
                        SwitchItem(
                            R.string.auto_disable_on_call, R.string.auto_disable_on_call_desc,
                            Icons.Rounded.Call, state.autoCall, viewModel::setAutoCall
                        ),
                        SwitchItem(
                            R.string.battery_saver_mode, R.string.battery_saver_mode_desc,
                            Icons.Rounded.BatterySaver, state.batterySaver,
                            viewModel::setBatterySaver
                        ),
                        SwitchItem(
                            R.string.focus_mode_integration, R.string.focus_mode_integration_desc,
                            Icons.Rounded.DoNotDisturbOn, state.focusMode, viewModel::setFocusMode
                        )
                    )
                )
            }
            item(key = "limit") { LimitCard(state.safeLimit, viewModel::setSafeLimit) }
            item(key = "look") {
                SwitchGroup(
                    stringResource(R.string.ui_settings_title),
                    listOf(
                        SwitchItem(
                            R.string.simple_ui_mode, R.string.simple_ui_mode_desc,
                            Icons.Rounded.ViewAgenda, state.simpleUi, viewModel::setSimpleUi
                        ),
                        SwitchItem(
                            R.string.amoled_theme, R.string.amoled_theme_desc,
                            Icons.Rounded.DarkMode, state.amoled, viewModel::setAmoled
                        )
                    )
                )
            }
        }
    }
    if (addingApp) {
        MediaAppSheet(
            onAdd = viewModel::addPackageOverride,
            onDismiss = { addingApp = false }
        )
    }
}

private class SwitchItem(
    val title: Int,
    val summary: Int,
    val icon: ImageVector,
    val checked: Boolean,
    val onChange: (Boolean) -> Unit
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SwitchGroup(title: String, items: List<SwitchItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        SectionTitle(title)
        items.forEachIndexed { index, item ->
            SwitchRow(
                title = stringResource(item.title),
                summary = stringResource(item.summary),
                checked = item.checked,
                onCheckedChange = item.onChange,
                index = index,
                count = items.size,
                icon = item.icon
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SleepTimerCard(state: AutomationSettingsUiState, viewModel: AutomationSettingsViewModel) {
    val timer = state.activeTimer
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        while (timer != null && now < timer.endTimeMs) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val left = (timer?.endTimeMs ?: 0L) - now
    val running = timer != null && left > 0
    DolbyCard(
        color = if (running) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceBright
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapedIcon(
                Icons.Rounded.Bedtime,
                shape = MaterialShapes.Cookie9Sided,
                size = 52.dp,
                container = if (running) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                content = if (running) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.sleep_timer_title),
                    style = MaterialTheme.typography.titleMediumEmphasized
                )
                Text(
                    stringResource(R.string.sleep_timer_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (running) {
                Text(
                    DateUtils.formatElapsedTime(left / 1000),
                    style = MaterialTheme.typography.headlineSmallEmphasized
                )
            }
        }
        if (running) {
            val total = maxOf(state.sleepMinutes * 60_000L, left)
            LinearWavyProgressIndicator(
                progress = { left.toFloat() / total },
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
            )
        } else {
            ValueSlider(
                label = stringResource(R.string.duration),
                value = state.sleepMinutes.toFloat(),
                range = 5f..120f,
                steps = 22,
                valueText = { minutes(it.roundToInt()) },
                onCommit = { viewModel.setSleepMinutes(it.roundToInt()) }
            )
        }
        Button(
            onClick = if (running) viewModel::cancelSleepTimer else viewModel::startSleepTimer,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shapes = ButtonDefaults.shapes()
        ) {
            Text(
                stringResource(
                    if (running) R.string.sleep_timer_cancel else R.string.sleep_timer_start
                )
            )
        }
        if (!running) {
            Labelled(stringResource(R.string.widget_sleep_duration_setting)) {
                ChoiceGroup(
                    options = DolbyConstants.WIDGET_SLEEP_MINUTE_OPTIONS.map {
                        Choice(it, it.toString())
                    },
                    selected = state.widgetSleepMinutes,
                    onSelect = viewModel::setWidgetSleepMinutes,
                    accent = Accent.Secondary,
                    perRow = 5
                )
            }
        }
    }
}

private fun minutes(value: Int): String = MeasureFormat
    .getInstance(Locale.getDefault(), MeasureFormat.FormatWidth.SHORT)
    .format(Measure(value, MeasureUnit.MINUTE))

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LimitCard(limit: Float, onLimit: (Float) -> Unit) {
    val off = stringResource(R.string.a11y_switch_off)
    DolbyCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapedIcon(
                Icons.Rounded.Hearing,
                shape = MaterialShapes.Cookie7Sided,
                active = limit > 0f,
                size = 52.dp,
                container = MaterialTheme.colorScheme.tertiaryContainer,
                content = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.safe_volume_title),
                    style = MaterialTheme.typography.titleMediumEmphasized
                )
                Text(
                    stringResource(R.string.safe_volume_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        ValueSlider(
            label = stringResource(R.string.safe_volume_max),
            value = limit,
            range = 0f..100f,
            steps = 19,
            valueText = { if (it < 1f) off else "${it.roundToInt()}%" },
            onCommit = onLimit,
            accent = Accent.Tertiary
        )
    }
}

private fun contentTypeName(type: String): Int = when (type) {
    "music" -> R.string.media_type_music
    "video" -> R.string.media_type_video
    "game" -> R.string.media_type_game
    else -> R.string.media_type_speech
}

private fun contentTypeIcon(type: String): ImageVector = when (type) {
    "music" -> Icons.Rounded.MusicNote
    "video" -> Icons.Rounded.Movie
    "game" -> Icons.Rounded.SportsEsports
    else -> Icons.Rounded.RecordVoiceOver
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaCard(
    state: AutomationSettingsUiState,
    viewModel: AutomationSettingsViewModel,
    onAddApp: () -> Unit
) {
    EffectCard(
        icon = Icons.Rounded.PlayCircle,
        shape = MaterialShapes.Clover4Leaf,
        accent = Accent.Tertiary,
        title = stringResource(R.string.media_content_detection),
        summary = stringResource(R.string.media_content_mapping_desc),
        checked = state.mediaDetect,
        onCheckedChange = viewModel::setMediaDetect
    ) {
        MediaContentRulesManager.CONTENT_TYPES.forEach { type ->
            val profile = when (type) {
                "music" -> state.musicProfile
                "video" -> state.videoProfile
                "game" -> state.gameProfile
                else -> state.speechProfile
            }
            Labelled(stringResource(contentTypeName(type))) {
                ProfileChoice(
                    profile, { viewModel.setMediaProfile(type, it) }, accent = Accent.Tertiary
                )
            }
        }
        Labelled(stringResource(R.string.media_package_overrides_title)) {
            state.packageOverrides.toSortedMap().forEach { (name, type) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShapedIcon(contentTypeIcon(type), size = 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(contentTypeName(type)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ActionIcon(
                        Icons.Rounded.Delete,
                        stringResource(R.string.a11y_delete),
                        { viewModel.removePackageOverride(name) }
                    )
                }
            }
            FilledTonalButton(
                onClick = onAddApp,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shapes = ButtonDefaults.shapes()
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.media_package_add))
            }
        }
    }
}

/** Picks the app from a list. A package name without a launcher icon can be typed in as well. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaAppSheet(onAdd: (String, String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var type by rememberSaveable { mutableStateOf(MediaContentRulesManager.CONTENT_TYPES.first()) }
    var query by rememberSaveable { mutableStateOf("") }
    val apps by produceState<List<AppInfo>?>(null) {
        value = AppProfileManager(context).getInstalledApps()
    }
    val text = query.trim()
    val found = apps.orEmpty().filter {
        text.isEmpty() || it.appName.contains(text, true) || it.packageName.contains(text, true)
    }
    val typed = text.takeIf { '.' in it && ' ' !in it && found.none { app -> app.packageName == it } }
    val add = { name: String ->
        onAdd(name, type)
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
        Unit
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                stringResource(R.string.media_package_add),
                modifier = Modifier.padding(horizontal = 8.dp),
                style = MaterialTheme.typography.headlineSmallEmphasized
            )
            ChoiceGroup(
                options = MediaContentRulesManager.CONTENT_TYPES.map {
                    Choice(it, stringResource(contentTypeName(it)))
                },
                selected = type,
                onSelect = { type = it },
                accent = Accent.Tertiary
            )
            SearchField(query, { query = it }, stringResource(R.string.media_package_hint))
            if (apps == null) {
                LoadingState(Modifier.fillMaxWidth().height(200.dp))
            }
            LazyColumn(
                Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                typed?.let {
                    item(key = "typed") {
                        ListRow(
                            it, 0, 1, { add(it) },
                            leading = { ShapedIcon(Icons.Rounded.Add, size = 44.dp) }
                        )
                    }
                }
                itemsIndexed(found, key = { _, app -> app.packageName }) { index, app ->
                    ListRow(
                        title = app.appName,
                        index = index,
                        count = found.size,
                        onClick = { add(app.packageName) },
                        supporting = app.packageName,
                        leading = { AppIcon(app) }
                    )
                }
            }
        }
    }
}
