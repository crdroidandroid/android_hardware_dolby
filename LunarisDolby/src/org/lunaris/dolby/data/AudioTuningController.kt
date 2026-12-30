/*
 * Copyright (C) 2024-2025 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.data

import android.content.Context
import android.content.SharedPreferences
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.DolbyConstants.DsParam
import org.lunaris.dolby.audio.DolbyAudioEffect
import org.lunaris.dolby.audio.DolbyDmsBridge
import org.lunaris.dolby.audio.DolbyDmsBridge.Param
import org.lunaris.dolby.audio.DolbyHalBridge
import org.lunaris.dolby.domain.models.AudioDeviceCategory

internal class AudioTuningController(
    private val context: Context,
    private val dolbyEffectProvider: () -> DolbyAudioEffect,
    private val checkEffect: () -> Unit,
    private val isReleased: () -> Boolean,
    private val profilePrefs: (Int) -> SharedPreferences,
    private val defaultPrefs: SharedPreferences,
    private val activeDeviceCategory: () -> AudioDeviceCategory
) {

    private val audioEngine = AudioEngineProcessor(context)

    /** Applies what the user has set for [profile]; see DolbyRepository.applyProfileSettings(). */
    fun applyAll(profile: Int) {
        if (isReleased()) return
        val prefs = profilePrefs(profile)
        if (isGeqInUse(profile)) {
            pushGeqToHardware(profile)
        }
        if (isGeqInUse(profile) || prefs.contains(DolbyConstants.PREF_GRAPHIC_EQ_ENABLED)) {
            applyGraphicEqEnable(profile)
        }
        if (prefs.contains(DolbyConstants.PREF_DIALOGUE_DUCKING_ENABLED)) {
            applyDialogueDucking(profile)
        }
        applyVirtualBass(profile)
        applyHeadphoneVirtualizerTuning(profile)
        applyCalibrationBoost()
        applySpatialMaster(profile)
    }

    /**
     * True when the graphic EQ of [profile] is not the factory one, or was not at some time.
     * The second part matters for turning the output boost or the high-pass filter off again.
     */
    private fun isGeqInUse(profile: Int): Boolean {
        val prefs = profilePrefs(profile)
        return prefs.getBoolean(PREF_GEQ_WRITTEN, false) ||
            prefs.contains(DolbyConstants.PREF_PRESET) ||
            getOutputBoostOffset(profile) != 0 ||
            audioEngine.preferences().isHighPassEnabled()
    }

    fun pushGeqToHardware(profile: Int) {
        if (isReleased()) return
        try {
            checkEffect()
            val raw = getRawGeqArray(profile)
            val offset = getOutputBoostOffset(profile)
            val applied = audioEngine.processGeqForHardware(raw, profile, offset)
            dolbyEffectProvider().setDapParameter(DsParam.GEQ_BAND_GAINS, applied, profile)
            val prefs = profilePrefs(profile)
            if (!prefs.getBoolean(PREF_GEQ_WRITTEN, false)) {
                prefs.edit().putBoolean(PREF_GEQ_WRITTEN, true).apply()
            }
        } catch (e: Exception) {
            DolbyConstants.dlog(TAG, "pushGeqToHardware failed: ${e.message}")
        }
    }

    /**
     * The gains the user has chosen, flat if there are none. This never reads the engine: it
     * holds the gains with the output boost and the high-pass filter already added, and using
     * them as the base would add both again.
     */
    fun getRawGeqArray(profile: Int): IntArray {
        val saved = profilePrefs(profile).getString(DolbyConstants.PREF_PRESET, null)
            ?.split(",")?.mapNotNull { it.trim().toIntOrNull() }
        return if (saved?.size == GEQ_BANDS) saved.toIntArray() else IntArray(GEQ_BANDS)
    }

    fun saveRawGeqArray(profile: Int, gains: IntArray) {
        profilePrefs(profile).edit()
            .putString(DolbyConstants.PREF_PRESET, gains.joinToString(","))
            .apply()
    }

    // --- Output boost (user-configurable range) ---

    fun isOutputBoostEnabled(profile: Int): Boolean =
        profilePrefs(profile).getBoolean(DolbyConstants.PREF_OUTPUT_BOOST_ENABLED, false)

    fun getOutputBoostTenths(profile: Int): Int {
        val engine = audioEngine.preferences()
        return profilePrefs(profile).getInt(DolbyConstants.PREF_OUTPUT_BOOST_TENTHS, 0)
            .let { engine.clampOutputBoostTenths(it) }
    }

    fun getOutputBoostMaxTenths(): Int = audioEngine.preferences().getOutputBoostMaxTenths()

    fun getOutputBoostMinTenths(): Int = audioEngine.preferences().getOutputBoostMinTenths()

    fun getOutputBoostOffset(profile: Int): Int =
        if (isOutputBoostEnabled(profile)) getOutputBoostTenths(profile) else 0

    fun setOutputBoost(profile: Int, enabled: Boolean, tenthsDb: Int) {
        if (isReleased()) return
        val engine = audioEngine.preferences()
        val clamped = engine.clampOutputBoostTenths(tenthsDb)
        profilePrefs(profile).edit()
            .putBoolean(DolbyConstants.PREF_OUTPUT_BOOST_ENABLED, enabled)
            .putInt(DolbyConstants.PREF_OUTPUT_BOOST_TENTHS, clamped)
            .apply()
        pushGeqToHardware(profile)
    }

    fun getAudioEnginePreferences(): AudioEnginePreferences = audioEngine.preferences()
    // --- Virtual bass ---

    fun isVirtualBassBluetoothEnabled(profile: Int): Boolean =
        profilePrefs(profile).getBoolean(DolbyConstants.PREF_VIRTUAL_BASS_BLUETOOTH, false)

    fun setVirtualBassBluetoothEnabled(profile: Int, enabled: Boolean) {
        if (isReleased()) return
        profilePrefs(profile).edit()
            .putBoolean(DolbyConstants.PREF_VIRTUAL_BASS_BLUETOOTH, enabled)
            .apply()
        applyVirtualBass(profile)
    }

    fun getVirtualBassMode(profile: Int): Int =
        profilePrefs(profile).getInt(DolbyConstants.PREF_VB_MODE, DolbyConstants.VB_MODE_STOCK)
            .coerceIn(0, DolbyConstants.VB_MODE_MAX)

    fun getVirtualBassOverallGain(profile: Int): Int =
        profilePrefs(profile).getInt(
            DolbyConstants.PREF_VB_OVERALL_GAIN, DolbyConstants.VB_OVERALL_GAIN_STOCK
        ).coerceIn(DolbyConstants.VB_OVERALL_GAIN_MIN, DolbyConstants.VB_OVERALL_GAIN_MAX)

    fun getVirtualBassSlopeGain(profile: Int): Int =
        profilePrefs(profile).getInt(
            DolbyConstants.PREF_VB_SLOPE_GAIN, DolbyConstants.VB_SLOPE_GAIN_STOCK
        ).coerceIn(DolbyConstants.VB_SLOPE_GAIN_MIN, DolbyConstants.VB_SLOPE_GAIN_MAX)

    fun setVirtualBassDetails(profile: Int, mode: Int, overallGain: Int, slopeGain: Int) {
        if (isReleased()) return
        profilePrefs(profile).edit()
            .putInt(DolbyConstants.PREF_VB_MODE, mode.coerceIn(0, DolbyConstants.VB_MODE_MAX))
            .putInt(
                DolbyConstants.PREF_VB_OVERALL_GAIN,
                overallGain.coerceIn(DolbyConstants.VB_OVERALL_GAIN_MIN, DolbyConstants.VB_OVERALL_GAIN_MAX)
            )
            .putInt(
                DolbyConstants.PREF_VB_SLOPE_GAIN,
                slopeGain.coerceIn(DolbyConstants.VB_SLOPE_GAIN_MIN, DolbyConstants.VB_SLOPE_GAIN_MAX)
            )
            .apply()
        applyVirtualBass(profile)
    }

    fun reapplyVirtualBass(profile: Int) = applyVirtualBass(profile)

    private fun applyVirtualBass(profile: Int) {
        val prefs = profilePrefs(profile)
        if (VIRTUAL_BASS_KEYS.none { prefs.contains(it) }) return
        // DMS applies these to the profile in use, so they must not come from another one.
        if (dolbyEffectProvider().profile != profile) return
        val mode = getVirtualBassMode(profile)
        val overall = getVirtualBassOverallGain(profile)
        val slope = getVirtualBassSlopeGain(profile)
        if (activeDeviceCategory() == AudioDeviceCategory.SPEAKER) {
            setDapInt(DsParam.VIRTUAL_BASS_ENABLE, profile, 0)
        }
        DolbyHalBridge.applyVirtualBassHal(context, false, mode, overall, slope)
    }

    // --- Graphic EQ processing enable ---

    fun isGraphicEqEnabled(profile: Int): Boolean =
        profilePrefs(profile).getBoolean(DolbyConstants.PREF_GRAPHIC_EQ_ENABLED, true)

    fun setGraphicEqEnabled(profile: Int, enabled: Boolean) {
        if (isReleased()) return
        profilePrefs(profile).edit()
            .putBoolean(DolbyConstants.PREF_GRAPHIC_EQ_ENABLED, enabled)
            .apply()
        applyGraphicEqEnable(profile)
    }

    private fun applyGraphicEqEnable(profile: Int) {
        setDapInt(DsParam.GRAPHIC_EQ_ENABLE, profile, if (isGraphicEqEnabled(profile)) 1 else 0)
    }

    // --- Dialogue ducking ---

    fun isDialogueDuckingEnabled(profile: Int): Boolean =
        profilePrefs(profile).getBoolean(DolbyConstants.PREF_DIALOGUE_DUCKING_ENABLED, false)

    fun getDialogueDuckingAmount(profile: Int): Int =
        profilePrefs(profile).getInt(DolbyConstants.PREF_DIALOGUE_DUCKING_AMOUNT, 8)
            .coerceIn(0, DolbyConstants.DIALOGUE_DUCKING_MAX)

    fun setDialogueDucking(profile: Int, enabled: Boolean, amount: Int) {
        if (isReleased()) return
        val clamped = amount.coerceIn(0, DolbyConstants.DIALOGUE_DUCKING_MAX)
        profilePrefs(profile).edit()
            .putBoolean(DolbyConstants.PREF_DIALOGUE_DUCKING_ENABLED, enabled)
            .putInt(DolbyConstants.PREF_DIALOGUE_DUCKING_AMOUNT, clamped)
            .apply()
        applyDialogueDucking(profile)
    }

    private fun applyDialogueDucking(profile: Int) {
        setDapInt(DsParam.DIALOGUE_DUCKING, profile, 0)
    }

    // --- Headphone virtualizer tuning ---

    /** The user's value, or what the engine has for the profile in use. */
    private fun readHpVirt(profile: Int, key: String, param: Param, fallback: Int): Int {
        val prefs = profilePrefs(profile)
        if (prefs.contains(key)) return prefs.getInt(key, fallback)
        return DolbyDmsBridge.getIntParam(param) ?: fallback
    }

    fun getHpVirtMode(profile: Int): Int =
        readHpVirt(profile, DolbyConstants.PREF_HP_VIRT_MODE, Param.HEADPHONE_VIRTUALIZER_MODE, 0)
            .coerceIn(0, 1)

    fun getHpVirtLrAngle(profile: Int): Int =
        readHpVirt(
            profile,
            DolbyConstants.PREF_HP_VIRT_LR_ANGLE,
            Param.HEADPHONE_VIRTUALIZER_STEERER_SOURCE_DISTANCE,
            45
        ).coerceIn(0, DolbyConstants.HP_VIRT_LR_ANGLE_MAX)

    fun getHpVirtStartBand(profile: Int): Int =
        readHpVirt(
            profile, DolbyConstants.PREF_HP_VIRT_START_BAND, Param.VIRTUALIZER_START_BAND, 0
        ).coerceIn(0, DolbyConstants.HP_VIRT_START_BAND_MAX)

    fun setHeadphoneVirtualizerTuning(profile: Int, mode: Int, lrAngle: Int, startBand: Int) {
        if (isReleased()) return
        // The UI sends all three values. Store the changed ones only, the others stay factory.
        val editor = profilePrefs(profile).edit()
        if (mode != getHpVirtMode(profile)) {
            editor.putInt(DolbyConstants.PREF_HP_VIRT_MODE, mode.coerceIn(0, 1))
        }
        if (lrAngle != getHpVirtLrAngle(profile)) {
            editor.putInt(
                DolbyConstants.PREF_HP_VIRT_LR_ANGLE,
                lrAngle.coerceIn(0, DolbyConstants.HP_VIRT_LR_ANGLE_MAX)
            )
        }
        if (startBand != getHpVirtStartBand(profile)) {
            editor.putInt(
                DolbyConstants.PREF_HP_VIRT_START_BAND,
                startBand.coerceIn(0, DolbyConstants.HP_VIRT_START_BAND_MAX)
            )
        }
        editor.apply()
        applyHeadphoneVirtualizerTuning(profile)
    }

    private fun applyHeadphoneVirtualizerTuning(profile: Int) {
        val prefs = profilePrefs(profile)
        if (HP_VIRT_KEYS.none { prefs.contains(it) }) return
        // DMS applies these to the profile in use, so they must not come from another one.
        if (dolbyEffectProvider().profile != profile) return
        DolbyHalBridge.applyHeadphoneVirtualizerTuning(
            mode = if (prefs.contains(DolbyConstants.PREF_HP_VIRT_MODE)) getHpVirtMode(profile) else null,
            lrAngle = if (prefs.contains(DolbyConstants.PREF_HP_VIRT_LR_ANGLE)) getHpVirtLrAngle(profile) else null,
            startBand = if (prefs.contains(DolbyConstants.PREF_HP_VIRT_START_BAND)) getHpVirtStartBand(profile) else null
        )
    }

    // --- Endpoint calibration boost (global per endpoint category) ---

    fun getCalibrationBoostSpeaker(): Int =
        defaultPrefs.getInt(DolbyConstants.PREF_CALIBRATION_BOOST_SPEAKER, 0)
            .coerceIn(0, DolbyConstants.CALIBRATION_BOOST_MAX)

    fun getCalibrationBoostHeadphone(): Int =
        defaultPrefs.getInt(DolbyConstants.PREF_CALIBRATION_BOOST_HEADPHONE, 0)
            .coerceIn(0, DolbyConstants.CALIBRATION_BOOST_MAX)

    fun getCalibrationBoostBluetooth(): Int =
        defaultPrefs.getInt(DolbyConstants.PREF_CALIBRATION_BOOST_BT, 0)
            .coerceIn(0, DolbyConstants.CALIBRATION_BOOST_MAX)

    fun setCalibrationBoostSpeaker(boost: Int) {
        defaultPrefs.edit()
            .putInt(
                DolbyConstants.PREF_CALIBRATION_BOOST_SPEAKER,
                boost.coerceIn(0, DolbyConstants.CALIBRATION_BOOST_MAX)
            )
            .apply()
        applyCalibrationBoost()
    }

    fun setCalibrationBoostHeadphone(boost: Int) {
        defaultPrefs.edit()
            .putInt(
                DolbyConstants.PREF_CALIBRATION_BOOST_HEADPHONE,
                boost.coerceIn(0, DolbyConstants.CALIBRATION_BOOST_MAX)
            )
            .apply()
        applyCalibrationBoost()
    }

    fun setCalibrationBoostBluetooth(boost: Int) {
        defaultPrefs.edit()
            .putInt(
                DolbyConstants.PREF_CALIBRATION_BOOST_BT,
                boost.coerceIn(0, DolbyConstants.CALIBRATION_BOOST_MAX)
            )
            .apply()
        applyCalibrationBoost()
    }

    fun applyCalibrationBoost() {
        if (CALIBRATION_KEYS.none { defaultPrefs.contains(it) }) return
        val boost = when (activeDeviceCategory()) {
            AudioDeviceCategory.SPEAKER -> getCalibrationBoostSpeaker()
            AudioDeviceCategory.WIRED, AudioDeviceCategory.USB -> getCalibrationBoostHeadphone()
            AudioDeviceCategory.BLUETOOTH -> getCalibrationBoostBluetooth()
            else -> 0
        }
        DolbyHalBridge.applyCalibrationBoost(context, boost)
    }

    // --- Spatial master (PREF_SPATIAL_AUDIO_ENABLED) ---

    fun isSpatialAudioEnabled(): Boolean =
        defaultPrefs.getBoolean(DolbyConstants.PREF_SPATIAL_AUDIO_ENABLED, false)

    fun setSpatialAudioEnabled(enabled: Boolean) {
        defaultPrefs.edit()
            .putBoolean(DolbyConstants.PREF_SPATIAL_AUDIO_ENABLED, enabled)
            .apply()
        applySpatialMaster()
    }

    private fun applySpatialMaster(@Suppress("UNUSED_PARAMETER") profile: Int = -1) {
        audioEngine.applySpatialProcessing(forceCrossfeed = isSpatialAudioEnabled())
    }

    private fun setDapInt(param: DsParam, profile: Int, value: Int) {
        try {
            checkEffect()
            dolbyEffectProvider().setDapParameter(param, value, profile)
        } catch (e: Exception) {
            DolbyConstants.dlog(TAG, "setDapInt $param=$value failed: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "AudioTuning"
        private const val GEQ_BANDS = 20
        private const val PREF_GEQ_WRITTEN = "dolby_geq_written"

        private val VIRTUAL_BASS_KEYS = listOf(
            DolbyConstants.PREF_VIRTUAL_BASS_BLUETOOTH,
            DolbyConstants.PREF_VB_MODE,
            DolbyConstants.PREF_VB_OVERALL_GAIN,
            DolbyConstants.PREF_VB_SLOPE_GAIN
        )
        private val HP_VIRT_KEYS = listOf(
            DolbyConstants.PREF_HP_VIRT_MODE,
            DolbyConstants.PREF_HP_VIRT_LR_ANGLE,
            DolbyConstants.PREF_HP_VIRT_START_BAND
        )
        private val CALIBRATION_KEYS = listOf(
            DolbyConstants.PREF_CALIBRATION_BOOST_SPEAKER,
            DolbyConstants.PREF_CALIBRATION_BOOST_HEADPHONE,
            DolbyConstants.PREF_CALIBRATION_BOOST_BT
        )
    }
}
