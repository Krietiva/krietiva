package com.runinga.com.core.network

import io.ktor.client.HttpClient
import kotlinx.serialization.Serializable

@Serializable
data class CloudinarySignatureDto(
    val signature: String = "r2_presigned",
    val timestamp: Long = 0L,
    val folder: String = "",
    val resourceType: String = "image",
    val apiKey: String = "",
    val cloudName: String = "cloudflare-r2",
    val uploadUrl: String? = null,
    val publicUrl: String? = null
)

@Serializable
data class CloudinaryUploadResponse(
    val secure_url: String,
    val public_id: String = ""
)

/**
 * Migration Facade: CloudinaryUploader -> R2Uploader
 *
 * All media upload calls across KMP now route directly to Cloudflare R2
 * using 15-minute S3 presigned URLs without streaming video through the backend.
 */
class CloudinaryUploader(authenticatedClient: HttpClient) {

    private val r2Uploader = R2Uploader(authenticatedClient)

    /**
     * Upload media directly to Cloudflare R2
     */
    suspend fun uploadMedia(
        folder: String,
        filePath: String,
        isVideo: Boolean = false
    ): NetworkResult<String> {
        return r2Uploader.uploadMedia(folder, filePath, isVideo)
    }

    /**
     * Upload image directly to Cloudflare R2
     */
    /**
     * Upload an image to Cloudflare R2.
     * Delegates to uploadMedia with isVideo = false for consistent error handling.
     */
    suspend fun uploadImage(filePath: String, folder: String): String {
        // Use the same flow as uploadMedia to get a NetworkResult and extract the URL.
        val result = r2Uploader.uploadMedia(folder, filePath, isVideo = false)
        return when (result) {
            is NetworkResult.Success -> result.data
            is NetworkResult.Error -> throw Exception(result.message)
            is NetworkResult.Loading -> throw Exception("Image upload is still in progress")
        }
    }

    /**
     * Dual upload for video and thumbnail
     */
    suspend fun uploadVideoWithThumbnail(
        folder: String,
        videoPath: String,
        thumbnailPath: String
    ): NetworkResult<DualUploadResult> {
        return r2Uploader.uploadVideoWithThumbnail(folder, videoPath, thumbnailPath)
    }

    /**
     * Save final public R2 entry URL in Prisma database
     */
    suspend fun saveEntry(
        mediaUrl: String,
        thumbnailUrl: String? = null,
        caption: String? = null,
        contestId: String? = null
    ): NetworkResult<EntryResponseDto> {
        return r2Uploader.saveEntry(mediaUrl, thumbnailUrl, caption, contestId)
    }
}
