/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import kotlinx.coroutines.launch
import org.lunaris.dolby.R
import org.lunaris.dolby.data.DolbyConfigExportManager
import org.lunaris.dolby.data.PresetExportManager
import org.lunaris.dolby.domain.models.EqualizerPreset
import org.lunaris.dolby.domain.models.EqualizerUiState
import org.lunaris.dolby.ui.kit.Accent
import org.lunaris.dolby.ui.kit.ActionIcon
import org.lunaris.dolby.ui.kit.ConfirmDialog
import org.lunaris.dolby.ui.kit.DolbyCard
import org.lunaris.dolby.ui.kit.GridWidth
import org.lunaris.dolby.ui.kit.MiniCurve
import org.lunaris.dolby.ui.kit.PageScaffold
import org.lunaris.dolby.ui.kit.SectionTitle
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.ShareCodeDialog
import org.lunaris.dolby.ui.kit.icon
import org.lunaris.dolby.ui.kit.pagePadding
import org.lunaris.dolby.ui.viewmodel.DolbyViewModel
import org.lunaris.dolby.ui.viewmodel.EqualizerViewModel
import org.lunaris.dolby.utils.PresetShareCodec

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ImportExportScreen(
    equalizerViewModel: EqualizerViewModel,
    dolbyViewModel: DolbyViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val state by equalizerViewModel.uiState.collectAsState()
    val presets = (state as? EqualizerUiState.Success)?.presets.orEmpty().filter { it.isUserDefined }
    val files = remember { PresetExportManager(context) }
    val backup = remember { DolbyConfigExportManager(context) }
    DisposableEffect(backup) { onDispose { backup.close() } }

    var busy by remember { mutableStateOf(false) }
    var restoreFrom by remember { mutableStateOf<Uri?>(null) }
    var exporting by remember { mutableStateOf<EqualizerPreset?>(null) }
    var sharing by remember { mutableStateOf<EqualizerPreset?>(null) }
    var deleting by remember { mutableStateOf<EqualizerPreset?>(null) }

    fun tell(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }

    fun work(block: suspend () -> String?) {
        scope.launch {
            busy = true
            val message = try {
                block()
            } finally {
                busy = false
            }
            message?.let(::tell)
        }
    }

    fun failed(id: Int, error: Throwable?): String =
        context.getString(id) + (error?.message?.let { ": $it" } ?: "")

    /** Returns the text to show for an imported preset. */
    fun store(result: Result<EqualizerPreset>): String = result.fold(
        { preset ->
            equalizerViewModel.saveImportedPreset(preset)
                ?: context.getString(R.string.preset_import_success)
        },
        { failed(R.string.preset_import_failed, it) }
    )

    val backupExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) work {
            backup.exportToFile(uri).fold(
                { context.getString(R.string.full_backup_export_success) },
                { context.getString(R.string.full_backup_export_failed, it.message.orEmpty()) }
            )
        }
    }
    val backupImport = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> restoreFrom = uri }
    val presetExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val preset = exporting
        exporting = null
        if (uri != null && preset != null) work {
            files.exportPresetToFile(preset, uri).fold(
                { context.getString(R.string.preset_export_success) },
                { failed(R.string.preset_export_failed, it) }
            )
        }
    }
    val presetImport = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) work { store(files.importPresetFromFile(uri)) } }
    val allExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) work {
            files.exportMultiplePresets(presets, uri).fold(
                { context.getString(R.string.preset_export_success) },
                { failed(R.string.preset_export_failed, it) }
            )
        }
    }
    val allImport = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) work {
            files.importMultiplePresets(uri).fold(
                { list ->
                    val saved = list.count { equalizerViewModel.saveImportedPreset(it) == null }
                    context.getString(R.string.presets_imported, saved, list.size)
                },
                { failed(R.string.preset_import_failed, it) }
            )
        }
    }

    PageScaffold(
        maxWidth = GridWidth,
        title = stringResource(R.string.preset_import_export),
        onBack = onBack,
        snackbarHostState = snackbar
    ) { inner ->
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(360.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = pagePadding(inner, maxWidth = GridWidth),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (busy) {
                item(key = "busy", span = StaggeredGridItemSpan.FullLine) {
                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            item(key = "backup") {
                TaskCard(
                    Icons.Rounded.Backup, MaterialShapes.Cookie9Sided, Accent.Primary,
                    stringResource(R.string.full_backup_title),
                    stringResource(R.string.full_backup_description)
                ) {
                    TwoButtons(
                        stringResource(R.string.full_backup_export),
                        { backupExport.launch("dolby_full_backup.ldb") },
                        stringResource(R.string.full_backup_import),
                        { backupImport.launch("*/*") },
                        !busy
                    )
                }
            }
            item(key = "import") {
                TaskCard(
                    Icons.Rounded.FileDownload, MaterialShapes.Cookie6Sided, Accent.Secondary,
                    stringResource(R.string.import_presets),
                    stringResource(R.string.import_presets_description)
                ) {
                    TwoButtons(
                        stringResource(R.string.import_single_file),
                        { presetImport.launch("*/*") },
                        stringResource(R.string.import_batch),
                        { allImport.launch("*/*") },
                        !busy
                    )
                    OutlinedButton(
                        onClick = { work { store(files.importPresetFromClipboard()) } },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.import_from_clipboard))
                    }
                }
            }
            item(key = "code") {
                ShareCodeCard { code ->
                    runCatching { PresetShareCodec.decode(code) }.fold(
                        { preset ->
                            val error = equalizerViewModel.saveImportedPreset(preset)
                            tell(
                                error ?: context.getString(R.string.preset_share_import_success)
                            )
                            error == null
                        },
                        {
                            tell(
                                context.getString(
                                    R.string.preset_share_import_failed, it.message.orEmpty()
                                )
                            )
                            false
                        }
                    )
                }
            }
            if (presets.isNotEmpty()) {
                item(key = "title", span = StaggeredGridItemSpan.FullLine) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(
                            stringResource(R.string.your_custom_presets), Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { allExport.launch("dolby_presets_backup.ldp") },
                            enabled = !busy,
                            shapes = ButtonDefaults.shapes()
                        ) { Text(stringResource(R.string.export_all)) }
                    }
                }
                items(presets, key = { "preset_" + it.name }) { preset ->
                    UserPresetCard(
                        preset = preset,
                        enabled = !busy,
                        onFile = {
                            exporting = preset
                            presetExport.launch(
                                preset.name.replace(" ", "_") + "_${preset.bandMode.value}band.ldp"
                            )
                        },
                        onCopy = {
                            work {
                                files.copyPresetToClipboard(preset).fold(
                                    { context.getString(R.string.preset_copied) },
                                    { failed(R.string.preset_export_failed, it) }
                                )
                            }
                        },
                        onCode = { sharing = preset },
                        onShare = {
                            work {
                                files.createShareIntent(preset).fold(
                                    {
                                        context.startActivity(it)
                                        null
                                    },
                                    { failed(R.string.preset_export_failed, it) }
                                )
                            }
                        },
                        onDelete = { deleting = preset }
                    )
                }
            }
        }
    }

    restoreFrom?.let { uri ->
        ConfirmDialog(
            icon = Icons.Rounded.SettingsBackupRestore,
            title = stringResource(R.string.full_backup_import_title),
            text = stringResource(R.string.full_backup_import_message),
            confirmLabel = stringResource(R.string.full_backup_import),
            onConfirm = {
                work {
                    backup.importFromFile(uri).fold(
                        {
                            equalizerViewModel.loadEqualizer()
                            dolbyViewModel.loadSettings()
                            context.getString(R.string.full_backup_import_success)
                        },
                        {
                            context.getString(
                                R.string.full_backup_import_failed, it.message.orEmpty()
                            )
                        }
                    )
                }
            },
            onDismiss = { restoreFrom = null },
            destructive = true
        )
    }
    sharing?.let { ShareCodeDialog(it) { sharing = null } }
    deleting?.let { preset ->
        ConfirmDialog(
            icon = Icons.Rounded.Delete,
            title = stringResource(R.string.dolby_geq_delete_preset),
            text = stringResource(R.string.custom_presets_delete_message, preset.name),
            confirmLabel = stringResource(R.string.a11y_delete),
            onConfirm = { equalizerViewModel.deletePreset(preset) },
            onDismiss = { deleting = null },
            destructive = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TaskCard(
    icon: ImageVector,
    shape: RoundedPolygon,
    accent: Accent,
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit
) {
    DolbyCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ShapedIcon(
                icon, shape = shape, size = 52.dp,
                container = accent.container, content = accent.onContainer
            )
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        content()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TwoButtons(
    first: String,
    onFirst: () -> Unit,
    second: String,
    onSecond: () -> Unit,
    enabled: Boolean
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onFirst,
            enabled = enabled,
            modifier = Modifier.weight(1f).height(48.dp),
            shapes = ButtonDefaults.shapes()
        ) { Text(first, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        FilledTonalButton(
            onClick = onSecond,
            enabled = enabled,
            modifier = Modifier.weight(1f).height(48.dp),
            shapes = ButtonDefaults.shapes()
        ) { Text(second, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** [onImport] returns true when the code was accepted. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShareCodeCard(onImport: (String) -> Boolean) {
    var code by rememberSaveable { mutableStateOf("") }
    TaskCard(
        Icons.Rounded.Groups, MaterialShapes.Clover8Leaf, Accent.Tertiary,
        stringResource(R.string.preset_share_title),
        stringResource(R.string.preset_share_desc)
    ) {
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.preset_share_import_hint)) },
            maxLines = 3,
            shape = MaterialTheme.shapes.large
        )
        FilledTonalButton(
            onClick = { if (onImport(code.trim())) code = "" },
            enabled = code.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shapes = ButtonDefaults.shapes()
        ) { Text(stringResource(R.string.preset_share_import)) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UserPresetCard(
    preset: EqualizerPreset,
    enabled: Boolean,
    onFile: () -> Unit,
    onCopy: () -> Unit,
    onCode: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    DolbyCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(preset.name, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    stringResource(R.string.eq_band_count, preset.bandMode.bandCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MiniCurve(preset.bandGains.map { it.gain }, Modifier.width(120.dp).height(40.dp))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            ActionIcon(
                Icons.Rounded.SaveAlt, stringResource(R.string.preset_export_single),
                onFile, enabled = enabled
            )
            ActionIcon(
                Icons.Rounded.ContentCopy, stringResource(R.string.preset_copy_clipboard),
                onCopy, enabled = enabled
            )
            ActionIcon(
                Icons.Rounded.Tag, stringResource(R.string.preset_share_generate),
                onCode, enabled = enabled
            )
            ActionIcon(
                Icons.Rounded.Share, stringResource(R.string.preset_share),
                onShare, enabled = enabled
            )
            ActionIcon(
                Icons.Rounded.Delete, stringResource(R.string.a11y_delete),
                onDelete, enabled = enabled
            )
        }
    }
}
