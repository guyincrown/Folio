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

    MediaListScreen(
        items = if (query.isBlank()) emptyList() else results,
        vm = vm, vaultVm = vaultVm, gate = gate, bottomInset = bottomInset,
        onOpen = { DiscordPresence.trackAction("Opening Search Result", it.name); vm.saveSearch(query); onOpenViewer("search", it.id) },
        topBar = {
            Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                TextField(
                    value = query, onValueChange = { vm.query.value = it }, singleLine = true,
                    placeholder = { Text("Search names, albums, types, months") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Rounded.Close, "Clear search") } },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = searchFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { DiscordPresence.trackAction("Searching Photos", query.ifBlank { "Browsing the library" }); vm.saveSearch(query); keyboard?.hide() }),
                )
            }
        },
        header = {
            if (query.isNotBlank()) {
                Text(
                    "${results.size} result${if (results.size == 1) "" else "s"}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
        },
        empty = {
            if (query.isBlank()) {
                LazyHome(recents, suggestions, onPick = { DiscordPresence.trackAction("Searching Photos", it); vm.query.value = it; vm.saveSearch(it) }, onRemove = { vm.removeSearch(it) }, onClear = { vm.clearSearches() })
            } else {
                EmptyState(Icons.Rounded.Search, "No matches", "Nothing in your library matches \"${query.trim()}\". Search looks at file names, album names, media type and month or year.")
            }
        },
    )
}

@Composable
private fun LazyHome(recents: List<String>, suggestions: List<String>, onPick: (String) -> Unit, onRemove: (String) -> Unit, onClear: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 4.dp)) {
        if (recents.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Recent", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onClear) { Text("Clear history") }
            }
            recents.forEach { r ->
                Row(Modifier.fillMaxWidth().clickable { onPick(r) }.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(14.dp))
                    Text(r, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    IconButton(onClick = { onRemove(r) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.Close, "Remove $r from history", Modifier.size(18.dp)) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (suggestions.isNotEmpty()) {
            Text("In your library", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { s -> SuggestionChip(onClick = { onPick(s) }, label = { Text(s) }) }
            }
        } else if (recents.isEmpty()) {
            EmptyState(Icons.Rounded.Search, "Search your library", "Find photos and videos by file name, album, type, or the month and year they were taken.")
        }
    }
}
