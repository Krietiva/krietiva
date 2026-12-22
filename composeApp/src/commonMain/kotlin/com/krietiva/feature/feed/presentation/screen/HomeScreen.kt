package com.krietiva.feature.feed.presentation.screen

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_visibility
import Krietiva.composeapp.generated.resources.ic_visibility_off
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import com.krietiva.com.core.ui.components.FullscreenOrientationEffect
import org.jetbrains.compose.resources.painterResource
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen

private val tabs = listOf("Contests", "Discover", "Lovers", "Admiring")

class HomeScreen : Screen {
    @Composable
    override fun Content() {
        var selectedTab by remember { mutableStateOf(1) } // Default: Discover
        var isClutterFree by remember { mutableStateOf(false) }
        var isLandscapeFullscreen by remember { mutableStateOf(false) }

        FullscreenOrientationEffect(isLandscapeFullscreen = isLandscapeFullscreen)

        // fillMaxSize with no inset padding so content bleeds edge-to-edge behind
        // the status bar (battery/time row) and nav bar
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            // Full-screen feed rendered first, sits behind everything
            key(selectedTab) {
                when (selectedTab) {
                    0 -> com.krietiva.feature.contests.presentation.screen
                        .ContestSubmissionFeedScreen().Content()
                    1 -> com.krietiva.feature.shorts.presentation.screen
                        .ShortsScreen(com.krietiva.feature.shorts.presentation.viewmodel.ShortsFeedType.DISCOVER).Content()
                    2 -> com.krietiva.feature.shorts.presentation.screen
                        .ShortsScreen(com.krietiva.feature.shorts.presentation.viewmodel.ShortsFeedType.LOVERS).Content()
                    3 -> com.krietiva.feature.shorts.presentation.screen
                        .ShortsScreen(com.krietiva.feature.shorts.presentation.viewmodel.ShortsFeedType.ADMIRING).Content()
                }
            }

            // Floating tab bar overlays the feed at the very top (hidden in clutter-free or landscape fullscreen mode).
            if (!isClutterFree && !isLandscapeFullscreen) {
                HomeTabBar(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                )
            }

            // Minimal floating controls for clutter-free viewing and landscape fullscreen toggle.
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { isClutterFree = !isClutterFree },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.35f))
                ) {
                    Icon(
                        painter = painterResource(if (isClutterFree) Res.drawable.ic_visibility else Res.drawable.ic_visibility_off),
                        contentDescription = if (isClutterFree) "Show controls" else "Clutter-free mode",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        isLandscapeFullscreen = !isLandscapeFullscreen
                        if (isLandscapeFullscreen) isClutterFree = true
                    },
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = if (isLandscapeFullscreen) "⤡" else "⤢",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    @Composable
    private fun HomeTabBar(
        selectedTab: Int,
        onTabSelected: (Int) -> Unit,
        modifier: Modifier = Modifier
    ) {
        Box(
            modifier = modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.3f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 40.dp)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, label ->
                    TabItem(
                        label = label,
                        isSelected = selectedTab == index,
                        onClick = { onTabSelected(index) }
                    )
                }
            }
        }
    }

    @Composable
    private fun TabItem(
        label: String,
        isSelected: Boolean,
        onClick: () -> Unit
    ) {
        val textAlpha by animateFloatAsState(
            targetValue = if (isSelected) 1f else 0.55f,
            animationSpec = tween(200),
            label = "tabAlpha"
        )
        val indicatorWidth by animateDpAsState(
            targetValue = if (isSelected) 28.dp else 0.dp,
            animationSpec = tween(220),
            label = "indicatorWidth"
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onClick
                )
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = textAlpha),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp,
                letterSpacing = 0.3.sp
            )
            Spacer(Modifier.height(4.dp))
            // Animated gold-to-orange pill indicator
            Box(
                modifier = Modifier
                    .height(2.5.dp)
                    .width(indicatorWidth)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected)
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFFFFD700), Color(0xFFFFA500))
                            )
                        else
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                    )
            )
        }
    }
}
