/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lunaris.dolby.R
import org.lunaris.dolby.data.BluetoothProfileManager
import org.lunaris.dolby.data.DeviceStateManager
import org.lunaris.dolby.domain.models.BluetoothProfileRule
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.Labelled
import org.lunaris.dolby.ui.kit.ListRow
import org.lunaris.dolby.ui.kit.MessageState
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.ProfileChoice
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.kit.rememberProfiles

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BluetoothRulesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember { BluetoothProfileManager(context) }
    var rules by remember { mutableStateOf(manager.getRules()) }
    var choices by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<BluetoothProfileRule?>(null) }
    LaunchedEffect(Unit) {
        choices = withContext(Dispatchers.IO) { bluetoothDevices(context, manager) }
    }
    PageScaffold(
        title = stringResource(R.string.bt_rules_title),
        subtitle = stringResource(R.string.bt_rules_desc),
        onBack = onBack,
        floatingActionButton = {
            if (choices.isNotEmpty()) {
                AddButton(stringResource(R.string.bt_rules_add_paired)) { adding = true }
            }
        }
    ) { inner ->
        if (rules.isEmpty()) {
            MessageState(
                Icons.Rounded.BluetoothDisabled,
                stringResource(R.string.bt_rules_none),
                Modifier.padding(inner),
                description = stringResource(R.string.bt_rules_empty)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = pagePadding(inner, extraBottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(rules, key = { it.deviceKey }) { rule ->
                    DolbyCard(Modifier.animateItem()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ShapedIcon(
                                Icons.Rounded.Bluetooth, shape = MaterialShapes.Gem, size = 52.dp
                            )
                            Text(
                                rule.displayName,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMediumEmphasized
                            )
                            ActionIcon(
                                Icons.Rounded.Delete,
                                stringResource(R.string.a11y_delete),
                                { deleting = rule }
                            )
                        }
                        ProfileChoice(
                            rule.profileId,
                            {
                                manager.addRule(rule.deviceKey, rule.displayName, it)
                                rules = manager.getRules()
                            }
                        )
                    }
                }
            }
        }
    }
    if (adding) {
        AddRuleSheet(
            devices = choices,
            onAdd = { device, profile ->
                manager.addRule(device.first, device.second, profile)
                rules = manager.getRules()
            },
            onDismiss = { adding = false }
        )
    }
    deleting?.let { rule ->
        ConfirmDialog(
            icon = Icons.Rounded.Delete,
            title = stringResource(R.string.bt_rules_delete_title),
            text = stringResource(R.string.bt_rules_delete_message, rule.displayName),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = {
                manager.deleteRule(rule.deviceKey)
                rules = manager.getRules()
            },
            onDismiss = { deleting = null },
            destructive = true
        )
    }
}

/** Key and name of the paired devices; a connected one that is not in that list comes first. */
private fun bluetoothDevices(
    context: Context,
    manager: BluetoothProfileManager
): List<Pair<String, String>> {
    val paired = manager.getBondedDevices().map { it.deviceKey to it.displayName }
    val connected = context.getSystemService(AudioManager::class.java)
        ?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        ?.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
        ?.let {
            val names = DeviceStateManager(context)
            names.deviceKey(it) to names.deviceDisplayName(it)
        }
    return if (connected == null || paired.any { it.first == connected.first }) {
        paired
    } else {
        listOf(connected) + paired
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddRuleSheet(
    devices: List<Pair<String, String>>,
    onAdd: (Pair<String, String>, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val profiles = rememberProfiles()
    var device by remember { mutableStateOf(devices.first()) }
    var profile by remember {
        mutableIntStateOf((profiles.firstOrNull { it.id == 2 } ?: profiles.first()).id)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                stringResource(R.string.bt_rules_pick_device),
                style = MaterialTheme.typography.headlineSmallEmphasized
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                devices.forEachIndexed { index, choice ->
                    ListRow(
                        title = choice.second,
                        index = index,
                        count = devices.size,
                        onClick = { device = choice },
                        selected = choice == device,
                        leading = {
                            ShapedIcon(
                                Icons.Rounded.Bluetooth, shape = MaterialShapes.Gem,
                                active = choice == device, size = 40.dp
                            )
                        }
                    )
                }
            }
            Labelled(stringResource(R.string.bt_rules_pick_profile)) {
                ProfileChoice(profile, { profile = it })
            }
            Button(
                onClick = {
                    onAdd(device, profile)
                    scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
                },
                modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight),
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight)
            ) {
                Text(
                    stringResource(R.string.save),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)
                )
            }
        }
    }
}
