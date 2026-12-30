/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.navigation.NavHostController
import org.lunaris.dolby.R
import org.lunaris.dolby.data.ProfileChangeHistoryManager
import org.lunaris.dolby.data.UndoOfferNotifier
import org.lunaris.dolby.domain.models.ActiveAudioDevice
import org.lunaris.dolby.domain.models.DolbyUiState
import org.lunaris.dolby.domain.models.EqualizerUiState
import org.lunaris.dolby.domain.models.ProfileSettings
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.Choice
import org.lunaris.dolby.ui.kit.ChoiceGroup
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.ErrorState
import org.lunaris.dolby.ui.kit.GridWidth
import org.lunaris.dolby.ui.kit.LoadingState
import org.lunaris.dolby.ui.kit.LocalPaneWidth
import org.lunaris.dolby.ui.kit.MiniCurve
import org.lunaris.dolby.ui.kit.MorphShape
import org.lunaris.dolby.ui.kit.NotificationAccessCard
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.Pill
import org.lunaris.dolby.ui.kit.ProfileUi
import org.lunaris.dolby.ui.kit.SectionTitle
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.hasNotificationAccess
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.label
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.rememberHaptics
import org.lunaris.dolby.ui.kit.rememberProfiles
import org.lunaris.dolby.ui.viewmodel.DolbyViewModel
import org.lunaris.dolby.ui.viewmodel.EqualizerViewModel

@Composable
fun HomeScreen(
    viewModel: DolbyViewModel,
    equalizerViewModel: EqualizerViewModel,
    navController: NavHostController
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var showReset by rememberSaveable { mutableStateOf(false) }
    var showCredits by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.userMessages.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(viewModel) {
        UndoOfferNotifier.offers.collect { offer ->
            val result = snackbar.showSnackbar(
                message = context.getString(R.string.undo_snackbar_message, offer.detail),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                val previous = ProfileChangeHistoryManager(context).consumeUndoProfile()
                viewModel.setProfile(previous ?: offer.previousProfileId)
            }
        }
    }

    val success = state as? DolbyUiState.Success
    PageScaffold(
        maxWidth = GridWidth,
        title = stringResource(R.string.dolby_title),
        subtitle = success?.activeAudioDevice?.label(context),
        snackbarHostState = snackbar,
        actions = {
            ActionIcon(
                icon = Icons.Rounded.Search,
                description = stringResource(R.string.search_features),
                onClick = { showSearch = true }
            )
            HomeMenu(onReset = { showReset = true }, onCredits = { showCredits = true })
        }
    ) { inner ->
        when (val current = state) {
            is DolbyUiState.Loading -> LoadingState(Modifier.padding(inner))
            is DolbyUiState.Error ->
                ErrorState(current.message, viewModel::loadSettings, Modifier.padding(inner))
            is DolbyUiState.Success -> Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(pagePadding(inner, maxWidth = GridWidth))
            ) {
                HomeContent(current, viewModel, equalizerViewModel, navController)
            }
        }
    }

    if (showSearch) {
        FeatureSearch(
            onDismiss = { showSearch = false },
            onOpen = { route ->
                showSearch = false
                if (route == Screen.Equalizer.route || route == Screen.Sound.route) {
                    navController.openTop(route)
                } else {
                    navController.openPage(route)
                }
            }
        )
    }
    if (showReset) {
        ConfirmDialog(
            icon = Icons.Rounded.RestartAlt,
            title = stringResource(R.string.dolby_reset_all),
            text = stringResource(R.string.dolby_reset_all_message),
            confirmLabel = stringResource(R.string.action_reset),
            onConfirm = viewModel::resetAllProfiles,
            onDismiss = { showReset = false },
            destructive = true
        )
    }
    if (showCredits) CreditsSheet { showCredits = false }
}

