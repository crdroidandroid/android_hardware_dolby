/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import org.lunaris.dolby.domain.models.BandGain
import kotlin.math.abs
import kotlin.math.roundToInt

/** Smooth line through [points] that never overshoots between two neighbours. */
private fun smoothPath(points: List<Offset>, path: Path = Path()): Path {
    path.rewind()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 1) return path
    val slopes = points.zipWithNext { a, b -> (b.y - a.y) / (b.x - a.x) }
    val tangents = FloatArray(points.size) { i ->
        when (i) {
            0 -> slopes.first()
            points.lastIndex -> slopes.last()
            else -> {
                val before = slopes[i - 1]
                val after = slopes[i]
                if (before * after <= 0f) 0f else 2f * before * after / (before + after)
            }
        }
    }
    for (i in 0 until points.lastIndex) {
        val a = points[i]
        val b = points[i + 1]
        val third = (b.x - a.x) / 3f
        path.cubicTo(
            a.x + third, a.y + tangents[i] * third,
            b.x - third, b.y - tangents[i + 1] * third,
            b.x, b.y
        )
    }
    return path
}

/** Small preview of an equalizer setting. */
@Composable
fun MiniCurve(
    gains: List<Int>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    range: Int = 150
) {
    Canvas(modifier) {
        if (gains.size < 2) return@Canvas
        val inset = 3.dp.toPx()
        val middle = size.height / 2f
        val step = (size.width - 2 * inset) / (gains.size - 1)
        val points = gains.mapIndexed { i, gain ->
            val part = (gain.toFloat() / range).coerceIn(-1f, 1f)
            Offset(inset + i * step, middle - part * (middle - inset))
        }
        val line = smoothPath(points)
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
        drawPath(
            line,
            color,
            style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Large equalizer curve. Dragging anywhere moves the band that is closest to the finger; the
 * value is reported for every step, so the change can be heard while dragging.
 *
 * Gains are in tenths of a decibel.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EqCurve(
    bands: List<BandGain>,
    maxGain: Int,
    editable: Boolean,
    active: Boolean,
    onGainChange: (index: Int, gain: Int) -> Unit,
    modifier: Modifier = Modifier,
    coloredLabels: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val bubbleStyle = MaterialTheme.typography.labelLargeEmphasized
    val haptics = rememberHaptics()

    var dragged by remember { mutableIntStateOf(-1) }
    // Keeps the last band for the time the handle needs to shrink again.
    var lastDragged by remember { mutableIntStateOf(-1) }
    val lift by animateFloatAsState(
        targetValue = if (dragged >= 0) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "handle"
    )
    val currentBands by rememberUpdatedState(bands)
    val currentChange by rememberUpdatedState(onGainChange)
    val handleShape = MaterialShapes.Cookie9Sided.toPath()

    val lineColor = if (active) colors.primary else colors.outline
    val grid = colors.outlineVariant

    Canvas(
        modifier.pointerInput(bands.size, maxGain, editable) {
            if (!editable || bands.isEmpty()) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                val plot = plotArea(size.width.toFloat(), size.height.toFloat(), density)
                val index = nearestBand(down.position.x, plot, currentBands.size)
                dragged = index
                lastDragged = index
                haptics.click()
                val startGain = currentBands.getOrNull(index)?.gain ?: 0
                val startY = down.position.y
                var reported = startGain
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    change.consume()
                    // Relative to the starting point: touching a band alone does not move it.
                    val delta = (startY - change.position.y) / plot.height * 2f * maxGain
                    val gain = (((startGain + delta) / STEP).roundToInt() * STEP)
                        .coerceIn(-maxGain, maxGain)
                    if (gain != reported) {
                        if (gain == 0 || abs(gain) == maxGain) haptics.click() else haptics.tick()
                        reported = gain
                        currentChange(index, gain)
                    }
                }
                dragged = -1
            }
        }
    ) {
        if (bands.isEmpty()) return@Canvas
        val plot = plotArea(size.width, size.height, density)
        val step = if (bands.size > 1) plot.width / (bands.size - 1) else 0f
        fun x(index: Int) = plot.left + index * step
        fun y(gain: Int) =
            plot.center.y - (gain.toFloat() / maxGain).coerceIn(-1f, 1f) * plot.height / 2f

        // Gain lines with their labels
        listOf(maxGain, maxGain / 2, 0, -maxGain / 2, -maxGain).forEach { gain ->
            drawLine(
                color = grid,
                start = Offset(plot.left, y(gain)),
                end = Offset(plot.right, y(gain)),
                strokeWidth = (if (gain == 0) 2.dp else 1.dp).toPx(),
                pathEffect = if (gain == 0) null else {
                    PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()))
                }
            )
            val labelColor = when {
                !coloredLabels || gain == 0 -> colors.onSurfaceVariant
                gain > 0 -> colors.primary
                else -> colors.tertiary
            }
            val text = measurer.measure(
                if (gain % 10 == 0) "%+d".format(gain / 10).replace("+0", "0") else formatGain(gain),
                axisStyle.copy(color = labelColor)
            )
            drawText(
                text,
                topLeft = Offset(
                    plot.left - text.size.width - 12.dp.toPx(),
                    y(gain) - text.size.height / 2f
                )
            )
        }

        // Frequencies; skip some when there is not enough room
        val labels = bands.map { measurer.measure(formatFrequency(it.frequency), axisStyle) }
        val widest = labels.maxOf { it.size.width } + 8.dp.toPx()
        val every = if (step > 0f) (widest / step).toInt() + 1 else 1
        labels.forEachIndexed { index, text ->
            if (index % every == 0) {
                drawText(
                    text,
                    topLeft = Offset(
                        x(index) - text.size.width / 2f,
                        size.height - text.size.height
                    )
                )
            }
        }

        val points = bands.mapIndexed { index, band -> Offset(x(index), y(band.gain)) }

        // A column from the zero line to every handle
        points.forEach { point ->
            drawLine(
                color = lineColor.copy(alpha = 0.18f),
                start = Offset(point.x, plot.center.y),
                end = point,
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        val line = smoothPath(points)
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, plot.bottom)
            lineTo(points.first().x, plot.bottom)
            close()
        }
        drawPath(
            area,
            Brush.verticalGradient(
                listOf(lineColor.copy(alpha = 0.32f), lineColor.copy(alpha = 0.02f)),
                startY = plot.top,
                endY = plot.bottom
            )
        )
        drawPath(
            line,
            lineColor,
            style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        if (editable) {
            val radius = minOf(7.dp.toPx(), maxOf(3.dp.toPx(), step * 0.3f))
            points.forEachIndexed { index, point ->
                if (index != lastDragged || lift <= 0.01f) {
                    drawCircle(colors.surfaceBright, radius + 2.dp.toPx(), point)
                    drawCircle(lineColor, radius, point)
                }
            }
            val selected = points.getOrNull(lastDragged)
            if (selected != null && lift > 0.01f) {
                val handle = (radius * 2f) + (34.dp.toPx() - radius * 2f) * lift
                drawShape(handleShape, selected, handle, colors.tertiary)
                val band = bands[lastDragged]
                drawBubble(
                    text = "${formatGain(band.gain)} dB · ${formatFrequency(band.frequency)}Hz",
                    anchor = selected,
                    lift = lift.coerceIn(0f, 1f),
                    measurer = measurer,
                    style = bubbleStyle,
                    background = colors.inverseSurface,
                    foreground = colors.inverseOnSurface
                )
            }
        }
    }
}

