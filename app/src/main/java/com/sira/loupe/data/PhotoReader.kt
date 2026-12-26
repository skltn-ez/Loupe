package com.sira.loupe.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Point
import android.net.Uri
import android.util.Log
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

sealed interface Reading {
    /** [isWhole] is false while the Devanagari reader is missing, so reading again finds more. */
    class Done(val text: PhotoText, val isWhole: Boolean = true) : Reading

    /** The file can't be opened. */
    data object NoPhoto : Reading

    /** Google Play services doesn't have the readers yet, for example without internet. */
    data object NoReader : Reading

    /** A reader is there, but it couldn't read this photo. */
    data object Failed : Reading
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

    /**
     * [onDownload] is called when the first use has to wait for Google Play services.
     *
     * Each reader is simply tried, and tried again while it's missing. Play services can say
     * whether it has them, but waiting for that answer left the reader stuck on a real phone
     * that had them all.
     */
    suspend fun read(context: Context, uri: Uri, onDownload: () -> Unit): Reading {
        val picture = PhotoCutter.forReading(context, uri) ?: return Reading.NoPhoto
        val first = read(picture)
        if (!first.isMissing) return first
        download(context)
        if (first !is Reading.NoReader) return first
        onDownload()
        return withTimeoutOrNull(DOWNLOAD_MS) {
            var reading: Reading
            do {
                delay(RETRY_MS)
                reading = read(picture)
            } while (reading is Reading.NoReader)
            reading
        } ?: Reading.NoReader
    }

    private val Reading.isMissing get() = this is Reading.NoReader || this is Reading.Done && !isWhole

    private suspend fun read(picture: Bitmap): Reading = coroutineScope {
        val image = InputImage.fromBitmap(picture, 0)
        val inLatin = async { attempt("Latin") { latin.process(image) } }
        val inDevanagari = async { attempt("Devanagari") { devanagari.process(image) } }
        val inCodes = async { attempt("QR") { codes.process(image) } }
        val text = inLatin.await()
        val found = inCodes.await()
        // Text in Latin letters and codes are read in any case. Devanagari joins when it's there.
        val more = inDevanagari.await()
        val needed = listOf(text, found)
        when {
            needed.any { it.isMissing } -> Reading.NoReader
            needed.any { it.value == null } -> Reading.Failed
            else -> Reading.Done(
                PhotoText(
                    width = picture.width,
                    height = picture.height,
                    words = PhotoText.better(
                        text.value?.let(::wordsOf).orEmpty(),
                        more.value?.let(::wordsOf).orEmpty(),
                    ),
                    codes = found.value.orEmpty().mapNotNull(::codeOf),
                ),
                isWhole = more.value != null,
            )
        }
    }

    private class Attempt<T>(val value: T?, val isMissing: Boolean = false)

    private suspend fun <T> attempt(reader: String, process: () -> Task<T>): Attempt<T> = try {
        Attempt(process().await())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "$reader reader failed", e)
        Attempt(null, isMissing = (e as? MlKitException)?.errorCode == MlKitException.UNAVAILABLE)
    }

    /** ML Kit asks for a missing reader only once while the app runs, so this asks every time. */
    private fun download(context: Context) {
        val request = ModuleInstallRequest.newBuilder()
        listOf(latin, devanagari, codes).forEach { request.addApi(it) }
        ModuleInstall.getClient(context).installModules(request.build())
            .addOnFailureListener { Log.w(TAG, "The readers can't be downloaded", it) }
    }

    private fun codeOf(code: Barcode): PhotoCode? {
        val text = code.rawValue?.takeIf { it.isNotBlank() } ?: return null
        return quadOf(code.cornerPoints)?.let { PhotoCode(text, it) }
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

    private const val TAG = "PhotoReader"
    private const val DOWNLOAD_MS = 60_000L
    private const val RETRY_MS = 1_500L
}
