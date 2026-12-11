@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.components

import com.folio.gallery.DiscordPresence

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.IntentSender
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.Folio
import com.folio.gallery.ui.theme.FolioShape
import com.folio.gallery.container
import com.folio.gallery.data.MediaFile
import com.folio.gallery.data.media.LegacyDelete
import com.folio.gallery.data.media.MediaOps
import com.folio.gallery.ui.theme.LocalMessage
import com.folio.gallery.ui.vm.LibraryViewModel
import com.folio.gallery.ui.vm.VaultViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Share / trash / delete / restore for media you do not own as a file.
 * - Android 11+: the system shows its own confirmation dialog.
 * - Android 10 and older: Folio shows its own "permanent delete" confirmation first.
 */
class MediaActions(
    private val ops: MediaOps,
    private val scope: CoroutineScope,
    private val message: (String) -> Unit,
    private val startShare: (android.content.Intent) -> Unit,
) {
    internal var launcher: ((IntentSender) -> Unit)? = null
    private var pending: ((Boolean) -> Unit)? = null
    private var legacyRemaining: List<MediaFile>? = null

    val canTrash get() = ops.canTrash

    /** True when Folio must show its own confirmation before calling [delete]/[trash]. */
    fun needsOwnConfirmation(permanent: Boolean) = permanent || !ops.canTrash

    fun share(items: List<MediaFile>) {
        if (items.isEmpty()) return
        try { startShare(ops.shareIntent(items)) } catch (e: ActivityNotFoundException) { message("No app available to share with") }
    }

    /** Moves to the recycle bin on Android 11+, or permanently deletes on older versions. */
    fun trash(items: List<MediaFile>, onDone: (Boolean) -> Unit = {}) {
        if (items.isEmpty()) return
        if (ops.canTrash) launchSender(ops.trashRequest(items, true), onDone) else deleteLegacy(items, onDone)
    }

    fun delete(items: List<MediaFile>, onDone: (Boolean) -> Unit = {}) {
        if (items.isEmpty()) return
        if (ops.canTrash) launchSender(ops.deleteRequest(items), onDone) else deleteLegacy(items, onDone)
    }

    fun restore(items: List<MediaFile>, onDone: (Boolean) -> Unit = {}) {
        if (items.isEmpty()) return
        launchSender(ops.trashRequest(items, false), onDone)
    }

    private fun launchSender(sender: IntentSender?, onDone: (Boolean) -> Unit) {
        if (sender == null) { onDone(false); return }
        pending = onDone
        launcher?.invoke(sender)
    }

    private fun deleteLegacy(items: List<MediaFile>, onDone: (Boolean) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { ops.legacyDelete(items) }
            when (result) {
                LegacyDelete.Done -> onDone(true)
                is LegacyDelete.Failed -> { message(result.reason); onDone(false) }
                is LegacyDelete.NeedsGrant -> {
                    legacyRemaining = result.remaining
                    launchSender(result.sender) { ok ->
                        val remaining = legacyRemaining
                        legacyRemaining = null
                        if (ok && remaining != null) deleteLegacy(remaining, onDone) else onDone(false)
                    }
                }
            }
        }
    }

    internal fun onResult(ok: Boolean) {
        val cb = pending
        pending = null
        cb?.invoke(ok)
    }
}

@Composable
fun rememberMediaActions(): MediaActions {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val message = LocalMessage.current
    val actions = remember { MediaActions(ctx.container.mediaOps, scope, message) { ctx.startActivity(it) } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        actions.onResult(it.resultCode == Activity.RESULT_OK)
    }
    SideEffect { actions.launcher = { sender -> launcher.launch(IntentSenderRequest.Builder(sender).build()) } }
    return actions
}

