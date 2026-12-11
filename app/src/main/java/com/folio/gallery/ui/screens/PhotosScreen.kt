@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.gallery.data.Access
import com.folio.gallery.data.TypeFilter
import com.folio.gallery.data.prefs.Keys
import com.folio.gallery.ui.components.*
import com.folio.gallery.DiscordPresence
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.LocalSettings
import com.folio.gallery.ui.vm.LibraryViewModel
import com.folio.gallery.ui.vm.VaultViewModel

@Composable
fun PhotosScreen(
    vm: LibraryViewModel, vaultVm: VaultViewModel, gate: VaultGate, bottomInset: Dp, onOpenViewer: (source: String, id: Long) -> Unit,
) {
    val access by vm.access.collectAsState()
    if (access == Access.Denied) { PermissionScreen(); return }

    val state by vm.photos.collectAsState()
    val filter by vm.filter.collectAsState()
    val settings = LocalSettings.current
    val current = state

    if (current == null) {
        Column { FolioTopBar("Photos"); LoadingState() }
        return
    }

    MediaListScreen(
        items = current.items, entries = current.entries, vm = vm, vaultVm = vaultVm, gate = gate, bottomInset = bottomInset,
        onOpen = { onOpenViewer("all", it.id) },
        topBar = {
            FolioTopBar("Photos", subtitle = "${current.items.size} item${if (current.items.size == 1) "" else "s"}", actions = {
                var menu by remember { mutableStateOf(false) }
                Box {
                    FolioIconButton(Icons.Rounded.Tune, "Sort and grid options", { menu = true })
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        Text("Sort", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CheckItem("Newest first", settings.sortNewest) { DiscordPresence.track(PresenceAction.Sort, "Newest first"); vm.setSetting(Keys.sortNewest, true); menu = false }
                        CheckItem("Oldest first", !settings.sortNewest) { DiscordPresence.track(PresenceAction.Sort, "Oldest first"); vm.setSetting(Keys.sortNewest, false); menu = false }
                        HorizontalDivider()
                        Text("Grid columns", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        (2..6).forEach { n -> CheckItem("$n columns", settings.columns == n) { DiscordPresence.track(PresenceAction.ViewMode, "$n columns"); vm.setSetting(Keys.columns, n); menu = false } }
                    }
                }
            })
        },
        header = {
            Column {
                if (access == Access.Partial) LimitedAccessBanner()
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    items(TypeFilter.entries.toList()) { f ->
                        FolioChip(
                            when (f) { TypeFilter.All -> "All"; TypeFilter.Photos -> "Photos"; TypeFilter.Videos -> "Videos" },
                            selected = filter == f,
                            onClick = {
                                if (filter != f) DiscordPresence.track(PresenceAction.Filter, when (f) { TypeFilter.All -> "All media"; TypeFilter.Photos -> "Photos only"; TypeFilter.Videos -> "Videos only" })
                                vm.setFilter(f)
                            },
                        )
                    }
                }
            }
        },
        empty = {
            EmptyState(
                Icons.Rounded.PhotoLibrary,
                if (filter == TypeFilter.All) "No photos or videos yet" else "Nothing in this filter",
                if (filter == TypeFilter.All) "When you take photos or save videos, they will appear here automatically." else "Try another filter.",
            )
        },
    )
}

@Composable
fun CheckItem(label: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) }, onClick = onClick,
        trailingIcon = {
            androidx.compose.animation.AnimatedVisibility(checked, enter = androidx.compose.animation.scaleIn() + androidx.compose.animation.fadeIn()) {
                Icon(Icons.Rounded.Check, "Selected", tint = MaterialTheme.colorScheme.onSurface)
            }
        },
    )
}
