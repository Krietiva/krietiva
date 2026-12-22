package com.krietiva.feature.profile.presentation.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import com.krietiva.com.core.navigation.HomeTab
import com.krietiva.feature.profile.presentation.viewmodel.ProfileViewModel
import org.koin.core.parameter.parametersOf

/**
 * Dedicated screen for viewing another user's profile.
 * Used from Explore search results, SocialListScreen, Comments, Shorts, Contests, and Marketplace.
 * Uses a unique ScreenKey and ScreenModel tag per userId so it never collides with the logged-in
 * user's own ProfileScreen/ProfileViewModel.
 * Renders inside the tab's own Navigator so the bottom nav bar remains visible.
 */
data class UserProfileScreen(val userId: String) : Screen {

    override val key: ScreenKey = "UserProfileScreen_$userId"

    @Composable
    override fun Content() {
        val profileViewModel = koinScreenModel<ProfileViewModel> { parametersOf(userId) }
        val bioLinksViewModel = koinScreenModel<com.krietiva.feature.profile.presentation.viewmodel.BioLinksViewModel>()

        val isHomeTab = LocalTabNavigator.current.current.key == HomeTab.key
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isHomeTab) Modifier.padding(bottom = 80.dp) else Modifier)
        ) {
            ProfileScreenContent(
                userId = userId,
                profileViewModel = profileViewModel,
                bioLinksViewModel = bioLinksViewModel,
                applyBottomNavPadding = isHomeTab
            )
        }
    }
}