/** Floating action pill shown while items are selected. */
@Composable
fun SelectionActionBar(
    selection: SelectionState,
    allItems: List<MediaFile>,
    vm: LibraryViewModel,
    vaultVm: VaultViewModel,
    gate: VaultGate,
    modifier: Modifier = Modifier,
    extra: (@Composable RowScope.(List<MediaFile>) -> Unit)? = null,
) {
    val actions = rememberMediaActions()
    val message = LocalMessage.current
    val scope = rememberCoroutineScope()
    val favorites by vm.favorites.collectAsState()
    val collections by vm.collections.collectAsState()

    val byId = remember(allItems) { allItems.associateBy { it.id } }
    val selected = selection.ids.mapNotNull { byId[it] }

    var confirmDelete by remember { mutableStateOf(false) }
    var confirmVault by remember { mutableStateOf(false) }
    var pickCollection by remember { mutableStateOf(false) }
    var newCollection by remember { mutableStateOf(false) }

    val allFav = selected.isNotEmpty() && selected.all { it.id in favorites }
    val permanent = !actions.canTrash

    val n = DiscordPresence.count(selected.size)
    Row(
        modifier.padding(horizontal = 24.dp)
            .shadow(14.dp, FolioShape.pill, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
            .clip(FolioShape.pill)
            .background(Folio.colors.chrome)
            .border(1.dp, Folio.colors.chromeOutline, FolioShape.pill)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        FolioIconButton(Icons.Rounded.Share, "Share", {
            DiscordPresence.track(if (selected.size == 1) (if (selected[0].isVideo) PresenceAction.ShareVideo else PresenceAction.Share) else PresenceAction.ShareMany, n)
            actions.share(selected)
        }, filled = false)
        FavoriteIconButton(allFav, filled = false) {
            DiscordPresence.track(if (allFav) PresenceAction.Unfavorite else PresenceAction.Favorite, n)
            vm.setFavorite(selected.map { it.id }, !allFav)
        }
        FolioIconButton(Icons.Rounded.CreateNewFolder, "Add to collection", { DiscordPresence.track(PresenceAction.AddToCollection, n); pickCollection = true }, filled = false)
        FolioIconButton(Icons.Rounded.Lock, "Move to private album", { DiscordPresence.track(PresenceAction.MoveToPrivate); confirmVault = true }, filled = false)
        extra?.invoke(this, selected)
        FolioIconButton(Icons.Rounded.Delete, "Delete", {
            DiscordPresence.track(PresenceAction.Delete, n)
            if (actions.needsOwnConfirmation(false)) confirmDelete = true
            else actions.trash(selected) { ok -> if (ok) { message("Moved ${selected.size} to Recently deleted"); selection.clear() } }
        }, filled = false)
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete ${selected.size} item${if (selected.size == 1) "" else "s"} permanently?",
            text = "Android ${if (permanent) "10 and older do" else "does"} not keep a recycle bin for apps. This cannot be undone.",
            confirmLabel = "Delete", destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                actions.delete(selected) { ok -> if (ok) { message("Deleted ${selected.size} item(s)"); selection.clear() } }
            },
        )
    }

    if (confirmVault) {
        ConfirmDialog(
            title = "Move to private album?",
            text = "Folio will make an encrypted copy, then ask Android to delete the originals from your gallery. " +
                "Originals are only deleted after encryption succeeds, and Android asks you to confirm.",
            confirmLabel = "Continue",
            onDismiss = { confirmVault = false },
            onConfirm = {
                confirmVault = false
                val toMove = selected
                gate.require {
                    scope.launch {
                        val r = vaultVm.import(toMove)
                        if (r.imported.isEmpty()) { message("Could not encrypt the selected items"); return@launch }
                        if (r.failed > 0) message("${r.failed} item(s) could not be encrypted and were left untouched")
                        actions.delete(r.imported) { ok ->
                            message(if (ok) "Moved ${r.imported.size} to Private album" else "Encrypted copies saved. Originals were kept")
                            selection.clear()
                        }
                    }
                }
            },
        )
    }

    if (pickCollection) {
        FolioSheet(onDismiss = { pickCollection = false }) {
            Column(Modifier.padding(bottom = 24.dp).navigationBarsPadding()) {
                Text("Add to collection", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                SettingsRow(Icons.Rounded.Add, "New collection", onClick = { pickCollection = false; newCollection = true })
                collections.forEach { c ->
                    SettingsRow(Icons.Rounded.Collections, c.name, onClick = {
                        DiscordPresence.track(PresenceAction.AddToCollection, c.name)
                        vm.addToCollection(c.id, selected.map { it.id })
                        message("Added to ${c.name}")
                        pickCollection = false
                        selection.clear()
                    })
                }
            }
        }
    }
    if (newCollection) {
        NameDialog("New collection", "", "Create", onDismiss = { newCollection = false }, onConfirm = { name ->
            DiscordPresence.track(PresenceAction.CreateCollection, name)
            vm.createCollection(name, selected.map { it.id })
            message("Added to $name")
            newCollection = false
            selection.clear()
        })
    }
}

/** Heart that pops when it fills: a short overshoot spring, the icon swaps with a crossfade. */
@Composable
fun FavoriteIconButton(favorite: Boolean, modifier: Modifier = Modifier, filled: Boolean = true, tint: androidx.compose.ui.graphics.Color = LocalContentColor.current, onToggle: () -> Unit) {
    val anim = com.folio.gallery.ui.theme.LocalSettings.current.animations
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    var last by remember { mutableStateOf(favorite) }
    LaunchedEffect(favorite) {
        if (anim && favorite && !last) {
            pop.snapTo(0.6f)
            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 500f))
        }
        last = favorite
    }
    Box(modifier.graphicsLayerScale { pop.value }) {
        FolioIconButton(
            if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            if (favorite) "Remove from favorites" else "Add to favorites",
            onToggle, filled = filled,
            tint = if (favorite) Color(0xFFFF5A6E) else tint,
        )
    }
}

private fun Modifier.graphicsLayerScale(scale: () -> Float): Modifier =
    this.then(Modifier.graphicsLayer { val v = scale(); scaleX = v; scaleY = v })
