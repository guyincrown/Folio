@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.folio.gallery.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.folio.gallery.data.MediaFile
import com.folio.gallery.domain.GridEntry
import com.folio.gallery.domain.Library
import com.folio.gallery.ui.theme.LocalSettings

@Stable
class SelectionState {
    var ids by mutableStateOf<Set<Long>>(emptySet())
        private set
    val active: Boolean get() = ids.isNotEmpty()
    val count: Int get() = ids.size
    fun toggle(id: Long) { ids = if (id in ids) ids - id else ids + id }
    fun setAll(all: Collection<Long>) { ids = all.toSet() }
    fun addAll(all: Collection<Long>) { ids = ids + all }
    fun removeAll(all: Collection<Long>) { ids = ids - all.toSet() }
    fun clear() { ids = emptySet() }
}

/** A thumbnail decoded at (at most) [sizePx], never at full resolution. */
@Composable
fun MediaThumb(item: MediaFile, sizePx: Int, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val ctx = LocalContext.current
    val request = remember(item.id, item.sortTime, sizePx) {
        ImageRequest.Builder(ctx)
            .data(item.uri)
            .size(sizePx)
            .memoryCacheKey("t${item.id}_$sizePx")
            .crossfade(120)
            .apply { if (item.isVideo) videoFrameMillis(1000) }
            .build()
    }
    AsyncImage(model = request, contentDescription = null, modifier = modifier, contentScale = contentScale)
}

@Composable
fun rememberThumbSize(columns: Int): Int {
    val density = LocalDensity.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val quality = LocalSettings.current.quality
    val factor = when (quality) { 0 -> 0.7f; 2 -> 1.5f; else -> 1f }
    return remember(columns, density.density, widthDp, factor) {
        ((widthDp * density.density / columns) * factor).toInt().coerceIn(120, 720)
    }
}

@Composable
fun MediaGrid(
    entries: List<GridEntry>,
    columns: Int,
    selection: SelectionState,
    favorites: Set<Long>,
    onOpen: (MediaFile) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val haptic = rememberHaptic()
    val sizePx = rememberThumbSize(columns)
    val selecting = selection.active
    val selected = selection.ids

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        items(
            entries,
            key = { it.key },
            span = { if (it is GridEntry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { if (it is GridEntry.Header) 0 else 1 },
        ) { entry ->
            when (entry) {
                is GridEntry.Header -> DateHeader(
                    entry, selecting,
                    allSelected = entry.ids.all { it in selected },
                    onToggle = {
                        if (entry.ids.all { it in selected }) selection.removeAll(entry.ids) else selection.addAll(entry.ids)
                    },
                )
                is GridEntry.Media -> {
                    val item = entry.item
                    MediaTile(
                        item = item, sizePx = sizePx,
                        selected = item.id in selected, selecting = selecting, favorite = item.id in favorites,
                        onClick = { if (selecting) selection.toggle(item.id) else onOpen(item) },
                        onLongClick = { haptic(); selection.toggle(item.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DateHeader(h: GridEntry.Header, selecting: Boolean, allSelected: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 18.dp, bottom = 6.dp).heightIn(min = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(h.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        if (selecting) {
            IconButton(onClick = onToggle, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (allSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    if (allSelected) "Deselect this day" else "Select this day",
                    tint = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun MediaTile(
    item: MediaFile, sizePx: Int, selected: Boolean, selecting: Boolean, favorite: Boolean,
    onClick: () -> Unit, onLongClick: () -> Unit,
) {
    val anim = LocalSettings.current.animations
    var appeared by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(item.id) { appeared = true }
    val reveal by animateFloatAsState(if (!anim || appeared) 1f else 0.88f, tween(if (anim) 260 else 0), label = "tileReveal")
    val alpha by animateFloatAsState(if (!anim || appeared) 1f else 0.35f, tween(if (anim) 260 else 0), label = "tileAlpha")
    val scale by animateFloatAsState((if (selected) 0.94f else 1f) * reveal, tween(if (anim) 190 else 0), label = "tileScale")
    val radius by animateDpAsState(if (selected) 16.dp else 11.dp, tween(if (anim) 220 else 0), label = "tileRadius")
    val kind = if (item.isVideo) "Video" else "Photo"
    val interaction = remember(item.id) { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.965f else 1f, tween(120), label = "tilePress")

    Box(
        Modifier.aspectRatio(1f).graphicsLayer { this.alpha = alpha }.clip(RoundedCornerShape(11.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .semantics { contentDescription = "$kind, ${item.name}"; this.selected = selected }
            .combinedClickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { scaleX = scale * pressScale; scaleY = scale * pressScale }.clip(RoundedCornerShape(radius))) {
            MediaThumb(item, sizePx, Modifier.fillMaxSize())
            if (selected) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
        }
        if (item.isVideo) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(9.dp))
                    .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(13.dp), tint = Color.White)
                if (item.durationMs > 0) {
                    Spacer(Modifier.width(2.dp))
                    Text(Library.formatDuration(item.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
        if (favorite && !selecting) {
            Icon(Icons.Rounded.Favorite, null, Modifier.align(Alignment.BottomStart).padding(6.dp).size(15.dp), tint = Color.White.copy(alpha = 0.95f))
        }
        if (selecting) {
            Box(Modifier.align(Alignment.TopStart).padding(8.dp)) {
                if (selected) {
                    Icon(
                        Icons.Rounded.CheckCircle, null, Modifier.size(22.dp).clip(CircleShape).background(Color.White),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(Icons.Rounded.RadioButtonUnchecked, null, Modifier.size(22.dp), tint = Color.White.copy(alpha = 0.85f))
                }
            }
        }
    }
}
