package com.sira.loupe.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sira.loupe.LoupeApp
import com.sira.loupe.ui.album.AlbumScreen
import com.sira.loupe.ui.album.AlbumViewModel
import com.sira.loupe.ui.albums.AlbumsScreen
import com.sira.loupe.ui.albums.AlbumsViewModel
import com.sira.loupe.ui.components.PillButton
import com.sira.loupe.ui.theme.GridBackground
import com.sira.loupe.ui.theme.TextSecondary
import com.sira.loupe.ui.viewer.ViewerScreen

private val mediaPermissions = arrayOf(
    Manifest.permission.READ_MEDIA_IMAGES,
    Manifest.permission.READ_MEDIA_VIDEO,
)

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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = snapshotPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
            LoupeNavHost(modifier = Modifier.fillMaxSize())
            if (!snapshot.hasFull) {
                PillButton(
                    text = "Allow all media",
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
            PillButton(text = "Open settings", onClick = onOpenSettings)
        }
    }
}

@Composable
private fun LoupeNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val repository = (context.applicationContext as LoupeApp).repository

    NavHost(
        navController = navController,
        startDestination = "albums",
        modifier = modifier,
    ) {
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
            )
        }
        composable(
            route = "album/{albumId}",
            arguments = listOf(navArgument("albumId") { type = NavType.LongType }),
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
                onOpenItem = { id, index ->
                    navController.navigate("viewer/$id/$index")
                },
            )
        }
        composable(
            route = "viewer/{albumId}/{startIndex}",
            arguments = listOf(
                navArgument("albumId") { type = NavType.LongType },
                navArgument("startIndex") { type = NavType.IntType },
            ),
        ) { backStackEntry ->
            val albumId = backStackEntry.arguments?.getLong("albumId") ?: 0L
            val startIndex = backStackEntry.arguments?.getInt("startIndex") ?: 0
            ViewerScreen(albumId = albumId, startIndex = startIndex)
        }
    }
}
