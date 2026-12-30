/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.ui.kit.LocalBottomSpace
import org.lunaris.dolby.ui.kit.LocalPaneWidth
import org.lunaris.dolby.ui.kit.rememberHaptics
import org.lunaris.dolby.ui.theme.DolbyAppearanceState
import org.lunaris.dolby.ui.viewmodel.AppProfileViewModel
import org.lunaris.dolby.ui.viewmodel.AutomationSettingsViewModel
import org.lunaris.dolby.ui.viewmodel.CustomPresetViewModel
import org.lunaris.dolby.ui.viewmodel.DeviceMemoryViewModel
import org.lunaris.dolby.ui.viewmodel.DolbyViewModel
import org.lunaris.dolby.ui.viewmodel.EqualizerViewModel
import org.lunaris.dolby.ui.viewmodel.ScheduledProfileViewModel
import org.lunaris.dolby.ui.viewmodel.dolbyAndroidViewModel

sealed class Screen(val route: String) {
    object Home : Screen("settings")
    object Equalizer : Screen("equalizer")
    object Sound : Screen("advanced")
    object Tools : Screen("tools")
    object AppProfiles : Screen("app_profiles")
    object DeviceMemory : Screen("device_memory")
    object CustomPresets : Screen("custom_presets")
    object Schedules : Screen("scheduled_profiles")
    object ImportExport : Screen("import_export")
    object Automation : Screen("automation_settings")
    object BluetoothRules : Screen("bluetooth_rules")
    object History : Screen("profile_history")

    companion object {
        // Has to stay lazy. When one of the objects above is used first, its class is still being
        // initialised while this companion runs, and an eager set would contain a null.
        val allRoutes: Set<String> by lazy {
            setOf(
                Home, Equalizer, Sound, Tools, AppProfiles, DeviceMemory, CustomPresets,
                Schedules, ImportExport, Automation, BluetoothRules, History
            ).map { it.route }.toSet()
        }
    }
}

