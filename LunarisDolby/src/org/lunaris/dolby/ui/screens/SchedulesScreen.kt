/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormatSymbols
import java.util.Calendar
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.lunaris.dolby.R
import org.lunaris.dolby.domain.models.ScheduledProfileRule
import org.lunaris.dolby.domain.models.ScheduledProfileUiState
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.DolbySwitch
import org.lunaris.dolby.ui.kit.EffectCard
import org.lunaris.dolby.ui.kit.ErrorState
import org.lunaris.dolby.ui.kit.ExactAlarmCard
import org.lunaris.dolby.ui.kit.Labelled
import org.lunaris.dolby.ui.kit.LoadingState
import org.lunaris.dolby.ui.kit.MessageState
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.Pill
import org.lunaris.dolby.ui.kit.ProfileChoice
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.ValueSlider
import org.lunaris.dolby.ui.kit.canScheduleExactAlarms
import org.lunaris.dolby.ui.kit.formatTime
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.label
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.profileName
import org.lunaris.dolby.ui.kit.rememberHaptics
import org.lunaris.dolby.ui.kit.rememberProfiles
import org.lunaris.dolby.ui.viewmodel.ScheduledProfileViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SchedulesScreen(viewModel: ScheduledProfileViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val exactAlarms = canScheduleExactAlarms()
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ScheduledProfileRule?>(null) }
    LaunchedEffect(Unit) { viewModel.load() }
    PageScaffold(
        title = stringResource(R.string.scheduled_profiles_title),
        onBack = onBack,
        floatingActionButton = {
            AddButton(stringResource(R.string.scheduled_profiles_add)) { adding = true }
        }
    ) { inner ->
        when (val current = state) {
            is ScheduledProfileUiState.Loading -> LoadingState(Modifier.padding(inner))
            is ScheduledProfileUiState.Error ->
                ErrorState(current.message, viewModel::load, Modifier.padding(inner))
            is ScheduledProfileUiState.Success -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = pagePadding(inner, extraBottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "switch") {
                    EffectCard(
                        icon = Icons.Rounded.Schedule,
                        shape = MaterialShapes.Sunny,
                        accent = Accent.Secondary,
                        title = stringResource(R.string.scheduled_profiles_enable),
                        summary = stringResource(R.string.scheduled_profiles_home_desc),
                        checked = current.enabled,
                        onCheckedChange = viewModel::setEnabled
                    )
                }
                if (current.enabled && !exactAlarms) item(key = "alarm") { ExactAlarmCard() }
                if (current.rules.isEmpty()) {
                    item(key = "empty") {
                        MessageState(
                            Icons.Rounded.EventBusy,
                            stringResource(R.string.scheduled_profiles_empty),
                            Modifier.fillMaxWidth().height(320.dp)
                        )
                    }
                }
                items(current.rules, key = { it.id }) { rule ->
                    RuleCard(
                        rule = rule,
                        active = current.enabled && rule.enabled,
                        onToggle = { viewModel.toggleRule(rule.id, it) },
                        onDelete = { deleting = rule },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
    if (adding) ScheduleSheet(viewModel) { adding = false }
    deleting?.let { rule ->
        ConfirmDialog(
            icon = Icons.Rounded.Delete,
            title = stringResource(R.string.scheduled_profiles_delete_title),
            text = stringResource(
                R.string.scheduled_profiles_delete_message,
                rule.name.ifBlank { stringResource(R.string.scheduled_profiles_unnamed) }
            ),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = { viewModel.deleteRule(rule.id) },
            onDismiss = { deleting = null },
            destructive = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RuleCard(
    rule: ScheduledProfileRule,
    active: Boolean,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val profile = rememberProfiles().firstOrNull { it.id == rule.profileId }
    val start = formatTime(context, rule.startHour, rule.startMinute)
    val end = formatTime(context, rule.endHour, rule.endMinute)
    DolbyCard(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapedIcon(
                profile?.icon ?: Icons.Rounded.Schedule,
                shape = profile?.shape ?: MaterialShapes.Sunny,
                active = active,
                size = 52.dp
            )
            Column(Modifier.weight(1f)) {
                Text(
                    "$start – $end",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(14.sp, 22.sp, 0.5.sp)
                )
                Text(
                    rule.name.ifBlank { stringResource(R.string.scheduled_profiles_unnamed) } +
                        "  ·  " + profileName(rule.profileId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                Modifier
                    .clip(CircleShape)
                    .toggleable(rule.enabled, role = Role.Switch) {
                        haptics.click()
                        onToggle(it)
                    }
                    .semantics { contentDescription = "$start – $end" }
                    .padding(4.dp)
            ) { DolbySwitch(rule.enabled) }
        }
        DayBar(rule.startHour, rule.endHour, active)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Pill(daysLabel(rule.daysOfWeek), icon = Icons.Rounded.CalendarMonth)
                if (rule.priority > 0) {
                    Pill(stringResource(R.string.scheduled_profiles_priority, rule.priority))
                }
            }
            ActionIcon(
                Icons.Rounded.Delete, stringResource(R.string.a11y_delete), onDelete
            )
        }
    }
}

/** Days in the order of the user's week, as Calendar.DAY_OF_WEEK values. */
private fun weekOrder(): List<Int> {
    val first = Calendar.getInstance().firstDayOfWeek
    return List(7) { (first - 1 + it) % 7 + 1 }
}

@Composable
private fun daysLabel(days: Set<Int>): String {
    if (days.isEmpty() || days.size == 7) return stringResource(R.string.every_day)
    val names = remember { DateFormatSymbols.getInstance().shortWeekdays }
    return weekOrder().filter { it in days }.joinToString(" ") { names[it] }
}

/** The 24 hours of a day, with the hours of the schedule filled in. */
@Composable
private fun DayBar(startHour: Int, endHour: Int, active: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val on by animateColorAsState(if (active) colors.primary else colors.outline, label = "hours")
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            val gap = 2.dp.toPx()
            val width = (size.width - 23 * gap) / 24
            repeat(24) { hour ->
                val inside = if (startHour <= endHour) {
                    hour in startHour until endHour
                } else {
                    hour >= startHour || hour < endHour
                }
                val height = if (inside) size.height else size.height * 0.4f
                drawRoundRect(
                    color = if (inside) on else colors.surfaceContainerHighest,
                    topLeft = Offset(hour * (width + gap), (size.height - height) / 2),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(width / 2)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(0, 6, 12, 18, 0).forEach {
                Text(
                    formatTime(context, it),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScheduleSheet(viewModel: ScheduledProfileViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        ScheduleEditor { name, profile, start, end, days, priority ->
            viewModel.addRule(
                name.ifBlank { context.getString(R.string.scheduled_profiles_unnamed) },
                profile, start, end, days, priority
            )
            scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScheduleEditor(onSave: (String, Int, Int, Int, Set<Int>, Int) -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val profiles = rememberProfiles()
    var name by rememberSaveable { mutableStateOf("") }
    var profile by rememberSaveable { mutableIntStateOf(profiles.firstOrNull()?.id ?: 0) }
    var start by rememberSaveable { mutableIntStateOf(22) }
    var end by rememberSaveable { mutableIntStateOf(7) }
    var priority by rememberSaveable { mutableIntStateOf(0) }
    val days = remember { mutableStateListOf<Int>() }
    val dayNames = remember { DateFormatSymbols.getInstance().shortWeekdays }
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            stringResource(R.string.scheduled_profiles_add),
            style = MaterialTheme.typography.headlineSmallEmphasized
        )
        DolbyCard {
            Text(
                "${formatTime(context, start)} – ${formatTime(context, end)}",
                style = MaterialTheme.typography.headlineMediumEmphasized,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(14.sp, 28.sp, 0.5.sp),
                color = MaterialTheme.colorScheme.primary
            )
            DayBar(start, end, active = true)
            ValueSlider(
                label = stringResource(R.string.schedule_start),
                value = start.toFloat(),
                range = 0f..23f,
                steps = 22,
                valueText = { formatTime(context, it.roundToInt()) },
                onCommit = { start = it.roundToInt() },
                onChange = { start = it.roundToInt() }
            )
            ValueSlider(
                label = stringResource(R.string.schedule_end),
                value = end.toFloat(),
                range = 0f..23f,
                steps = 22,
                valueText = { formatTime(context, it.roundToInt()) },
                onCommit = { end = it.roundToInt() },
                onChange = { end = it.roundToInt() }
            )
        }
        Labelled(stringResource(R.string.scheduled_profiles_profile_label)) {
            ProfileChoice(profile, { profile = it })
        }
        Labelled(stringResource(R.string.scheduled_profiles_days_label)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                weekOrder().forEach { day ->
                    ToggleButton(
                        checked = day in days,
                        onCheckedChange = {
                            haptics.click()
                            if (it) days += day else days -= day
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text(
                            dayNames[day],
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(9.sp, 14.sp, 0.5.sp)
                        )
                    }
                }
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.scheduled_profiles_rule_name)) },
            singleLine = true,
            shape = MaterialTheme.shapes.large
        )
        ValueSlider(
            label = stringResource(R.string.schedule_priority),
            value = priority.toFloat(),
            range = 0f..10f,
            steps = 9,
            valueText = { it.roundToInt().toString() },
            onCommit = { priority = it.roundToInt() },
            accent = Accent.Tertiary
        )
        Button(
            onClick = { onSave(name.trim(), profile, start, end, days.toSet(), priority) },
            enabled = start != end,
            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight)
        ) {
            Text(
                stringResource(R.string.save),
                style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)
            )
        }
    }
}
