/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.VerticalSlider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.lunaris.dolby.R
import org.lunaris.dolby.data.AudioEnginePreferences
import org.lunaris.dolby.domain.models.BandGain
import org.lunaris.dolby.domain.models.BandMode
import org.lunaris.dolby.domain.models.EqualizerPreset
import org.lunaris.dolby.domain.models.EqualizerUiState
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.Choice
import org.lunaris.dolby.ui.kit.ChoiceGroup
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.EffectCard
import org.lunaris.dolby.ui.kit.EqCurve
import org.lunaris.dolby.ui.kit.ErrorState
import org.lunaris.dolby.ui.kit.LiveBars
import org.lunaris.dolby.ui.kit.LoadingState
import org.lunaris.dolby.ui.kit.LocalBottomSpace
import org.lunaris.dolby.ui.kit.LocalPaneWidth
import org.lunaris.dolby.ui.kit.MiniCurve
import org.lunaris.dolby.ui.kit.NameDialog
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.ReadingWidth
import org.lunaris.dolby.ui.kit.SectionTitle
import org.lunaris.dolby.ui.kit.ShareCodeDialog
import org.lunaris.dolby.ui.kit.formatFrequency
import org.lunaris.dolby.ui.kit.formatGain
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.rememberHaptics
import org.lunaris.dolby.ui.viewmodel.EqualizerViewModel

private val TwoPaneWidth = 900.dp
private val TwoPaneContentWidth = 1360.dp

private enum class EqDialog { Save, Share, Reset, Delete }

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel, onImportExport: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    val success = state as? EqualizerUiState.Success
    var dialog by rememberSaveable { mutableStateOf<EqDialog?>(null) }
    PageScaffold(
        maxWidth = if (LocalPaneWidth.current >= TwoPaneWidth) TwoPaneContentWidth else ReadingWidth,
        title = stringResource(R.string.equalizer),
        subtitle = success?.currentPreset?.name,
        floatingActionButton = {
            if (success != null) {
                EqualizerMenu(
                    canDelete = success.currentPreset.isUserDefined,
                    onDialog = { dialog = it },
                    onImportExport = onImportExport
                )
            }
        }
    ) { inner ->
        when (val current = state) {
            is EqualizerUiState.Loading -> LoadingState(Modifier.padding(inner))
            is EqualizerUiState.Error ->
                ErrorState(current.message, viewModel::loadEqualizer, Modifier.padding(inner))
            is EqualizerUiState.Success -> EqualizerContent(current, viewModel, inner)
        }
    }
    if (success != null) {
        EqualizerDialogs(dialog, success, viewModel) { dialog = null }
    }
}

