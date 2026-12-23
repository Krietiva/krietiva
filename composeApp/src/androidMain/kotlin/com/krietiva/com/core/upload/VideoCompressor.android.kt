package com.krietiva.com.core.upload

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.krietiva.com.core.util.FileStreamer
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume

@OptIn(UnstableApi::class)
actual class VideoCompressor(private val context: Context) {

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

        val inputUri = if (inputPath.startsWith("content://") || inputPath.startsWith("file://")) {
            Uri.parse(inputPath)
        } else {
            Uri.fromFile(File(inputPath))
        }

        val outputDir = File(context.cacheDir, "compressed_videos").apply { mkdirs() }
        val outputFile = File(outputDir, "short_${UUID.randomUUID()}.mp4")
        val mainHandler = Handler(Looper.getMainLooper())

        return suspendCancellableCoroutine { continuation ->
            mainHandler.post {
                try {
                    val progressHolder = ProgressHolder()
                    var transformerRef: Transformer? = null
                    var finished = false

                    val listener = object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (finished) return
                            finished = true
                            val compressedSize = outputFile.takeIf { it.exists() }?.length() ?: 0L
                            if (compressedSize > 0L && (originalSize <= 0L || compressedSize < originalSize)) {
                                println("VideoCompressor(Android): ${originalSize / 1024 / 1024} MB -> ${compressedSize / 1024 / 1024} MB")
                                onProgress(100)
                                continuation.resume(
                                    CompressedVideoResult(
                                        filePath = outputFile.absolutePath,
                                        originalSizeBytes = originalSize,
                                        compressedSizeBytes = compressedSize,
                                        wasCompressed = true
                                    )
                                )
                            } else {
                                outputFile.delete()
                                onProgress(100)
                                continuation.resume(
                                    CompressedVideoResult(
                                        filePath = inputPath,
                                        originalSizeBytes = originalSize,
                                        compressedSizeBytes = originalSize,
                                        wasCompressed = false
                                    )
                                )
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (finished) return
                            finished = true
                            println("VideoCompressor(Android): Transcoding failed, falling back to original: ${exportException.message}")
                            outputFile.delete()
                            continuation.resume(
                                CompressedVideoResult(
                                    filePath = inputPath,
                                    originalSizeBytes = originalSize,
                                    compressedSizeBytes = originalSize,
                                    wasCompressed = false
                                )
                            )
                        }
                    }

                    // Compute target video bitrate dynamically so final MP4 stays <= ~9 MB (with ~128 kbps audio).
                    val durationSeconds = try {
                        val retriever = android.media.MediaMetadataRetriever()
                        retriever.setDataSource(context, inputUri)
                        val ms = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        retriever.release()
                        (ms / 1000.0).coerceAtLeast(1.0)
                    } catch (_: Exception) {
                        30.0
                    }
                    val targetTotalBits = 9.0 * 1024.0 * 1024.0 * 8.0 // ~9 MB hard target
                    val audioBps = 96_000.0
                    val computedVideoBps = ((targetTotalBits / durationSeconds) - audioBps)
                        .toInt()
                        .coerceIn(350_000, 2_000_000)

                    val encoderFactory = androidx.media3.transformer.DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(
                            androidx.media3.transformer.VideoEncoderSettings.Builder()
                                .setBitrate(computedVideoBps)
                                .build()
                        )
                        .build()

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .setEncoderFactory(encoderFactory)
                        .addListener(listener)
                        .build()
                    transformerRef = transformer

                    val mediaItem = MediaItem.fromUri(inputUri)
                    val videoEffects = listOf(
                        androidx.media3.effect.FrameDropEffect.createDefaultFrameDropEffect(30f),
                        Presentation.createForHeight(1280)
                    )
                    val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                        .setEffects(Effects(emptyList(), videoEffects))
                        .build()

                    transformer.start(editedMediaItem, outputFile.absolutePath)

                    val progressRunnable = object : Runnable {
                        override fun run() {
                            if (finished) return
                            val state = transformer.getProgress(progressHolder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress(progressHolder.progress.coerceIn(0, 99))
                            }
                            if (!finished) {
                                mainHandler.postDelayed(this, 300L)
                            }
                        }
                    }
                    mainHandler.postDelayed(progressRunnable, 300L)

                    continuation.invokeOnCancellation {
                        mainHandler.post {
                            finished = true
                            mainHandler.removeCallbacks(progressRunnable)
                            transformerRef?.cancel()
                            outputFile.delete()
                        }
                    }
                } catch (e: Exception) {
                    println("VideoCompressor(Android): Setup failed, falling back to original: ${e.message}")
                    outputFile.delete()
                    if (continuation.isActive) {
                        continuation.resume(
                            CompressedVideoResult(
                                filePath = inputPath,
                                originalSizeBytes = originalSize,
                                compressedSizeBytes = originalSize,
                                wasCompressed = false
                            )
                        )
                    }
                }
            }
        }
    }

    actual fun deleteTempFile(filePath: String) {
        try {
            val file = File(filePath)
            if (file.exists() && file.absolutePath.contains("compressed_videos")) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }
}
