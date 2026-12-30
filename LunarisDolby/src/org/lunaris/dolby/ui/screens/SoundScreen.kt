/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.data.AudioEnginePreferences
import org.lunaris.dolby.data.DolbyRepository
import org.lunaris.dolby.data.HeadroomInfo
import org.lunaris.dolby.domain.models.DolbyUiState
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.Choice
import org.lunaris.dolby.ui.kit.ChoiceGroup
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.EffectCard
import org.lunaris.dolby.ui.kit.ErrorState
import org.lunaris.dolby.ui.kit.GridWidth
import org.lunaris.dolby.ui.kit.LoadingState
import org.lunaris.dolby.ui.kit.MessageState
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.SectionTitle
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.ValueSlider
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.profileName
import org.lunaris.dolby.ui.viewmodel.DolbyViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SoundScreen(viewModel: DolbyViewModel) {
    val state by viewModel.uiState.collectAsState()
    var showReset by rememberSaveable { mutableStateOf(false) }
    val success = state as? DolbyUiState.Success
    val profile = success?.settings?.currentProfile
    PageScaffold(
        maxWidth = GridWidth,
        title = stringResource(R.string.nav_sound),
        subtitle = profile?.let { profileName(it) },
        actions = {
            if (success?.settings?.enabled == true) {
                ActionIcon(
                    icon = Icons.Rounded.RestartAlt,
                    description = stringResource(R.string.reset_profile_title),
                    onClick = { showReset = true },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    ) { inner ->
        when (val current = state) {
            is DolbyUiState.Loading -> LoadingState(Modifier.padding(inner))
            is DolbyUiState.Error ->
                ErrorState(current.message, viewModel::loadSettings, Modifier.padding(inner))
            is DolbyUiState.Success -> if (current.settings.enabled) {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Adaptive(340.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = pagePadding(inner, maxWidth = GridWidth),
                    verticalItemSpacing = 12.dp,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val full = StaggeredGridItemSpan.FullLine
                    item(key = "tone", span = full) {
                        SectionTitle(stringResource(R.string.sound_tone_section))
                    }
                    item(key = "bass") { BassCard(current, viewModel) }
                    item(key = "treble") { TrebleCard(current, viewModel) }
                    item(key = "mid") { MidCard(current, viewModel) }
                    item(key = "highpass") { HighPassCard(current.settings.currentProfile) }
                    if (current.settings.currentProfile != 0) {
                        item(key = "space", span = full) {
                            SectionTitle(stringResource(R.string.sound_space_section))
                        }
                        item(key = "virtualizer") {
                            if (current.isOnSpeaker) {
                                SpeakerVirtualizerCard(current, viewModel)
                            } else {
                                HeadphoneVirtualizerCard(current, viewModel)
                            }
                        }
                        item(key = "dialogue") { DialogueCard(current, viewModel) }
                    }
                    item(key = "level", span = full) {
                        SectionTitle(stringResource(R.string.sound_level_section))
                    }
                    item(key = "boost") { OutputBoostCard(current, viewModel) }
                    item(key = "headroom") { HeadroomCard(current, viewModel) }
                    if (current.settings.currentProfile == 0) {
                        item(key = "footer", span = full) {
                            Text(
                                stringResource(R.string.dolby_adv_settings_footer),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                MessageState(
                    icon = Icons.Rounded.PowerSettingsNew,
                    title = stringResource(R.string.home_off_title),
                    description = stringResource(R.string.dolby_adv_settings_footer),
                    modifier = Modifier.padding(inner)
                ) {
                    Button(
                        onClick = { viewModel.setDolbyEnabled(true) },
                        shapes = ButtonDefaults.shapes()
                    ) { Text(stringResource(R.string.dolby_enable)) }
                }
            }
        }
    }
    if (showReset && profile != null) {
        ConfirmDialog(
            icon = Icons.Rounded.RestartAlt,
            title = stringResource(R.string.reset_profile_title),
            text = stringResource(R.string.reset_profile_message, profileName(profile)),
            confirmLabel = stringResource(R.string.action_reset),
            onConfirm = viewModel::resetCurrentProfile,
            onDismiss = { showReset = false },
            destructive = true
        )
    }
}

/** Slider for a 0-100 level. The engine is only told about whole steps, not every pixel. */
@Composable
private fun LevelSlider(label: String, level: Int, accent: Accent, onLevel: (Int) -> Unit) {
    ValueSlider(
        label = label,
        value = level.toFloat(),
        range = 0f..100f,
        steps = 19,
        valueText = { "${it.roundToInt()}%" },
        accent = accent,
        onCommit = { onLevel(it.roundToInt()) }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BassCard(state: DolbyUiState.Success, viewModel: DolbyViewModel) {
    val names = stringArrayResource(R.array.dolby_bass_curve_entries)
    val values = stringArrayResource(R.array.dolby_bass_curve_values)
    EffectCard(
        icon = Icons.Rounded.SpeakerGroup,
        shape = MaterialShapes.Cookie12Sided,
        title = stringResource(R.string.dolby_bass_enhancer),
        summary = stringResource(R.string.dolby_bass_enhancer_summary),
        checked = state.profileSettings.bassLevel > 0,
        onCheckedChange = { viewModel.setBassLevel(if (it) 50 else 0) }
    ) {
        LevelSlider(
            stringResource(R.string.dolby_bass_level),
            state.profileSettings.bassLevel,
            Accent.Primary,
            viewModel::setBassLevel
        )
        LabelledChoice(stringResource(R.string.dolby_bass_curve)) {
            ChoiceGroup(
                options = names.zip(values).mapNotNull { (name, value) ->
                    value.toIntOrNull()?.let { Choice(it, name) }
                },
                selected = state.profileSettings.bassCurve,
                onSelect = viewModel::setBassCurve
            )
        }
    }
}

@Composable
private fun LabelledChoice(label: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MidCard(state: DolbyUiState.Success, viewModel: DolbyViewModel) {
    val level = state.profileSettings.midLevel
    EffectCard(
        icon = Icons.Rounded.GraphicEq,
        shape = MaterialShapes.Clover4Leaf,
        accent = Accent.Secondary,
        title = stringResource(R.string.dolby_mid_enhancer),
        summary = stringResource(R.string.dolby_mid_enhancer_summary),
        checked = level > 0,
        onCheckedChange = { viewModel.setMidLevel(if (it) 40 else 0) }
    ) {
        LevelSlider(
            stringResource(R.string.dolby_mid_level), level, Accent.Secondary,
            viewModel::setMidLevel
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TrebleCard(state: DolbyUiState.Success, viewModel: DolbyViewModel) {
    val level = state.profileSettings.trebleLevel
    EffectCard(
        icon = Icons.Rounded.WbSunny,
        shape = MaterialShapes.Sunny,
        accent = Accent.Tertiary,
        title = stringResource(R.string.dolby_treble_enhancer),
        summary = stringResource(R.string.dolby_treble_enhancer_summary),
        checked = level > 0,
        onCheckedChange = { viewModel.setTrebleLevel(if (it) 30 else 0) }
    ) {
        LevelSlider(
            stringResource(R.string.dolby_treble_level), level, Accent.Tertiary,
            viewModel::setTrebleLevel
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HighPassCard(profile: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { AudioEnginePreferences(context) }
    val repository = remember { DolbyRepository(context) }
    DisposableEffect(repository) { onDispose { repository.close() } }
    var enabled by remember { mutableStateOf(prefs.isHighPassEnabled()) }
    var frequency by remember { mutableIntStateOf(prefs.getHighPassHz()) }
    fun apply() {
        scope.launch(Dispatchers.IO) { repository.refreshGeq(profile) }
    }
    EffectCard(
        icon = Icons.Rounded.FilterAlt,
        shape = MaterialShapes.Arch,
        accent = Accent.Secondary,
        title = stringResource(R.string.high_pass_enabled),
        summary = stringResource(R.string.high_pass_summary),
        checked = enabled,
        onCheckedChange = {
            enabled = it
            prefs.setBoolean(DolbyConstants.PREF_HIGH_PASS_ENABLED, it)
            apply()
        }
    ) {
        ValueSlider(
            label = stringResource(R.string.high_pass_frequency),
            value = frequency.toFloat(),
            range = 20f..120f,
            steps = 9,
            valueText = { "${it.roundToInt()} Hz" },
            accent = Accent.Secondary,
            onCommit = { value ->
                frequency = value.roundToInt()
                context.getSharedPreferences("dolby_prefs", 0).edit {
                    putInt(DolbyConstants.PREF_HIGH_PASS_HZ, frequency)
                }
                apply()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpeakerVirtualizerCard(state: DolbyUiState.Success, viewModel: DolbyViewModel) {
    EffectCard(
        icon = Icons.Rounded.Speaker,
        shape = MaterialShapes.Cookie6Sided,
        accent = Accent.Tertiary,
        title = stringResource(R.string.dolby_spk_virtualizer),
        summary = stringResource(R.string.dolby_spk_virtualizer_summary),
        checked = state.profileSettings.speakerVirtualizerEnabled,
        onCheckedChange = viewModel::setSpeakerVirtualizer
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeadphoneVirtualizerCard(state: DolbyUiState.Success, viewModel: DolbyViewModel) {
    val settings = state.profileSettings
    val mode = settings.hpVirtMode
    val angle = settings.hpVirtLrAngle
    val band = settings.hpVirtStartBand
    EffectCard(
        icon = Icons.Rounded.Headphones,
        shape = MaterialShapes.Cookie6Sided,
        accent = Accent.Tertiary,
        title = stringResource(R.string.dolby_hp_virtualizer),
        summary = stringResource(R.string.dolby_hp_virtualizer_summary),
        checked = settings.headphoneVirtualizerEnabled,
        onCheckedChange = viewModel::setHeadphoneVirtualizer
    ) {
        var shownAngle by remember(angle) { mutableFloatStateOf(angle.toFloat()) }
        SpeakerStage(
            shownAngle,
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 280.dp)
                .fillMaxWidth()
                .aspectRatio(2f)
        )
        ValueSlider(
            label = stringResource(R.string.hp_virt_angle_title),
            value = angle.toFloat(),
            range = 0f..90f,
            steps = 17,
            valueText = { "${it.roundToInt()}°" },
            accent = Accent.Tertiary,
            onChange = { shownAngle = it },
            onCommit = { viewModel.setHeadphoneVirtualizerTuning(mode, it.roundToInt(), band) }
        )
        ValueSlider(
            label = stringResource(R.string.dolby_hp_virtualizer_dolby_strength),
            value = settings.stereoWideningAmount.toFloat(),
            range = 4f..64f,
            valueText = { it.roundToInt().toString() },
            accent = Accent.Tertiary,
            onCommit = { viewModel.setStereoWidening(it.roundToInt()) }
        )
        ValueSlider(
            label = stringResource(R.string.hp_virt_start_band_title),
            value = band.toFloat(),
            range = 0f..19f,
            steps = 18,
            valueText = { it.roundToInt().toString() },
            accent = Accent.Tertiary,
            onCommit = { viewModel.setHeadphoneVirtualizerTuning(mode, angle, it.roundToInt()) }
        )
        LabelledChoice(stringResource(R.string.hp_virt_mode_title)) {
            ChoiceGroup(
                options = listOf(Choice(0, "0"), Choice(1, "1")),
                selected = mode,
                onSelect = { viewModel.setHeadphoneVirtualizerTuning(it, angle, band) },
                accent = Accent.Tertiary
            )
        }
    }
}

/** Shows where the two virtual speakers stand around the listener. */
@Composable
private fun SpeakerStage(angle: Float, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier) {
        val dot = 12.dp.toPx()
        val radius = minOf(size.width / 2f, size.height) - dot * 1.5f
        val head = Offset(size.width / 2f, size.height - dot * 1.4f)
        drawArc(
            color = colors.outlineVariant,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(head.x - radius, head.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(2.dp.toPx())
        )
        drawArc(
            color = colors.tertiaryContainer,
            startAngle = 270f - angle,
            sweepAngle = angle * 2,
            useCenter = true,
            topLeft = Offset(head.x - radius, head.y - radius),
            size = Size(radius * 2, radius * 2)
        )
        listOf(-angle, angle).forEach { degrees ->
            val radians = Math.toRadians(degrees.toDouble())
            val at = Offset(
                head.x + radius * sin(radians).toFloat(),
                head.y - radius * cos(radians).toFloat()
            )
            drawLine(colors.tertiary, head, at, 3.dp.toPx(), StrokeCap.Round)
            drawCircle(colors.tertiary, dot, at)
        }
        drawCircle(colors.onTertiaryContainer, dot * 1.2f, head)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DialogueCard(state: DolbyUiState.Success, viewModel: DolbyViewModel) {
    EffectCard(
        icon = Icons.Rounded.RecordVoiceOver,
        shape = MaterialShapes.Flower,
        title = stringResource(R.string.dolby_dialogue_enhancer),
        summary = stringResource(R.string.dolby_dialogue_enhancer_summary),
        checked = state.profileSettings.dialogueEnhancerEnabled,
        onCheckedChange = viewModel::setDialogueEnhancer
    ) {
        ValueSlider(
            label = stringResource(R.string.dolby_dialogue_enhancer_dolby_strength),
            value = state.profileSettings.dialogueEnhancerAmount.toFloat(),
            range = 1f..12f,
            steps = 10,
            valueText = { it.roundToInt().toString() },
            onCommit = { viewModel.setDialogueEnhancerAmount(it.roundToInt()) }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OutputBoostCard(state: DolbyUiState.Success, viewModel: DolbyViewModel) {
    val context = LocalContext.current
    val prefs = remember { AudioEnginePreferences(context) }
    val tenths = state.profileSettings.outputBoostTenthsDb
    fun set(value: Int) {
        if (value > DolbyConstants.OUTPUT_BOOST_STANDARD_MAX) {
            prefs.setExtendedOutputBoostEnabled(true)
        }
        viewModel.setOutputBoost(true, value)
    }
    EffectCard(
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        shape = MaterialShapes.Burst,
        title = stringResource(R.string.output_boost_title),
        summary = stringResource(R.string.output_boost_summary),
        checked = state.profileSettings.outputBoostEnabled,
        onCheckedChange = { on ->
            if (on) set(tenths.takeIf { it > 0 } ?: 30) else viewModel.setOutputBoost(false, tenths)
        }
    ) {
        ChoiceGroup(
            options = listOf(30, 60, 90, 120).map { Choice(it, "+${it / 10} dB") },
            selected = tenths,
            onSelect = ::set
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeadroomCard(state: DolbyUiState.Success, viewModel: DolbyViewModel) {
    val context = LocalContext.current
    val shown = remember { AudioEnginePreferences(context).isHeadroomWarningEnabled() }
    if (!shown) return
    val info: HeadroomInfo = remember(state) { viewModel.getHeadroomInfo() } ?: return
    val colors = MaterialTheme.colorScheme
    val used by animateFloatAsState(
        if (info.maxAllowedDb > 0) {
            (info.totalUsedDb / info.maxAllowedDb).coerceIn(0f, 1f)
        } else {
            0f
        },
        MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "headroom"
    )
    val over = info.isOverLimit
    DolbyCard(
        Modifier.fillMaxWidth(),
        color = if (over) colors.errorContainer else colors.surfaceBright
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapedIcon(
                icon = Icons.Rounded.Speed,
                shape = MaterialShapes.Gem,
                size = 52.dp,
                container = if (over) colors.error else colors.secondaryContainer,
                content = if (over) colors.onError else colors.onSecondaryContainer
            )
            Column {
                Text(
                    stringResource(R.string.headroom_title),
                    style = MaterialTheme.typography.titleMediumEmphasized
                )
                Text(
                    if (over) {
                        stringResource(R.string.headroom_over_limit)
                    } else {
                        "%s: %.1f dB".format(
                            stringResource(R.string.headroom_remaining), info.remainingDb
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        LinearWavyProgressIndicator(
            progress = { used.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
            color = if (over) colors.error else colors.primary,
            trackColor = if (over) colors.onErrorContainer.copy(alpha = 0.2f)
            else colors.primaryContainer
        )
        Text(
            "%s %+.1f dB  ·  %s %+.1f dB".format(
                stringResource(R.string.headroom_peak_eq), info.peakEqDb,
                stringResource(R.string.headroom_output_boost), info.outputBoostDb
            ),
            style = MaterialTheme.typography.bodySmall
        )
    }
}