@Composable
private fun HomeMenu(onReset: () -> Unit, onCredits: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = 8.dp)) {
        ActionIcon(
            icon = Icons.Rounded.MoreVert,
            description = stringResource(R.string.more_options),
            onClick = { open = true }
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = MaterialTheme.shapes.large
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.dolby_reset_all)) },
                leadingIcon = { Icon(Icons.Rounded.RestartAlt, null) },
                onClick = {
                    open = false
                    onReset()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.credits_title)) },
                leadingIcon = { Icon(Icons.Rounded.Info, null) },
                onClick = {
                    open = false
                    onCredits()
                }
            )
        }
    }
}

@Composable
private fun HomeContent(
    state: DolbyUiState.Success,
    viewModel: DolbyViewModel,
    equalizerViewModel: EqualizerViewModel,
    navController: NavHostController
) {
    val width = LocalPaneWidth.current
    val hero: @Composable (Modifier, Boolean) -> Unit = { modifier, horizontal ->
        HeroCard(
            enabled = state.settings.enabled,
            profile = state.settings.currentProfile,
            device = state.activeAudioDevice,
            horizontal = horizontal,
            onToggle = viewModel::setDolbyEnabled,
            onBypass = viewModel::setDolbyBypass,
            modifier = modifier
        )
    }
    val controls: @Composable ColumnScope.() -> Unit = {
        if (!hasNotificationAccess()) {
            NotificationAccessCard(Modifier.fillMaxWidth())
        }
        EnabledOnly(state.settings.enabled) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileSection(state.settings.currentProfile, viewModel::setProfile)
                if (state.settings.currentProfile != 0) {
                    IeqSection(state.profileSettings.ieqPreset, viewModel::setIeqPreset)
                }
            }
        }
        EqualizerSummary(state, equalizerViewModel) {
            navController.openTop(Screen.Equalizer.route)
        }
        SoundSummary(state.profileSettings, state.isOnSpeaker) {
            navController.openTop(Screen.Sound.route)
        }
    }
    if (width >= 840.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            hero(Modifier.weight(0.8f), false)
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = controls
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            hero(Modifier.fillMaxWidth(), width >= 560.dp)
            controls()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EnabledOnly(visible: Boolean, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
    ) { content() }
}

