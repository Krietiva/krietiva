package com.krietiva.com.core.ui.components

import androidx.compose.runtime.Composable

/**
 * Hides the system status bar (time, battery, notifications) while the screen is visible,
 * restoring it automatically when leaving.
 */
@Composable
expect fun HideSystemStatusBar()