@Composable
private fun EqualizerContent(
    state: EqualizerUiState.Success,
    viewModel: EqualizerViewModel,
    inner: PaddingValues
) {
    val context = LocalContext.current
    val prefs = remember { AudioEnginePreferences(context) }
    var range by remember { mutableStateOf(prefs.getEqRangePreset()) }
    val setRange = { preset: AudioEnginePreferences.EqRangePreset ->
        prefs.setExtendedEqEnabled(preset != AudioEnginePreferences.EqRangePreset.STANDARD)
        prefs.setEqRangePreset(preset)
        range = prefs.getEqRangePreset()
    }
    val coloredLabels = remember { prefs.isEqColoredDbLabelsEnabled() }
    val enter = Modifier.fillMaxSize()
    if (LocalPaneWidth.current >= TwoPaneWidth) {
        val padding = pagePadding(inner, maxWidth = TwoPaneContentWidth)
        val direction = LocalLayoutDirection.current
        Row(
            enter.padding(
                start = padding.calculateStartPadding(direction),
                end = padding.calculateEndPadding(direction)
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val vertical = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding()
            )
            LazyColumn(
                modifier = Modifier.weight(1.5f).fillMaxHeight(),
                contentPadding = vertical,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "curve") {
                    ResponseCard(state, viewModel, range.maxRaw, coloredLabels, 340.dp)
                }
                item(key = "live") { LiveCard() }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    // Keeps the last card clear of the menu button.
                    bottom = padding.calculateBottomPadding() + 80.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "switch") { ProcessingCard(state, viewModel) }
                presetGrid(state, viewModel::setPreset)
                item(key = "bands") { BandModeCard(state.bandMode, viewModel::setBandMode) }
                item(key = "range") { RangeCard(range, setRange) }
            }
        }
    } else {
        val padding = pagePadding(inner, extraBottom = 80.dp)
        LazyColumn(
            modifier = enter,
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "curve") {
                ResponseCard(state, viewModel, range.maxRaw, coloredLabels, 280.dp)
            }
            item(key = "presets") { PresetStrip(state, viewModel::setPreset) }
            item(key = "switch") { ProcessingCard(state, viewModel) }
            item(key = "bands") { BandModeCard(state.bandMode, viewModel::setBandMode) }
            item(key = "range") { RangeCard(range, setRange) }
            item(key = "live") { LiveCard() }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProcessingCard(state: EqualizerUiState.Success, viewModel: EqualizerViewModel) {
    EffectCard(
        icon = Icons.Rounded.Equalizer,
        shape = MaterialShapes.Cookie12Sided,
        title = stringResource(R.string.graphic_eq_enable_title),
        summary = stringResource(R.string.eq_processing_summary),
        checked = state.graphicEqEnabled,
        onCheckedChange = viewModel::setGraphicEqEnabled
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ResponseCard(
    state: EqualizerUiState.Success,
    viewModel: EqualizerViewModel,
    maxGain: Int,
    coloredLabels: Boolean,
    height: Dp
) {
    var sliders by rememberSaveable { mutableStateOf(false) }
    val motion = MaterialTheme.motionScheme
    val flat = stringResource(R.string.dolby_preset_default)
    val editable = state.currentPreset.bandMode == state.bandMode || state.currentPreset.name == flat
    val bandLabel = stringResource(R.string.eq_band_count, state.currentPreset.bandMode.bandCount)
    DolbyCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    state.currentPreset.name,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    stringResource(
                        when {
                            !editable -> R.string.dolby_read_only
                            sliders -> R.string.eq_hint_sliders
                            else -> R.string.eq_hint_curve
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ChoiceGroup(
                options = listOf(
                    Choice(false, stringResource(R.string.dolby_geq_view_curve)),
                    Choice(true, stringResource(R.string.dolby_geq_view_sliders))
                ),
                selected = sliders,
                onSelect = { sliders = it },
                modifier = Modifier.width(188.dp),
                accent = Accent.Secondary
            )
        }
        if (!editable) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = MaterialTheme.shapes.large
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(R.string.eq_mismatch, bandLabel),
                        modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(
                        onClick = { viewModel.setBandMode(state.currentPreset.bandMode) },
                        shapes = ButtonDefaults.shapes()
                    ) { Text(bandLabel, color = MaterialTheme.colorScheme.onTertiaryContainer) }
                }
            }
        }
        AnimatedContent(
            targetState = sliders,
            transitionSpec = {
                (fadeIn(motion.defaultEffectsSpec()) +
                    scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f)) togetherWith
                    fadeOut(motion.fastEffectsSpec())
            },
            label = "view"
        ) { showSliders ->
            if (showSliders) {
                BandSliders(
                    state.bandGains, maxGain, editable && state.graphicEqEnabled,
                    viewModel::setBandGain, Modifier.fillMaxWidth().height(height)
                )
            } else {
                EqCurve(
                    bands = state.bandGains,
                    maxGain = maxGain,
                    editable = editable && state.graphicEqEnabled,
                    active = state.graphicEqEnabled,
                    onGainChange = viewModel::setBandGain,
                    modifier = Modifier.fillMaxWidth().height(height),
                    coloredLabels = coloredLabels
                )
            }
        }
    }
}