private const val STEP = 5

private fun plotArea(width: Float, height: Float, density: Float) = Rect(
    left = 44f * density,
    top = 14f * density,
    right = width - 16f * density,
    bottom = height - 32f * density
)

private fun nearestBand(x: Float, plot: Rect, count: Int): Int {
    if (count < 2) return 0
    return ((x - plot.left) / plot.width * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

private fun DrawScope.drawShape(unit: Path, center: Offset, diameter: Float, color: Color) {
    val path = Path().apply {
        addPath(unit)
        transform(Matrix().apply { scale(diameter, diameter) })
    }
    val offset = center - path.getBounds().center
    path.translate(offset)
    drawPath(path, color)
}

private fun DrawScope.drawBubble(
    text: String,
    anchor: Offset,
    lift: Float,
    measurer: androidx.compose.ui.text.TextMeasurer,
    style: TextStyle,
    background: Color,
    foreground: Color
) {
    val layout = measurer.measure(text, style)
    val paddingX = 14.dp.toPx()
    val paddingY = 8.dp.toPx()
    val bubble = Size(layout.size.width + 2 * paddingX, layout.size.height + 2 * paddingY)
    val gap = 26.dp.toPx()
    val above = anchor.y - gap - bubble.height >= 0f
    val left = (anchor.x - bubble.width / 2f).coerceIn(0f, maxOf(0f, size.width - bubble.width))
    val top = if (above) anchor.y - gap - bubble.height else anchor.y + gap
    drawRoundRect(
        color = background.copy(alpha = lift),
        topLeft = Offset(left, top),
        size = bubble,
        cornerRadius = CornerRadius(bubble.height / 2f)
    )
    drawText(
        layout,
        color = foreground.copy(alpha = lift),
        topLeft = Offset(left + paddingX, top + paddingY)
    )
}
