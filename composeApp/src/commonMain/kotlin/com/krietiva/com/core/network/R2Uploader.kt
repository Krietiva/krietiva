package com.krietiva.com.core.network

import com.krietiva.com.core.util.FileStreamer
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.serialization.Serializable

@Serializable
data class PresignRequestDto(
    val fileType: String,
    val folder: String,
    val withThumbnail: Boolean = false,
    val thumbnailFileType: String = "image/jpeg",
    val fileSizeBytes: Long? = null
)

@Serializable
data class PresignResponseDto(
    val uploadUrl: String,
    val publicUrl: String,
    val key: String,
    val expiresInSeconds: Int = 900,
    val thumbnailUploadUrl: String? = null,
    val thumbnailPublicUrl: String? = null,
    val thumbnailKey: String? = null
)

@Serializable
data class MultipartInitRequestDto(
    val fileType: String,
    val folder: String,
    val fileSizeBytes: Long,
    val partSizeBytes: Long
)

@Serializable
data class MultipartPartUrlDto(
    val partNumber: Int,
    val uploadUrl: String
)

@Serializable
data class MultipartInitResponseDto(
    val uploadId: String,
    val key: String,
    val publicUrl: String,
    val parts: List<MultipartPartUrlDto>,
    val partSizeBytes: Long,
    val expiresInSeconds: Int = 3600
)

@Serializable
data class MultipartCompletedPartDto(
    val partNumber: Int,
    val eTag: String
)

@Serializable
data class MultipartCompleteRequestDto(
    val key: String,
    val uploadId: String,
    val parts: List<MultipartCompletedPartDto>
)

@Serializable
data class MultipartAbortRequestDto(
    val key: String,
    val uploadId: String
)

@Serializable
data class DualUploadResult(
    val videoUrl: String,
    val thumbnailUrl: String
)

@Serializable
data class CreateEntryRequestDto(
    val mediaUrl: String,
    val thumbnailUrl: String? = null,
    val mediaType: String = "VIDEO",
    val caption: String? = null,
    val contestId: String? = null,
    val proofUrls: List<String>? = null
)

@Serializable
data class EntryResponseDto(
    val id: String,
    val mediaUrl: String,
    val thumbnailUrl: String? = null,
    val contestId: String? = null,
    val caption: String? = null
)

/**
 * Direct upload helper to Cloudflare R2 using standard Ktor HTTP PUT.
 * Enhanced with detailed error logging for CORS and connectivity issues.
 */
suspend fun uploadVideoToR2(
    httpClient: HttpClient,
    presignedUrl: String,
    videoBytes: ByteArray,
    mimeType: String = "video/mp4"
): Boolean {
    try {
        // Extract domain for logging (without query params for security)
        val domain = try {
            presignedUrl.split("?")[0].split("/").take(3).joinToString("/")
        } catch (e: Exception) {
            "unknown-domain"
        }
        
        println("R2StorageHttp: Uploading to domain: $domain")
        println("R2StorageHttp: Content-Type: $mimeType, Size: ${videoBytes.size} bytes")
        
        val response = httpClient.put(presignedUrl) {
            header(HttpHeaders.ContentType, mimeType)
            setBody(videoBytes)
        }
        
        val statusCode = response.status.value
        println("R2StorageHttp: Response status: $statusCode")
        
        // Detect CORS errors
        if (statusCode == 0 || statusCode == 403) {
            println("R2StorageHttp: CORS error detected - bucket may lack CORS configuration")
            if (statusCode == 403) {
                println("R2StorageHttp: HTTP 403 Forbidden - check bucket CORS policy allows PUT from origin")
            }
            return false
        }
        
        if (!response.status.isSuccess()) {
            println("R2StorageHttp: Upload failed with status $statusCode")
            return false
        }
        
        println("R2StorageHttp: Upload successful")
        return true
    } catch (e: Exception) {
        println("R2StorageHttp: Exception during upload: ${e.message}")
        e.printStackTrace()
        return false
    }
}