@Composable
private fun BandSliders(
    bands: List<BandGain>,
    maxGain: Int,
    enabled: Boolean,
    onGainChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier) {
        val width = maxOf(46.dp, maxWidth / bands.size.coerceAtLeast(1))
        Row(Modifier.fillMaxHeight().horizontalScroll(rememberScrollState())) {
            bands.forEachIndexed { index, band ->
                key(bands.size, maxGain, index) {
                    BandSlider(band, maxGain, enabled, Modifier.width(width).fillMaxHeight()) {
                        onGainChange(index, it)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BandSlider(
    band: BandGain,
    maxGain: Int,
    enabled: Boolean,
    modifier: Modifier,
    onGain: (Int) -> Unit
) {
    val haptics = rememberHaptics()
    val currentGain by rememberUpdatedState(onGain)
    val limit = maxGain.toFloat()
    val slider = remember { SliderState(band.gain.toFloat(), valueRange = -limit..limit) }
    val source = remember { MutableInteractionSource() }
    val description = "${formatFrequency(band.frequency)}, ${formatGain(band.gain)}"
    var reported by remember { mutableIntStateOf(band.gain) }
    slider.onValueChange = { value ->
        slider.value = value
        val gain = ((value / 5f).roundToInt() * 5).coerceIn(-maxGain, maxGain)
        if (gain != reported) {
            if (gain == 0) haptics.click() else haptics.tick()
            reported = gain
            currentGain(gain)
        }
    }
    LaunchedEffect(band.gain) {
        // A new preset moves the sliders; the value the finger just set must not pull it back.
        if (band.gain != reported) {
            reported = band.gain
            slider.value = band.gain.toFloat().coerceIn(-limit, limit)
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "%+.1f".format(band.gain / 10f).takeIf { band.gain != 0 } ?: "0",
            style = MaterialTheme.typography.labelMediumEmphasized,
            color = if (band.gain == 0) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            },
            maxLines = 1
        )
        VerticalSlider(
            state = slider,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
                .semantics { contentDescription = description },
            enabled = enabled,
            reverseDirection = true,
            interactionSource = source,
            thumb = {
                SliderDefaults.Thumb(
                    interactionSource = source,
                    sliderState = slider,
                    enabled = enabled,
                    thumbSize = DpSize(32.dp, 4.dp)
                )
            },
            track = {
                SliderDefaults.CenteredTrack(
                    sliderState = slider,
                    modifier = Modifier.width(20.dp),
                    enabled = enabled,
                    trackCornerSize = 8.dp
                )
            }
        )
        Text(
            formatFrequency(band.frequency),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun EqualizerPreset.sameAs(other: EqualizerPreset) =
    name == other.name && isUserDefined == other.isUserDefined && bandMode == other.bandMode

@Composable
private fun PresetStrip(state: EqualizerUiState.Success, onSelect: (EqualizerPreset) -> Unit) {
    val start = state.presets.indexOfFirst { it.sameAs(state.currentPreset) }.coerceAtLeast(0)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = start)
    Column {
        SectionTitle(stringResource(R.string.dolby_geq_preset))
        LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.presets) { preset ->
                PresetCard(
                    preset, preset.sameAs(state.currentPreset),
                    Modifier.width(148.dp)
                ) { onSelect(preset) }
            }
        }
    }
}

private fun LazyListScope.presetGrid(
    state: EqualizerUiState.Success,
    onSelect: (EqualizerPreset) -> Unit
) {
    item(key = "presets") { SectionTitle(stringResource(R.string.dolby_geq_preset)) }
    items(state.presets.chunked(3)) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { preset ->
                PresetCard(
                    preset, preset.sameAs(state.currentPreset),
                    Modifier.weight(1f)
                ) { onSelect(preset) }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PresetCard(
    preset: EqualizerPreset,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val corner by animateDpAsState(
        if (selected) 36.dp else 20.dp,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "corner"
    )
    val container by animateColorAsState(
        if (selected) colors.primaryContainer else colors.surfaceBright,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "container"
    )
    Surface(
        selected = selected,
        onClick = {
            haptics.click()
            onClick()
        },
        modifier = modifier,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniCurve(
                preset.bandGains.map { it.gain },
                Modifier.fillMaxWidth().height(44.dp),
                color = if (selected) colors.primary else colors.secondary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    preset.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (preset.isUserDefined) {
                    Icon(
                        Icons.Rounded.Person,
                        contentDescription = stringResource(R.string.your_custom_presets),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingCard(title: String, description: String, content: @Composable () -> Unit) {
    DolbyCard {
        Column {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        content()
    }
}

@Composable
private fun BandModeCard(mode: BandMode, onMode: (BandMode) -> Unit) {
    SettingCard(
        stringResource(R.string.band_configuration),
        stringResource(R.string.choose_equalizer_precision)
    ) {
        ChoiceGroup(
            options = BandMode.entries.map { Choice(it, it.bandCount.toString()) },
            selected = mode,
            onSelect = onMode
        )
    }
}

@Composable
private fun RangeCard(
    range: AudioEnginePreferences.EqRangePreset,
    onRange: (AudioEnginePreferences.EqRangePreset) -> Unit
) {
    SettingCard(
        stringResource(R.string.eq_limits_section),
        stringResource(
            when (range) {
                AudioEnginePreferences.EqRangePreset.STANDARD -> R.string.eq_range_standard
                AudioEnginePreferences.EqRangePreset.EXTENDED -> R.string.eq_range_extended
                AudioEnginePreferences.EqRangePreset.EXTREME -> R.string.eq_range_extreme
            }
        )
    ) {
        ChoiceGroup(
            options = AudioEnginePreferences.EqRangePreset.entries.map {
                Choice(it, "±${it.maxRaw / 10} dB")
            },
            selected = range,
            onSelect = onRange,
            accent = Accent.Tertiary
        )
    }
}

@Composable
private fun LiveCard() {
    SettingCard(
        stringResource(R.string.eq_visualizer_title),
        stringResource(R.string.eq_visualizer_desc)
    ) {
        LiveBars(Modifier.fillMaxWidth().height(96.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EqualizerMenu(
    canDelete: Boolean,
    onDialog: (EqDialog) -> Unit,
    onImportExport: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val label = stringResource(R.string.more_options)
    BackHandler(expanded) { expanded = false }
    FloatingActionButtonMenu(
        expanded = expanded,
        // The menu brings its own margin of 16 dp at the end and at the bottom.
        modifier = Modifier
            .offset(x = 16.dp, y = 16.dp)
            .padding(bottom = LocalBottomSpace.current),
        button = {
            ToggleFloatingActionButton(
                checked = expanded,
                onCheckedChange = {
                    haptics.click()
                    expanded = it
                },
                modifier = Modifier.semantics { contentDescription = label }
            ) {
                val open by remember { derivedStateOf { checkedProgress > 0.5f } }
                Icon(
                    if (open) Icons.Rounded.Close else Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = with(ToggleFloatingActionButtonDefaults) {
                        Modifier.animateIcon({ checkedProgress })
                    }
                )
            }
        }
    ) {
        val run = { action: () -> Unit ->
            expanded = false
            action()
        }
        if (canDelete) {
            FloatingActionButtonMenuItem(
                onClick = { run { onDialog(EqDialog.Delete) } },
                icon = { Icon(Icons.Rounded.Delete, null) },
                text = { Text(stringResource(R.string.dolby_geq_delete_preset)) },
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        }
        FloatingActionButtonMenuItem(
            onClick = { run { onDialog(EqDialog.Reset) } },
            icon = { Icon(Icons.Rounded.RestartAlt, null) },
            text = { Text(stringResource(R.string.dolby_geq_reset_gains)) }
        )
        FloatingActionButtonMenuItem(
            onClick = { run(onImportExport) },
            icon = { Icon(Icons.Rounded.SwapVert, null) },
            text = { Text(stringResource(R.string.import_export_presets)) }
        )
        FloatingActionButtonMenuItem(
            onClick = { run { onDialog(EqDialog.Share) } },
            icon = { Icon(Icons.Rounded.Share, null) },
            text = { Text(stringResource(R.string.eq_share_code)) }
        )
        FloatingActionButtonMenuItem(
            onClick = { run { onDialog(EqDialog.Save) } },
            icon = { Icon(Icons.Rounded.Save, null) },
            text = { Text(stringResource(R.string.dolby_geq_new_preset)) }
        )
    }
}

@Composable
private fun EqualizerDialogs(
    dialog: EqDialog?,
    state: EqualizerUiState.Success,
    viewModel: EqualizerViewModel,
    onDismiss: () -> Unit
) {
    when (dialog) {
        null -> Unit
        EqDialog.Save -> NameDialog(
            icon = Icons.Rounded.Save,
            title = stringResource(R.string.dolby_geq_new_preset),
            label = stringResource(R.string.dolby_geq_preset_name),
            confirmLabel = stringResource(R.string.save),
            onConfirm = viewModel::savePreset,
            onDismiss = onDismiss
        )
        EqDialog.Share -> ShareCodeDialog(
            EqualizerPreset(
                name = state.currentPreset.name,
                bandGains = state.bandGains,
                isUserDefined = true,
                bandMode = state.bandMode
            ),
            onDismiss
        )
        EqDialog.Reset -> ConfirmDialog(
            icon = Icons.Rounded.RestartAlt,
            title = stringResource(R.string.dolby_geq_reset_gains),
            text = stringResource(R.string.dolby_geq_reset_gains_prompt),
            confirmLabel = stringResource(R.string.action_reset),
            onConfirm = viewModel::resetGains,
            onDismiss = onDismiss,
            destructive = true
        )
        EqDialog.Delete -> ConfirmDialog(
            icon = Icons.Rounded.Delete,
            title = stringResource(R.string.dolby_geq_delete_preset),
            text = stringResource(R.string.dolby_geq_delete_preset_prompt),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = { viewModel.deletePreset(state.currentPreset) },
            onDismiss = onDismiss,
            destructive = true
        )
    }
}
