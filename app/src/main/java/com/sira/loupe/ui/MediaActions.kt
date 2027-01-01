package com.sira.loupe.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.PersistableBundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.sira.loupe.data.AlbumMove
import com.sira.loupe.data.MediaItem
import com.sira.loupe.data.ViewerActions
import com.sira.loupe.data.WifiLogin

/**
 * Opens Android's share sheet for [items] with a read grant. [context] must be the
 * activity: starting from the application context throws.
 */
fun shareMedia(context: Context, items: List<MediaItem>) {
    if (tooMany(context, items, ViewerActions.MAX_SHARED, "share")) return
    val uris = items.map { Uri.parse(it.contentUri) }
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE)
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    send.type = ViewerActions.shareMime(items)
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(send, null))
    } catch (_: SecurityException) {
        // A file opened from an app that lets Loupe view it but not pass it on.
        Toast.makeText(context, "This file can't be shared from here", Toast.LENGTH_LONG).show()
    }
}

/** Opens Android's share sheet for [text]. */
fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}

/** Android itself shows what was copied, or only dots when [isSecret]. */
fun copyText(context: Context, text: String, isSecret: Boolean = false) {
    val clip = ClipData.newPlainText("Loupe", text)
    if (isSecret) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

/**
 * Android's own panel that asks to save and join [wifi]. It must be started for a result:
 * the panel shows which app is asking.
 */
fun joinWifi(wifi: WifiLogin): Intent {
    val network = WifiNetworkSuggestion.Builder().setSsid(wifi.name).setIsHiddenSsid(wifi.isHidden)
    wifi.password?.let {
        if (wifi.isWpa3) network.setWpa3Passphrase(it) else network.setWpa2Passphrase(it)
    }
    return Intent(Settings.ACTION_WIFI_ADD_NETWORKS).putParcelableArrayListExtra(
        Settings.EXTRA_WIFI_NETWORK_LIST,
        arrayListOf(network.build()),
    )
}

/** Opens [link] in the browser, or the app that handles it. False if there is none. */
fun openLink(context: Context, link: String): Boolean = try {
    context.startActivity(
        Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE),
    )
    true
} catch (_: ActivityNotFoundException) {
    false
}

/**
 * Moves items into the trash, or back out when [trash] is false. Android asks the
 * user first; [onDone] gets the items once they agree.
 */
@Composable
fun rememberTrashRequest(
    trash: Boolean,
    onDone: (List<MediaItem>) -> Unit,
): (List<MediaItem>) -> Unit {
    val context = LocalContext.current
    val currentOnDone by rememberUpdatedState(onDone)
    var pending by remember { mutableStateOf(emptyList<MediaItem>()) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val items = pending
        pending = emptyList()
        if (result.resultCode == Activity.RESULT_OK) currentOnDone(items)
    }
    return remember(context, launcher, trash) {
        { items ->
            val verb = if (trash) "trash" else "restore"
            if (items.isNotEmpty() && !tooMany(context, items, ViewerActions.MAX_TRASHED, verb)) {
                val request = MediaStore.createTrashRequest(
                    context.contentResolver,
                    items.map { Uri.parse(it.contentUri) },
                    trash,
                )
                pending = items
                launcher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            }
        }
    }
}

/**
 * Lets Loupe move items into another folder. Android asks the user once; [onAllowed]
 * gets the items once they agree, and nothing happens if they refuse.
 */
@Composable
fun rememberWriteRequest(onAllowed: (List<MediaItem>) -> Unit): (List<MediaItem>) -> Unit {
    val context = LocalContext.current
    val currentOnAllowed by rememberUpdatedState(onAllowed)
    var pending by remember { mutableStateOf(emptyList<MediaItem>()) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val items = pending
        pending = emptyList()
        if (result.resultCode == Activity.RESULT_OK) currentOnAllowed(items)
    }
    return remember(context, launcher) {
        { items ->
            if (items.isNotEmpty() && !tooMany(context, items, AlbumMove.MAX_MOVED, "move")) {
                val request = MediaStore.createWriteRequest(
                    context.contentResolver,
                    items.map { Uri.parse(it.contentUri) },
                )
                pending = items
                launcher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            }
        }
    }
}

private fun tooMany(context: Context, items: List<MediaItem>, max: Int, verb: String): Boolean {
    if (items.size <= max) return false
    val text = "You can $verb up to ${Labels.count(max)} at a time"
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    return true
}
