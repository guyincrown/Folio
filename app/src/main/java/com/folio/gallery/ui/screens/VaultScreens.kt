@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.folio.gallery.ui.screens

import com.folio.gallery.ui.theme.Folio
import com.folio.gallery.ui.theme.FolioShape
import android.graphics.Bitmap
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.folio.gallery.data.db.VaultEntity
import com.folio.gallery.domain.Library
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.theme.LocalMessage
import com.folio.gallery.ui.vm.VaultViewModel

/** Blocks screenshots and hides the app preview in Recents while private media is on screen. */
@Composable
fun SecureWindow() {
    val activity = LocalContext.current.findActivity()
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
fun VaultScreen(vaultVm: VaultViewModel, gate: VaultGate, onBack: () -> Unit, onOpen: (String) -> Unit) {
    SecureWindow()
    val unlocked by vaultVm.unlocked.collectAsState()
    val items by vaultVm.items.collectAsState()
    val message = LocalMessage.current
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()

    LaunchedEffect(Unit) { if (!vaultVm.unlocked.value && gate.isAvailable()) gate.require {} }
    BackHandler(selecting) { selected = emptySet() }

    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            SelectionTopBar(selected.size, items.size, { selected = emptySet() }, {
                selected = if (selected.size >= items.size) emptySet() else items.map { it.id }.toSet()
            })
        } else {
            FolioTopBar("Private album", subtitle = if (unlocked) "${items.size} item${if (items.size == 1) "" else "s"}, encrypted" else "Locked", onBack = onBack, actions = {
                androidx.compose.animation.AnimatedVisibility(unlocked, enter = androidx.compose.animation.scaleIn() + androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut()) {
                    FolioIconButton(Icons.Rounded.Lock, "Lock now", { vaultVm.lock() })
                }
            })
        }

        when {
            !unlocked -> {
                if (gate.isAvailable()) {
                    EmptyState(Icons.Rounded.Lock, "Private album is locked", "Unlock with your fingerprint, face or screen lock to see your private photos and videos.", actionLabel = "Unlock", onAction = { gate.require {} })
                } else {
                    EmptyState(Icons.Rounded.Lock, "Set up a screen lock first", "The private album is protected by your phone's screen lock. Add a PIN, pattern or password in Android settings to use it.", actionLabel = "Open security settings", onAction = { gate.openSecuritySettings() })
                }
            }
            items.isEmpty() -> EmptyState(
                Icons.Rounded.Lock, "Nothing here yet",
                "Select photos or videos anywhere in Folio and choose Move to private album. They are encrypted with a key kept in the Android Keystore and never show up in other gallery apps.",
            )
            else -> Box(Modifier.weight(1f)) {
                LazyVerticalGrid(
                    GridCells.Fixed(3), contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    items(items, key = { it.id }) { e ->
                        val isSel = e.id in selected
                        Box(
                            Modifier.aspectRatio(1f).revealOnAppear(e.id, lift = 8).clip(RoundedCornerShape(10.dp)).background(Folio.colors.tile)
                                .combinedClickable(
                                    onClick = { if (selecting) selected = if (isSel) selected - e.id else selected + e.id else onOpen(e.id) },
                                    onLongClick = { selected = selected + e.id },
                                )
                        ) {
                            VaultThumb(vaultVm, e, Modifier.fillMaxSize())
                            if (e.isVideo) Icon(Icons.Rounded.PlayArrow, "Video", Modifier.align(Alignment.BottomEnd).padding(6.dp).size(18.dp), tint = Color.White)
                            if (isSel) {
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
                                Icon(Icons.Rounded.CheckCircle, "Selected", Modifier.align(Alignment.TopStart).padding(8.dp).size(22.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    selecting, Modifier.align(Alignment.BottomCenter),
                    enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
                ) {
                    Surface(
                        Modifier.padding(bottom = 12.dp).navigationBarsPadding(),
                        shape = FolioShape.pill, color = Folio.colors.chrome, shadowElevation = 8.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, Folio.colors.chromeOutline),
                    ) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            TextButton(onClick = {
                                val list = items.filter { it.id in selected }
                                vaultVm.restore(list) { ok, failed ->
                                    message(if (failed == 0) "Restored $ok to Pictures/Folio" else "Restored $ok, $failed could not be restored")
                                }
                                selected = emptySet()
                            }) { Icon(Icons.Rounded.Restore, null, tint = MaterialTheme.colorScheme.onSurface); Spacer(Modifier.width(6.dp)); Text("Restore to gallery", color = MaterialTheme.colorScheme.onSurface) }
                            TextButton(onClick = { confirmDelete = true }) {
                                Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(6.dp)); Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            "Delete ${selected.size} private item${if (selected.size == 1) "" else "s"} forever?",
            "These encrypted files will be erased from Folio. They are not in a recycle bin and cannot be recovered.",
            "Delete", destructive = true, onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                vaultVm.delete(items.filter { it.id in selected }) { message("Deleted") }
                selected = emptySet()
            },
        )
    }
}

@Composable
fun VaultThumb(vm: VaultViewModel, e: VaultEntity, modifier: Modifier) {
    val bmp by produceState<Bitmap?>(null, e.id) { value = vm.repo.thumbnail(e, 360) }
    bmp?.let { Image(it.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop) }
}

@Composable
fun VaultViewerScreen(vaultVm: VaultViewModel, startId: String, onBack: () -> Unit) {
    SecureWindow()
    val unlocked by vaultVm.unlocked.collectAsState()
    val items by vaultVm.items.collectAsState()
    if (!unlocked || items.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
        Box(Modifier.fillMaxSize().background(Color.Black)); return
    }
    val start = remember { items.indexOfFirst { it.id == startId }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = start) { items.size }
    var zoomed by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !zoomed, key = { items.getOrNull(it)?.id ?: it }) { page ->
            val e = items.getOrNull(page) ?: return@HorizontalPager
            if (e.isVideo) {
                Box(Modifier.fillMaxSize().padding(bottom = 16.dp).navigationBarsPadding().statusBarsPadding()) {
                    if (page == pager.settledPage) {
                        VideoPlayer(Uri.parse("folio-vault://${e.id}"), Modifier.fillMaxSize(), vaultReader = { vaultVm.repo.openReader(e) })
                    } else VaultThumb(vaultVm, e, Modifier.fillMaxSize())
                }
            } else {
                val bmp by produceState<Bitmap?>(null, e.id) { value = vaultVm.repo.fullImage(e) }
                ZoomableBox(onTap = {}, onZoomChanged = { z -> if (page == pager.currentPage) zoomed = z }) {
                    bmp?.let { Image(it.asImageBitmap(), "Private photo", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                }
            }
        }
        IconButton(onClick = onBack, Modifier.statusBarsPadding().padding(4.dp).align(Alignment.TopStart).background(Color.Black.copy(alpha = 0.45f), androidx.compose.foundation.shape.CircleShape)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
        }
    }
}
