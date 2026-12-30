/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.data.AppInfo
import org.lunaris.dolby.domain.models.AppProfileUiState
import org.lunaris.dolby.service.AppProfileMonitorService
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.Choice
import org.lunaris.dolby.ui.kit.ChoiceGroup
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.EffectCard
import org.lunaris.dolby.ui.kit.ErrorState
import org.lunaris.dolby.ui.kit.ListRow
import org.lunaris.dolby.ui.kit.LoadingState
import org.lunaris.dolby.ui.kit.MessageState
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.Pill
import org.lunaris.dolby.ui.kit.PlainSwitch
import org.lunaris.dolby.ui.kit.SearchField
import org.lunaris.dolby.ui.kit.SectionTitle
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.hasUsageAccess
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.profileName
import org.lunaris.dolby.ui.kit.rememberHaptics
import org.lunaris.dolby.ui.kit.rememberOnResume
import org.lunaris.dolby.ui.kit.rememberProfiles
import org.lunaris.dolby.ui.kit.startSettings
import org.lunaris.dolby.ui.viewmodel.AppProfileViewModel

const val PREF_APP_MONITORING = "app_profile_monitoring_enabled"
private const val PREF_HEADPHONE_ONLY = "app_profile_headphone_only"
private const val PREF_SHOW_TOASTS = "app_profile_show_toasts"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppProfilesScreen(viewModel: AppProfileViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var clearAll by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AppInfo?>(null) }
    val success = state as? AppProfileUiState.Success
    PageScaffold(
        title = stringResource(R.string.app_profiles_title),
        onBack = onBack,
        actions = {
            if (success?.appsWithProfiles?.isNotEmpty() == true) {
                ActionIcon(
                    Icons.Rounded.DeleteSweep,
                    stringResource(R.string.app_profiles_clear_all),
                    { clearAll = true }
                )
            }
            ActionIcon(
                Icons.Rounded.Refresh,
                stringResource(R.string.refresh),
                viewModel::loadApps,
                Modifier.padding(end = 8.dp)
            )
        }
    ) { inner ->
        val apps = remember(success, query) {
            success?.apps.orEmpty()
                .filter {
                    query.isBlank() || it.appName.contains(query.trim(), ignoreCase = true) ||
                        it.packageName.contains(query.trim(), ignoreCase = true)
                }
                .partition { it.assignedProfile >= 0 }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(inner),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            item(key = "settings") { MonitoringSettings() }
            item(key = "search") {
                SearchField(
                    query, { query = it },
                    stringResource(R.string.app_profiles_search_placeholder),
                    Modifier.padding(vertical = 16.dp)
                )
            }
            when (val current = state) {
                is AppProfileUiState.Loading -> item(key = "loading") {
                    LoadingState(
                        Modifier.fillMaxWidth().height(240.dp),
                        stringResource(R.string.app_profiles_loading)
                    )
                }
                is AppProfileUiState.Error -> item(key = "error") {
                    ErrorState(
                        current.message, viewModel::loadApps,
                        Modifier.fillMaxWidth().height(320.dp)
                    )
                }
                is AppProfileUiState.Success -> {
                    val (assigned, others) = apps
                    if (assigned.isEmpty() && others.isEmpty()) {
                        item(key = "empty") {
                            MessageState(
                                Icons.Rounded.SearchOff,
                                stringResource(R.string.app_profiles_no_apps_found),
                                Modifier.fillMaxWidth().height(280.dp)
                            )
                        }
                    }
                    appSection(R.string.app_profiles_section_assigned, assigned) { editing = it }
                    appSection(R.string.app_profiles_section_all, others) { editing = it }
                }
            }
        }
    }
    editing?.let { app ->
        AppProfileSheet(
            app = app,
            onSelect = { viewModel.setAppProfile(app.packageName, it) },
            onDismiss = { editing = null }
        )
    }
    if (clearAll) {
        ConfirmDialog(
            icon = Icons.Rounded.DeleteSweep,
            title = stringResource(R.string.app_profiles_clear_all),
            text = stringResource(R.string.app_profiles_clear_all_message),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = viewModel::clearAllAppProfiles,
            onDismiss = { clearAll = false },
            destructive = true
        )
    }
}

private fun LazyListScope.appSection(title: Int, apps: List<AppInfo>, onClick: (AppInfo) -> Unit) {
    if (apps.isEmpty()) return
    item(key = "title$title") { SectionTitle(stringResource(title)) }
    itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
        ListRow(
            title = app.appName,
            index = index,
            count = apps.size,
            onClick = { onClick(app) },
            modifier = Modifier.animateItem(),
            supporting = app.packageName,
            leading = { AppIcon(app) },
            trailing = {
                if (app.assignedProfile >= 0) Pill(profileName(app.assignedProfile))
            }
        )
    }
}

@Composable
fun AppIcon(app: AppInfo, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val image = remember(app.packageName, pixels) {
        runCatching { app.icon?.toBitmap(pixels, pixels)?.asImageBitmap() }.getOrNull()
    }
    if (image != null) {
        Image(image, contentDescription = null, modifier = modifier.size(size))
    } else {
        ShapedIcon(Icons.Rounded.Android, modifier, size = size)
    }
}

