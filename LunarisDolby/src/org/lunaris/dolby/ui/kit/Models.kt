/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.kit

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tablet
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.graphics.shapes.RoundedPolygon
import org.lunaris.dolby.R
import org.lunaris.dolby.domain.models.ActiveAudioDevice
import org.lunaris.dolby.domain.models.AudioDeviceCategory
import java.util.Calendar
import java.util.Date

/** A sound profile the tuning file of this device offers. */
data class ProfileUi(
    val id: Int,
    val name: String,
    val icon: ImageVector,
    val shape: RoundedPolygon
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun loadProfiles(context: Context): List<ProfileUi> {
    val names = context.resources.getStringArray(R.array.dolby_profile_entries)
    val ids = context.resources.getStringArray(R.array.dolby_profile_values)
    val thirdIsVoice = context.resources.getBoolean(R.bool.dolby_profile_3_is_voice)
    return names.zip(ids).mapNotNull { (name, value) ->
        val id = value.toIntOrNull() ?: return@mapNotNull null
        val (icon, shape) = when (id) {
            0 -> Icons.Rounded.AutoAwesome to MaterialShapes.SoftBurst
            1 -> Icons.Rounded.Movie to MaterialShapes.Cookie4Sided
            2 -> Icons.Rounded.MusicNote to MaterialShapes.Cookie9Sided
            3 -> if (thirdIsVoice) {
                Icons.Rounded.RecordVoiceOver to MaterialShapes.Clover4Leaf
            } else {
                Icons.Rounded.SportsEsports to MaterialShapes.Gem
            }
            4 -> Icons.Rounded.Work to MaterialShapes.Pentagon
            5 -> Icons.Rounded.Coffee to MaterialShapes.Clover8Leaf
            6 -> Icons.Rounded.Favorite to MaterialShapes.Flower
            else -> Icons.Rounded.SurroundSound to MaterialShapes.Cookie12Sided
        }
        ProfileUi(id, name, icon, shape)
    }
}

@Composable
fun rememberProfiles(): List<ProfileUi> {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { loadProfiles(context) }
}

@Composable
fun profileName(id: Int): String =
    rememberProfiles().firstOrNull { it.id == id }?.name ?: id.toString()

/** Buttons for choosing one profile, used in dialogs and sheets. */
@Composable
fun ProfileChoice(
    selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Accent = Accent.Primary
) {
    val profiles = rememberProfiles()
    ChoiceGroup(
        options = profiles.map { Choice(it.id, it.name) },
        selected = selected,
        onSelect = onSelect,
        modifier = modifier,
        enabled = enabled,
        accent = accent
    )
}

val AudioDeviceCategory.icon: ImageVector
    get() = when (this) {
        AudioDeviceCategory.SPEAKER -> Icons.Rounded.Tablet
        AudioDeviceCategory.WIRED -> Icons.Rounded.Headphones
        AudioDeviceCategory.BLUETOOTH -> Icons.Rounded.Bluetooth
        AudioDeviceCategory.USB -> Icons.Rounded.Usb
        AudioDeviceCategory.OTHER -> Icons.Rounded.Speaker
    }

fun ActiveAudioDevice.label(context: Context): String = when (category) {
    AudioDeviceCategory.SPEAKER -> context.getString(R.string.audio_output_speaker)
    AudioDeviceCategory.WIRED -> context.getString(R.string.audio_output_wired)
    AudioDeviceCategory.USB -> name.ifBlank { context.getString(R.string.audio_output_usb) }
    AudioDeviceCategory.BLUETOOTH ->
        name.ifBlank { context.getString(R.string.audio_output_bluetooth) }
    AudioDeviceCategory.OTHER -> context.getString(R.string.audio_output_unknown)
}

/** "22:30" or "10:30 PM", as the user has set it in the system. */
fun formatTime(context: Context, hour: Int, minute: Int = 0): String {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return DateFormat.getTimeFormat(context).format(Date(calendar.timeInMillis))
}

fun formatFrequency(hz: Int): String = when {
    hz < 1000 -> hz.toString()
    hz % 1000 == 0 -> "${hz / 1000}k"
    else -> "%.1fk".format(hz / 1000f)
}

/** Tenths of a decibel as "+3.5". */
fun formatGain(tenths: Int): String =
    if (tenths == 0) "0" else "%+.1f".format(tenths / 10f)
