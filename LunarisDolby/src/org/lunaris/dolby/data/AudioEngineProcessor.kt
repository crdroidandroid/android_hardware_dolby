/*
 * Copyright (C) 2024-2025 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.data

import android.content.Context

internal class AudioEngineProcessor(private val context: Context) {

    private val engine = AudioEnginePreferences(context)

    fun processGeqForHardware(raw: IntArray, profile: Int, outputBoostOffset: Int): IntArray {
        val gains = engine.applyHighPassIfNeeded(raw.copyOf())
        return gains.map { engine.clampEqGain(it + outputBoostOffset) }.toIntArray()
    }

    fun preferences(): AudioEnginePreferences = engine
}