private class TopDestination(
    val screen: Screen,
    val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

private val topDestinations by lazy {
    listOf(
        TopDestination(Screen.Home, R.string.home, Icons.Outlined.Home, Icons.Rounded.Home),
        TopDestination(
            Screen.Equalizer, R.string.equalizer,
            Icons.Outlined.Equalizer, Icons.Rounded.Equalizer
        ),
        TopDestination(Screen.Sound, R.string.nav_sound, Icons.Outlined.Tune, Icons.Rounded.Tune),
        TopDestination(
            Screen.Tools, R.string.nav_tools, Icons.Outlined.Widgets, Icons.Rounded.Widgets
        )
    )
}

private val CompactWidth = 600.dp
private val RailWidth = 96.dp
private val ToolbarSpace = 88.dp

fun NavHostController.openTop(route: String) {
    navigate(route) {
        popUpTo(Screen.Home.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

fun NavHostController.openPage(route: String) {
    navigate(route) { launchSingleTop = true }
}

@Composable
fun DolbyApp(
    dolbyViewModel: DolbyViewModel,
    equalizerViewModel: EqualizerViewModel,
    startRoute: String? = null
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val revision by DolbyAppearanceState.revision.collectAsState()
    val simpleMode = remember(revision) {
        context.getSharedPreferences("dolby_prefs", Context.MODE_PRIVATE)
            .getBoolean(DolbyConstants.PREF_SIMPLE_UI_MODE, false)
    }
    val destinations = topDestinations.filter { !simpleMode || it.screen != Screen.Sound }
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Screen.Home.route

    // Saved, so that turning the screen does not open the requested page again.
    var openedRoute by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(startRoute) {
        if (startRoute == openedRoute) return@LaunchedEffect
        // The graph is set when the pane is laid out, which can be after this effect starts.
        navController.currentBackStackEntryFlow.first()
        openedRoute = startRoute
        if (startRoute != null && startRoute != Screen.Home.route &&
            startRoute in Screen.allRoutes
        ) {
            if (topDestinations.any { it.screen.route == startRoute }) {
                navController.openTop(startRoute)
            } else {
                navController.openPage(startRoute)
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        val systemBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val isTop = topDestinations.any { it.screen.route == route }
        if (maxWidth < CompactWidth) {
            CompositionLocalProvider(
                LocalPaneWidth provides maxWidth,
                LocalBottomSpace provides systemBar + if (isTop) ToolbarSpace else 0.dp
            ) {
                DolbyNavHost(navController, dolbyViewModel, equalizerViewModel)
            }
            BottomToolbar(
                visible = isTop,
                destinations = destinations,
                currentRoute = route,
                onSelect = navController::openTop,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = systemBar + 12.dp)
            )
        } else {
            val total = maxWidth
            Row(Modifier.fillMaxSize()) {
                SideRail(destinations, if (isTop) route else Screen.Tools.route) {
                    navController.openTop(it)
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                    CompositionLocalProvider(
                        // Measured against the collapsed rail, so that opening the rail
                        // does not switch the layout of the page.
                        LocalPaneWidth provides minOf(maxWidth, total - RailWidth),
                        LocalBottomSpace provides systemBar
                    ) {
                        DolbyNavHost(navController, dolbyViewModel, equalizerViewModel)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomToolbar(
    visible: Boolean,
    destinations: List<TopDestination>,
    currentRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = MaterialTheme.motionScheme
    val haptics = rememberHaptics()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(motion.defaultSpatialSpec()) { it * 2 } +
            fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.defaultSpatialSpec()) { it * 2 } +
            fadeOut(motion.fastEffectsSpec())
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
            expandedShadowElevation = 3.dp
        ) {
            destinations.forEach { destination ->
                val selected = destination.screen.route == currentRoute
                ToggleButton(
                    checked = selected,
                    onCheckedChange = {
                        if (!selected) {
                            haptics.click()
                            onSelect(destination.screen.route)
                        }
                    },
                    modifier = Modifier.height(48.dp),
                    colors = ToggleButtonDefaults.toggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        if (selected) destination.selectedIcon else destination.icon,
                        contentDescription = stringResource(destination.label)
                    )
                    AnimatedVisibility(selected) {
                        Text(
                            stringResource(destination.label),
                            modifier = Modifier.padding(start = 8.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SideRail(
    destinations: List<TopDestination>,
    currentRoute: String,
    onSelect: (String) -> Unit
) {
    val state = rememberWideNavigationRailState(WideNavigationRailValue.Collapsed)
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val expanded = state.targetValue == WideNavigationRailValue.Expanded
    WideNavigationRail(
        state = state,
        colors = WideNavigationRailDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        arrangement = Arrangement.Center,
        header = {
            IconButton(
                onClick = { scope.launch { state.toggle() } },
                modifier = Modifier.padding(start = 24.dp)
            ) {
                Icon(
                    if (expanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                    contentDescription = stringResource(
                        if (expanded) R.string.nav_collapse else R.string.nav_expand
                    )
                )
            }
        }
    ) {
        destinations.forEach { destination ->
            val selected = destination.screen.route == currentRoute
            WideNavigationRailItem(
                selected = selected,
                onClick = {
                    haptics.click()
                    onSelect(destination.screen.route)
                },
                icon = {
                    Icon(
                        if (selected) destination.selectedIcon else destination.icon,
                        contentDescription = null
                    )
                },
                label = { Text(stringResource(destination.label)) },
                railExpanded = expanded
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DolbyNavHost(
    navController: NavHostController,
    dolbyViewModel: DolbyViewModel,
    equalizerViewModel: EqualizerViewModel
) {
    val motion = MaterialTheme.motionScheme
    val back: () -> Unit = { navController.popBackStack() }
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
            fadeIn(motion.defaultEffectsSpec()) +
                scaleIn(motion.defaultSpatialSpec(), initialScale = 0.94f)
        },
        exitTransition = { fadeOut(motion.fastEffectsSpec()) },
        popEnterTransition = {
            fadeIn(motion.defaultEffectsSpec()) +
                scaleIn(motion.defaultSpatialSpec(), initialScale = 1.04f)
        },
        popExitTransition = {
            fadeOut(motion.fastEffectsSpec()) +
                scaleOut(motion.defaultSpatialSpec(), targetScale = 0.94f)
        }
    ) {
        composable(Screen.Home.route) {
            HomeScreen(dolbyViewModel, equalizerViewModel, navController)
        }
        composable(Screen.Equalizer.route) {
            LaunchedEffect(Unit) { equalizerViewModel.loadEqualizer() }
            EqualizerScreen(equalizerViewModel) {
                navController.openPage(Screen.ImportExport.route)
            }
        }
        composable(Screen.Sound.route) { SoundScreen(dolbyViewModel) }
        composable(Screen.Tools.route) { ToolsScreen(navController::openPage) }
        composable(Screen.AppProfiles.route) {
            AppProfilesScreen(dolbyAndroidViewModel<AppProfileViewModel>(), back)
        }
        composable(Screen.DeviceMemory.route) {
            DeviceMemoryScreen(dolbyAndroidViewModel<DeviceMemoryViewModel>(), back)
        }
        composable(Screen.CustomPresets.route) {
            PresetsScreen(
                viewModel = dolbyAndroidViewModel<CustomPresetViewModel>(),
                onApplied = {
                    dolbyViewModel.loadSettings()
                    equalizerViewModel.loadEqualizer()
                },
                onBack = back
            )
        }
        composable(Screen.Schedules.route) {
            SchedulesScreen(dolbyAndroidViewModel<ScheduledProfileViewModel>(), back)
        }
        composable(Screen.ImportExport.route) {
            LaunchedEffect(Unit) { equalizerViewModel.loadEqualizer() }
            ImportExportScreen(equalizerViewModel, dolbyViewModel, back)
        }
        composable(Screen.Automation.route) {
            AutomationScreen(dolbyAndroidViewModel<AutomationSettingsViewModel>(), back)
        }
        composable(Screen.BluetoothRules.route) { BluetoothRulesScreen(back) }
        composable(Screen.History.route) { HistoryScreen(back) }
    }
}
