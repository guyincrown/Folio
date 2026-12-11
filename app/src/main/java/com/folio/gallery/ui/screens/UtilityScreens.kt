@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import com.folio.gallery.DiscordPresence
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.Folio
import com.folio.gallery.ui.theme.FolioShape
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.folio.gallery.data.MediaFile
import com.folio.gallery.domain.DuplicateFinder
import com.folio.gallery.domain.GridEntry
import com.folio.gallery.domain.Library
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.theme.LocalMessage
import com.folio.gallery.ui.theme.LocalSettings
import com.folio.gallery.ui.vm.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Recently deleted: the Android 11+ system recycle bin, with real restore. */
@Composable
fun TrashScreen(vm: LibraryViewModel, bottomInset: Dp, onBack: () -> Unit) {
    val trash by vm.trash.collectAsState()
    val actions = rememberMediaActions()
    val message = LocalMessage.current
    val selection = remember { SelectionState() }
    var confirmForever by remember { mutableStateOf(false) }
    val items = trash

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (selection.active) SelectionTopBar(selection.count, items?.size ?: 0, { selection.clear() }, {
                if (selection.count >= (items?.size ?: 0)) selection.clear() else selection.setAll(items.orEmpty().map { it.id })
            }) else FolioTopBar("Recently deleted", onBack = onBack, subtitle = if (actions.canTrash) "Android removes these automatically after about 30 days" else null)
            when {
                !actions.canTrash -> EmptyState(Icons.Rounded.RestoreFromTrash, "No recycle bin on this Android version", "Android 10 and older give apps no recycle bin, so Folio always asks before deleting and deletions are permanent. Android 11 and newer support recovery.")
                items == null -> LoadingState()
                items.isEmpty() -> EmptyState(Icons.Rounded.RestoreFromTrash, "Nothing recently deleted", "Photos and videos you delete in Folio wait here so you can bring them back.")
                else -> MediaGrid(
                    entries = items.sortedByDescending { it.sortTime }.map { GridEntry.Media(it) }, columns = LocalSettings.current.columns,
                    selection = selection, favorites = emptySet(), onOpen = { selection.toggle(it.id) }, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = bottomInset + 96.dp),
                )
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            selection.active, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
        ) {
            Box(Modifier.fillMaxWidth()) {
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset + 12.dp).padding(horizontal = 24.dp)
                    .shadow(14.dp, FolioShape.pill).clip(FolioShape.pill).background(Folio.colors.chrome)
                    .border(1.dp, Folio.colors.chromeOutline, FolioShape.pill).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    val picked = items.orEmpty().filter { it.id in selection.ids }
                    TextButton(onClick = { DiscordPresence.track(PresenceAction.Restore, DiscordPresence.count(picked.size)); actions.restore(picked) { ok -> if (ok) { message("Restored ${picked.size}"); selection.clear() } } }) {
                        Icon(Icons.Rounded.Restore, null, tint = MaterialTheme.colorScheme.onSurface); Spacer(Modifier.width(6.dp)); Text("Restore", color = MaterialTheme.colorScheme.onSurface)
                    }
                    TextButton(onClick = { confirmForever = true }) {
                        Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(6.dp)); Text("Delete forever", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    if (confirmForever) {
        val picked = items.orEmpty().filter { it.id in selection.ids }
        ConfirmDialog("Delete ${picked.size} item(s) forever?", "This cannot be undone.", "Delete forever", destructive = true,
            onDismiss = { confirmForever = false },
            onConfirm = { confirmForever = false; DiscordPresence.track(PresenceAction.Delete, DiscordPresence.count(picked.size)); actions.delete(picked) { ok -> if (ok) { message("Deleted"); selection.clear() } } })
    }
}

/** Duplicate finder: groups by size, then confirms with a SHA-256 of the full contents. Never auto-deletes. */
@Composable
fun DuplicatesScreen(vm: LibraryViewModel, bottomInset: Dp, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val all by vm.sortedAll.collectAsState()
    val actions = rememberMediaActions()
    val message = LocalMessage.current
    var groups by remember { mutableStateOf<List<List<MediaFile>>?>(null) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val selection = remember { SelectionState() }
    var confirm by remember { mutableStateOf(false) }
    val sizePx = rememberThumbSize(4)

    val liveIds = remember(all) { all.orEmpty().map { it.id }.toSet() }
    val shown = groups?.map { g -> g.filter { it.id in liveIds } }?.filter { it.size > 1 }

    Column(Modifier.fillMaxSize()) {
        FolioTopBar("Duplicates", onBack = onBack, subtitle = "Files with exactly the same content")
        Box(Modifier.weight(1f)) {
            when {
                progress != null -> Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    val (d, t) = progress!!
                    Text("Comparing files", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(progress = { if (t == 0) 0f else d.toFloat() / t }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("$d of $t", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { job?.cancel(); progress = null }) { Text("Cancel") }
                }
                shown == null -> EmptyState(
                    Icons.Rounded.ContentCopy, "Find duplicate photos and videos",
                    "Folio compares file sizes first, then a SHA-256 fingerprint of the full contents, so only identical files are matched. Nothing is deleted unless you choose it. Scanning reads your files and can take a while on large libraries.",
                    actionLabel = "Start scan",
                    onAction = {
                        selection.clear()
                        DiscordPresence.track(PresenceAction.FindDuplicates)
                        progress = 0 to 0
                        job = scope.launch {
                            val found = withContext(Dispatchers.IO) {
                                DuplicateFinder.find(all.orEmpty(), context.contentResolver) { d, t -> progress = d to t }
                            }
                            groups = found
                            progress = null
                        }
                    },
                )
                shown.isEmpty() -> EmptyState(Icons.Rounded.CheckCircle, "No duplicates found", "Every file in your library has different content.")
                else -> LazyColumn(contentPadding = PaddingValues(bottom = bottomInset + 96.dp)) {
                    item {
                        Text("${shown.size} group${if (shown.size == 1) "" else "s"}. Tap photos to mark the ones you want to remove. The oldest copy is labelled so you can keep it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    }
                    items(shown, key = { it.first().id }) { g ->
                        Column(Modifier.padding(vertical = 10.dp)) {
                            Text("${g.size} identical files, ${Library.formatSize(g.first().size)} each", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(g, key = { it.id }) { m ->
                                    val sel = m.id in selection.ids
                                    Column(Modifier.width(104.dp).clickable { selection.toggle(m.id) }) {
                                        Box(Modifier.size(104.dp).clip(RoundedCornerShape(14.dp))) {
                                            MediaThumb(m, sizePx, Modifier.fillMaxSize())
                                            if (sel) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
                                            Icon(if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (sel) "Marked for deletion" else "Not marked", Modifier.align(Alignment.TopStart).padding(6.dp), tint = if (sel) MaterialTheme.colorScheme.primary else Color.White)
                                        }
                                        Text(if (m == g.first()) "Oldest" else m.bucketName, style = MaterialTheme.typography.labelSmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (shown != null && shown.isNotEmpty()) {
                Box(Modifier.fillMaxSize()) {
                    Row(Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset + 12.dp).padding(horizontal = 24.dp)
                    .shadow(14.dp, FolioShape.pill).clip(FolioShape.pill).background(Folio.colors.chrome)
                    .border(1.dp, Folio.colors.chromeOutline, FolioShape.pill).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        TextButton(onClick = { selection.setAll(shown.flatMap { it.drop(1) }.map { it.id }) }) { Text("Mark extras", color = MaterialTheme.colorScheme.onSurface) }
                        TextButton(enabled = selection.active, onClick = { confirm = true }) {
                            Text("Delete ${selection.count}", color = if (selection.active) MaterialTheme.colorScheme.error else Color.Unspecified)
                        }
                    }
                }
            }
        }
    }
    if (confirm) {
        val picked = shown.orEmpty().flatten().filter { it.id in selection.ids }
        val everyCopy = shown.orEmpty().any { g -> g.all { it.id in selection.ids } }
        ConfirmDialog(
            "Delete ${picked.size} duplicate${if (picked.size == 1) "" else "s"}?",
            (if (everyCopy) "Warning: for at least one group you marked every copy, which removes that photo completely. " else "") +
                if (actions.canTrash) "They move to Recently deleted and Android asks you to confirm." else "Android 10 and older cannot recover deleted files. This is permanent.",
            "Delete", destructive = true, onDismiss = { confirm = false },
            onConfirm = {
                confirm = false
                val done: (Boolean) -> Unit = { ok -> if (ok) { message("Removed ${picked.size}"); selection.clear() } }
                if (actions.canTrash) actions.trash(picked, done) else actions.delete(picked, done)
            },
        )
    }
}

@Composable
fun StorageScreen(vm: LibraryViewModel, onBack: () -> Unit) {
    val all by vm.sortedAll.collectAsState()
    val albums by vm.albums.collectAsState()
    val media = all.orEmpty()
    val stat = remember { StatFs(Environment.getDataDirectory().path) }
    val total = stat.totalBytes
    val free = stat.availableBytes
    val photoBytes = media.filter { !it.isVideo }.sumOf { it.size }
    val videoBytes = media.filter { it.isVideo }.sumOf { it.size }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp).let { it }) {
        item { FolioTopBar("Storage", onBack = onBack) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("${Library.formatSize(total - free)} used of ${Library.formatSize(total)}", style = MaterialTheme.typography.headlineSmall)
                Text("${Library.formatSize(free)} free on this device", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                val used by animateFloatAsState((total - free).toFloat() / total, tween(900, easing = FolioMotion.Emphasized), label = "storageUsed")
                LinearProgressIndicator(progress = { used }, Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)), color = MaterialTheme.colorScheme.onSurface, trackColor = Folio.colors.tileHigh, strokeCap = androidx.compose.ui.graphics.StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
            }
        }
        item { SectionLabel("Your library") }
        item { StatRow("Photos", "${media.count { !it.isVideo }} files", Library.formatSize(photoBytes), photoBytes, photoBytes + videoBytes) }
        item { StatRow("Videos", "${media.count { it.isVideo }} files", Library.formatSize(videoBytes), videoBytes, photoBytes + videoBytes) }
        item { SectionLabel("Largest albums") }
        items(albums.sortedByDescending { it.totalBytes }.take(6), key = { it.bucketId }) { a ->
            StatRow(a.name, "${a.count} items", Library.formatSize(a.totalBytes), a.totalBytes, (photoBytes + videoBytes).coerceAtLeast(1))
        }
    }
}

@Composable
private fun StatRow(title: String, sub: String, size: String, value: Long, max: Long) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 5.dp).clip(FolioShape.card).background(Folio.colors.field).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(size, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(6.dp))
        val target = if (max == 0L) 0f else (value.toFloat() / max).coerceIn(0f, 1f)
        val p by animateFloatAsState(target, tween(700, easing = FolioMotion.Emphasized), label = "stat")
        LinearProgressIndicator(progress = { p }, Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)), color = MaterialTheme.colorScheme.primary, trackColor = Folio.colors.tileHigh, gapSize = 0.dp, drawStopIndicator = {})
    }
}
