@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.folio.gallery.ui.screens

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.Folio
import com.folio.gallery.ui.theme.FolioShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.exifinterface.media.ExifInterface
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.folio.gallery.data.MediaFile
import com.folio.gallery.DiscordPresence
import com.folio.gallery.domain.Library
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.theme.LocalIsDark
import com.folio.gallery.ui.theme.LocalMessage
import com.folio.gallery.ui.vm.LibraryViewModel
import com.folio.gallery.ui.vm.VaultViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun ViewerScreen(
    vm: LibraryViewModel, vaultVm: VaultViewModel, gate: VaultGate,
    source: String, startId: Long, onBack: () -> Unit, onEdit: (Long) -> Unit,
) {
    val all by vm.sortedAll.collectAsState()
    val collectionItems by vm.collectionItems.collectAsState()
    val favorites by vm.favorites.collectAsState()
    // Favorites and search results are frozen at open time so an item does not vanish when you un-favorite it.
    val frozenFavs = remember { vm.favorites.value }
    val frozenSearch = remember { vm.searchResults.value }
    val items = remember(all, collectionItems, source) {
        Library.resolve(source, all.orEmpty(), frozenFavs, collectionItems, frozenSearch)
    }

    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }

    val startPage = remember { items.indexOfFirst { it.id == startId }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = startPage) { items.size }
    val current = items.getOrNull(pager.currentPage) ?: items.last()

    var chrome by remember { mutableStateOf(true) }
    var zoomed by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val view = LocalView.current
    val isDark = LocalIsDark.current
    val message = LocalMessage.current
    val actions = rememberMediaActions()
    val activity = remember(context) { context.findActivity() }
    val showBars = (chrome || current.isVideo) && !fullscreen

    // System bars + orientation. Restored when the viewer closes.
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            controller?.isAppearanceLightStatusBars = !isDark
            controller?.isAppearanceLightNavigationBars = !isDark
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    LaunchedEffect(showBars) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) } ?: return@LaunchedEffect
        if (showBars) controller.show(WindowInsetsCompat.Type.systemBars()) else controller.hide(WindowInsetsCompat.Type.systemBars())
    }
    LaunchedEffect(current.id) { zoomed = false }
    // Discord: the item actually on screen. Swiping to a video switches to "Watching a Video".
    var videoPaused by remember(current.id) { mutableStateOf(false) }
    LaunchedEffect(current.id, current.isVideo, videoPaused) { DiscordPresence.onMedia(current.name, current.isVideo, paused = videoPaused) }

    BackHandler(fullscreen) {
        fullscreen = false
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pager, modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !zoomed && !fullscreen,
            key = { items.getOrNull(it)?.id ?: it },
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            if (item.isVideo) {
                VideoPage(
                    item, active = page == pager.settledPage, fullscreen = fullscreen,
                    onPlayingChanged = { playing -> if (item.id == current.id) videoPaused = !playing },
                    onFullscreen = { fs ->
                        fullscreen = fs
                        activity?.requestedOrientation =
                            if (fs) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    },
                )
            } else {
                ZoomableBox(onTap = { chrome = !chrome }, onZoomChanged = { z -> if (page == pager.currentPage) zoomed = z }) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(item.uri).size(Size(3072, 3072)).memoryCacheKey("v${item.id}").build(),
                        contentDescription = item.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        CompositionLocalProvider(LocalContentColor provides Color.White) {
            AnimatedVisibility(
                showBars, Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { -it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 2 },
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                        .statusBarsPadding().padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViewerButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                    Spacer(Modifier.width(12.dp))
                    AnimatedContent(current, Modifier.weight(1f), transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, contentKey = { it.id }, label = "viewerTitle") { item ->
                        Column {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.sortTime)),
                                style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                    }
                    Text(
                        "${pager.currentPage + 1} / ${items.size}", style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clip(FolioShape.pill).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            AnimatedVisibility(
                showBars, Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 420f)) { it },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it },
            ) {
                val isFav = current.id in favorites
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.clip(FolioShape.pill).background(Color(0xE6131313))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), FolioShape.pill)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FavoriteIconButton(isFav, filled = false, tint = Color.White) {
                            DiscordPresence.track(if (isFav) PresenceAction.Unfavorite else PresenceAction.Favorite, current.name)
                            vm.setFavorite(listOf(current.id), !isFav)
                        }
                        FolioIconButton(Icons.Rounded.Share, "Share", {
                            DiscordPresence.track(if (current.isVideo) PresenceAction.ShareVideo else PresenceAction.Share, current.name)
                            actions.share(listOf(current))
                        }, filled = false, tint = Color.White)
                        if (!current.isVideo) FolioIconButton(Icons.Rounded.Tune, "Edit", {
                            DiscordPresence.track(PresenceAction.EditTool, current.name); onEdit(current.id)
                        }, filled = false, tint = Color.White)
                        FolioIconButton(Icons.Rounded.Info, "Details", {
                            DiscordPresence.track(PresenceAction.Details, current.name); showInfo = true
                        }, filled = false, tint = Color.White)
                        FolioIconButton(Icons.Rounded.Delete, "Delete", {
                            DiscordPresence.track(PresenceAction.Delete, current.name)
                            if (actions.needsOwnConfirmation(false)) confirmDelete = true
                            else actions.trash(listOf(current)) { ok -> if (ok) message("Moved to Recently deleted") }
                        }, filled = false, tint = Color.White)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            "Delete permanently?", "Android 10 and older do not keep a recycle bin for apps. This cannot be undone.", "Delete", destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; actions.delete(listOf(current)) { ok -> if (ok) message("Deleted") } },
        )
    }
    if (showInfo) MediaInfoSheet(current) { showInfo = false }
}

