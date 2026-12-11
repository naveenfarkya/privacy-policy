package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Abstraction for zero-cost compressed image storage in Firestore, designed so Firebase Storage
 * or cloud object storage can be swapped in later without modifying UI or ViewModels.
 */
interface MediaStorageRepository {
    suspend fun encodeImageFromUri(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 720,
        maxBytes: Int = 140_000
    ): Result<String>

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap?
}

class FirestoreCompressedImageStore : MediaStorageRepository {

    override suspend fun encodeImageFromUri(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int,
        maxBytes: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            // Decode in a single pass so temporary Photo Picker / SAF URIs never fail on a second openInputStream().
            val initialBitmap: Bitmap = decodeSinglePass(context, uri, maxDimensionPx)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Could not read this photo. Try selecting a JPG or PNG image.")
                )

            // Guarantee final Base64 fits safely within maxBytes (Base64 adds ~33% overhead).
            // Never truncate Base64 strings; iteratively reduce quality and resolution instead.
            val targetRawBytes = (maxBytes * 3) / 4
            var currentBitmap = scaleDownIfNeeded(initialBitmap, maxDimensionPx)
            val output = ByteArrayOutputStream()

            var attempt = 0
            while (attempt < 5) {
                var quality = 82
                output.reset()
                currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
                while (output.size() > targetRawBytes && quality > 28) {
                    output.reset()
                    quality -= 12
                    currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
                }
                if (output.size() <= targetRawBytes) {
                    break
                }
                // Still too large -> shrink dimensions by 25% and retry
                val nextW = max(160, (currentBitmap.width * 0.75f).toInt())
                val nextH = max(160, (currentBitmap.height * 0.75f).toInt())
                val smaller = Bitmap.createScaledBitmap(currentBitmap, nextW, nextH, true)
                if (smaller != currentBitmap) {
                    currentBitmap.recycle()
                    currentBitmap = smaller
                }
                attempt++
            }
            currentBitmap.recycle()

            val compressedBytes = output.toByteArray()
            if (compressedBytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Image compression failed."))
            }

            val base64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
            Result.success(base64)
        } catch (e: Exception) {
            Result.failure(
                IllegalArgumentException("Unable to upload photo: ${e.localizedMessage ?: "unsupported file"}")
            )
        }
    }

    private fun decodeSinglePass(context: Context, uri: Uri, maxDimensionPx: Int): Bitmap? {
        // On Android 9+ (API 28+), ImageDecoder handles EXIF rotation, HEIC, WebP, PNG, JPG natively in one pass.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    if (w > 0 && h > 0) {
                        val scale = min(
                            maxDimensionPx.toFloat() / w.toFloat(),
                            maxDimensionPx.toFloat() / h.toFloat()
                        ).coerceAtMost(1f)
                        if (scale < 1f) {
                            decoder.setTargetSize(
                                max(1, (w * scale).toInt()),
                                max(1, (h * scale).toInt())
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Fall back to byte-array stream decode below
            }
        }

        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        if (rawBytes.isEmpty()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        while ((bounds.outWidth / inSampleSize) > maxDimensionPx * 2 ||
            (bounds.outHeight / inSampleSize) > maxDimensionPx * 2
        ) {
            inSampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        return BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val scale = min(
            maxDimensionPx.toFloat() / bitmap.width.toFloat(),
            maxDimensionPx.toFloat() / bitmap.height.toFloat()
        ).coerceAtMost(1f)
        if (scale >= 1f) return bitmap
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * scale).toInt()),
            max(1, (bitmap.height * scale).toInt()),
            true
        )
        if (scaled != bitmap) bitmap.recycle()
        return scaled
    }

    override fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}
