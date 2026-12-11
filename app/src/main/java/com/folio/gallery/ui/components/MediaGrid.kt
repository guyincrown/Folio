@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.folio.gallery.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import com.folio.gallery.ui.theme.Folio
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
            .crossfade(160)
            .allowHardware(true)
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
    // Each tile fades in the first time it is ever shown in this grid; scrolling back never replays it.
    val revealed = remember { HashSet<Long>() }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        state = state,
        contentPadding = PaddingValues(
            start = 6.dp, end = 6.dp,
            top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding(),
        ),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        itemsIndexed(
            entries,
            key = { _, it -> it.key },
            span = { _, it -> if (it is GridEntry.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { _, it -> if (it is GridEntry.Header) 0 else 1 },
        ) { index, entry ->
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
                    val first = remember(item.id) { revealed.add(item.id) }
                    MediaTile(
                        item = item, sizePx = sizePx,
                        selected = item.id in selected, selecting = selecting, favorite = item.id in favorites,
                        onClick = { if (selecting) selection.toggle(item.id) else onOpen(item) },
                        onLongClick = { haptic(); selection.toggle(item.id) },
                        modifier = Modifier.revealOnAppear(item.id, delayMs = if (index < 30) index * 12 else 0, lift = 8, enabled = first),
                    )
                }
            }
        }
    }
}

@Composable
private fun DateHeader(h: GridEntry.Header, selecting: Boolean, allSelected: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 20.dp, bottom = 8.dp).heightIn(min = 30.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(h.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        AnimatedVisibility(selecting, enter = fadeIn() + scaleIn(initialScale = 0.6f), exit = fadeOut() + scaleOut(targetScale = 0.6f)) {
            IconButton(onClick = onToggle, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (allSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    if (allSelected) "Deselect this day" else "Select this day",
                    tint = if (allSelected) MaterialTheme.colorScheme.onSurface else Folio.colors.muted,
                )
            }
        }
    }
}

@Composable
fun MediaTile(
    item: MediaFile, sizePx: Int, selected: Boolean, selecting: Boolean, favorite: Boolean,
    onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val anim = LocalSettings.current.animations
    val scale by animateFloatAsState(if (selected) 0.88f else 1f, if (anim) spring(dampingRatio = 0.6f, stiffness = 600f) else snap<Float>(), label = "tileScale")
    val radius by animateDpAsState(if (selected) 18.dp else 10.dp, tween(if (anim) 220 else 0), label = "tileRadius")
    val kind = if (item.isVideo) "Video" else "Photo"
    val interaction = remember(item.id) { MutableInteractionSource() }

    Box(
        modifier.aspectRatio(1f)
            .semantics { contentDescription = "$kind, ${item.name}"; this.selected = selected }
            .pressBounce(interaction, 0.95f)
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick)
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    scaleX = scale; scaleY = scale
                    shape = RoundedCornerShape(radius); clip = true
                }
                .background(Folio.colors.tile)
        ) {
            MediaThumb(item, sizePx, Modifier.fillMaxSize())
            if (selected) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
        }
        if (item.isVideo) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(12.dp), tint = Color.White)
                if (item.durationMs > 0) {
                    Spacer(Modifier.width(2.dp))
                    Text(Library.formatDuration(item.durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
        AnimatedVisibility(
            favorite && !selecting, Modifier.align(Alignment.BottomStart).padding(6.dp),
            enter = scaleIn(spring(dampingRatio = 0.45f, stiffness = 500f)) + fadeIn(), exit = scaleOut() + fadeOut(),
        ) { Icon(Icons.Rounded.Favorite, null, Modifier.size(15.dp), tint = Color.White.copy(alpha = 0.95f)) }
        AnimatedVisibility(
            selecting, Modifier.align(Alignment.TopStart).padding(7.dp),
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.5f), exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.5f),
        ) {
            AnimatedContent(
                selected,
                transitionSpec = { (scaleIn(spring(dampingRatio = 0.5f, stiffness = 700f), initialScale = 0.4f) + fadeIn()) togetherWith fadeOut(tween(90)) },
                label = "check",
            ) { on ->
                if (on) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp).clip(CircleShape).background(Color.Black), tint = Color.White)
                else Icon(Icons.Rounded.RadioButtonUnchecked, null, Modifier.size(22.dp), tint = Color.White.copy(alpha = 0.9f))
            }
        }
    }
}
