@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.folio.gallery.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import com.folio.gallery.data.Access
import com.folio.gallery.DiscordPresence
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.Folio
import com.folio.gallery.ui.theme.FolioShape
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.vm.LibraryViewModel
import com.folio.gallery.ui.vm.VaultViewModel

@Composable
fun SearchScreen(
    vm: LibraryViewModel, vaultVm: VaultViewModel, gate: VaultGate, bottomInset: Dp,
    onOpenViewer: (source: String, id: Long) -> Unit,
) {
    val access by vm.access.collectAsState()
    if (access == Access.Denied) { PermissionScreen(); return }

    val query by vm.query.collectAsState()
    val results by vm.searchResults.collectAsState()
    val recents by vm.recentSearches.collectAsState()
    val suggestions by vm.suggestions.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current

    // Discord: the query itself is never sent, only that the user is searching.
    LaunchedEffect(query.isBlank()) { if (query.isNotBlank()) DiscordPresence.track(PresenceAction.Search) }

    MediaListScreen(
        items = if (query.isBlank()) emptyList() else results,
        vm = vm, vaultVm = vaultVm, gate = gate, bottomInset = bottomInset,
        onOpen = { vm.saveSearch(query); onOpenViewer("search", it.id) },
        topBar = {
            Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)) {
                    FolioLogo(30.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Search", style = MaterialTheme.typography.headlineMedium)
                }
                FolioSearchField(
                    query, { vm.query.value = it }, "Names, albums, types, months",
                    onSearch = { DiscordPresence.track(PresenceAction.Search); vm.saveSearch(query); keyboard?.hide() },
                    onClear = { DiscordPresence.track(PresenceAction.ClearSearch); vm.query.value = "" },
                )
            }
        },
        header = {
            AnimatedVisibility(query.isNotBlank(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                AnimatedContent(results.size, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) }, label = "resultCount") { n ->
                    Text(
                        "$n result${if (n == 1) "" else "s"}", style = MaterialTheme.typography.labelLarge,
                        color = Folio.colors.muted, modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
                    )
                }
            }
        },
        empty = {
            if (query.isBlank()) {
                LazyHome(recents, suggestions, onPick = { DiscordPresence.track(PresenceAction.Search); vm.query.value = it; vm.saveSearch(it) }, onRemove = { vm.removeSearch(it) }, onClear = { vm.clearSearches() })
            } else {
                EmptyState(Icons.Rounded.Search, "No matches", "Nothing in your library matches \"${query.trim()}\". Search looks at file names, album names, media type and month or year.")
            }
        },
    )
}

@Composable
private fun LazyHome(recents: List<String>, suggestions: List<String>, onPick: (String) -> Unit, onRemove: (String) -> Unit, onClear: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
        if (recents.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onClear, shape = FolioShape.pill) { Text("Clear", color = Folio.colors.muted) }
            }
            SettingsCard(Modifier.padding(top = 6.dp).animateContentSize()) {
                recents.forEach { r ->
                    key(r) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp).clip(RoundedCornerShape(22.dp)).clickable { onPick(r) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.History, null, Modifier.size(20.dp), tint = Folio.colors.muted)
                            Spacer(Modifier.width(14.dp))
                            Text(r, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            IconButton(onClick = { onRemove(r) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.Close, "Remove $r from history", Modifier.size(18.dp), tint = Folio.colors.muted) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        if (suggestions.isNotEmpty()) {
            Text("In your library", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp))
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEachIndexed { i, sug -> FolioChip(sug, selected = false, onClick = { onPick(sug) }, modifier = Modifier.revealOnAppear(sug, i.coerceAtMost(12) * 25)) }
            }
            Spacer(Modifier.height(140.dp))
        } else if (recents.isEmpty()) {
            EmptyState(Icons.Rounded.Search, "Search your library", "Find photos and videos by file name, album, type, or the month and year they were taken.")
        }
    }
}
