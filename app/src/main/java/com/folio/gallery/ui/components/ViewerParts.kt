@file:OptIn(UnstableApi::class)

package com.folio.gallery.ui.components

import android.net.Uri
import android.view.View
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.folio.gallery.data.vault.VaultCrypto

/**
 * Pinch-to-zoom, double-tap zoom and pan. One-finger drags are only consumed while zoomed in, so the parent pager
 * can still swipe between items at 1x.
 */
@Composable
fun ZoomableBox(
    modifier: Modifier = Modifier,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(o: Offset, s: Float): Offset {
        val maxX = boxSize.width * (s - 1f) / 2f
        val maxY = boxSize.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    LaunchedEffect(scale) { onZoomChanged(scale > 1.01f) }

    Box(
        modifier.fillMaxSize().clipToBounds()
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (scale > 1.01f) { scale = 1f; offset = Offset.Zero } else {
                            val target = 2.6f
                            val c = Offset(boxSize.width / 2f, boxSize.height / 2f)
                            scale = target
                            offset = clamp((c - tap) * (target - 1f), target)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val multi = event.changes.size > 1
                        if (multi || scale > 1.01f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val newScale = (scale * zoom).coerceIn(1f, 6f)
                            if (centroid != Offset.Unspecified) {
                                val cc = centroid - Offset(boxSize.width / 2f, boxSize.height / 2f)
                                offset = clamp(cc - (cc - offset) * (newScale / scale) + pan, newScale)
                            }
                            scale = newScale
                            if (scale <= 1.01f) offset = Offset.Zero
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }
    ) { content() }
}

/** Reads decrypted bytes of a private video on the fly. Plaintext is never written to disk. */
class VaultDataSource(private val reader: VaultCrypto.Reader, private val uri: Uri) : DataSource {
    private var position = 0L
    private var remaining = 0L
    private var opened = false

    override fun addTransferListener(transferListener: TransferListener) {}

    override fun open(dataSpec: DataSpec): Long {
        position = dataSpec.position
        remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else reader.plainSize - position
        opened = true
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining <= 0L) return C.RESULT_END_OF_INPUT
        val n = reader.readAt(position, buffer, offset, minOf(length.toLong(), remaining).toInt())
        if (n < 0) return C.RESULT_END_OF_INPUT
        position += n
        remaining -= n
        return n
    }

    override fun getUri(): Uri = uri

    override fun close() { if (opened) { opened = false; reader.close() } }
}

/**
 * Media3 player with the built-in controller (play/pause, seek bar, duration, full screen).
 * Handles audio focus, pauses when the app stops, and releases the player when it leaves composition.
 * Pass [vaultReader] to play a private (encrypted) video.
 */
@Composable
fun VideoPlayer(
    uri: Uri,
    modifier: Modifier = Modifier,
    vaultReader: (() -> VaultCrypto.Reader)? = null,
    autoPlay: Boolean = true,
    onFullscreenToggle: (Boolean) -> Unit = {},
    onPlayingChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build().also { p ->
                if (vaultReader != null) {
                    val factory = DataSource.Factory { VaultDataSource(vaultReader(), uri) }
                    p.setMediaSource(ProgressiveMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(uri)))
                } else {
                    p.setMediaItem(MediaItem.fromUri(uri))
                }
                p.prepare()
                p.playWhenReady = autoPlay
            }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    // Reports play/pause intent (not buffering) so Discord can say a video is paused.
    val playingCallback by rememberUpdatedState(onPlayingChanged)
    DisposableEffect(player) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { playingCallback(playWhenReady) }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) player.pause() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = true
                controllerShowTimeoutMs = 2500
                setShowNextButton(false)
                setShowPreviousButton(false)
                setFullscreenButtonClickListener { isFullscreen -> onFullscreenToggle(isFullscreen) }
                keepScreenOn = false
                visibility = View.VISIBLE
            }
        },
        update = { it.player = player },
        onRelease = { it.player = null },
    )
}
