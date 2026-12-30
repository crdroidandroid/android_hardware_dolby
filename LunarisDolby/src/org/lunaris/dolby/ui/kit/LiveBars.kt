/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.kit

import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import org.lunaris.dolby.DolbyConstants
import kotlin.math.abs
import kotlin.math.max

/** Level bars of the sound that is playing right now. They only move while something plays. */
@Composable
fun LiveBars(
    modifier: Modifier = Modifier,
    barCount: Int = 32,
    color: Color = MaterialTheme.colorScheme.primary
) {
    var levels by remember(barCount) { mutableStateOf(FloatArray(barCount)) }

    DisposableEffect(barCount) {
        val handler = Handler(Looper.getMainLooper())
        var visualizer: Visualizer? = null
        try {
            visualizer = Visualizer(0).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1]
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            val next = waveform?.let { peaks(it, barCount) } ?: return
                            handler.post { if (!next.contentEquals(levels)) levels = next }
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) = Unit
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    false
                )
                enabled = true
            }
        } catch (e: Exception) {
            DolbyConstants.dlog("LiveBars", "Visualizer unavailable: ${e.message}")
        }
        onDispose {
            try {
                visualizer?.enabled = false
                visualizer?.release()
            } catch (_: Exception) {
            }
            handler.removeCallbacksAndMessages(null)
        }
    }

    Canvas(modifier) {
        val slot = size.width / barCount
        val bar = slot * 0.6f
        levels.forEachIndexed { index, level ->
            // Silence is a row of dots, sound grows them from the middle.
            val height = max(bar, size.height * level)
            drawRoundRect(
                color = color.copy(alpha = 0.35f + 0.65f * level),
                topLeft = Offset(index * slot + (slot - bar) / 2f, (size.height - height) / 2f),
                size = Size(bar, height),
                cornerRadius = CornerRadius(bar / 2f)
            )
        }
    }
}

/** The capture is unsigned 8 bit PCM, so 128 is silence. */
private fun peaks(waveform: ByteArray, barCount: Int): FloatArray {
    val chunk = max(1, waveform.size / barCount)
    return FloatArray(barCount) { index ->
        var peak = 0
        val start = index * chunk
        for (i in start until minOf(start + chunk, waveform.size)) {
            peak = max(peak, abs((waveform[i].toInt() and 0xFF) - 128))
        }
        (peak / 128f).coerceIn(0f, 1f)
    }
}
