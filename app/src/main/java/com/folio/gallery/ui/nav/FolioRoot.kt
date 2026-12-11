@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.nav

import android.net.Uri
import com.folio.gallery.DiscordPresence
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.folio.gallery.data.MediaFile
import com.folio.gallery.domain.Library
import com.folio.gallery.ui.components.*
import com.folio.gallery.ui.screens.*
import com.folio.gallery.ui.theme.FolioTheme
import com.folio.gallery.ui.theme.FolioShape
import com.folio.gallery.PresenceAction
import com.folio.gallery.ui.theme.LocalMessage
import com.folio.gallery.ui.theme.LocalSettings
import com.folio.gallery.ui.vm.LibraryViewModel
import com.folio.gallery.ui.vm.VaultViewModel
import kotlinx.coroutines.launch

private val tabs = listOf(
    NavTab("photos", "Photos", Icons.Outlined.PhotoLibrary, Icons.Rounded.PhotoLibrary),
    NavTab("albums", "Albums", Icons.Outlined.Folder, Icons.Rounded.Folder),
    NavTab("collections", "Collections", Icons.Outlined.Collections, Icons.Rounded.Collections),
    NavTab("search", "Search", Icons.Outlined.Search, Icons.Rounded.Search),
    NavTab("settings", "Settings", Icons.Outlined.Settings, Icons.Rounded.Settings),
)
private val tabRoutes = tabs.map { it.route }.toSet()
private fun String?.isViewer() = this?.startsWith("viewer/") == true || this?.startsWith("vaultview/") == true

