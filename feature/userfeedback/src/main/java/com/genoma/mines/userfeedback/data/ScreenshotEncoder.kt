package com.genoma.mines.userfeedback.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Shrinks feedback screenshots so they fit inside the feedback document.
 *
 * Firebase Storage needs a paid plan, so instead each picked image is scaled
 * down and re-compressed to a small JPEG (about 180 KB at most) and stored as
 * Base64 text. A Firestore document is capped at 1 MiB, so at most
 * [MAX_SCREENSHOTS] images are kept. Images that can't be read or can't be
 * made small enough are skipped.
 */
object ScreenshotEncoder {

    const val MAX_SCREENSHOTS = 3
    private const val MAX_EDGE_PX = 1280
    private const val MAX_BYTES = 180_000
    private const val START_QUALITY = 70
    private const val MIN_QUALITY = 20

    suspend fun encode(context: Context, uris: List<Uri>): List<String> =
        withContext(Dispatchers.IO) {
            uris.take(MAX_SCREENSHOTS).mapNotNull { uri ->
                runCatching { encodeOne(context, uri) }.getOrNull()
            }
        }

    private fun encodeOne(context: Context, uri: Uri): String? {
        val resolver = context.contentResolver

        // First pass: read only the size, so huge photos aren't fully decoded.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE_PX) {
            sample *= 2
        }

        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null

        val longestEdge = max(decoded.width, decoded.height)
        val bitmap = if (longestEdge > MAX_EDGE_PX) {
            val scale = MAX_EDGE_PX.toFloat() / longestEdge
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).roundToInt().coerceAtLeast(1),
                (decoded.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }

        var quality = START_QUALITY
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > MAX_BYTES && quality >= MIN_QUALITY)

        if (bitmap !== decoded) bitmap.recycle()
        decoded.recycle()

        return if (bytes.size <= MAX_BYTES) Base64.encodeToString(bytes, Base64.NO_WRAP) else null
    }
}
