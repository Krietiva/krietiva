package com.krietiva.com.core.navigation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape


import org.jetbrains.compose.resources.painterResource
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.tab.CurrentTab
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabNavigator
import com.krietiva.com.core.theme.KrietivaColors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.krietiva.com.core.util.BackHandler
import com.krietiva.com.core.util.exitApp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText

@OptIn(ExperimentalMaterial3Api::class)
class MainScreen : Screen {

    @Composable
    override fun Content() {
        var showCreateSheet by remember { mutableStateOf(false) }
        var backPressedOnce by remember { mutableStateOf(false) }
        var tabSwitchCounter by remember { mutableStateOf(0) }
        val isBottomBarVisible by BottomBarVisibilityController.isVisible.collectAsState()
        val scope = rememberCoroutineScope()

        TabNavigator(
            tab = HomeTab,
            key = "MainTabNavigator"
        ) {
            val tabNavigator = LocalTabNavigator.current
            val currentTab = tabNavigator.current

            // Refresh tab state when user switches tabs so Explore resets search, Profile returns to root, etc.
            LaunchedEffect(currentTab.key) {
                tabSwitchCounter++
                if (currentTab != HomeTab) {
                    BottomBarVisibilityController.show()
                }
            }
            
            BackHandler {
                when (currentTab) {
                    HomeTab -> {
                        if (backPressedOnce) {
                            exitApp()
                        } else {
                            backPressedOnce = true
                            tabSwitchCounter++
                            scope.launch {
                                delay(2000)
                                backPressedOnce = false
                            }
                        }
                    }
                    ProfileTab, ChatsTab, ExploreTab -> {
                        tabNavigator.current = HomeTab
                    }
                    else -> {
                        tabNavigator.current = HomeTab
                    }
                }
            }
            
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (currentTab != HomeTab || isBottomBarVisible) {
                        KrietivaBottomBar(
                            onCreateClick = { showCreateSheet = true }
                        )
                    }
                },
                content = { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (currentTab == HomeTab)
                                    Modifier // HomeTab: full bleed, no bottom padding
                                else
                                    Modifier.padding(innerPadding)
                            )
                    ) {
                        // Key by tab + switch counter so leaving & returning to any tab resets to its fresh root screen
                        key(currentTab.key, tabSwitchCounter) {
                            CurrentTab()
                        }
                    }
                }
            )
        }

        if (showCreateSheet) {
            CreateBottomSheet(onDismiss = { showCreateSheet = false })
        }
    }
}

@Composable
private fun KrietivaBottomBar(onCreateClick: () -> Unit) {
    NavigationBar(
        containerColor = KrietivaColors.BackgroundElevated,
        contentColor = KrietivaColors.OnSurface,
    ) {
        TabItem(HomeTab)
        TabItem(ExploreTab)
        
        // Consistent Center Action Button across all tabs
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(KrietivaColors.Primary)
                    .clickable { onCreateClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_add),
                    contentDescription = "Create",
                    tint = KrietivaColors.Background,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        
        TabItem(ChatsTab)
        TabItem(ProfileTab)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateBottomSheet(onDismiss: () -> Unit) {
    val navigator = LocalNavigator.currentOrThrow
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val httpClient = org.koin.compose.koinInject<io.ktor.client.HttpClient>()
    var isBrandOrAdmin by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val resp: io.ktor.client.statement.HttpResponse = httpClient.get("${com.krietiva.com.core.network.ApiConstants.USERS_ME}/judging-access")
            val text = resp.bodyAsText()
            isBrandOrAdmin = text.contains("\"isAdmin\":true") || text.contains("\"accountType\":\"BUSINESS\"")
        } catch (_: Exception) {
            isBrandOrAdmin = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KrietivaColors.BackgroundElevated,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Create New", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
            Spacer(modifier = Modifier.height(24.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CreateOption("Short", "🎥", Color(0xFFE53935)) {
                    navigator.push(com.krietiva.feature.shorts.presentation.screen.CreateShortScreen())
                    onDismiss()
                }
                CreateOption("Campaign", "🏆", Color(0xFFFFB300)) {
                    navigator.push(com.krietiva.feature.boosts.presentation.screen.CreateModeWizardScreen())
                    onDismiss()
                }
                if (isBrandOrAdmin) {
                    CreateOption("Boost", "🚀", Color(0xFF00ACC1)) {
                        navigator.push(com.krietiva.feature.boosts.presentation.screen.CreateModeWizardScreen(initialMode = com.krietiva.feature.boosts.presentation.screen.CreationMode.BOOST))
                        onDismiss()
                    }
                }
                CreateOption("Product", "🛍️", Color(0xFF43A047)) {
                    navigator.push(com.krietiva.feature.shop.presentation.screen.CreateListingScreen())
                    onDismiss()
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CreateOption(title: String, emoji: String, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Box(
            modifier = Modifier.size(60.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, fontSize = 28.sp)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = KrietivaColors.OnSurface)
    }
}

@Composable
private fun RowScope.TabItem(tab: Tab) {
    val tabNavigator = LocalTabNavigator.current
    val isSelected = tabNavigator.current.key == tab.key

    NavigationBarItem(
        selected = isSelected,
        onClick = { tabNavigator.current = tab },
        icon = {
            tab.options.icon?.let { painter ->
                Icon(
                    painter = painter,
                    contentDescription = tab.options.title
                )
            }
        },
        label = {
            Text(
                text = tab.options.title,
                style = MaterialTheme.typography.labelSmall
            )
        },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = KrietivaColors.Primary,
            selectedTextColor = KrietivaColors.Primary,
            unselectedIconColor = KrietivaColors.OnSurfaceVariant,
            unselectedTextColor = KrietivaColors.OnSurfaceVariant,
            indicatorColor = KrietivaColors.PrimaryContainer
        )
    )
}

