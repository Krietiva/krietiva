package com.krietiva.com.core.upload

import com.krietiva.com.core.util.FileStreamer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVAssetExportPreset1280x720
import platform.AVFoundation.AVAssetExportPreset1920x1080
import platform.AVFoundation.AVAssetExportPresetMediumQuality
import platform.AVFoundation.AVAssetExportSession
import platform.AVFoundation.AVAssetExportSessionStatusCompleted
import platform.AVFoundation.AVFileTypeMPEG4
import platform.AVFoundation.AVURLAsset
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_MSEC
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time
import kotlin.coroutines.resume

@OptIn(ExperimentalForeignApi::class)
actual class VideoCompressor {

    actual suspend fun compress(
        inputPath: String,
        onProgress: (Int) -> Unit
    ): CompressedVideoResult {
        val originalSize = FileStreamer.getFileSize(inputPath)
        // Skip compression for small videos (< 10 MB) to keep uploads instant
        if (originalSize in 1 until 10L * 1024L * 1024L) {
            onProgress(100)
            return CompressedVideoResult(
                filePath = inputPath,
                originalSizeBytes = originalSize,
                compressedSizeBytes = originalSize,
                wasCompressed = false
            )
        }

        val inputUrl = if (inputPath.startsWith("file://")) {
            NSURL.URLWithString(inputPath)
        } else {
            NSURL.fileURLWithPath(inputPath)
        } ?: return fallback(inputPath, originalSize)

        val asset = AVURLAsset(uRL = inputUrl, options = null)
        val exportSession = AVAssetExportSession(
            asset = asset,
            presetName = AVAssetExportPreset1920x1080
        ) ?: AVAssetExportSession(
            asset = asset,
            presetName = AVAssetExportPreset1280x720
        ) ?: AVAssetExportSession(
            asset = asset,
            presetName = AVAssetExportPresetMediumQuality
        ) ?: return fallback(inputPath, originalSize)

        val outputPath = "${NSTemporaryDirectory()}compressed_${NSUUID().UUIDString}.mp4"
        val outputUrl = NSURL.fileURLWithPath(outputPath)
        NSFileManager.defaultManager.removeItemAtURL(outputUrl, null)

        exportSession.outputURL = outputUrl
        exportSession.outputFileType = AVFileTypeMPEG4
        exportSession.shouldOptimizeForNetworkUse = true

        return suspendCancellableCoroutine { continuation ->
            var finished = false

            fun pollProgress() {
                if (finished) return
                val pct = (exportSession.progress * 100f).toInt().coerceIn(0, 99)
                onProgress(pct)
                val nextTick = dispatch_time(DISPATCH_TIME_NOW, 300L * NSEC_PER_MSEC.toLong())
                dispatch_after(nextTick, dispatch_get_main_queue()) {
                    pollProgress()
                }
            }
            pollProgress()

            continuation.invokeOnCancellation {
                finished = true
                exportSession.cancelExport()
                NSFileManager.defaultManager.removeItemAtURL(outputUrl, null)
            }

            exportSession.exportAsynchronouslyWithCompletionHandler {
                if (finished) return@exportAsynchronouslyWithCompletionHandler
                finished = true

                if (exportSession.status == AVAssetExportSessionStatusCompleted) {
                    val compressedSize = FileStreamer.getFileSize(outputPath)
                    if (compressedSize > 0L && (originalSize <= 0L || compressedSize < originalSize)) {
                        println("VideoCompressor(iOS): ${originalSize / 1024 / 1024} MB -> ${compressedSize / 1024 / 1024} MB")
                        onProgress(100)
                        continuation.resume(
                            CompressedVideoResult(
                                filePath = outputPath,
                                originalSizeBytes = originalSize,
                                compressedSizeBytes = compressedSize,
                                wasCompressed = true
                            )
                        )
                        return@exportAsynchronouslyWithCompletionHandler
                    }
                } else {
                    println("VideoCompressor(iOS): Export failed (${exportSession.error?.localizedDescription}), falling back to original")
                }

                NSFileManager.defaultManager.removeItemAtURL(outputUrl, null)
                onProgress(100)
                continuation.resume(fallback(inputPath, originalSize))
            }
        }
    }

    actual fun deleteTempFile(filePath: String) {
        if (filePath.contains("compressed_")) {
            NSFileManager.defaultManager.removeItemAtPath(filePath, null)
        }
    }

    private fun fallback(inputPath: String, originalSize: Long) = CompressedVideoResult(
        filePath = inputPath,
        originalSizeBytes = originalSize,
        compressedSizeBytes = originalSize,
        wasCompressed = false
    )
}
