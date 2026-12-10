@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.vm.LibraryViewModel

/**
 * Collections live inside Folio (stored in its own database). They are NOT folders on the phone,
 * and the screen says so.
 */
@Composable
fun CollectionsScreen(vm: LibraryViewModel, bottomInset: Dp, onOpenFavorites: () -> Unit, onOpenCollection: (Long) -> Unit, onOpenVault: () -> Unit) {
    val collections by vm.collections.collectAsState()
    val items by vm.collectionItems.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val all by vm.sortedAll.collectAsState()
    var creating by remember { mutableStateOf(false) }
    val byId = remember(all) { all.orEmpty().associateBy { it.id } }
    val sizePx = rememberThumbSize(2)

    Column(Modifier.fillMaxSize()) {
        FolioTopBar("Collections", subtitle = "Saved inside Folio. Your files stay where they are.", actions = {
            IconButton(onClick = { creating = true }) { Icon(Icons.Rounded.Add, "New collection") }
        })
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SpecialRow(Icons.Rounded.Favorite, "Favorites", "${favorites.count { it in byId }} item${if (favorites.count { it in byId } == 1) "" else "s"}", onOpenFavorites)
                    SpecialRow(Icons.Rounded.Lock, "Private album", "Encrypted. Needs your fingerprint or screen lock", onOpenVault)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Your collections", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
            }
            if (collections.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No collections yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Select photos in any grid and choose Add to collection, or tap + to start one.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
            items(collections, key = { "c${it.id}" }) { c ->
                val ids = items[c.id].orEmpty()
                val present = ids.mapNotNull { byId[it] }
                Column(Modifier.clip(RoundedCornerShape(22.dp)).clickable { onOpenCollection(c.id) }) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        val cover = present.maxByOrNull { it.sortTime }
                        if (cover != null) MediaThumb(cover, sizePx, Modifier.fillMaxSize())
                        else Icon(Icons.Rounded.Collections, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
                    Text("${present.size} item${if (present.size == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
        }
    }
    if (creating) NameDialog("New collection", "", "Create", onDismiss = { creating = false }, onConfirm = { vm.createCollection(it); creating = false })
}

@Composable
private fun SpecialRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
