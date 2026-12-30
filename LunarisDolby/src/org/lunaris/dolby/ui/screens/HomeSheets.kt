/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.lunaris.dolby.R
import org.lunaris.dolby.ui.kit.ListRow
import org.lunaris.dolby.ui.kit.ShapedIcon
import org.lunaris.dolby.ui.kit.startSettings

private class SearchTarget(
    val route: String,
    val title: Int,
    val icon: ImageVector,
    val keywords: String
)

private val extraTargets by lazy {
    listOf(
        SearchTarget(
            Screen.Equalizer.route, R.string.dolby_preset, Icons.Rounded.Search,
            "equalizer eq bands preset gain curve frequency"
        ),
        SearchTarget(
            Screen.Sound.route, R.string.dolby_category_adv_settings, Icons.Rounded.Search,
            "bass mid treble virtualizer dialogue boost high pass volume surround"
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureSearch(onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val targets = remember {
        extraTargets + toolEntries.map { SearchTarget(it.route, it.title, it.icon, it.keywords) }
    }
    val results = targets.filter {
        val text = query.trim()
        text.isEmpty() || context.getString(it.title).contains(text, ignoreCase = true) ||
            it.keywords.contains(text, ignoreCase = true)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .focusRequester(focus),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(results, key = { _, target -> target.route }) { index, target ->
                ListRow(
                    title = stringResource(target.title),
                    index = index,
                    count = results.size,
                    onClick = { onOpen(target.route) },
                    leading = { ShapedIcon(target.icon, size = 40.dp) }
                )
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

private const val REPOSITORY =
    "https://github.com/crdroidandroid/android_hardware_nothing/tree/16.0/dolby/LunarisDolby"

private class Contributor(val name: String, val user: String, val work: String)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CreditsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) = context.startSettings(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    val people = listOf(
        Contributor("MySelly", "MySelly", stringResource(R.string.credits_contributor_myselly)),
        Contributor("Ghost", "Ghosuto", "Rewrite Dolby in Compose (Lunaris Dolby)"),
        Contributor("Adithya R", "adithya2306", "AOSPA Dolby Manager (Initial Code)"),
        Contributor("Kenway", "kenway214", "Base & Treble Changes, EQ Tuning"),
        Contributor("tranQuila", "MrTopia", "Adding per-device dolby state memory")
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShapedIcon(
                        Icons.Rounded.Favorite,
                        shape = MaterialShapes.Sunny,
                        size = 96.dp,
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        content = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        stringResource(R.string.credits_title),
                        style = MaterialTheme.typography.headlineMediumEmphasized
                    )
                    Text(
                        stringResource(R.string.credits_thanks),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            itemsIndexed(people) { index, person ->
                ListRow(
                    title = person.name,
                    supporting = person.work,
                    index = index,
                    count = people.size + 1,
                    onClick = { open("https://github.com/${person.user}") },
                    leading = { ShapedIcon(Icons.Rounded.Person, size = 40.dp) },
                    trailing = { OpenIcon() }
                )
            }
            item {
                ListRow(
                    title = stringResource(R.string.credits_view_github),
                    supporting = stringResource(R.string.credits_github_repo_name),
                    index = people.size,
                    count = people.size + 1,
                    onClick = { open(REPOSITORY) },
                    leading = {
                        ShapedIcon(
                            Icons.Rounded.Code,
                            shape = MaterialShapes.Cookie4Sided,
                            size = 40.dp,
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            content = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    },
                    trailing = { OpenIcon() }
                )
            }
        }
    }
}

@Composable
private fun OpenIcon() {
    Icon(
        Icons.AutoMirrored.Rounded.OpenInNew,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
