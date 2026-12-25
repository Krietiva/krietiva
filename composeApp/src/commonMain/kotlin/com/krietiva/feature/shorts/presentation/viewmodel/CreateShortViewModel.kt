package com.krietiva.feature.shorts.presentation.viewmodel

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.krietiva.com.core.network.R2MediaUploader
import com.krietiva.com.core.network.NetworkResult
import com.krietiva.com.core.network.ApiConstants
import com.krietiva.feature.shorts.domain.repository.ShortsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CreateShortState(
    val caption: String = "",
    val videoFile: io.github.vinceglb.filekit.core.PlatformFile? = null,
    val imageFiles: List<io.github.vinceglb.filekit.core.PlatformFile> = emptyList(),
    val isLocked: Boolean = false,
    val unlockPriceLocal: String = "",
    val unlockPriceKr: Double? = null,
    val isPosting: Boolean = false,
    val uploadProgressPercent: Int = 0,  // 0-100 for progress bar
    val uploadStatusText: String = "",
    val success: Boolean = false,
    val error: String? = null
)

class CreateShortViewModel(
    private val repository: ShortsRepository,
    private val r2MediaUploader: R2MediaUploader
) : ScreenModel {

    private val _state = MutableStateFlow(CreateShortState())
    val state: StateFlow<CreateShortState> = _state.asStateFlow()

    fun updateCaption(caption: String) {
        _state.value = _state.value.copy(caption = caption)
    }

    fun setVideo(file: io.github.vinceglb.filekit.core.PlatformFile) {
        _state.value = _state.value.copy(videoFile = file, imageFiles = emptyList(), error = null)
    }

    fun addImages(files: List<io.github.vinceglb.filekit.core.PlatformFile>) {
        if (files.isEmpty()) return
        val combined = (_state.value.imageFiles + files).take(10)
        _state.value = _state.value.copy(imageFiles = combined, videoFile = null, error = null)
    }

    fun removeImageAt(index: Int) {
        val updated = _state.value.imageFiles.toMutableList().apply {
            if (index in indices) removeAt(index)
        }
        _state.value = _state.value.copy(imageFiles = updated)
    }

    fun toggleLock(isLocked: Boolean) {
        _state.value = _state.value.copy(isLocked = isLocked)
    }

    fun updateUnlockPrice(priceLocal: String, exchangeRate: Double?) {
        _state.value = _state.value.copy(unlockPriceLocal = priceLocal)
        
        // Convert to Rc if valid number and exchange rate available
        val priceDouble = priceLocal.toDoubleOrNull()
        if (priceDouble != null && priceDouble > 0 && exchangeRate != null && exchangeRate > 0) {
            // Convert local currency to Kr: Kr = localAmount / exchangeRate
            val krAmount = priceDouble / exchangeRate
            _state.value = _state.value.copy(unlockPriceKr = krAmount)
        } else {
            _state.value = _state.value.copy(unlockPriceKr = null)
        }
    }

    fun post() {
        val currentState = _state.value
        if (currentState.videoFile == null && currentState.imageFiles.isEmpty()) {
            _state.value = currentState.copy(error = "Please select a video or image(s)")
            return
        }

        if (currentState.isLocked && currentState.unlockPriceKr == null) {
            _state.value = currentState.copy(error = "Please enter a valid unlock price")
            return
        }

        if (currentState.imageFiles.isNotEmpty()) {
            val firstPath = com.krietiva.com.core.util.FileStreamer.getFilePathOrUri(currentState.imageFiles.first())
            screenModelScope.launch {
                _state.value = currentState.copy(
                    isPosting = true,
                    error = null,
                    uploadProgressPercent = 10,
                    uploadStatusText = "Uploading ${currentState.imageFiles.size} image(s)…"
                )
                try {
                    val urls = mutableListOf<String>()
                    for (img in currentState.imageFiles) {
                        val imgPath = com.krietiva.com.core.util.FileStreamer.getFilePathOrUri(img)
                        when (val res = r2MediaUploader.uploadMedia(ApiConstants.StorageFolders.SHORTS_PHOTO, imgPath, isVideo = false)) {
                            is NetworkResult.Success -> urls.add(res.data)
                            is NetworkResult.Error -> throw Exception(res.message)
                            is NetworkResult.Loading -> {}
                        }
                    }
                    when (val createRes = repository.createShort(
                        videoUrl = urls.joinToString(","),
                        caption = currentState.caption,
                        isLocked = currentState.isLocked,
                        unlockAmountKr = currentState.unlockPriceKr
                    )) {
                        is NetworkResult.Success -> {
                            _state.value = _state.value.copy(
                                isPosting = false,
                                uploadStatusText = "Short posted!",
                                success = true
                            )
                        }
                        is NetworkResult.Error -> {
                            _state.value = _state.value.copy(
                                isPosting = false,
                                uploadStatusText = "",
                                error = createRes.message
                            )
                        }
                        is NetworkResult.Loading -> {}
                    }
                } catch (e: Exception) {
                    _state.value = _state.value.copy(
                        isPosting = false,
                        uploadStatusText = "",
                        error = "Failed to upload images: ${e.message ?: firstPath}"
                    )
                }
            }
            return
        }

        val filePath = com.krietiva.com.core.util.FileStreamer.getFilePathOrUri(currentState.videoFile!!)
        val fileSizeBytes = com.krietiva.com.core.util.FileStreamer.getFileSize(filePath)
        val maxBytes = 500L * 1024L * 1024L
        if (fileSizeBytes > maxBytes) {
            _state.value = currentState.copy(error = "File exceeds 500 MB limit. Please choose a smaller video.")
            return
        }

        screenModelScope.launch {
            _state.value = currentState.copy(
                isPosting = true,
                error = null,
                uploadProgressPercent = 0,
                uploadStatusText = "Queuing upload…"
            )

            try {
                com.krietiva.com.core.upload.BackgroundUploader.enqueueUpload(
                    type = com.krietiva.com.core.upload.UploadType.SHORT,
                    filePath = filePath,
                    caption = currentState.caption,
                    isLocked = currentState.isLocked,
                    unlockAmountKr = currentState.unlockPriceKr
                )
                _state.value = _state.value.copy(
                    isPosting = false,
                    uploadStatusText = "Upload queued — uploading in background",
                    success = true
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isPosting = false,
                    uploadStatusText = "",
                    error = "Failed to queue upload: ${e.message}"
                )
            }
        }
    }
}
