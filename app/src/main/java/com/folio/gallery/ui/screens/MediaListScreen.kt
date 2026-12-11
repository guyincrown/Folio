@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.folio.gallery.DiscordPresence
import com.folio.gallery.PresenceAction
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

    // Discord: describe selecting as managing photos, with a count only (never names).
    LaunchedEffect(selection.count) {
        if (selection.count > 0) DiscordPresence.track(PresenceAction.Select, DiscordPresence.count(selection.count))
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            AnimatedContent(
                selection.active,
                transitionSpec = { fadeIn(tween(200)) + slideInVertically { -it / 4 } togetherWith fadeOut(tween(120)) },
                label = "selectionHeader",
            ) { selecting ->
                if (selecting) {
                    SelectionTopBar(
                        count = selection.count, total = items.size, onClose = { selection.clear() },
                        onToggleAll = { if (selection.count >= items.size) selection.clear() else selection.setAll(items.map { it.id }) },
                    )
                } else topBar()
            }
            header()
            AnimatedContent(items.isEmpty(), Modifier.weight(1f), transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "listEmpty") { isEmpty ->
                if (isEmpty) Box(Modifier.fillMaxSize()) { empty() } else {
                    MediaGrid(
                        entries = rows, columns = columns, selection = selection, favorites = favorites, onOpen = onOpen,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomInset + if (selection.active) 96.dp else 24.dp),
                    )
                }
            }
        }
        AnimatedVisibility(
            selection.active, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.78f, stiffness = 420f)) { it } + fadeIn(tween(160)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(140)),
        ) {
            SelectionActionBar(
                selection = selection, allItems = items, vm = vm, vaultVm = vaultVm, gate = gate,
                modifier = Modifier.padding(bottom = bottomInset + 12.dp),
                extra = extra,
            )
        }
    }
}
