package com.krietiva.com.core.upload

/**
 * Result of client-side video compression/transcoding prior to upload.
 */
data class CompressedVideoResult(
    val filePath: String,
    val originalSizeBytes: Long,
    val compressedSizeBytes: Long,
    val wasCompressed: Boolean
)

/**
 * Native hardware-accelerated video compressor:
 * - Android: Media3 Transformer (H.264/AAC MP4, max 720p)
 * - iOS: AVFoundation AVAssetExportSession (H.264 MP4, 1280x720)
 */
expect class VideoCompressor {
    suspend fun compress(
        inputPath: String,
        onProgress: (Int) -> Unit = {}
    ): CompressedVideoResult

    fun deleteTempFile(filePath: String)
}
