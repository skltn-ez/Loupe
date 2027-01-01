package com.sira.loupe.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sira.loupe.LoupeApp
import com.sira.loupe.R
import com.sira.loupe.data.Album
import com.sira.loupe.data.EssentialAlbums
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.settings.PhotoSize
import com.sira.loupe.settings.SettingsStore
import com.sira.loupe.ui.album.AlbumScreen
import com.sira.loupe.ui.album.AlbumViewModel
import com.sira.loupe.ui.albums.AlbumsScreen
import com.sira.loupe.ui.albums.AlbumsViewModel
import com.sira.loupe.ui.cleanup.CleanUpScreen
import com.sira.loupe.ui.cleanup.CleanUpViewModel
import com.sira.loupe.ui.components.FloatingNavBar
import com.sira.loupe.ui.components.LocalFrost
import com.sira.loupe.ui.components.LoupeTabs
import com.sira.loupe.ui.components.NavScrollFeed
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.components.PillShape
import com.sira.loupe.ui.components.PrimaryButton
import com.sira.loupe.ui.components.headerClearance
import com.sira.loupe.ui.components.loupeIcon
import com.sira.loupe.ui.player.FloatingVideoHost
import com.sira.loupe.ui.player.MiniPlayer
import com.sira.loupe.ui.player.PlaybackViewModel
import com.sira.loupe.ui.player.rememberPlayback
import com.sira.loupe.ui.settings.AppearanceScreen
import com.sira.loupe.ui.settings.EssentialAlbumsScreen
import com.sira.loupe.ui.settings.SettingsScreen
import com.sira.loupe.ui.theme.GrowOrigin
import com.sira.loupe.ui.theme.GrowOrigins
import com.sira.loupe.ui.theme.LocalGrowOrigins
import com.sira.loupe.ui.theme.LocalSettings
import com.sira.loupe.ui.theme.LocalSkin
import com.sira.loupe.ui.theme.LoupeType
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.theme.flyBack
import com.sira.loupe.ui.theme.rememberFlyBack
import com.sira.loupe.ui.timeline.TimelineScreen
import com.sira.loupe.ui.timeline.TimelineViewModel
import com.sira.loupe.ui.trash.TrashScreen
import com.sira.loupe.ui.trash.TrashViewModel
import com.sira.loupe.ui.viewer.Opening
import com.sira.loupe.ui.viewer.OpeningOverlay
import com.sira.loupe.ui.viewer.ViewerScreen
import com.sira.loupe.ui.viewer.frame.Box4
import kotlinx.coroutines.launch

// Android 14+ must also be asked for the "selected photos" permission. Without
// it a partial choice temporarily reports the other two as granted, which looks
// like full access.
private val mediaPermissions = buildList {
    add(Manifest.permission.READ_MEDIA_IMAGES)
    add(Manifest.permission.READ_MEDIA_VIDEO)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    }
}.toTypedArray()

private val tabRoutes = LoupeTabs.map { it.route }.toSet()

private data class PermissionSnapshot(
    val images: Boolean,
    val videos: Boolean,
    val partial: Boolean,
) {
    val hasAny: Boolean get() = images || videos || partial
    val hasFull: Boolean get() = images && videos
}