// ---------------------------------------------------------------------------------------------
// Hero
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroCard(
    enabled: Boolean,
    profile: Int,
    device: ActiveAudioDevice,
    horizontal: Boolean,
    onToggle: (Boolean) -> Unit,
    onBypass: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val background by animateColorAsState(
        if (enabled) colors.primaryContainer else colors.surfaceContainerHighest,
        motion.slowEffectsSpec(),
        label = "hero"
    )
    val foreground by animateColorAsState(
        if (enabled) colors.onPrimaryContainer else colors.onSurfaceVariant,
        motion.slowEffectsSpec(),
        label = "heroText"
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(40.dp),
        color = background,
        contentColor = foreground
    ) {
        Box {
            HeroBackdrop(enabled, Modifier.matchParentSize())
            if (horizontal) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    PowerButton(enabled, onToggle)
                    HeroText(enabled, profile, device, onBypass, Alignment.Start, Modifier.weight(1f))
                }
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    PowerButton(enabled, onToggle, 152.dp)
                    HeroText(
                        enabled, profile, device, onBypass,
                        Alignment.CenterHorizontally, Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/** Two large faint shapes behind the button; they turn once when Dolby is switched. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroBackdrop(enabled: Boolean, modifier: Modifier) {
    val turn by animateFloatAsState(
        if (enabled) 45f else 0f,
        MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "turn"
    )
    val color by animateColorAsState(
        if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        label = "backdrop"
    )
    val large = remember { Morph(MaterialShapes.Cookie12Sided, MaterialShapes.Cookie12Sided) }
    val small = remember { Morph(MaterialShapes.Clover8Leaf, MaterialShapes.Clover8Leaf) }
    Box(modifier) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 90.dp, y = (-100).dp)
                .requiredSize(300.dp)
                .clip(MorphShape(large, 0f, turn))
                .background(color.copy(alpha = 0.08f))
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-70).dp, y = 80.dp)
                .requiredSize(220.dp)
                .clip(MorphShape(small, 0f, -turn))
                .background(color.copy(alpha = 0.08f))
        )
    }
}

/** The main switch: a plain circle while Dolby is off, a sun-like shape while it is on. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PowerButton(enabled: Boolean, onToggle: (Boolean) -> Unit, size: Dp = 184.dp) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val progress by animateFloatAsState(
        if (enabled) 1f else 0f, motion.slowSpatialSpec(), label = "power"
    )
    val scale by animateFloatAsState(
        if (pressed) 0.9f else 1f, motion.fastSpatialSpec(), label = "press"
    )
    val container by animateColorAsState(
        if (enabled) colors.primary else colors.surfaceBright,
        motion.defaultEffectsSpec(),
        label = "powerColor"
    )
    val content by animateColorAsState(
        if (enabled) colors.onPrimary else colors.onSurfaceVariant,
        motion.defaultEffectsSpec(),
        label = "powerIcon"
    )
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.SoftBurst) }
    val label = stringResource(R.string.dolby_enable)
    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .clip(MorphShape(morph, progress, progress * 90f))
            .background(container)
            .toggleable(
                value = enabled,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.Switch,
                onValueChange = {
                    haptics.heavy()
                    onToggle(it)
                }
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.PowerSettingsNew,
            contentDescription = null,
            modifier = Modifier.size(size * 0.4f),
            tint = content
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun HeroText(
    enabled: Boolean,
    profile: Int,
    device: ActiveAudioDevice,
    onBypass: (Boolean) -> Unit,
    alignment: Alignment.Horizontal,
    modifier: Modifier
) {
    val context = LocalContext.current
    val current = rememberProfiles().firstOrNull { it.id == profile }
    val centered = alignment == Alignment.CenterHorizontally
    Column(
        modifier,
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            stringResource(if (enabled) R.string.dolby_on else R.string.dolby_off),
            style = MaterialTheme.typography.labelLargeEmphasized
        )
        Text(
            if (enabled) current?.name.orEmpty() else stringResource(R.string.home_off_title),
            style = MaterialTheme.typography.displaySmallEmphasized,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        FlowRow(
            modifier = Modifier.padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, alignment),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Pill(
                text = device.label(context),
                icon = device.category.icon,
                modifier = Modifier.height(40.dp),
                container = MaterialTheme.colorScheme.surfaceBright,
                content = MaterialTheme.colorScheme.onSurface
            )
            if (enabled) BypassButton(onBypass)
        }
    }
}

/** While held down, the sound plays without Dolby, for a quick comparison. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BypassButton(onBypass: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    val colors = MaterialTheme.colorScheme
    var held by remember { mutableStateOf(false) }
    val corner by animateDpAsState(
        if (held) 10.dp else 20.dp,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "corner"
    )
    val container by animateColorAsState(
        if (held) colors.tertiary else colors.tertiaryContainer, label = "bypass"
    )
    Row(
        Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(corner))
            .background(container)
            .pointerInput(onBypass) {
                detectTapGestures(
                    onPress = {
                        haptics.click()
                        held = true
                        onBypass(true)
                        try {
                            tryAwaitRelease()
                        } finally {
                            held = false
                            onBypass(false)
                        }
                    }
                )
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val content = if (held) colors.onTertiary else colors.onTertiaryContainer
        Icon(Icons.Rounded.Hearing, null, Modifier.size(18.dp), tint = content)
        Text(
            stringResource(
                if (held) R.string.dolby_bypass_active else R.string.dolby_bypass_hold
            ),
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = content,
            maxLines = 1
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Profiles
// ---------------------------------------------------------------------------------------------

@Composable
private fun ProfileSection(selected: Int, onSelect: (Int) -> Unit) {
    val profiles = rememberProfiles()
    val columns = if (profiles.size <= 4) profiles.size.coerceAtLeast(1) else 4
    Column {
        SectionTitle(stringResource(R.string.dolby_profile_title))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            profiles.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { profile ->
                        val isSelected = profile.id == selected
                        val weight by animateFloatAsState(
                            if (isSelected) 1.3f else 1f,
                            MaterialTheme.motionScheme.defaultSpatialSpec(),
                            label = "weight"
                        )
                        ProfileTile(
                            profile = profile,
                            selected = isSelected,
                            onClick = { onSelect(profile.id) },
                            modifier = Modifier.weight(weight.coerceAtLeast(0.5f))
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProfileTile(
    profile: ProfileUi,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptics = rememberHaptics()
    val container by animateColorAsState(
        if (selected) colors.primary else colors.surfaceBright,
        motion.defaultEffectsSpec(),
        label = "tile"
    )
    val content by animateColorAsState(
        if (selected) colors.onPrimary else colors.onSurface,
        motion.defaultEffectsSpec(),
        label = "tileText"
    )
    val corner by animateDpAsState(
        if (selected) 40.dp else 24.dp, motion.defaultSpatialSpec(), label = "tileCorner"
    )
    Column(
        modifier
            .height(132.dp)
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(container)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) {
                        haptics.click()
                        onClick()
                    }
                }
            )
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        ShapedIcon(
            icon = profile.icon,
            shape = profile.shape,
            active = selected,
            size = 56.dp,
            container = colors.primaryContainer,
            content = colors.onPrimaryContainer
        )
        Text(
            profile.name,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = content,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(10.sp, 15.sp, 0.5.sp)
        )
    }
}

@Composable
private fun IeqSection(selected: Int, onSelect: (Int) -> Unit) {
    val names = stringArrayResource(R.array.dolby_ieq_entries)
    val values = stringArrayResource(R.array.dolby_ieq_values)
    Column {
        SectionTitle(stringResource(R.string.dolby_ieq))
        DolbyCard(Modifier.fillMaxWidth()) {
            ChoiceGroup(
                options = names.zip(values).mapNotNull { (name, value) ->
                    value.toIntOrNull()?.let { Choice(it, name) }
                },
                selected = selected,
                onSelect = onSelect,
                accent = Accent.Tertiary
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Summaries of the other pages
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SummaryHeader(title: String, value: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            value?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun EqualizerSummary(
    state: DolbyUiState.Success,
    equalizerViewModel: EqualizerViewModel,
    onOpen: () -> Unit
) {
    val equalizer by equalizerViewModel.uiState.collectAsState()
    LaunchedEffect(
        state.settings.currentProfile, state.settings.bandMode,
        state.currentPresetName, state.profileSettings.graphicEqEnabled
    ) {
        equalizerViewModel.loadEqualizer()
    }
    // Keep showing the last curve while the next one is loading.
    var last by remember { mutableStateOf<EqualizerUiState.Success?>(null) }
    (equalizer as? EqualizerUiState.Success)?.let { if (it != last) last = it }
    val shown = last
    val on = state.settings.enabled && shown?.graphicEqEnabled != false
    DolbyCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        SummaryHeader(
            stringResource(R.string.equalizer),
            shown?.currentPreset?.name ?: state.currentPresetName
        )
        MiniCurve(
            gains = shown?.bandGains?.map { it.gain }.orEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            color = if (on) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundSummary(
    settings: ProfileSettings,
    onSpeaker: Boolean,
    onOpen: () -> Unit
) {
    val virtualizer =
        if (onSpeaker) settings.speakerVirtualizerEnabled else settings.headphoneVirtualizerEnabled
    val active = listOfNotNull(
        R.string.dolby_bass_enhancer.takeIf { settings.bassLevel > 0 },
        R.string.dolby_mid_enhancer.takeIf { settings.midLevel > 0 },
        R.string.dolby_treble_enhancer.takeIf { settings.trebleLevel > 0 },
        R.string.dolby_dialogue_enhancer.takeIf {
            settings.profile != 0 && settings.dialogueEnhancerEnabled
        },
        (if (onSpeaker) R.string.dolby_spk_virtualizer else R.string.dolby_hp_virtualizer)
            .takeIf { settings.profile != 0 && virtualizer },
        R.string.output_boost_title.takeIf { settings.outputBoostEnabled }
    )
    DolbyCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        SummaryHeader(
            stringResource(R.string.nav_sound),
            stringResource(if (active.isEmpty()) R.string.sound_none_active else R.string.sound_active)
        )
        if (active.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                active.forEach { Pill(stringResource(it)) }
            }
        }
    }
}
