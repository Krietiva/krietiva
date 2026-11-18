package com.runinga.com.core.upload

import com.runinga.com.core.network.CloudinaryUploader
import com.runinga.com.core.network.ApiConstants
import com.runinga.com.core.network.NetworkResult
import io.ktor.client.HttpClient

/**
 * Legacy alias — now delegates to ApiConstants.StorageFolders (Cloudflare R2 paths).
 * Kept for backward compatibility with GroupSettingsViewModel and other consumers.
 */
object CloudinaryFolders {
    const val PROFILE_IMAGES = ApiConstants.StorageFolders.PROFILE_PHOTO
    const val SHORTS_VIDEOS = ApiConstants.StorageFolders.SHORTS_VIDEO
    const val SHORTS_IMAGES = ApiConstants.StorageFolders.SHORTS_PHOTO
    const val CONTESTS_IMAGES = ApiConstants.StorageFolders.CONTESTS_PHOTO
    const val CONTESTS_VIDEOS = ApiConstants.StorageFolders.CONTESTS_VIDEO
    const val SHOP_IMAGES = ApiConstants.StorageFolders.SHOP_PHOTO
    const val CHAT_DIRECT_IMAGES = ApiConstants.StorageFolders.CHAT_PHOTO
    const val CHAT_DIRECT_VIDEOS = ApiConstants.StorageFolders.CHAT_VIDEO
    const val CHAT_GROUP_IMAGES = ApiConstants.StorageFolders.CHAT_GROUP_PHOTO
    const val CHAT_GROUP_VIDEOS = ApiConstants.StorageFolders.CHAT_GROUP_VIDEO
    const val CHAT_GROUP_AVATAR_IMAGES = ApiConstants.StorageFolders.CHAT_GROUP_AVATAR
    const val STORIES_IMAGES = ApiConstants.StorageFolders.STORIES_IMAGE
    const val STORIES_VIDEOS = ApiConstants.StorageFolders.STORIES_VIDEO
}

interface UploadApi {
    suspend fun uploadImage(filePath: String, folder: String): NetworkResult<String>
    suspend fun uploadVideo(filePath: String, folder: String): NetworkResult<String>
    suspend fun uploadMedia(folder: String, filePath: String, isVideo: Boolean): NetworkResult<String>
}

class UploadApiImpl(private val client: HttpClient) : UploadApi {
    private val uploader = CloudinaryUploader(client)
    
    override suspend fun uploadImage(filePath: String, folder: String): NetworkResult<String> {
        return uploader.uploadMedia(folder, filePath, isVideo = false)
    }

    override suspend fun uploadVideo(filePath: String, folder: String): NetworkResult<String> {
        return uploader.uploadMedia(folder, filePath, isVideo = true)
    }

    override suspend fun uploadMedia(folder: String, filePath: String, isVideo: Boolean): NetworkResult<String> {
        return uploader.uploadMedia(folder, filePath, isVideo = isVideo)
    }
}
