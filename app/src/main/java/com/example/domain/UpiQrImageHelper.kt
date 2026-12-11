package com.example.domain

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import java.io.File
import java.io.FileOutputStream

/**
 * Decodes Base64 QR images and saves UPI QR bitmaps to the device Gallery (Pictures/StudySpace)
 * using zero-permission MediaStore on Android 10+ so Library Owners can pay via "Scan from Gallery"
 * inside GPay, PhonePe, or Paytm without triggering third-party UPI intent Risk blocks.
 */
object UpiQrImageHelper {

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        val clean = base64.trim()
        if (clean.isBlank()) return null
        return runCatching {
            val payload = clean.substringAfter(",", clean)
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun saveQrBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String = "StudySpace_Admin_UPI_QR"
    ): Result<String> {
        val fileName = "${fileNamePrefix}_${System.currentTimeMillis()}.png"
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/StudySpace")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create gallery entry.")
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IllegalStateException("Failed to encode QR image.")
                    }
                } ?: throw IllegalStateException("Could not open gallery output stream.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Saved to Gallery (Pictures/StudySpace)"
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir,
                    "StudySpace"
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                "QR saved (${outFile.name})"
            }
        }
    }
}
