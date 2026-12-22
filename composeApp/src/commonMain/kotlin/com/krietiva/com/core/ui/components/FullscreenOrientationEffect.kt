package com.krietiva.com.core.ui.components

import androidx.compose.runtime.Composable

/**
 * Toggles landscape fullscreen and hides/shows system bars for clutter-free video viewing.
 */
@Composable
expect fun FullscreenOrientationEffect(isLandscapeFullscreen: Boolean)
