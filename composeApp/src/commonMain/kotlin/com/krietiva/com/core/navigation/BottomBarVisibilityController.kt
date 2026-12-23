package com.krietiva.com.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates immersive bottom navigation bar visibility with video playback.
 * Hidden while a short/contest video is actively playing; shown when paused or on other tabs.
 */
object BottomBarVisibilityController {
    private val _isVisible = MutableStateFlow(true)
    val isVisible: StateFlow<Boolean> = _isVisible.asStateFlow()

    fun setVisible(visible: Boolean) {
        if (_isVisible.value != visible) {
            _isVisible.value = visible
        }
    }

    fun show() = setVisible(true)
    fun hide() = setVisible(false)
}