/** The switches that used to be on the main screen. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonitoringSettings() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dolby_prefs", Context.MODE_PRIVATE) }
    val usageAccess = rememberOnResume { context.hasUsageAccess() }
    var enabled by remember { mutableStateOf(prefs.getBoolean(PREF_APP_MONITORING, false)) }
    var headphoneOnly by remember { mutableStateOf(prefs.getBoolean(PREF_HEADPHONE_ONLY, false)) }
    var showToasts by remember { mutableStateOf(prefs.getBoolean(PREF_SHOW_TOASTS, true)) }
    var askPermission by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EffectCard(
            icon = Icons.Rounded.Apps,
            shape = MaterialShapes.Clover4Leaf,
            accent = Accent.Tertiary,
            title = stringResource(R.string.app_profiles_auto_switch),
            summary = stringResource(R.string.app_profiles_desc),
            checked = enabled,
            onCheckedChange = { on ->
                if (on && !usageAccess) {
                    askPermission = true
                } else {
                    enabled = on
                    prefs.edit { putBoolean(PREF_APP_MONITORING, on) }
                    if (on) {
                        AppProfileMonitorService.startMonitoring(context)
                    } else {
                        AppProfileMonitorService.stopMonitoring(context)
                    }
                }
            }
        ) {
            if (!usageAccess) {
                TextButton(
                    onClick = { askPermission = true },
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(R.string.app_profiles_permission_required)) }
            }
            PlainSwitch(
                stringResource(R.string.app_profiles_headphone_only),
                stringResource(R.string.app_profiles_headphone_only_description),
                headphoneOnly
            ) {
                headphoneOnly = it
                prefs.edit { putBoolean(PREF_HEADPHONE_ONLY, it) }
            }
            PlainSwitch(
                stringResource(R.string.app_profiles_show_toasts),
                stringResource(R.string.app_profiles_show_toasts_desc),
                showToasts
            ) {
                showToasts = it
                prefs.edit { putBoolean(PREF_SHOW_TOASTS, it) }
            }
        }
        if (enabled) PriorityCard()
    }
    if (askPermission) {
        ConfirmDialog(
            icon = Icons.Rounded.Lock,
            title = stringResource(R.string.app_profiles_permission_required),
            text = stringResource(R.string.app_profiles_permission_required_details),
            confirmLabel = stringResource(R.string.app_profiles_grant_permission),
            onConfirm = { context.startSettings(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
            onDismiss = { askPermission = false }
        )
    }
}

/** Which one wins when app profiles and device memory are both on. Hidden otherwise. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PriorityCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dolby_prefs", Context.MODE_PRIVATE) }
    val both = prefs.getBoolean(PREF_APP_MONITORING, false) &&
        prefs.getBoolean(DolbyConstants.PREF_DEVICE_STATE_MEMORY, false)
    if (!both) return
    var priority by remember {
        mutableStateOf(
            prefs.getString(DolbyConstants.PREF_PROFILE_PRIORITY, null)
                ?: DolbyConstants.PROFILE_PRIORITY_DEVICE
        )
    }
    DolbyCard(modifier) {
        Column {
            Text(
                stringResource(R.string.profile_priority_title),
                style = MaterialTheme.typography.titleMediumEmphasized
            )
            Text(
                stringResource(R.string.hybrid_both_enabled_info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        ChoiceGroup(
            options = listOf(
                Choice(
                    DolbyConstants.PROFILE_PRIORITY_DEVICE,
                    stringResource(R.string.profile_priority_device)
                ),
                Choice(
                    DolbyConstants.PROFILE_PRIORITY_APP,
                    stringResource(R.string.profile_priority_app)
                )
            ),
            selected = priority,
            onSelect = {
                priority = it
                prefs.edit { putString(DolbyConstants.PREF_PROFILE_PRIORITY, it) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppProfileSheet(app: AppInfo, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    val profiles = rememberProfiles()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val choose = { profile: Int ->
        haptics.click()
        onSelect(profile)
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
        Unit
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            Row(
                Modifier.padding(start = 8.dp, end = 8.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AppIcon(app, size = 56.dp)
                Column {
                    Text(app.appName, style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        stringResource(R.string.scheduled_profiles_profile_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val count = profiles.size + 1
            ListRow(
                title = stringResource(R.string.app_profiles_default),
                index = 0,
                count = count,
                onClick = { choose(-1) },
                selected = app.assignedProfile < 0,
                leading = { ShapedIcon(Icons.Rounded.Block, active = false, size = 40.dp) }
            )
            profiles.forEachIndexed { index, profile ->
                ListRow(
                    title = profile.name,
                    index = index + 1,
                    count = count,
                    onClick = { choose(profile.id) },
                    selected = app.assignedProfile == profile.id,
                    leading = { ShapedIcon(profile.icon, shape = profile.shape, size = 40.dp) }
                )
            }
        }
    }
}
