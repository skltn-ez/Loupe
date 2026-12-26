package com.sira.loupe.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.net.Uri
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

sealed interface Reading {
    class Done(val text: PhotoText) : Reading

    /** The file can't be opened. */
    data object NoPhoto : Reading

    /** Google Play services couldn't get what it needs to read, for example without internet. */
    data object NoReader : Reading
}

/**
 * Finds text and QR codes in photos, on the phone itself. Google Play services does the reading,
 * and downloads what it needs for that once.
 */
object PhotoReader {

    private val latin by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val devanagari by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }
    private val codes by lazy {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
    }

    private var isReady = false

    /** [onDownload] is called when the first use has to wait for Google Play services. */
    suspend fun read(context: Context, uri: Uri, onDownload: () -> Unit): Reading {
        val picture = PhotoCutter.forReading(context, uri) ?: return Reading.NoPhoto
        return try {
            if (!isReady) isReady = getReady(context, onDownload)
            if (isReady) Reading.Done(read(picture)) else Reading.NoReader
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Play services is missing, too old or still busy. Ask it again next time.
            isReady = false
            Reading.NoReader
        }
    }

    private suspend fun read(picture: Bitmap): PhotoText = coroutineScope {
        val image = InputImage.fromBitmap(picture, 0)
        val inLatin = async { latin.process(image).await() }
        val inDevanagari = async { devanagari.process(image).await() }
        val found = codes.process(image).await()
        PhotoText(
            width = picture.width,
            height = picture.height,
            words = PhotoText.better(wordsOf(inLatin.await()), wordsOf(inDevanagari.await())),
            codes = found.mapNotNull { code ->
                val text = code.rawValue?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                quadOf(code.cornerPoints)?.let { PhotoCode(text, it) }
            },
        )
    }

    private suspend fun getReady(context: Context, onDownload: () -> Unit): Boolean {
        val client = ModuleInstall.getClient(context)
        val readers = arrayOf(latin, devanagari, codes)
        if (client.areModulesAvailable(*readers).await().areModulesAvailable()) return true
        onDownload()
        val installed = CompletableDeferred<Boolean>()
        val listener = InstallStatusListener { update ->
            when (update.installState) {
                InstallState.STATE_COMPLETED -> installed.complete(true)
                InstallState.STATE_FAILED, InstallState.STATE_CANCELED -> installed.complete(false)
            }
        }
        val request = ModuleInstallRequest.newBuilder().setListener(listener)
        readers.forEach { request.addApi(it) }
        return try {
            client.installModules(request.build()).await().areModulesAlreadyInstalled() ||
                withTimeoutOrNull(DOWNLOAD_MS) { installed.await() } ?: false
        } finally {
            client.unregisterListener(listener)
        }
    }

    private fun wordsOf(text: Text): List<PhotoWord> =
        text.textBlocks.flatMap { it.lines }.flatMapIndexed { line, words ->
            words.elements.mapNotNull { word ->
                quadOf(word.cornerPoints)?.let { PhotoWord(word.text, it, line) }
            }
        }

    private fun quadOf(corners: Array<Point>?): Quad? {
        if (corners?.size != 4) return null
        val (a, b, c, d) = corners.map { Spot(it.x.toFloat(), it.y.toFloat()) }
        return Quad(a, b, c, d)
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { waiting ->
        addOnSuccessListener { waiting.resume(it) }
        addOnFailureListener { waiting.resumeWithException(it) }
        addOnCanceledListener { waiting.cancel() }
    }

    private const val DOWNLOAD_MS = 60_000L
}