/**
 * R2Uploader - Cloudflare R2 Direct Storage Service
 *
 * Direct S3 Presigned URL Flow:
 * 1. KMP App requests upload URL from TypeScript API (POST /api/uploads/presign)
 * 2. Backend generates 15-minute temporary R2 upload link
 * 3. KMP App streams bytes directly to Cloudflare R2 via HTTP PUT (no backend RAM/bandwidth overhead)
 * 4. KMP App saves public R2 URL in Prisma database (POST /api/entries)
 */
class R2Uploader(private val authenticatedClient: HttpClient) {

    // Max 500 MB for video (chunked streaming), Max 5 MB for images
    companion object {
        const val MAX_VIDEO_BYTES = 500L * 1024L * 1024L  // 500 MB
        const val MAX_IMAGE_BYTES = 5L * 1024L * 1024L    // 5 MB
        // Chunk size for streaming upload: 8 MB per chunk to avoid OOM on 250MB+ files
        private const val CHUNK_SIZE = 8 * 1024 * 1024    // 8 MB
    }

    // Dedicated plain client for R2 object storage with no app auth headers
    private val plainStorageClient = HttpClient {
        install(ContentNegotiation) {
            json(KtorClientFactory.json)
        }
        install(Logging) {
            logger = object : Logger {
                override fun log(message: String) {
                    println("R2StorageHttp: $message")
                }
            }
            level = LogLevel.HEADERS // Enhanced to log headers for debugging
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 600_000L // 10 min for large video streaming
            connectTimeoutMillis = 60_000L
            socketTimeoutMillis = 600_000L
        }
    }

    /**
     * Upload single media (video or photo) directly to Cloudflare R2 via presigned URL.
     * Videos larger than CHUNK_SIZE are streamed in chunks to avoid OOM.
     */
    suspend fun uploadMedia(
        folder: String,
        filePath: String,
        isVideo: Boolean = false
    ): NetworkResult<String> {
        return safeApiCall {
            val totalBytes = FileStreamer.getFileSize(filePath)

            val maxAllowed = if (isVideo) MAX_VIDEO_BYTES else MAX_IMAGE_BYTES
            if (totalBytes > maxAllowed) {
                val sizeMb = totalBytes / (1024 * 1024)
                val limitMb = maxAllowed / (1024 * 1024)
                throw Exception("File size ($sizeMb MB) exceeds the $limitMb MB limit.")
            }

            val mimeType = if (isVideo) "video/mp4" else "image/jpeg"

            // Large videos use true S3/R2 multipart upload (streams one 8 MB chunk at a time — no OOM)
            if (isVideo && totalBytes > CHUNK_SIZE) {
                return@safeApiCall uploadVideoMultipart(
                    folder = folder,
                    filePath = filePath,
                    totalBytes = totalBytes,
                    mimeType = mimeType
                )
            }

            // Small files use single presigned PUT
            val presignRequest = PresignRequestDto(
                fileType = mimeType,
                folder = folder,
                withThumbnail = false,
                fileSizeBytes = totalBytes
            )

            val presignResponse = authenticatedClient.post(ApiConstants.UPLOADS_PRESIGN) {
                contentType(ContentType.Application.Json)
                setBody(presignRequest)
            }

            if (!presignResponse.status.isSuccess()) {
                val errorBody = presignResponse.bodyAsText()
                throw Exception("Failed to get R2 presigned URL (HTTP ${presignResponse.status.value}): $errorBody")
            }

            val presignDto: PresignResponseDto = presignResponse.body()
            val fileBytes = FileStreamer.readChunk(filePath, 0L, totalBytes.toInt())
            val uploadSuccess = uploadVideoToR2(plainStorageClient, presignDto.uploadUrl, fileBytes, mimeType)

            if (!uploadSuccess) {
                throw Exception("Failed to upload to R2. Check network connection and try again.")
            }

            presignDto.publicUrl
        }
    }