@Composable
fun FolioRoot(vm: LibraryViewModel, vaultVm: VaultViewModel, permissionActions: PermissionActions) {
    val settings by vm.settings.collectAsState()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    FolioTheme(settings) {
        val message: (String) -> Unit = remember { { m -> scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(m) } } }
        CompositionLocalProvider(LocalMessage provides message, LocalPermissionActions provides permissionActions) {
            val nav = rememberNavController()
            val gate = rememberVaultGate(vaultVm)
            val backStackEntry by nav.currentBackStackEntryAsState()
            val route = backStackEntry?.destination?.route

            // Discord: preferences and the current screen. Viewer and editor report their exact item themselves.
            LaunchedEffect(settings.discordPresence, settings.discordFileNames) {
                DiscordPresence.setShowFileNames(settings.discordFileNames)
                DiscordPresence.setEnabled(settings.discordPresence)
            }
            LaunchedEffect(route) { DiscordPresence.onScreen(route) }

            val isTab = route in tabRoutes
            val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val tabInset = navInset + NavBarClearance
            val anim = settings.animations

            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    nav, startDestination = "photos", modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        when {
                            !anim -> EnterTransition.None
                            targetState.destination.route.isViewer() ->
                                fadeIn(tween(FolioMotion.Short)) + scaleIn(spring(dampingRatio = 0.86f, stiffness = 380f), initialScale = 0.9f)
                            initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes ->
                                fadeIn(tween(220, delayMillis = 60)) + scaleIn(tween(260), initialScale = 0.985f)
                            else -> slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 420f)) { it / 8 } + fadeIn(tween(200))
                        }
                    },
                    exitTransition = {
                        when {
                            !anim -> ExitTransition.None
                            targetState.destination.route.isViewer() -> fadeOut(tween(220)) + scaleOut(tween(260), targetScale = 0.97f)
                            initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes -> fadeOut(tween(120))
                            else -> slideOutHorizontally(tween(220)) { -it / 8 } + fadeOut(tween(160))
                        }
                    },
                    popEnterTransition = {
                        when {
                            !anim -> EnterTransition.None
                            initialState.destination.route.isViewer() -> fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.97f)
                            else -> slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 420f)) { -it / 8 } + fadeIn(tween(200))
                        }
                    },
                    popExitTransition = {
                        when {
                            !anim -> ExitTransition.None
                            initialState.destination.route.isViewer() -> fadeOut(tween(FolioMotion.Short)) + scaleOut(tween(220), targetScale = 0.9f)
                            else -> slideOutHorizontally(tween(220)) { it / 8 } + fadeOut(tween(160))
                        }
                    },
                ) {
                    val open: (String, Long) -> Unit = { source, id -> nav.navigate("viewer/${Uri.encode(source)}/$id") }
                    val back: () -> Unit = { nav.popBackStack() }

                    composable("photos") { PhotosScreen(vm, vaultVm, gate, tabInset, open) }
                    composable("albums") { AlbumsScreen(vm, tabInset) { nav.navigate(it) } }
                    composable("collections") {
                        CollectionsScreen(vm, tabInset, { nav.navigate("favorites") }, { nav.navigate("collection/$it") }, { nav.navigate("vault") })
                    }
                    composable("search") { SearchScreen(vm, vaultVm, gate, tabInset, open) }
                    composable("settings") { SettingsScreen(vm, tabInset) { nav.navigate(it) } }

                    composable("album/{id}", listOf(navArgument("id") { type = NavType.LongType })) { e ->
                        val id = e.arguments?.getLong("id") ?: 0L
                        val albums by vm.albums.collectAsState()
                        SourceListScreen("album:$id", albums.firstOrNull { it.bucketId == id }?.name ?: "Album", vm, vaultVm, gate, navInset, back, open)
                    }
                    composable("videos") { SourceListScreen("videos", "Videos", vm, vaultVm, gate, navInset, back, open) }
                    composable("favorites") { SourceListScreen("favorites", "Favorites", vm, vaultVm, gate, navInset, back, open) }
                    composable("collection/{id}", listOf(navArgument("id") { type = NavType.LongType })) { e ->
                        val id = e.arguments?.getLong("id") ?: 0L
                        CollectionDetail(id, vm, vaultVm, gate, navInset, back, open)
                    }

                    composable(
                        "viewer/{source}/{id}",
                        listOf(navArgument("source") { type = NavType.StringType }, navArgument("id") { type = NavType.LongType }),
                    ) { e ->
                        ViewerScreen(
                            vm, vaultVm, gate, e.arguments?.getString("source") ?: "all", e.arguments?.getLong("id") ?: 0L,
                            onBack = back, onEdit = { nav.navigate("editor/$it") },
                        )
                    }
                    composable("editor/{id}", listOf(navArgument("id") { type = NavType.LongType })) { e ->
                        val id = e.arguments?.getLong("id") ?: 0L
                        val all by vm.sortedAll.collectAsState()
                        EditorScreen(all?.firstOrNull { it.id == id }, back)
                    }

                    composable("vault") { VaultScreen(vaultVm, gate, back) { nav.navigate("vaultview/$it") } }
                    composable("vaultview/{id}", listOf(navArgument("id") { type = NavType.StringType })) { e ->
                        VaultViewerScreen(vaultVm, e.arguments?.getString("id").orEmpty(), back)
                    }
                    composable("trash") { TrashScreen(vm, navInset, back) }
                    composable("duplicates") { DuplicatesScreen(vm, navInset, back) }
                    composable("storage") { StorageScreen(vm, back) }
                    composable("about") { AboutScreen(back) }
                    composable("privacy") { PrivacyScreen(back) }
                    composable("licenses") { LicensesScreen(back) }
                }

                AnimatedVisibility(
                    visible = isTab,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = if (anim) slideInVertically(spring(dampingRatio = 0.8f, stiffness = 420f)) { it } + fadeIn(tween(180)) else EnterTransition.None,
                    exit = if (anim) slideOutVertically(tween(200)) { it } + fadeOut(tween(150)) else ExitTransition.None,
                ) {
                    FloatingNavBar(tabs, route, onSelect = { t ->
                        nav.navigate(t.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    })
                }

                SnackbarHost(
                    snack,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = if (isTab) tabInset else navInset + 8.dp).padding(horizontal = 16.dp),
                ) { data ->
                    Snackbar(
                        data, shape = FolioShape.card,
                        containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface,
                    )
                }
            }
            }
        }
    }
}

