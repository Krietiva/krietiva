package com.krietiva.com.core.upload

import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import com.krietiva.com.core.network.R2MediaUploader
import com.krietiva.feature.shorts.domain.repository.ShortsRepository
import com.krietiva.feature.feed.domain.repository.FeedRepository
import com.krietiva.com.core.network.NetworkResult
import com.krietiva.com.core.network.ApiConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object IosUploadProcessor : KoinComponent {

    private val r2MediaUploader: R2MediaUploader by inject()
    private val videoCompressor: VideoCompressor by inject()
    private val shortsRepository: ShortsRepository by inject()
    private val feedRepository: FeedRepository by inject()

    suspend fun processUpload(
        type: UploadType,
        filePath: String,
        caption: String,
        additionalData: Map<String, String>,
        isLocked: Boolean = false,
        unlockAmountKr: Double? = null
    ): Boolean = withContext(Dispatchers.Default) {
        println("IosUploadProcessor: Starting upload for $type from $filePath")
        try {
            when (type) {
                UploadType.SHORT -> {
                    val compressed = videoCompressor.compress(filePath) { pct ->
                        println("IosUploadProcessor: Compressing video... $pct%")
                    }
                    val uploadPath = compressed.filePath
                    val uploadResult = try {
                        r2MediaUploader.uploadMedia(ApiConstants.CloudinaryFolders.SHORTS_VIDEO, uploadPath, isVideo = true)
                    } finally {
                        if (compressed.wasCompressed) {
                            videoCompressor.deleteTempFile(uploadPath)
                        }
                    }
                    when (val result = uploadResult) {
                        is NetworkResult.Success -> {
                            val createResult = shortsRepository.createShort(
                                videoUrl = result.data,
                                caption = caption,
                                isLocked = isLocked,
                                unlockAmountKr = unlockAmountKr
                            )
                            if (createResult is NetworkResult.Success) {
                                println("IosUploadProcessor: Short uploaded successfully!")
                                // Notify that upload is complete so the shorts feed can refresh
                                UploadCompletionNotifier.notifyUploadComplete(
                                    type = UploadType.SHORT,
                                    contentId = createResult.data.id,
                                    success = true
                                )
                                return@withContext true
                            } else {
                                UploadCompletionNotifier.notifyUploadComplete(
                                    type = UploadType.SHORT,
                                    contentId = "",
                                    success = false
                                )
                            }
                        }
                        is NetworkResult.Error -> {
                            UploadCompletionNotifier.notifyUploadComplete(
                                type = UploadType.SHORT,
                                contentId = "",
                                success = false
                            )
                        }
                        else -> {
                            UploadCompletionNotifier.notifyUploadComplete(
                                type = UploadType.SHORT,
                                contentId = "",
                                success = false
                            )
                        }
                    }
                }
                UploadType.POST -> {
                    when (val result = r2MediaUploader.uploadMedia(ApiConstants.CloudinaryFolders.FEED_PHOTO, filePath, isVideo = false)) {
                        is NetworkResult.Success -> {
                            val createResult = feedRepository.createPost(
                                imageUrls = listOf(result.data),
                                caption = caption,
                                isLocked = isLocked,
                                unlockAmountKr = unlockAmountKr
                            )
                            if (createResult is NetworkResult.Success) {
                                println("IosUploadProcessor: Post uploaded successfully!")
                                UploadCompletionNotifier.notifyUploadComplete(
                                    type = UploadType.POST,
                                    contentId = createResult.data.id,
                                    success = true
                                )
                                return@withContext true
                            } else {
                                UploadCompletionNotifier.notifyUploadComplete(
                                    type = UploadType.POST,
                                    contentId = "",
                                    success = false
                                )
                            }
                        }
                        is NetworkResult.Error -> {
                            UploadCompletionNotifier.notifyUploadComplete(
                                type = UploadType.POST,
                                contentId = "",
                                success = false
                            )
                        }
                        else -> {
                            UploadCompletionNotifier.notifyUploadComplete(
                                type = UploadType.POST,
                                contentId = "",
                                success = false
                            )
                        }
                    }
                }
                UploadType.CONTEST -> {
                    println("IosUploadProcessor: Contest draft queued.")
                    return@withContext true
                }
                UploadType.STORY -> {
                    println("IosUploadProcessor: Story upload not yet implemented.")
                    return@withContext false
                }
            }
            return@withContext false
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext false
        }
    }
}
