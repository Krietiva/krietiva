package com.krietiva.feature.chat.data.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

actual class ImageCompressor {

    companion object {
        const val MAX_IMAGE_BYTES = 5L * 1024L * 1024L // 5MB payload safety limit
    }

    actual suspend fun compress(
        imageBytes: ByteArray,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): ByteArray {
        onProgress(0f)

        if (imageBytes.isEmpty()) return imageBytes

        // Prevent OutOfMemoryError: Decode image bounds first to determine inSampleSize
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, options)

        val maxDimension = 1920
        var sampleSize = 1
        while (options.outWidth / sampleSize > maxDimension || options.outHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }

        onProgress(0.2f)

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, decodeOptions)
            ?: return imageBytes

        val scale = minOf(
            maxDimension.toFloat() / bitmap.width,
            maxDimension.toFloat() / bitmap.height,
            1f
        )

        val targetWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)

        onProgress(0.5f)

        val scaledBitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } else {
            bitmap
        }

        onProgress(0.7f)

        val outputStream = ByteArrayOutputStream()
        val format = when {
            mimeType.contains("png") -> Bitmap.CompressFormat.PNG
            else -> Bitmap.CompressFormat.JPEG
        }

        scaledBitmap.compress(format, 85, outputStream)

        onProgress(1f)

        if (scaledBitmap != bitmap) {
            scaledBitmap.recycle()
        }
        bitmap.recycle()

        return outputStream.toByteArray()
    }

    actual suspend fun compressToMaxSize(
        imageBytes: ByteArray,
        maxSizeBytes: Long,
        mimeType: String
    ): ByteArray {
        val effectiveMaxSize = minOf(maxSizeBytes, MAX_IMAGE_BYTES)
        var quality = 90
        var compressed = compress(imageBytes, mimeType)

        while (compressed.size > effectiveMaxSize && quality > 10) {
            quality -= 15
            val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size) ?: break
            val outputStream = ByteArrayOutputStream()
            val format = when {
                mimeType.contains("png") -> Bitmap.CompressFormat.PNG
                else -> Bitmap.CompressFormat.JPEG
            }
            bitmap.compress(format, quality, outputStream)
            compressed = outputStream.toByteArray()
            bitmap.recycle()
        }

        return compressed
    }
}
