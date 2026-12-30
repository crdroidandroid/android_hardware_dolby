/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.kit

import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.lunaris.dolby.R
import org.lunaris.dolby.service.DolbyNotificationListener

/** [check] evaluated now and again whenever the user comes back to the app. */
@Composable
fun rememberOnResume(check: () -> Boolean): Boolean {
    var value by remember { mutableStateOf(check()) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) value = check()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return value
}

fun Context.startSettings(intent: Intent) {
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun Context.hasNotificationAccess(): Boolean {
    val listeners = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
    val own = ComponentName(this, DolbyNotificationListener::class.java)
    return listeners.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == own }
}

fun Context.hasUsageAccess(): Boolean {
    val appOps = getSystemService(AppOpsManager::class.java) ?: return false
    val mode = appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        packageName
    )
    return mode == AppOpsManager.MODE_ALLOWED
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    text: String,
    button: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    DolbyCard(modifier = modifier, color = colors.errorContainer) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShapedIcon(
                icon = icon,
                shape = MaterialShapes.SoftBurst,
                size = 52.dp,
                container = colors.error,
                content = colors.onError
            )
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = colors.onErrorContainer
                )
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onErrorContainer
                )
            }
        }
        Button(
            onClick = onClick,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.align(Alignment.End),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.error,
                contentColor = colors.onError
            )
        ) { Text(button) }
    }
}

/** Asks for notification access, which keeps the service alive. Empty once it is granted. */
@Composable
fun NotificationAccessCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (rememberOnResume { context.hasNotificationAccess() }) return
    PermissionCard(
        icon = Icons.Rounded.NotificationsActive,
        title = stringResource(R.string.notification_access_required),
        text = stringResource(R.string.notification_access_required_desc),
        button = stringResource(R.string.open_settings),
        modifier = modifier
    ) {
        context.startSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}

@Composable
fun hasNotificationAccess(): Boolean {
    val context = LocalContext.current
    return rememberOnResume { context.hasNotificationAccess() }
}

@Composable
fun canScheduleExactAlarms(): Boolean {
    val context = LocalContext.current
    return rememberOnResume {
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() != false
    }
}

@Composable
fun ExactAlarmCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    PermissionCard(
        icon = Icons.Rounded.Alarm,
        title = stringResource(R.string.exact_alarm_required),
        text = stringResource(R.string.exact_alarm_required_desc),
        button = stringResource(R.string.exact_alarm_open_settings),
        modifier = modifier
    ) {
        context.startSettings(
            Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.fromParts("package", context.packageName, null)
            )
        )
    }
}