@Composable
private fun ViewerButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    FolioIconButton(icon, label, onClick, filled = false, tint = Color.White, modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f)))
}

@Composable
private fun VideoPage(item: MediaFile, active: Boolean, fullscreen: Boolean, onPlayingChanged: (Boolean) -> Unit, onFullscreen: (Boolean) -> Unit) {
    // Keeps the player clear of the bottom action bar when not full screen.
    val bottomPad = if (fullscreen) 0.dp else 76.dp
    Box(Modifier.fillMaxSize().padding(bottom = bottomPad).then(if (fullscreen) Modifier else Modifier.navigationBarsPadding()), contentAlignment = Alignment.Center) {
        if (active) {
            VideoPlayer(item.uri, Modifier.fillMaxSize(), onFullscreenToggle = onFullscreen, onPlayingChanged = onPlayingChanged)
        } else {
            MediaThumb(item, 720, Modifier.fillMaxSize(), ContentScale.Fit)
            Icon(Icons.Rounded.PlayArrow, "Video", Modifier.size(56.dp), tint = Color.White.copy(alpha = 0.9f))
        }
    }
}

@Composable
fun MediaInfoSheet(item: MediaFile, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val exif by produceState<List<Pair<String, String>>>(emptyList(), item.id) {
        if (item.isVideo) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(item.uri)?.use { s ->
                    val e = ExifInterface(s)
                    buildList {
                        val cam = listOfNotNull(e.getAttribute(ExifInterface.TAG_MAKE), e.getAttribute(ExifInterface.TAG_MODEL)).joinToString(" ")
                        if (cam.isNotBlank()) add("Camera" to cam)
                        e.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { add("Aperture" to "f/$it") }
                        e.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.toDoubleOrNull()?.let { t ->
                            add("Exposure" to if (t < 1) "1/${Math.round(1 / t)} s" else "$t s")
                        }
                        e.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)?.let { add("ISO" to it) }
                    }
                }.orEmpty()
            } catch (_: Exception) { emptyList() }
        }
    }
    FolioSheet(onDismiss = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text("Details", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 12.dp))
            val rows = buildList {
                add("Name" to item.name)
                add("Date" to DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(Date(item.sortTime)))
                add("Type" to item.mime)
                if (item.width > 0 && item.height > 0) {
                    val mp = item.width.toLong() * item.height / 1_000_000.0
                    add("Resolution" to "${item.width} × ${item.height}" + if (!item.isVideo) "  (%.1f MP)".format(mp) else "")
                }
                add("Size" to Library.formatSize(item.size))
                if (item.isVideo && item.durationMs > 0) add("Duration" to Library.formatDuration(item.durationMs))
                add("Album" to item.bucketName)
                if (item.folderPath.isNotBlank()) add("Location" to item.folderPath)
                addAll(exif)
            }
            Column(Modifier.clip(FolioShape.card).background(Folio.colors.tileHigh).padding(horizontal = 16.dp, vertical = 8.dp).animateContentSize()) {
                rows.forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                        Text(k, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium, color = Folio.colors.muted)
                        Text(v, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
