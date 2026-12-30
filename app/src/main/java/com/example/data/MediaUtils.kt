package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Compresses a user-selected Photo Picker URI into a compact JPEG Base64 data URI
 * safe to embed inside a Firestore post document (well under the 350 KB rule cap).
 * Honors EXIF orientation metadata so portrait camera photos do not upload sideways.
 */
suspend fun encodeCompressedImageDataUrl(
    context: Context,
    uri: Uri,
    maxDimension: Int = 720,
    maxBytes: Int = 240_000,
): Result<String> = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return@withContext Result.failure(IllegalArgumentException("Unable to read image."))

        val orientation = try {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (longest / sampleSize > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode image."))

        val scaled = scaleAndOrientBitmap(decoded, maxDimension, orientation)
        if (scaled !== decoded) decoded.recycle()

        var quality = 74
        var bytes: ByteArray
        val baos = ByteArrayOutputStream()
        do {
            baos.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            bytes = baos.toByteArray()
            quality -= 10
        } while (bytes.size > maxBytes && quality >= 24)

        scaled.recycle()

        if (bytes.size > maxBytes) {
            return@withContext Result.failure(
                IllegalArgumentException("Photo is too large. Please pick a simpler image.")
            )
        }

        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val dataUrl = "data:image/jpeg;base64,$base64"
        Result.success(dataUrl)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private fun scaleAndOrientBitmap(bitmap: Bitmap, maxDim: Int, exifOrientation: Int): Bitmap {
    val w = bitmap.width
    val h = bitmap.height
    val longest = maxOf(w, h)
    val scale = if (longest > maxDim) maxDim.toFloat() / longest.toFloat() else 1f
    val matrix = Matrix()
    if (scale < 1f) {
        matrix.postScale(scale, scale)
    }
    when (exifOrientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
            matrix.postRotate(180f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(-90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(-90f)
        else -> Unit
    }
    if (matrix.isIdentity) return bitmap
    return Bitmap.createBitmap(bitmap, 0, 0, w, h, matrix, true)
}

fun decodeDataUrlToBytes(dataUrl: String): ByteArray? {
    if (!dataUrl.startsWith("data:image/")) return null
    val commaIdx = dataUrl.indexOf(',')
    if (commaIdx <= 0 || commaIdx >= dataUrl.lastIndex) return null
    return try {
        Base64.decode(dataUrl.substring(commaIdx + 1), Base64.DEFAULT)
    } catch (_: Exception) {
        null
    }
}
