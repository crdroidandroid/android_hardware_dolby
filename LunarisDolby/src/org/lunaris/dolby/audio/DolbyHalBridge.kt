/*
 * Copyright (C) 2024-2025 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.audio

import android.content.Context
import org.lunaris.dolby.DolbyConstants

/**
 * Tuning for the DAX parameters the AudioEffect DsParam channel cannot carry.
 *
 * Everything here goes to the Dolby Management Service through [DolbyDmsBridge].
 * AudioManager.setParameters() was never an option for these: the audio HAL has no consumer
 * for DAX parameter names, so those keys were dropped without an error, and no amount of
 * underscore/hyphen name variants would have helped.
 */
object DolbyHalBridge {

    fun applyVirtualBassHal(
        context: Context,
        enabled: Boolean,
        mode: Int = DolbyConstants.VB_MODE_STOCK,
        overallGain: Int = DolbyConstants.VB_OVERALL_GAIN_STOCK,
        slopeGain: Int = DolbyConstants.VB_SLOPE_GAIN_STOCK
    ) {
        val flag = if (enabled) 1 else 0
        val vbMode = mode.coerceIn(0, DolbyConstants.VB_MODE_MAX)
        val overall = overallGain.coerceIn(DolbyConstants.VB_OVERALL_GAIN_MIN, DolbyConstants.VB_OVERALL_GAIN_MAX)
        val slope = slopeGain.coerceIn(DolbyConstants.VB_SLOPE_GAIN_MIN, DolbyConstants.VB_SLOPE_GAIN_MAX)
        // Enable first. DMS rejects virtual-bass-process-enable for non-speaker endpoints and
        // says so in its own log; the tuning values are still valid for the endpoint in use.
        val applied = DolbyDmsBridge.setIntParams(
            linkedMapOf(
                DolbyDmsBridge.Param.VIRTUAL_BASS_PROCESS_ENABLE to flag,
                DolbyDmsBridge.Param.VIRTUAL_BASS_MODE to vbMode,
                DolbyDmsBridge.Param.VIRTUAL_BASS_OVERALL_GAIN to overall,
                DolbyDmsBridge.Param.VIRTUAL_BASS_SLOPE_GAIN to slope
            )
        )
        DolbyConstants.dlog(TAG, "virtual_bass=$flag mode=$vbMode overall=$overall slope=$slope applied=$applied")
    }

    /** A null value is left as the engine has it. */
    fun applyHeadphoneVirtualizerTuning(mode: Int?, lrAngle: Int?, startBand: Int?) {
        val values = linkedMapOf<DolbyDmsBridge.Param, Int>()
        mode?.let { values[DolbyDmsBridge.Param.HEADPHONE_VIRTUALIZER_MODE] = it.coerceIn(0, 1) }
        lrAngle?.let {
            values[DolbyDmsBridge.Param.HEADPHONE_VIRTUALIZER_STEERER_SOURCE_DISTANCE] =
                it.coerceIn(0, DolbyConstants.HP_VIRT_LR_ANGLE_MAX)
        }
        startBand?.let {
            values[DolbyDmsBridge.Param.VIRTUALIZER_START_BAND] =
                it.coerceIn(0, DolbyConstants.HP_VIRT_START_BAND_MAX)
        }
        val applied = DolbyDmsBridge.setIntParams(values)
        DolbyConstants.dlog(TAG, "hp_virt_tuning mode=$mode angle=$lrAngle startBand=$startBand applied=$applied")
    }

    fun applyCalibrationBoost(context: Context, boost: Int) {
        val value = boost.coerceIn(0, DolbyConstants.CALIBRATION_BOOST_MAX)
        val applied = DolbyDmsBridge.setIntParam(DolbyDmsBridge.Param.CALIBRATION_BOOST, value)
        DolbyConstants.dlog(TAG, "calibration_boost=$value applied=$applied")
    }

    /**
     * No-op on purpose: DAX has no game-latency parameter. Neither "game-latency-mode" nor
     * "dolby-low-latency" exists in the libdlbdsservice.so name table, so there is no engine
     * side to set. Kept so the call sites stay intact until the setting is either wired to a
     * real mechanism or removed from the UI.
     */
    fun applyGameLatencyHal(context: Context, enabled: Boolean) {
        DolbyConstants.dlog(TAG, "game_latency=$enabled not applied: DAX has no such parameter")
    }

    /**
     * No-op on purpose: DAX has no stereo-balance, mono-mix or crossfeed parameter, so these
     * names are not in the libdlbdsservice.so table either. See [applyGameLatencyHal].
     */
    fun applySpatialAudio(
        context: Context,
        balanceEnabled: Boolean,
        balance: Int,
        monoEnabled: Boolean,
        crossfeedEnabled: Boolean,
        crossfeedStrength: Int
    ) {
        DolbyConstants.dlog(TAG, "spatial audio not applied: DAX has no balance/mono/crossfeed parameter")
    }

    private const val TAG = "DolbyHalBridge"
}
