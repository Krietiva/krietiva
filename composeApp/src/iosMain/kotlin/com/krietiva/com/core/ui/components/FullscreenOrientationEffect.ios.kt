package com.krietiva.com.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.Foundation.setValue
import platform.UIKit.UIDevice
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationPortrait

@Composable
actual fun FullscreenOrientationEffect(isLandscapeFullscreen: Boolean) {
    DisposableEffect(isLandscapeFullscreen) {
        val target = if (isLandscapeFullscreen) {
            UIInterfaceOrientationLandscapeRight
        } else {
            UIInterfaceOrientationPortrait
        }
        try {
            UIDevice.currentDevice.setValue(target, forKey = "orientation")
        } catch (_: Exception) {
        }
        onDispose {
            if (isLandscapeFullscreen) {
                try {
                    UIDevice.currentDevice.setValue(UIInterfaceOrientationPortrait, forKey = "orientation")
                } catch (_: Exception) {
                }
            }
        }
    }
}
