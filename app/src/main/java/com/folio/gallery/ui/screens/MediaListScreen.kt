@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.gallery.data.MediaFile
import com.folio.gallery.domain.GridEntry
import com.folio.gallery.domain.Library
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.theme.LocalSettings
import com.folio.gallery.ui.vm.LibraryViewModel
import com.folio.gallery.ui.vm.VaultViewModel

/**
 * The shared "grid of media with selection" screen used by Photos, album detail, collection detail,
 * favorites, videos and search results.
 */
@Composable
fun MediaListScreen(
    items: List<MediaFile>,
    vm: LibraryViewModel,
    vaultVm: VaultViewModel,
    gate: VaultGate,
    bottomInset: Dp,
    onOpen: (MediaFile) -> Unit,
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    entries: List<GridEntry>? = null,
    header: @Composable () -> Unit = {},
    empty: @Composable () -> Unit,
    extraSelectionActions: (@Composable RowScope.(List<MediaFile>, SelectionState) -> Unit)? = null,
) {
    val selection = remember { SelectionState() }
    val favorites by vm.favorites.collectAsState()
    val columns = LocalSettings.current.columns
    val rows = entries ?: remember(items) { Library.groupByDate(items) }

    BackHandler(selection.active) { selection.clear() }

    val extra: (@Composable RowScope.(List<MediaFile>) -> Unit)? =
        if (extraSelectionActions == null) null else { picked -> extraSelectionActions.invoke(this, picked, selection) }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (selection.active) {
                SelectionTopBar(
                    count = selection.count, total = items.size, onClose = { selection.clear() },
                    onToggleAll = { if (selection.count >= items.size) selection.clear() else selection.setAll(items.map { it.id }) },
                )
            } else topBar()
            header()
            if (items.isEmpty()) empty() else {
                MediaGrid(
                    entries = rows, columns = columns, selection = selection, favorites = favorites, onOpen = onOpen,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = bottomInset + 100.dp),
                )
            }
        }
        if (selection.active) {
            SelectionActionBar(
                selection = selection, allItems = items, vm = vm, vaultVm = vaultVm, gate = gate,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset + 12.dp),
                extra = extra,
            )
        }
    }
}
