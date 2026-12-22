package com.krietiva.feature.profile.presentation.screen

import cafe.adriel.voyager.core.screen.Screen
import androidx.compose.runtime.Composable

/**
 * Dedicated screen for viewing another user's profile.
 * Used from Explore search results, SocialListScreen, etc.
 * Renders inside the tab's own Navigator so the bottom nav bar remains visible.
 * ProfileScreen already shows a back button when userId != null (isOwnProfile = false).
 */
class UserProfileScreen(private val userId: String) : Screen {
    @Composable
    override fun Content() {
        ProfileScreen(userId = userId).Content()
    }
}
