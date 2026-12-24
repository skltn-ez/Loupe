package com.sira.loupe.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sira.loupe.LoupeApp
import com.sira.loupe.data.Favorites
import com.sira.loupe.data.MediaItem
import com.sira.loupe.ui.album.AlbumScreen
import com.sira.loupe.ui.album.AlbumViewModel
import com.sira.loupe.ui.albums.AlbumsScreen
import com.sira.loupe.ui.albums.AlbumsViewModel
import com.sira.loupe.ui.components.FloatingNavBar
import com.sira.loupe.ui.components.LoupeTabs
import com.sira.loupe.ui.components.NavScrollFeed
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.player.MiniPlayer
import com.sira.loupe.ui.player.PlaybackViewModel
import com.sira.loupe.ui.theme.GridBackground
import com.sira.loupe.ui.theme.Motion
import com.sira.loupe.ui.timeline.TimelineScreen
import com.sira.loupe.ui.timeline.TimelineViewModel
import com.sira.loupe.ui.viewer.ViewerScreen

// EdgeBlur gradient: #0E0E0E alphas [0.82,0.62,0.38,0.17,0.05,0] at stops
// [0,0.2,0.42,0.64,0.84,1] x shade 0.6, applied bottom-up so the scrim is
// strongest nearest the bar.
private val NavEdgeFade = Brush.verticalGradient(
    colorStops = arrayOf(
        0f to Color(0xFF0E0E0E).copy(alpha = 0f),
        0.2f to Color(0xFF0E0E0E).copy(alpha = 0.03f),
        0.42f to Color(0xFF0E0E0E).copy(alpha = 0.102f),
        0.64f to Color(0xFF0E0E0E).copy(alpha = 0.228f),
        0.84f to Color(0xFF0E0E0E).copy(alpha = 0.372f),
        1f to Color(0xFF0E0E0E).copy(alpha = 0.492f),
    ),
)

// Android 14+ must also be asked for the "selected photos" permission. Without
// it a partial choice temporarily reports the other two as granted, which looks
// like full access and would let hidden favorites be pruned.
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
fun LoupeRoot(modifier: Modifier = Modifier) {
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

    // Shared by every viewer and the miniplayer, so it lives above both.
    val playback: PlaybackViewModel = viewModel(
        factory = viewModelFactory {
            initializer { PlaybackViewModel(context.applicationContext) }
        },
    )
    val view = LocalView.current
    DisposableEffect(view, playback.isPlaying) {
        view.keepScreenOn = playback.isPlaying
        onDispose { view.keepScreenOn = false }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> snapshot = snapshotPermissions(context)
                Lifecycle.Event.ON_START -> playback.onAppStart()
                Lifecycle.Event.ON_STOP -> playback.onAppStop()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navController = rememberNavController()
    val navFeed = remember { NavScrollFeed() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showNavBar = currentRoute in tabRoutes

    when {
        !snapshot.hasAny -> PermissionDeniedScreen(
            onOpenSettings = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
            modifier = modifier,
        )
        else -> Box(modifier = modifier.fillMaxSize()) {
            LoupeNavHost(
                navController = navController,
                navFeed = navFeed,
                playback = playback,
                modifier = Modifier.fillMaxSize(),
            )
            if (showNavBar) {
                val bottomInset =
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                // Edge fade: strongest scrim at the bottom (just above the bar),
                // transparent at the top of the 104dp strip.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(104.dp + bottomInset)
                        .background(NavEdgeFade),
                )
                FloatingNavBar(
                    selectedRoute = currentRoute,
                    compact = navFeed.compact,
                    onTabSelected = { route -> navigateToTab(navController, route) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
            MiniPlayer(
                playback = playback,
                onExpand = { video ->
                    navController.navigate(viewerRoute(video.source, video.item)) {
                        // Opened over a photo: take that viewer's place.
                        popUpTo(VIEWER_ROUTE) { inclusive = true }
                    }
                },
            )
            if (!snapshot.hasFull) {
                PillButton(
                    text = "Allow all media",
                    icon = Icons.Outlined.PhotoLibrary,
                    onClick = {
                        permissionLauncher.launch(mediaPermissions)
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 60.dp),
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

private const val VIEWER_ROUTE = "viewer/{source}/{startKey}"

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
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(GridBackground)
            .statusBarsPadding()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Text(
            text = "Loupe needs permission to show your photos and videos.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Box(modifier = Modifier.padding(top = 24.dp)) {
            PillButton(
                text = "Open settings",
                onClick = onOpenSettings,
                icon = Icons.Outlined.Settings,
            )
        }
    }
}

@Composable
private fun LoupeNavHost(
    navController: NavHostController,
    navFeed: NavScrollFeed,
    playback: PlaybackViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repository = (context.applicationContext as LoupeApp).repository

    NavHost(
        navController = navController,
        startDestination = "pictures",
        modifier = modifier,
        enterTransition = { Motion.fadeEnter },
        exitTransition = { Motion.fadeExit },
        popEnterTransition = { Motion.fadeEnter },
        popExitTransition = { Motion.fadeExit },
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
                title = "Loupe",
                showVideoCount = false,
                onOpenItem = { item -> navController.navigate(viewerRoute("all", item)) },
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
                onOpenAlbum = { albumId -> navController.navigate("album/$albumId") },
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
                showVideoCount = true,
                onOpenItem = { item -> navController.navigate(viewerRoute("videos", item)) },
                returnKey = "videos",
                navFeed = navFeed,
            )
        }
        composable(
            route = "album/{albumId}",
            arguments = listOf(navArgument("albumId") { type = NavType.LongType }),
            enterTransition = { Motion.albumEnter },
            popExitTransition = { Motion.albumPopExit },
        ) { backStackEntry ->
            val albumId = backStackEntry.arguments?.getLong("albumId") ?: 0L
            val viewModel: AlbumViewModel = viewModel(
                viewModelStoreOwner = backStackEntry,
                factory = viewModelFactory {
                    initializer { AlbumViewModel(repository, albumId) }
                },
            )
            AlbumScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenItem = { item ->
                    navController.navigate(viewerRoute("album-$albumId", item))
                },
                returnKey = "album-$albumId",
            )
        }
        composable(
            route = VIEWER_ROUTE,
            arguments = listOf(
                navArgument("source") { type = NavType.StringType },
                navArgument("startKey") { type = NavType.LongType },
            ),
            enterTransition = { Motion.viewerEnter },
            popExitTransition = { Motion.viewerPopExit },
        ) { backStackEntry ->
            val source = backStackEntry.arguments?.getString("source") ?: "all"
            val startKey = backStackEntry.arguments?.getLong("startKey") ?: 0L
            ViewerScreen(
                source = source,
                startKey = startKey,
                playback = playback,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