    /**
     * True S3/R2 multipart upload: streams one CHUNK_SIZE (8 MB) slice at a time
     * directly to Cloudflare R2 so peak memory stays ~8-16 MB even on 250-500 MB videos.
     */
    private suspend fun uploadVideoMultipart(
        folder: String,
        filePath: String,
        totalBytes: Long,
        mimeType: String
    ): String {
        val partSize = CHUNK_SIZE.toLong()
        val initResponse = authenticatedClient.post(ApiConstants.UPLOADS_MULTIPART_INIT) {
            contentType(ContentType.Application.Json)
            setBody(
                MultipartInitRequestDto(
                    fileType = mimeType,
                    folder = folder,
                    fileSizeBytes = totalBytes,
                    partSizeBytes = partSize
                )
            )
        }

        if (!initResponse.status.isSuccess()) {
            val errorBody = initResponse.bodyAsText()
            throw Exception("Failed to initialize multipart upload (HTTP ${initResponse.status.value}): $errorBody")
        }

        val initDto: MultipartInitResponseDto = initResponse.body()
        val completedParts = mutableListOf<MultipartCompletedPartDto>()

        try {
            var uploadedBytes = 0L
            val partCount = initDto.parts.size
            val semaphore = Semaphore(2)
            val progressMutex = Mutex()

            coroutineScope {
                initDto.parts.mapIndexed { index, part ->
                    val partOffset = index.toLong() * partSize
                    val remaining = totalBytes - partOffset
                    val chunkLen = remaining.coerceAtMost(partSize).toInt()
                    async {
                        if (chunkLen <= 0) return@async null
                        semaphore.acquire()
                        try {
                            val chunk = FileStreamer.readChunk(filePath, partOffset, chunkLen)
                            var lastError: Exception? = null
                            var eTag: String? = null
                            for (attempt in 1..3) {
                                try {
                                    val partResponse = plainStorageClient.put(part.uploadUrl) {
                                        header(HttpHeaders.ContentType, mimeType)
                                        setBody(chunk)
                                    }
                                    if (!partResponse.status.isSuccess()) {
                                        throw Exception("HTTP ${partResponse.status.value}")
                                    }
                                    eTag = partResponse.headers[HttpHeaders.ETag]?.replace("\"", "")
                                        ?: throw Exception("Missing ETag")
                                    break
                                } catch (e: Exception) {
                                    lastError = e
                                    if (attempt < 3) {
                                        println("R2Uploader: Chunk ${part.partNumber}/$partCount attempt $attempt failed (${e.message}), retrying...")
                                        kotlinx.coroutines.delay(1000L * attempt)
                                    }
                                }
                            }
                            if (eTag == null) {
                                throw Exception("Failed to upload chunk ${part.partNumber}/$partCount after 3 attempts: ${lastError?.message}")
                            }
                            progressMutex.lock()
                            try {
                                uploadedBytes += chunkLen
                                println("R2Uploader: Uploaded chunk ${part.partNumber}/$partCount (${uploadedBytes * 100 / totalBytes}%)")
                            } finally {
                                progressMutex.unlock()
                            }
                            MultipartCompletedPartDto(partNumber = part.partNumber, eTag = eTag)
                        } finally {
                            semaphore.release()
                        }
                    }
                }.mapNotNull { it.await() }.let { parts ->
                    completedParts.addAll(parts.sortedBy { it.partNumber })
                }
            }

            val completeResponse = authenticatedClient.post(ApiConstants.UPLOADS_MULTIPART_COMPLETE) {
                contentType(ContentType.Application.Json)
                setBody(
                    MultipartCompleteRequestDto(
                        key = initDto.key,
                        uploadId = initDto.uploadId,
                        parts = completedParts
                    )
                )
            }

            if (!completeResponse.status.isSuccess()) {
                val errorBody = completeResponse.bodyAsText()
                throw Exception("Failed to finalize multipart upload (HTTP ${completeResponse.status.value}): $errorBody")
            }

            return initDto.publicUrl
        } catch (e: Exception) {
            try {
                authenticatedClient.post(ApiConstants.UPLOADS_MULTIPART_ABORT) {
                    contentType(ContentType.Application.Json)
                    setBody(MultipartAbortRequestDto(key = initDto.key, uploadId = initDto.uploadId))
                }
            } catch (_: Exception) {
                // Best-effort abort cleanup
            }
            throw e
        }
    }

