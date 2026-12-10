@file:OptIn(ExperimentalMaterial3Api::class)

package com.folio.gallery.ui.nav

import android.net.Uri
import com.folio.gallery.DiscordPresence
import androidx.compose.animation.EnterTransition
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
import com.folio.gallery.ui.theme.LocalMessage
import com.folio.gallery.ui.theme.LocalSettings
import com.folio.gallery.ui.vm.LibraryViewModel
import com.folio.gallery.ui.vm.VaultViewModel
import kotlinx.coroutines.launch

private class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("photos", "Photos", Icons.Rounded.PhotoLibrary),
    Tab("albums", "Albums", Icons.Rounded.Folder),
    Tab("collections", "Collections", Icons.Rounded.Collections),
    Tab("search", "Search", Icons.Rounded.Search),
    Tab("settings", "Settings", Icons.Rounded.Settings),
)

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
            val routeId = backStackEntry?.arguments?.getLong("id")
            val media by vm.sortedAll.collectAsState()
            val currentMedia = remember(media, routeId, route) {
                if (route?.startsWith("viewer/") == true || route?.startsWith("editor/") == true)
                    media?.firstOrNull { it.id == (routeId ?: -1L) }
                else null
            }
            LaunchedEffect(route, settings.discordPresence, currentMedia?.id, currentMedia?.name, currentMedia?.isVideo) {
                DiscordPresence.setEnabled(settings.discordPresence)
                if (route?.startsWith("viewer/") == true || route?.startsWith("editor/") == true) {
                    DiscordPresence.updateForMedia(route, currentMedia?.name, currentMedia?.isVideo == true)
                } else {
                    DiscordPresence.updateForRoute(route)
                }
            }
            val isTab = tabs.any { it.route == route }
            val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val anim = settings.animations

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(snack, if (isTab) Modifier else Modifier.navigationBarsPadding()) },
                bottomBar = {
                    if (isTab) {
                        Surface(
                            modifier = Modifier.fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(start = 12.dp, end = 12.dp, top = 5.dp, bottom = 7.dp),
                            shape = RoundedCornerShape(25.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        ) {
                            Row(
                                Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 5.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                tabs.forEach { t ->
                                    val selected = route == t.route
                                    val tint by animateColorAsState(
                                        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        spring(stiffness = 520f), label = "tabTint",
                                    )
                                    val pillWidth by androidx.compose.animation.core.animateDpAsState(
                                        if (selected) 48.dp else 42.dp,
                                        spring(dampingRatio = 0.72f, stiffness = 620f),
                                        label = "tabPillWidth",
                                    )
                                    val iconScale by androidx.compose.animation.core.animateFloatAsState(
                                        if (selected) 1f else 0.94f,
                                        spring(dampingRatio = 0.68f, stiffness = 650f),
                                        label = "tabIconScale",
                                    )
                                    val interaction = remember { MutableInteractionSource() }
                                    Column(
                                        Modifier.weight(1f).fillMaxHeight()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable(interactionSource = interaction, indication = null) {
                                                nav.navigate(t.route) {
                                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }.padding(vertical = 1.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Box(
                                            Modifier.width(pillWidth).height(31.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                t.icon, null,
                                                tint = tint,
                                                modifier = Modifier.size(21.dp).graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                },
                                            )
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            t.label,
                                            color = tint,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
            ) { inner ->
                NavHost(
                    nav, startDestination = "photos", modifier = Modifier.padding(bottom = inner.calculateBottomPadding()),
                    enterTransition = {
                        if (anim) {
                            fadeIn(tween(260)) +
                                slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 420f)) { it / 5 } +
                                scaleIn(initialScale = 0.975f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 430f))
                        } else EnterTransition.None
                    },
                    exitTransition = {
                        if (anim) {
                            fadeOut(tween(150)) +
                                slideOutHorizontally(tween(190)) { -it / 18 } +
                                scaleOut(targetScale = 0.985f, animationSpec = tween(170))
                        } else ExitTransition.None
                    },
                    popEnterTransition = {
                        if (anim) {
                            fadeIn(tween(260)) +
                                slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 420f)) { -it / 5 } +
                                scaleIn(initialScale = 0.975f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 430f))
                        } else EnterTransition.None
                    },
                    popExitTransition = {
                        if (anim) {
                            fadeOut(tween(150)) +
                                slideOutHorizontally(tween(190)) { it / 18 } +
                                scaleOut(targetScale = 0.985f, animationSpec = tween(170))
                        } else ExitTransition.None
                    },
                ) {
                    val open: (String, Long) -> Unit = { source, id -> nav.navigate("viewer/${Uri.encode(source)}/$id") }
                    val back: () -> Unit = { nav.popBackStack() }

                    composable("photos") { PhotosScreen(vm, vaultVm, gate, 0.dp, open) }
                    composable("albums") { AlbumsScreen(vm, 0.dp) { nav.navigate(it) } }
                    composable("collections") {
                        CollectionsScreen(vm, 0.dp, { nav.navigate("favorites") }, { nav.navigate("collection/$it") }, { nav.navigate("vault") })
                    }
                    composable("search") { SearchScreen(vm, vaultVm, gate, 0.dp, open) }
                    composable("settings") { SettingsScreen(vm, 0.dp) { nav.navigate(it) } }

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
                        enterTransition = { if (anim) fadeIn(tween(180)) + scaleIn(tween(220), 0.96f) else EnterTransition.None },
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
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More options") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; rename = true })
                        DropdownMenuItem(text = { Text("Delete collection") }, onClick = { menu = false; delete = true })
                    }
                }
            })
        },
        empty = { EmptyState(Icons.Rounded.Collections, "This collection is empty", "Select photos in Photos or Albums and choose Add to collection.") },
        extraSelectionActions = { picked, selection ->
            IconButton(onClick = { vm.removeFromCollection(id, picked.map { it.id }); selection.clear() }) { Icon(Icons.Rounded.RemoveCircleOutline, "Remove from this collection") }
        },
    )
    if (rename) NameDialog("Rename collection", collection.name, "Save", onConfirm = { vm.renameCollection(id, it); rename = false }, onDismiss = { rename = false })
    if (delete) ConfirmDialog(
        "Delete \"${collection.name}\"?", "Only the collection is removed. Your photos and videos are not deleted.", "Delete collection", destructive = true,
        onDismiss = { delete = false }, onConfirm = { delete = false; vm.deleteCollection(id) },
    )
}
