/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.lunaris.dolby.R

/** Width of the area the current screen is drawn in (without the navigation rail). */
val LocalPaneWidth = compositionLocalOf { 400.dp }

/** Space at the bottom that the system bar and the floating toolbar cover. */
val LocalBottomSpace = compositionLocalOf { 0.dp }

val PageMargin = 16.dp

/** Widest column for pages that are read from top to bottom. */
val ReadingWidth = 720.dp

/** Widest content for pages that put their cards in several columns. */
val GridWidth = 1120.dp

/**
 * Padding for scrolling content: keeps it clear of the bars and centred in a column that is not
 * wider than [maxWidth].
 */
@Composable
fun pagePadding(inner: PaddingValues, maxWidth: Dp = ReadingWidth, extraBottom: Dp = 0.dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    val side = sideMargin(maxWidth)
    return PaddingValues(
        start = side + inner.calculateStartPadding(direction),
        end = side + inner.calculateEndPadding(direction),
        top = inner.calculateTopPadding() + 8.dp,
        bottom = LocalBottomSpace.current + 24.dp + extraBottom
    )
}

@Composable
private fun sideMargin(maxWidth: Dp): Dp =
    maxOf(PageMargin, (LocalPaneWidth.current - maxWidth) / 2)

/** [maxWidth] is the width that the page gives to [pagePadding]: the title lines up with it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PageScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    maxWidth: Dp = ReadingWidth,
    onBack: (() -> Unit)? = null,
    snackbarHostState: SnackbarHostState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val barModifier = Modifier.padding(horizontal = sideMargin(maxWidth) - PageMargin)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
    )
    val subtitleContent: (@Composable () -> Unit)? = subtitle?.let {
        { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            snackbarHostState?.let {
                SnackbarHost(it, Modifier.padding(bottom = LocalBottomSpace.current))
            }
        },
        floatingActionButton = floatingActionButton,
        topBar = {
            if (onBack == null) {
                LargeFlexibleTopAppBar(
                    modifier = barModifier,
                    title = {
                        Text(
                            title,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    subtitle = subtitleContent,
                    actions = actions,
                    colors = colors,
                    scrollBehavior = scrollBehavior
                )
            } else {
                MediumFlexibleTopAppBar(
                    modifier = barModifier,
                    title = {
                        Text(
                            title,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    subtitle = subtitleContent,
                    navigationIcon = { BackButton(onBack) },
                    actions = actions,
                    colors = colors,
                    scrollBehavior = scrollBehavior
                )
            }
        },
        content = content
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BackButton(onBack: () -> Unit) {
    ActionIcon(
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        description = stringResource(R.string.back),
        onClick = onBack,
        modifier = Modifier.padding(horizontal = 8.dp)
    )
}

/** Tonal icon button that changes its shape while it is pressed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActionIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier,
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Icon(icon, contentDescription = description)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingState(modifier: Modifier = Modifier, text: String = stringResource(R.string.loading)) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        ContainedLoadingIndicator(Modifier.size(96.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    MessageState(
        icon = Icons.Rounded.ErrorOutline,
        title = message,
        modifier = modifier,
        error = true
    ) {
        Button(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.app_profiles_retry))
        }
    }
}

/** Full-page message with a large shape, for empty lists and errors. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MessageState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    error: Boolean = false,
    action: @Composable () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ShapedIcon(
                icon = icon,
                shape = if (error) MaterialShapes.Burst else MaterialShapes.Cookie7Sided,
                size = 128.dp,
                container = if (error) colors.errorContainer else colors.tertiaryContainer,
                content = if (error) colors.onErrorContainer else colors.onTertiaryContainer,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                textAlign = TextAlign.Center
            )
            description?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            action()
        }
    }
}
