@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.Folio
import com.folio.gallery.ui.theme.FolioShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.gallery.ui.components.*
import com.folio.gallery.DiscordPresence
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
    val favCount = favorites.count { it in byId }

    Column(Modifier.fillMaxSize()) {
        FolioTopBar("Collections", subtitle = "Saved inside Folio. Your files stay where they are.", actions = {
            FolioIconButton(Icons.Rounded.Add, "New collection", { DiscordPresence.track(PresenceAction.CreateCollection); creating = true })
        })
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomInset + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SpecialRow(Icons.Rounded.Favorite, Color(0xFFFF5A6E), "Favorites", "$favCount item${if (favCount == 1) "" else "s"}", onOpenFavorites, Modifier.revealOnAppear("fav"))
                    SpecialRow(Icons.Rounded.Lock, Color(0xFF8FB4FF), "Private album", "Encrypted. Needs your fingerprint or screen lock", onOpenVault, Modifier.revealOnAppear("vault", 40))
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Your collections", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            }
            if (collections.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp).revealOnAppear("empty"), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(Folio.colors.field), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Collections, null, tint = Folio.colors.muted)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("No collections yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Select photos in any grid and choose Add to collection, or tap + to start one.",
                            style = MaterialTheme.typography.bodyMedium, color = Folio.colors.muted, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        FolioButton("New collection", { DiscordPresence.track(PresenceAction.CreateCollection); creating = true }, icon = Icons.Rounded.Add)
                    }
                }
            }
            itemsIndexed(collections, key = { _, c -> "c${c.id}" }) { i, c ->
                val present = items[c.id].orEmpty().mapNotNull { byId[it] }
                val interaction = remember(c.id) { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Column(
                    Modifier.animateItem().revealOnAppear(c.id, delayMs = i.coerceAtMost(10) * 30)
                        .pressBounce(interaction, 0.96f).clip(FolioShape.card)
                        .clickable(interactionSource = interaction, indication = null) { onOpenCollection(c.id) },
                ) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(FolioShape.card).background(Folio.colors.tile),
                        contentAlignment = Alignment.Center,
                    ) {
                        val cover = present.maxByOrNull { it.sortTime }
                        if (cover != null) MediaThumb(cover, sizePx, Modifier.fillMaxSize())
                        else Icon(Icons.Rounded.Collections, null, tint = Folio.colors.muted)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
                    Text("${present.size} item${if (present.size == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall, color = Folio.colors.muted, modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
        }
    }
    if (creating) NameDialog("New collection", "", "Create", onDismiss = { creating = false }, onConfirm = { DiscordPresence.track(PresenceAction.CreateCollection, it); vm.createCollection(it); creating = false })
}

@Composable
private fun SpecialRow(icon: ImageVector, accent: Color, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier.fillMaxWidth().pressBounce(interaction, 0.97f).clip(FolioShape.card).background(Folio.colors.field)
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = accent)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Folio.colors.muted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Folio.colors.muted)
    }
}