    /**
     * Upload dual media: video and extracted thumbnail poster in parallel
     */
    suspend fun uploadVideoWithThumbnail(
        folder: String,
        videoPath: String,
        thumbnailPath: String
    ): NetworkResult<DualUploadResult> {
        return safeApiCall {
            val videoBytesCount = FileStreamer.getFileSize(videoPath)
            if (videoBytesCount > MAX_VIDEO_BYTES) {
                throw Exception("Video exceeds ${MAX_VIDEO_BYTES / (1024 * 1024)} MB limit.")
            }

            // Request paired presigned URLs
            val presignRequest = PresignRequestDto(
                fileType = "video/mp4",
                folder = folder,
                withThumbnail = true,
                thumbnailFileType = "image/jpeg",
                fileSizeBytes = videoBytesCount
            )

            val presignResponse = authenticatedClient.post(ApiConstants.UPLOADS_PRESIGN) {
                contentType(ContentType.Application.Json)
                setBody(presignRequest)
            }

            if (!presignResponse.status.isSuccess()) {
                val errorBody = presignResponse.bodyAsText()
                throw Exception("Failed to get paired R2 presigned URLs: $errorBody")
            }

            val presignDto: PresignResponseDto = presignResponse.body()
            val thumbUrl = presignDto.thumbnailUploadUrl
                ?: throw Exception("Backend did not return thumbnail upload URL")

            val videoBytes = FileStreamer.readChunk(videoPath, 0L, videoBytesCount.toInt())
            val thumbBytesCount = FileStreamer.getFileSize(thumbnailPath).toInt()
            val thumbBytes = FileStreamer.readChunk(thumbnailPath, 0L, thumbBytesCount)

            // Direct upload video to R2
            val videoOk = uploadVideoToR2(plainStorageClient, presignDto.uploadUrl, videoBytes, "video/mp4")
            if (!videoOk) throw Exception("Video upload to R2 failed: Check logs for detailed error information")

            // Direct upload thumbnail to R2
            val thumbOk = uploadVideoToR2(plainStorageClient, thumbUrl, thumbBytes, "image/jpeg")
            if (!thumbOk) throw Exception("Thumbnail upload to R2 failed: Check logs for detailed error information")

            DualUploadResult(
                videoUrl = presignDto.publicUrl,
                thumbnailUrl = presignDto.thumbnailPublicUrl ?: ""
            )
        }
    }

    /**
     * Save completed public R2 URL in Prisma database (POST /api/entries)
     */
    suspend fun saveEntry(
        mediaUrl: String,
        thumbnailUrl: String? = null,
        caption: String? = null,
        contestId: String? = null
    ): NetworkResult<EntryResponseDto> {
        return safeApiCall {
            val request = CreateEntryRequestDto(
                mediaUrl = mediaUrl,
                thumbnailUrl = thumbnailUrl,
                caption = caption,
                contestId = contestId
            )
            val response = authenticatedClient.post(ApiConstants.ENTRIES) {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            if (!response.status.isSuccess()) {
                throw Exception("Failed to save entry in database: ${response.bodyAsText()}")
            }
            response.body()
        }
    }

    /**
     * Synchronous helper for image uploads (EditProfile, avatars, etc.)
     */
    suspend fun uploadImage(filePath: String, folder: String): String {
        val result = uploadMedia(folder, filePath, isVideo = false)
        return when (result) {
            is NetworkResult.Success -> result.data
            is NetworkResult.Error -> throw Exception(result.message)
            is NetworkResult.Loading -> throw Exception("Upload in progress")
        }
    }
}

