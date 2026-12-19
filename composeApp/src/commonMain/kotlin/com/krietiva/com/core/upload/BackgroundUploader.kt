package com.krietiva.com.core.upload

import io.github.vinceglb.filekit.core.PlatformFile

enum class UploadType {
    SHORT,
    POST,
    CONTEST,
    STORY
}

expect object BackgroundUploader {
    fun enqueueUpload(
        type: UploadType,
        filePath: String,
        caption: String,
        additionalData: Map<String, String> = emptyMap(),
        isLocked: Boolean = false,
        unlockAmountKr: Double? = null
    )
}
