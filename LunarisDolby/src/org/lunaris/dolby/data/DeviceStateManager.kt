/*
 * Copyright (C) 2026 tranQuila-Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.data

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioDeviceInfo
import android.media.AudioManager

import org.json.JSONObject
import org.lunaris.dolby.DolbyConstants
import org.lunaris.dolby.R
import org.lunaris.dolby.domain.models.DeviceSnapshotSummary

class DeviceStateManager(private val context: Context) {

    fun deviceKey(device: AudioDeviceInfo): String {
        return when (device.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST -> {
                val addr = device.address?.takeIf { it.isNotBlank() } ?: "unknown"
                "bt_${addr.replace(":", "_")}"
            }
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE -> "wired_headphones"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "builtin_speaker"
            else -> "device_type_${device.type}"
        }
    }

    fun getCurrentOutputDevice(audioManager: AudioManager? = null): AudioDeviceInfo? {
        val am = audioManager
            ?: context.getSystemService(AudioManager::class.java)
            ?: return null
        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        for (type in OUTPUT_DEVICE_PRIORITY) {
            devices.firstOrNull { it.type == type }?.let { return it }
        }
        return devices.firstOrNull()
    }

    fun deviceDisplayName(device: AudioDeviceInfo): String {
        val productName = device.productName?.toString()?.takeIf { it.isNotBlank() }
        return when (device.type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> context.getString(R.string.audio_output_speaker)
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> productName ?: context.getString(R.string.audio_output_wired)
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE -> productName ?: context.getString(R.string.audio_output_usb)
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST -> productName ?: context.getString(R.string.audio_output_bluetooth)
            else -> productName ?: context.getString(R.string.audio_output_unknown)
        }
    }

    /**
     * Stores what the user has set, not what the engine reports: a snapshot of every value
     * would turn the factory tuning of the profile into user settings on restore.
     */
    fun saveSnapshot(deviceKey: String, repository: DolbyRepository) {
        val profile = repository.getCurrentProfile()
        getDevicePrefs(deviceKey).edit()
            .putInt(KEY_VERSION, SNAPSHOT_VERSION)
            .putBoolean(KEY_DOLBY_ENABLED, repository.isEnabledByUser())
            .putInt(KEY_PROFILE, profile)
            .putString(KEY_SETTINGS, repository.exportProfileSettings(profile).toString())
            .apply()
        DolbyConstants.dlog(TAG,
            "Snapshot saved for device=$deviceKey profile=$profile v=$SNAPSHOT_VERSION")
    }

    fun restoreSnapshot(deviceKey: String, repository: DolbyRepository): Boolean {
        val prefs = getDevicePrefs(deviceKey)

        if (!prefs.contains(KEY_VERSION)) {
            DolbyConstants.dlog(TAG, "No snapshot for device=$deviceKey")
            return false
        }

        val storedVersion = prefs.getInt(KEY_VERSION, -1)
        if (storedVersion != SNAPSHOT_VERSION) {
            DolbyConstants.dlog(TAG,
                "Snapshot version mismatch for $deviceKey: stored=$storedVersion current=$SNAPSHOT_VERSION — discarding")
            clearSnapshot(deviceKey)
            return false
        }

        return try {
            val enabled = prefs.getBoolean(KEY_DOLBY_ENABLED, true)
            val profile = prefs.getInt(KEY_PROFILE, 0)
            val settings = JSONObject(prefs.getString(KEY_SETTINGS, null) ?: "{}")

            repository.setDolbyEnabled(enabled)
            repository.setCurrentProfile(profile)
            // Starting again from the factory tuning can be heard, so only do it for a change.
            if (settings.toString() != repository.exportProfileSettings(profile).toString()) {
                repository.importProfileSettings(profile, settings)
            }

            DolbyConstants.dlog(TAG,
                "Snapshot restored for device=$deviceKey profile=$profile v=$storedVersion")
            true
        } catch (e: Exception) {
            DolbyConstants.dlog(TAG,
                "Failed to restore snapshot for $deviceKey: ${e.message} — discarding")
            clearSnapshot(deviceKey)
            false
        }
    }

    fun hasSnapshot(deviceKey: String): Boolean {
        val prefs = getDevicePrefs(deviceKey)
        return prefs.contains(KEY_VERSION) &&
                prefs.getInt(KEY_VERSION, -1) == SNAPSHOT_VERSION
    }

    fun clearSnapshot(deviceKey: String) {
        getDevicePrefs(deviceKey).edit().clear().apply()
        DolbyConstants.dlog(TAG, "Snapshot cleared for device=$deviceKey")
    }

    fun clearAllSnapshots() {
        getAllDeviceKeys().forEach { clearSnapshot(it) }
        DolbyConstants.dlog(TAG, "All device snapshots cleared")
    }

    fun getSnapshotSummary(deviceKey: String, currentDeviceKey: String?): DeviceSnapshotSummary {
        val prefs = getDevicePrefs(deviceKey)
        return DeviceSnapshotSummary(
            deviceKey = deviceKey,
            displayName = deviceKeyToDisplayName(deviceKey),
            profile = prefs.getInt(KEY_PROFILE, 0),
            dolbyEnabled = prefs.getBoolean(KEY_DOLBY_ENABLED, true),
            isCurrentDevice = deviceKey == currentDeviceKey
        )
    }

    fun getSnapshotSummaries(currentDeviceKey: String?): List<DeviceSnapshotSummary> {
        return getAllDeviceKeys()
            .filter { hasSnapshot(it) }
            .map { getSnapshotSummary(it, currentDeviceKey) }
            .sortedWith(
                compareByDescending<DeviceSnapshotSummary> { it.isCurrentDevice }
                    .thenBy { it.displayName.lowercase() }
            )
    }

    fun deviceKeyToDisplayName(deviceKey: String): String {
        return when (deviceKey) {
            "builtin_speaker" -> context.getString(R.string.audio_output_speaker)
            "wired_headphones" -> context.getString(R.string.audio_output_wired)
            else -> when {
                deviceKey.startsWith("bt_") -> {
                    val address = deviceKey.removePrefix("bt_").replace("_", ":")
                    findDeviceNameByAddress(address) ?: "Bluetooth ($address)"
                }
                deviceKey.startsWith("device_type_") -> context.getString(R.string.audio_output_unknown)
                else -> deviceKey
            }
        }
    }

    private fun findDeviceNameByAddress(address: String): String? {
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return null
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.address == address }
            ?.productName?.toString()?.takeIf { it.isNotBlank() }
    }

    fun getAllDeviceKeys(): List<String> {
        val dir = context.filesDir.parentFile?.let {
            java.io.File(it, "shared_prefs")
        } ?: return emptyList()
        return dir.listFiles()
            ?.filter { it.name.startsWith("device_state_") }
            ?.map { it.name.removePrefix("device_state_").removeSuffix(".xml") }
            ?: emptyList()
    }

    private fun getDevicePrefs(deviceKey: String): SharedPreferences =
        context.getSharedPreferences("device_state_$deviceKey", Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "DeviceStateManager"

        const val SNAPSHOT_VERSION = 5

        val OUTPUT_DEVICE_PRIORITY = listOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        )

        private const val KEY_VERSION = "snapshot_version"
        private const val KEY_DOLBY_ENABLED = "enabled"
        private const val KEY_PROFILE = "profile"
        private const val KEY_SETTINGS = "settings"
    }
}
