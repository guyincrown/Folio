@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.folio.gallery.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.Folio
import com.folio.gallery.ui.theme.FolioShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.gallery.data.Access
import com.folio.gallery.DiscordPresence
import com.folio.gallery.data.Album
import com.folio.gallery.data.MediaFile
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.vm.LibraryViewModel

private val pinnedNames = listOf("camera", "screenshots", "download", "downloads")

/** One row in the albums grid. Virtual entries (all videos) are labelled so they are never mistaken for folders. */
private data class AlbumCardData(val key: String, val title: String, val count: Int, val cover: MediaFile, val route: String, val virtual: Boolean)

@Composable
fun AlbumsScreen(vm: LibraryViewModel, bottomInset: Dp, onOpenAlbum: (route: String) -> Unit) {
    val access by vm.access.collectAsState()
    if (access == Access.Denied) { PermissionScreen(); return }

    val albums by vm.albums.collectAsState()
    val all by vm.sortedAll.collectAsState()
    var sort by rememberSaveable { mutableIntStateOf(0) } // 0 name, 1 item count, 2 newest
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }

    if (all == null) { Column { FolioTopBar("Albums"); LoadingState() }; return }

    val cards = remember(albums, all, sort, query) {
        fun Album.toCard() = AlbumCardData("a${bucketId}", name, count, cover, "album/$bucketId", false)
        val comparator: Comparator<Album> = when (sort) {
            1 -> compareByDescending<Album> { it.count }.thenBy { it.name.lowercase() }
            2 -> compareByDescending<Album> { it.newest }
            else -> compareBy<Album> { it.name.lowercase() }
        }
        val pinned = albums.filter { it.name.lowercase() in pinnedNames }.sortedBy { pinnedNames.indexOf(it.name.lowercase()) }
        val rest = albums.filterNot { it in pinned }.sortedWith(comparator)
        val videos = all.orEmpty().filter { it.isVideo }
        val videoCard = videos.firstOrNull()?.let { AlbumCardData("videos", "Videos", videos.size, it, "videos", true) }
        val list = pinned.map { it.toCard() } + listOfNotNull(videoCard) + rest.map { it.toCard() }
        if (query.isBlank()) list else list.filter { it.title.contains(query.trim(), ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize()) {
        AnimatedContent(
            searching,
            transitionSpec = { (fadeIn(tween(200)) + slideInVertically { -it / 3 }) togetherWith fadeOut(tween(120)) },
            label = "albumsHeader",
        ) { isSearching ->
            if (isSearching) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp).heightIn(min = 60.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    FolioIconButton(Icons.Rounded.Close, "Close search", { searching = false; query = "" })
                    Spacer(Modifier.width(10.dp))
                    FolioSearchField(query, { query = it }, "Search albums", Modifier.weight(1f).focusRequester(focus))
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            } else {
                FolioTopBar("Albums", subtitle = "${cards.size} album${if (cards.size == 1) "" else "s"}", actions = {
                    FolioIconButton(Icons.Rounded.Search, "Search albums", { DiscordPresence.track(PresenceAction.SearchAlbums, "Finding an album"); searching = true })
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        FolioIconButton(Icons.Rounded.SwapVert, "Sort albums", { menu = true })
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            CheckItem("Name", sort == 0) { DiscordPresence.track(PresenceAction.SortAlbums, "By name"); sort = 0; menu = false }
                            CheckItem("Most items", sort == 1) { DiscordPresence.track(PresenceAction.SortAlbums, "Most items first"); sort = 1; menu = false }
                            CheckItem("Recently updated", sort == 2) { DiscordPresence.track(PresenceAction.SortAlbums, "Recently updated"); sort = 2; menu = false }
                        }
                    }
                })
            }
        }

        if (cards.isEmpty()) {
            EmptyState(
                Icons.Rounded.Folder,
                if (query.isNotBlank()) "No album matches \"${query.trim()}\"" else "No albums yet",
                if (query.isNotBlank()) "Check the spelling or try a shorter name." else "Folders that contain photos or videos will appear here.",
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 24.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(cards, key = { _, it -> it.key }) { i, c ->
                    AlbumCard(c, Modifier.animateItem().revealOnAppear(c.key, delayMs = (i.coerceAtMost(10)) * 30)) { onOpenAlbum(c.route) }
                }
            }
        }
    }
}


@Composable
private fun AlbumCard(c: AlbumCardData, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val sizePx = rememberThumbSize(2)
    val interaction = remember(c.key) { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier.pressBounce(interaction, 0.96f).clip(FolioShape.card).clickable(
            interactionSource = interaction, indication = null,
            role = Role.Button, onClickLabel = "Open ${c.title}", onClick = onClick,
        ),
    ) {
        MediaThumb(
            c.cover, sizePx,
            Modifier.fillMaxWidth().aspectRatio(1f).clip(FolioShape.card).background(Folio.colors.tile),
        )
        Spacer(Modifier.height(10.dp))
        Text(c.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${c.count} item${if (c.count == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall, color = Folio.colors.muted)
            if (c.virtual) Tag("All videos")
        }
    }
}