@Composable
fun LoupeRoot(modifier: Modifier = Modifier, isStartingToFloat: Boolean = false) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshot by remember { mutableStateOf(snapshotPermissions(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { snapshot = snapshotPermissions(context) }

    // Ask once per launch. After repeated denials Android answers without a
    // dialog and the "Open settings" screen stays.
    var askedForMedia by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!snapshot.hasAny && !askedForMedia) {
            askedForMedia = true
            permissionLauncher.launch(mediaPermissions)
        }
    }

    val settingsStore = (context.applicationContext as LoupeApp).settingsStore

    // Shared by every viewer and the miniplayer, so it lives above both.
    val playback = rememberPlayback(settingsStore)
    LaunchedEffect(isStartingToFloat) { playback.isStartingToFloat = isStartingToFloat }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) snapshot = snapshotPermissions(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openAppSettings() {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ),
        )
    }

    val growOrigins = remember { GrowOrigins() }
    val navController = rememberNavController()
    val navFeed = remember { NavScrollFeed() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showNavBar = currentRoute in tabRoutes
    // Kept while another page is open, so the bar fades out with its tab still marked.
    var shownTab by rememberSaveable { mutableStateOf(LoupeTabs.first().route) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != null && showNavBar) shownTab = currentRoute
    }

    // The viewer is black in every theme, so it always gets white status bar icons.
    val darkIcons = LocalSkin.current.isLight && currentRoute != VIEWER_ROUTE
    val activity = LocalActivity.current
    LaunchedEffect(activity, darkIcons) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
    val scope = rememberCoroutineScope()

    when {
        !snapshot.hasAny -> PermissionDeniedScreen(
            onOpenSettings = ::openAppSettings,
            modifier = modifier,
        )
        else -> FloatingVideoHost(playback, settingsStore) {
            Box(modifier = modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalGrowOrigins provides growOrigins) {
                    LoupeNavHost(
                        navController = navController,
                        navFeed = navFeed,
                        playback = playback,
                        settingsStore = settingsStore,
                        hasFullAccess = snapshot.hasFull,
                        onManageAccess = {
                            if (snapshot.hasFull) {
                                openAppSettings()
                            } else {
                                permissionLauncher.launch(mediaPermissions)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                AnimatedVisibility(
                    visible = showNavBar && !navFeed.hidden,
                    enter = Motion.fadeEnter,
                    exit = Motion.fadeExit,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalFrost provides navFeed.frost) {
                            val showTopButton = navFeed.page?.isFarDown == true
                            FloatingNavBar(
                                selectedRoute = shownTab,
                                onTabSelected = { route ->
                                    if (route == currentRoute) {
                                        scope.launch { navFeed.page?.scrollToTop?.invoke() }
                                    } else {
                                        navigateToTab(navController, route)
                                    }
                                },
                                onBackToTop = {
                                    scope.launch { navFeed.page?.scrollToTop?.invoke() }
                                },
                                showTopButton = showTopButton,
                                isScrolling = navFeed.page?.isScrolling == true,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                            if (!snapshot.hasFull) {
                                // Makes room for the back-to-top button.
                                val above by animateDpAsState(
                                    targetValue = if (showTopButton) 138.dp else 82.dp,
                                    label = "accessPill",
                                )
                                PillButton(
                                    text = "Allow all photos and videos",
                                    icon = loupeIcon(R.drawable.ic_image),
                                    onClick = { permissionLauncher.launch(mediaPermissions) },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(bottom = above),
                                )
                            }
                        }
                    }
                }
                growOrigins.opening?.let { opening ->
                    OpeningOverlay(opening, onDone = { growOrigins.opening = null })
                    // Went back before it was done.
                    DisposableEffect(opening, currentRoute) {
                        val inViewer = currentRoute == VIEWER_ROUTE
                        onDispose { if (inViewer && growOrigins.opening === opening) growOrigins.opening = null }
                    }
                }
                MiniPlayer(
                    playback = playback,
                    onExpand = { video ->
                        growOrigins.openViewer(Favorites.keyFor(video.item), GrowOrigin.Center)
                        navController.navigate(viewerRoute(video.source, video.item)) {
                            // Opened over a photo: take that viewer's place.
                            popUpTo(VIEWER_ROUTE) { inclusive = true }
                        }
                    },
                )
            }
        }
    }
}

private fun navigateToTab(navController: NavController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Which way the tabs move: 1 towards the right-hand tabs, -1 back. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabStep(): Int {
    fun index(entry: NavBackStackEntry) =
        LoupeTabs.indexOfFirst { it.route == entry.destination.route }
    return if (index(targetState) >= index(initialState)) 1 else -1
}

/** Enough photos to fill the previews in settings. */
private const val PREVIEW_ITEMS = 13

/** Pages that slide in over settings. */
private val settingsPages = listOf(APPEARANCE_ROUTE, ESSENTIAL_ALBUMS_ROUTE)

private const val SETTINGS_ROUTE = "settings"
private const val APPEARANCE_ROUTE = "appearance"
private const val ESSENTIAL_ALBUMS_ROUTE = "essentialalbums"
private const val TRASH_ROUTE = "trash"
private const val CLEAN_UP_ROUTE = "cleanup/{source}"
private const val VIEWER_ROUTE = "viewer/{source}/{startKey}"
private const val ALBUM_ROUTE = "album/{albumId}"

private fun viewerRoute(source: String, item: MediaItem): String =
    "viewer/$source/${Favorites.keyFor(item)}"

private fun snapshotPermissions(context: Context): PermissionSnapshot {
    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    return PermissionSnapshot(
        images = granted(Manifest.permission.READ_MEDIA_IMAGES),
        videos = granted(Manifest.permission.READ_MEDIA_VIDEO),
        partial = granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
    )
}

@Composable
private fun PermissionDeniedScreen(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val skin = LocalSkin.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(skin.background)
            .statusBarsPadding()
            .padding(36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(112.dp, 64.dp)
                .background(skin.card, PillShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = loupeIcon(R.drawable.ic_image),
                contentDescription = null,
                tint = skin.text,
                modifier = Modifier.size(30.dp),
            )
        }
        Text(
            text = "Photo access is off",
            style = LoupeType.sheetTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = skin.text,
            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
        )
        Text(
            text = "Loupe needs access to photos and videos to show your gallery.",
            style = MaterialTheme.typography.bodyLarge,
            color = skin.quiet,
            textAlign = TextAlign.Center,
        )
        PrimaryButton(
            text = "Open settings",
            onClick = onOpenSettings,
            icon = loupeIcon(R.drawable.ic_gear),
            modifier = Modifier.padding(top = 28.dp),
        )
    }
}

@Composable
private fun LoupeNavHost(
    navController: NavHostController,
    navFeed: NavScrollFeed,
    playback: PlaybackViewModel,
    settingsStore: SettingsStore,
    hasFullAccess: Boolean,
    onManageAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val growOrigins = LocalGrowOrigins.current
    val tabShift = with(LocalDensity.current) { 32.dp.roundToPx() }

    val frameStore = (context.applicationContext as LoupeApp).frameStore

    fun openViewer(source: String, item: MediaItem, from: GrowOrigin, items: List<MediaItem>) {
        // A second tap while the first is still opening.
        if (growOrigins.opening != null) return
        val key = Favorites.keyFor(item)
        growOrigins.openViewer(key, from)
        growOrigins.handOver(source, items)
        val part = if (item.isVideo) frameStore.get(key)?.rect else null
        growOrigins.opening = Opening.of(context, item, from.tile, part)
        navController.navigate(viewerRoute(source, item)) { launchSingleTop = true }
    }

    fun openSettings() {
        navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
    }

    fun openCleanUp(source: String) {
        navController.navigate("cleanup/$source") { launchSingleTop = true }
    }

    fun setPhotoSize(size: PhotoSize) = settingsStore.update { it.copy(photoSize = size) }
    val repository = (context.applicationContext as LoupeApp).repository

    /** The back gesture shows the way back before [entry] is gone. */
    fun isDragged(entry: NavBackStackEntry) = navController.currentBackStackEntry?.id == entry.id

    NavHost(
        navController = navController,
        startDestination = "pictures",
        modifier = modifier,
        enterTransition = { Motion.tabEnter(tabStep() * tabShift) },
        exitTransition = {
            // A page that opens on top grows over this one, so it stays put below.
            if (targetState.destination.route in tabRoutes) {
                Motion.tabExit(tabStep() * tabShift)
            } else {
                ExitTransition.KeepUntilTransitionsFinished
            }
        },
        popEnterTransition = {
            if (initialState.destination.route in tabRoutes) {
                Motion.tabBackEnter(tabStep() * tabShift, isDragged(initialState))
            } else {
                EnterTransition.None
            }
        },
        popExitTransition = { Motion.tabBackExit(tabStep() * tabShift, isDragged(initialState)) },
    ) {
        composable("pictures") { backStackEntry ->
            val viewModel: TimelineViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = viewModelFactory {
                    initializer { TimelineViewModel(repository, videosOnly = false) }
                },
            )
            TimelineScreen(
                viewModel = viewModel,
                title = "Pictures",
                videosOnly = false,
                onOpenItem = { item, from -> openViewer("all", item, from, viewModel.state.value.items) },
                onOpenSettings = ::openSettings,
                onPhotoSize = ::setPhotoSize,
                onCleanUp = { openCleanUp("all") },
                returnKey = "all",
                navFeed = navFeed,
            )
        }
        composable("albums") { backStackEntry ->
            val viewModel: AlbumsViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = viewModelFactory {
                    initializer { AlbumsViewModel(repository) }
                },
            )
            AlbumsScreen(
                viewModel = viewModel,
                onOpenAlbum = { albumId, from ->
                    growOrigins.album = from
                    navController.navigate("album/$albumId") { launchSingleTop = true }
                },
                onOpenSettings = ::openSettings,
                navFeed = navFeed,
            )
        }
        composable("videos") { backStackEntry ->
            val viewModel: TimelineViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = viewModelFactory {
                    initializer { TimelineViewModel(repository, videosOnly = true) }
                },
            )
            TimelineScreen(
                viewModel = viewModel,
                title = "Videos",
                videosOnly = true,
                onOpenItem = { item, from -> openViewer("videos", item, from, viewModel.state.value.items) },
                onOpenSettings = ::openSettings,
                onPhotoSize = ::setPhotoSize,
                onCleanUp = { openCleanUp("videos") },
                returnKey = "videos",
                navFeed = navFeed,
            )
        }
        composable(
            route = ALBUM_ROUTE,
            arguments = listOf(navArgument("albumId") { type = NavType.LongType }),
            enterTransition = { Motion.growEnter(growOrigins.album) },
            // It flies back by itself, see below.
            popExitTransition = { ExitTransition.None },
        ) { backStackEntry ->
            val albumId = backStackEntry.arguments?.getLong("albumId") ?: 0L
            val viewModel: AlbumViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = viewModelFactory {
                    initializer { AlbumViewModel(repository, albumId) }
                },
            )
            val flight = rememberFlyBack(
                // These two open on top of it.
                isBack = {
                    navController.currentBackStackEntry?.destination?.route !in listOf(VIEWER_ROUTE, CLEAN_UP_ROUTE)
                },
                byGesture = { isDragged(backStackEntry) },
                tile = { growOrigins.album.tile },
            )
            val header = with(LocalDensity.current) { headerClearance().toPx() }
            AlbumScreen(
                viewModel = viewModel,
                modifier = Modifier.flyBack(flight, onlyPicture = false, fadeFrom = 0.7f) { page, tile ->
                    // Its first photo is the one on the cover.
                    Box4(0f, header, page.width, page.width * tile.height / tile.width)
                },
                onBack = { navController.popBackStack() },
                onOpenItem = { item, from ->
                    val items = viewModel.state.value.album?.items.orEmpty()
                    openViewer("album-$albumId", item, from, items)
                },
                onPhotoSize = ::setPhotoSize,
                onCleanUp = { openCleanUp("album-$albumId") },
                returnKey = "album-$albumId",
            )
        }
        composable(
            route = SETTINGS_ROUTE,
            enterTransition = { Motion.growEnter(GrowOrigin.Center) },
            exitTransition = {
                if (targetState.destination.route in settingsPages) {
                    Motion.pageBelowExit
                } else {
                    ExitTransition.KeepUntilTransitionsFinished
                }
            },
            popEnterTransition = {
                if (initialState.destination.route in settingsPages) {
                    Motion.pageBelowEnter(isDragged(initialState))
                } else {
                    EnterTransition.None
                }
            },
            popExitTransition = { Motion.sinkExit(isDragged(initialState)) },
        ) {
            val settings = LocalSettings.current
            val recent by produceState(emptyList<MediaItem>()) {
                value = repository.loadEssentialMedia().take(PREVIEW_ITEMS)
            }
            // Albums that are gone don't count; until they are loaded, all do.
            val hiddenAlbums by produceState(settings.hiddenAlbums.size) {
                value = EssentialAlbums.choices(repository.loadAlbums()).count { it.id in settings.hiddenAlbums }
            }
            SettingsScreen(
                recent = recent,
                hiddenAlbums = hiddenAlbums,
                hasFullAccess = hasFullAccess,
                onChange = settingsStore::update,
                onOpenAppearance = {
                    navController.navigate(APPEARANCE_ROUTE) { launchSingleTop = true }
                },
                onOpenEssentialAlbums = {
                    navController.navigate(ESSENTIAL_ALBUMS_ROUTE) { launchSingleTop = true }
                },
                onManageAccess = onManageAccess,
                onOpenTrash = { navController.navigate(TRASH_ROUTE) { launchSingleTop = true } },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = APPEARANCE_ROUTE,
            enterTransition = { Motion.pageEnter },
            popExitTransition = { Motion.pageExit(isDragged(initialState)) },
        ) {
            AppearanceScreen(
                onChange = settingsStore::update,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = ESSENTIAL_ALBUMS_ROUTE,
            enterTransition = { Motion.pageEnter },
            popExitTransition = { Motion.pageExit(isDragged(initialState)) },
        ) {
            val albums by produceState<List<Album>?>(null) {
                value = EssentialAlbums.choices(repository.loadAlbums())
            }
            EssentialAlbumsScreen(
                albums = albums,
                onChange = settingsStore::update,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = TRASH_ROUTE,
            enterTransition = { Motion.growEnter(GrowOrigin.Center) },
            popExitTransition = { Motion.sinkExit(isDragged(initialState)) },
        ) { backStackEntry ->
            val viewModel: TrashViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = viewModelFactory {
                    initializer { TrashViewModel(repository) }
                },
            )
            TrashScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(
            route = CLEAN_UP_ROUTE,
            arguments = listOf(navArgument("source") { type = NavType.StringType }),
            enterTransition = { Motion.growEnter(GrowOrigin.Center) },
            popExitTransition = { Motion.sinkExit(isDragged(initialState)) },
        ) { backStackEntry ->
            val source = backStackEntry.arguments?.getString("source") ?: "all"
            val decisionStore = (context.applicationContext as LoupeApp).decisionStore
            val viewModel: CleanUpViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = viewModelFactory {
                    initializer { CleanUpViewModel(repository, decisionStore, source) }
                },
            )
            CleanUpScreen(
                viewModel = viewModel,
                // Only this one, to zoom or play it; the others have their turn here.
                onOpenItem = { item -> openViewer(source, item, GrowOrigin.Center, listOf(item)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = VIEWER_ROUTE,
            arguments = listOf(
                navArgument("source") { type = NavType.StringType },
                navArgument("startKey") { type = NavType.LongType },
            ),
            enterTransition = {
                if (growOrigins.opening != null) {
                    Motion.openEnter
                } else {
                    Motion.growEnter(growOrigins.viewerEnter)
                }
            },
            popExitTransition = { ExitTransition.None },
        ) { backStackEntry ->
            val source = backStackEntry.arguments?.getString("source") ?: "all"
            val startKey = backStackEntry.arguments?.getLong("startKey") ?: 0L
            val below = remember { navController.previousBackStackEntry?.id }
            val flight = rememberFlyBack(
                // An album from the details or a video from the miniplayer takes its place instead.
                isBack = { isDragged(backStackEntry) || navController.currentBackStackEntry?.id == below },
                byGesture = { isDragged(backStackEntry) },
                // A video that goes on in the miniplayer has left the page.
                tile = { growOrigins.viewedTile.takeIf { playback.mini == null } },
            )
            ViewerScreen(
                flyBack = flight,
                source = source,
                startKey = startKey,
                playback = playback,
                onBack = { navController.popBackStack() },
                onOpenAlbum = { albumId ->
                    // A second tap while leaving does nothing.
                    if (navController.currentBackStackEntry?.id == backStackEntry.id) {
                        val below = navController.previousBackStackEntry
                        if (below?.destination?.route == ALBUM_ROUTE &&
                            below.arguments?.getLong("albumId") == albumId
                        ) {
                            navController.popBackStack()
                        } else {
                            growOrigins.album = GrowOrigin.Center
                            // Back goes to the grid, not to the viewer.
                            navController.navigate("album/$albumId") {
                                popUpTo(VIEWER_ROUTE) { inclusive = true }
                            }
                        }
                    }
                },
                // A slow first frame can bring it in while its picture is still at its tile.
                modifier = Modifier.graphicsLayer {
                    val opening = growOrigins.opening
                    alpha = if (opening?.key == startKey && !opening.isCovering) 0f else 1f
                },
            )
        }
    }
}
