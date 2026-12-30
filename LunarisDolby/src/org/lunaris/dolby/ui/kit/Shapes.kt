/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/** A shape somewhere between two Material shapes. */
class MorphShape(
    private val morph: Morph,
    private val progress: Float,
    private val rotation: Float = 0f
) : Shape {
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = morph.toPath(progress)
        val matrix = Matrix()
        matrix.translate(size.width / 2f, size.height / 2f)
        matrix.rotateZ(rotation)
        matrix.scale(size.width, size.height)
        matrix.translate(-0.5f, -0.5f)
        path.transform(matrix)
        val center = path.getBounds().center
        path.translate(Offset(size.width / 2f - center.x, size.height / 2f - center.y))
        return Outline.Generic(path)
    }
}

/** Which of the three accent colours of the theme an element uses. */
@Immutable
enum class Accent {
    Primary, Secondary, Tertiary;

    val color: Color
        @Composable get() = when (this) {
            Primary -> MaterialTheme.colorScheme.primary
            Secondary -> MaterialTheme.colorScheme.secondary
            Tertiary -> MaterialTheme.colorScheme.tertiary
        }

    val container: Color
        @Composable get() = when (this) {
            Primary -> MaterialTheme.colorScheme.primaryContainer
            Secondary -> MaterialTheme.colorScheme.secondaryContainer
            Tertiary -> MaterialTheme.colorScheme.tertiaryContainer
        }

    val onContainer: Color
        @Composable get() = when (this) {
            Primary -> MaterialTheme.colorScheme.onPrimaryContainer
            Secondary -> MaterialTheme.colorScheme.onSecondaryContainer
            Tertiary -> MaterialTheme.colorScheme.onTertiaryContainer
        }
}

/**
 * An icon on a Material shape. While [active] is false the shape is a plain circle in a neutral
 * colour, and it morphs into [shape] when it becomes active.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShapedIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    shape: RoundedPolygon = MaterialShapes.Cookie9Sided,
    active: Boolean = true,
    size: Dp = 48.dp,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    inactiveContainer: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    inactiveContent: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val morph = remember(shape) { Morph(MaterialShapes.Circle, shape) }
    val progress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "shape"
    )
    val background by animateColorAsState(
        targetValue = if (active) container else inactiveContainer,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "container"
    )
    val foreground by animateColorAsState(
        targetValue = if (active) content else inactiveContent,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "content"
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(MorphShape(morph, progress))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(size * 0.5f),
            tint = foreground
        )
    }
}