/** Album detail, Videos and Favorites: a resolved list shown with the shared grid. */
@Composable
private fun SourceListScreen(
    source: String, title: String, vm: LibraryViewModel, vaultVm: VaultViewModel, gate: VaultGate, bottomInset: Dp,
    onBack: () -> Unit, onOpen: (String, Long) -> Unit,
) {
    val all by vm.sortedAll.collectAsState()
    val favs by vm.favorites.collectAsState()
    val cols by vm.collectionItems.collectAsState()
    if (all == null) { LoadingState(); return }
    val items = remember(all, favs, cols, source) { Library.resolve(source, all.orEmpty(), favs, cols, emptyList()) }
    MediaListScreen(
        items = items, vm = vm, vaultVm = vaultVm, gate = gate, bottomInset = bottomInset,
        onOpen = { onOpen(source, it.id) },
        topBar = { FolioTopBar(title, subtitle = "${items.size} item${if (items.size == 1) "" else "s"}", onBack = onBack) },
        empty = {
            EmptyState(
                if (source == "favorites") Icons.Rounded.Favorite else Icons.Rounded.PhotoLibrary,
                if (source == "favorites") "No favorites yet" else "Nothing here",
                if (source == "favorites") "Tap the heart while viewing a photo, or select photos and choose the heart." else "This album has no photos or videos.",
            )
        },
    )
}

@Composable
private fun CollectionDetail(
    id: Long, vm: LibraryViewModel, vaultVm: VaultViewModel, gate: VaultGate, bottomInset: Dp,
    onBack: () -> Unit, onOpen: (String, Long) -> Unit,
) {
    val all by vm.sortedAll.collectAsState()
    val cols by vm.collectionItems.collectAsState()
    val collection = vm.collections.collectAsState().value.firstOrNull { it.id == id }
    if (all == null) { LoadingState(); return }
    if (collection == null) { LaunchedEffect(Unit) { onBack() }; return }
    val source = "col:$id"
    val items = remember(all, cols) { Library.resolve(source, all.orEmpty(), emptySet(), cols, emptyList()) }
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }

    MediaListScreen(
        items = items, vm = vm, vaultVm = vaultVm, gate = gate, bottomInset = bottomInset,
        onOpen = { onOpen(source, it.id) },
        topBar = {
            FolioTopBar(collection.name, subtitle = "${items.size} item${if (items.size == 1) "" else "s"}, saved in Folio", onBack = onBack, actions = {
                var menu by remember { mutableStateOf(false) }
                Box {
                    FolioIconButton(Icons.Rounded.MoreVert, "More options", { menu = true })
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; rename = true })
                        DropdownMenuItem(text = { Text("Delete collection") }, leadingIcon = { Icon(Icons.Rounded.Delete, null) }, onClick = { menu = false; delete = true })
                    }
                }
            })
        },
        empty = { EmptyState(Icons.Rounded.Collections, "This collection is empty", "Select photos in Photos or Albums and choose Add to collection.") },
        extraSelectionActions = { picked, selection ->
            IconButton(onClick = { DiscordPresence.track(PresenceAction.RemoveFromCollection); vm.removeFromCollection(id, picked.map { it.id }); selection.clear() }) { Icon(Icons.Rounded.RemoveCircleOutline, "Remove from this collection") }
        },
    )
    if (rename) NameDialog("Rename collection", collection.name, "Save", onConfirm = { DiscordPresence.track(PresenceAction.RenameCollection); vm.renameCollection(id, it); rename = false }, onDismiss = { rename = false })
    if (delete) ConfirmDialog(
        "Delete \"${collection.name}\"?", "Only the collection is removed. Your photos and videos are not deleted.", "Delete collection", destructive = true,
        onDismiss = { delete = false }, onConfirm = { delete = false; DiscordPresence.track(PresenceAction.DeleteCollection); vm.deleteCollection(id) },
    )
}
