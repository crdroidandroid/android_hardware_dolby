/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import org.lunaris.dolby.DolbyConstants

/**
 * The font the ROM uses for its own headlines or body text, so that the font picker of the
 * system also changes this app. Falls back to the default font.
 */
private fun systemFontFamily(configName: String): FontFamily {
    val name = try {
        val res = Resources.getSystem()
        val id = res.getIdentifier(configName, "string", "android")
        if (id != 0) res.getString(id) else ""
    } catch (_: Exception) {
        ""
    }
    if (name.isBlank()) return FontFamily.Default
    val family = DeviceFontFamilyName(name)
    return FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
            .map { Font(family, weight = it) }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun dolbyTypography(): Typography {
    val headline = systemFontFamily("config_headlineFontFamily")
    val body = systemFontFamily("config_bodyFontFamily")
    fun TextStyle.head() = copy(fontFamily = headline)
    fun TextStyle.body() = copy(fontFamily = body)
    // Headlines carry the page: heavier than the default emphasis of Material.
    fun TextStyle.strong() = copy(fontFamily = headline, fontWeight = FontWeight.Bold)
    return with(Typography()) {
        copy(
            displayLarge = displayLarge.head(),
            displayMedium = displayMedium.head(),
            displaySmall = displaySmall.head(),
            headlineLarge = headlineLarge.head(),
            headlineMedium = headlineMedium.head(),
            headlineSmall = headlineSmall.head(),
            titleLarge = titleLarge.head(),
            titleMedium = titleMedium.head(),
            titleSmall = titleSmall.head(),
            bodyLarge = bodyLarge.body(),
            bodyMedium = bodyMedium.body(),
            bodySmall = bodySmall.body(),
            labelLarge = labelLarge.body(),
            labelMedium = labelMedium.body(),
            labelSmall = labelSmall.body(),
            displayLargeEmphasized = displayLargeEmphasized.strong(),
            displayMediumEmphasized = displayMediumEmphasized.strong(),
            displaySmallEmphasized = displaySmallEmphasized.strong(),
            headlineLargeEmphasized = headlineLargeEmphasized.strong(),
            headlineMediumEmphasized = headlineMediumEmphasized.strong(),
            headlineSmallEmphasized = headlineSmallEmphasized.strong(),
            titleLargeEmphasized = titleLargeEmphasized.strong(),
            titleMediumEmphasized = titleMediumEmphasized.head(),
            titleSmallEmphasized = titleSmallEmphasized.head(),
            bodyLargeEmphasized = bodyLargeEmphasized.body(),
            bodyMediumEmphasized = bodyMediumEmphasized.body(),
            bodySmallEmphasized = bodySmallEmphasized.body(),
            labelLargeEmphasized = labelLargeEmphasized.body(),
            labelMediumEmphasized = labelMediumEmphasized.body(),
            labelSmallEmphasized = labelSmallEmphasized.body()
        )
    }
}

/** Pure black backgrounds; cards keep a little of the scheme's tone so they stay visible. */
private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Color.Black,
    surfaceContainerHigh = surfaceContainerLow,
    surfaceContainerHighest = surfaceContainer,
    surfaceBright = surfaceContainerLow
)

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DolbyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("dolby_prefs", Context.MODE_PRIVATE)
    }
    val revision by DolbyAppearanceState.revision.collectAsState()
    val amoled = remember(revision) { prefs.getBoolean(DolbyConstants.PREF_AMOLED_THEME, false) }
    val useDynamic = remember(revision) {
        dynamicColor && prefs.getBoolean(DolbyConstants.PREF_DYNAMIC_COLOR, true)
    }

    val base = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        darkTheme -> darkColorScheme()
        else -> expressiveLightColorScheme()
    }
    val colorScheme = if (amoled && darkTheme) base.toAmoled() else base

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = remember { dolbyTypography() },
        content = content
    )
}
