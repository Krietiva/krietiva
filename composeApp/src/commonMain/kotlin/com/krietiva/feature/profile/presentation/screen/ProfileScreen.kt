package com.krietiva.feature.profile.presentation.screen

import org.jetbrains.compose.resources.painterResource
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.*
import cafe.adriel.voyager.core.screen.Screen
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.Navigator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.koin.koinScreenModel
import com.krietiva.feature.profile.presentation.viewmodel.ProfileViewModel
import com.krietiva.feature.profile.presentation.viewmodel.BioLinksViewModel
import com.krietiva.feature.profile.domain.model.BioLink
import com.krietiva.feature.wallet.presentation.screen.WalletScreen
import com.krietiva.com.core.theme.KrietivaColors
import androidx.compose.ui.platform.LocalUriHandler
import com.krietiva.feature.auth.presentation.screen.LoginScreen
import androidx.compose.foundation.BorderStroke
import org.koin.core.parameter.parametersOf
import org.koin.compose.koinInject
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush


class ProfileScreen(val userId: String? = null) : Screen {

    override val key: cafe.adriel.voyager.core.screen.ScreenKey
        get() = "ProfileScreen_${userId ?: "me"}"

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val profileViewModel = koinScreenModel<ProfileViewModel> { parametersOf(userId) }
        val bioLinksViewModel = koinScreenModel<BioLinksViewModel>()
        ProfileScreenContent(
            userId = userId,
            profileViewModel = profileViewModel,
            bioLinksViewModel = bioLinksViewModel
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileScreenContent(
    userId: String?,
    profileViewModel: ProfileViewModel,
    bioLinksViewModel: BioLinksViewModel,
    applyBottomNavPadding: Boolean = false
) {
        val navigator = LocalNavigator.currentOrThrow
        com.krietiva.com.core.ui.components.HideSystemStatusBar()
        // Find root navigator by traversing up the hierarchy
        var rootNavigator = navigator
        while (rootNavigator.parent != null) {
            rootNavigator = rootNavigator.parent!!
        }
        val chatRepository = koinInject<com.krietiva.feature.chat.domain.repository.ChatRepository>()
        val shortsRepository = koinInject<com.krietiva.feature.shorts.domain.repository.ShortsRepository>()
        val scope = rememberCoroutineScope()
        
        val profileState by profileViewModel.state.collectAsState()
        val bioLinksState by bioLinksViewModel.state.collectAsState()

        var userShorts by remember { mutableStateOf<List<com.krietiva.feature.shorts.domain.model.Short>>(emptyList()) }
        var isShortsLoading by remember { mutableStateOf(false) }

        var menuExpanded by remember { mutableStateOf(false) }
        var showBioLinkSheet by remember { mutableStateOf(false) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        var showFullScreenImage by remember { mutableStateOf(false) }
        var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
        
        val isOwnProfile = profileViewModel.isOwnProfile
        
        val profile = profileState.profile
        val isLoading = profileState.isLoading
        val error = profileState.error

        // Always refresh real-time profile data from backend when screen is entered
        LaunchedEffect(userId) {
            profileViewModel.refreshProfile()
        }

        // Load shorts uploaded by this profile user
        LaunchedEffect(profile?.id) {
            val targetId = profile?.id ?: return@LaunchedEffect
            isShortsLoading = true
            when (val result = shortsRepository.getUserShorts(targetId)) {
                is com.krietiva.com.core.network.NetworkResult.Success -> {
                    userShorts = result.data.items
                }
                else -> {}
            }
            isShortsLoading = false
        }

        // Refresh shorts automatically when a new short finishes uploading
        LaunchedEffect(profile?.id, isOwnProfile) {
            if (!isOwnProfile) return@LaunchedEffect
            val targetId = profile?.id ?: return@LaunchedEffect
            com.krietiva.com.core.upload.UploadCompletionNotifier.uploadCompletions.collectLatest { event ->
                if (event.success && event.type == com.krietiva.com.core.upload.UploadType.SHORT) {
                    when (val result = shortsRepository.getUserShorts(targetId)) {
                        is com.krietiva.com.core.network.NetworkResult.Success -> {
                            userShorts = result.data.items
                        }
                        else -> {}
                    }
                }
            }
        }

        // Handle navigation events
        LaunchedEffect(Unit) {
            profileViewModel.navigationEvents.collectLatest { event ->
                when (event) {
                    is com.krietiva.feature.profile.presentation.viewmodel.ProfileViewModel.NavigationEvent.OpenChat -> {
                        navigator.push(com.krietiva.feature.chat.presentation.room.ChatRoomScreen(event.chatId, ""))
                    }
                    is com.krietiva.feature.profile.presentation.viewmodel.ProfileViewModel.NavigationEvent.ShowError -> {
                        errorMessage = event.message
                    }
                }
            }
        }
        

        
        if (isLoading && profile == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = KrietivaColors.Primary)
            }
        } else if (error != null && profile == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    Text("😕", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        error, 
                        color = KrietivaColors.Error,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { profileViewModel.refreshProfile() },
                        colors = ButtonDefaults.buttonColors(containerColor = KrietivaColors.Primary)
                    ) { 
                        Text("Retry", color = KrietivaColors.OnPrimary) 
                    }
                }
            }
        } else if (profile != null) {
            if (profile.accountType == com.krietiva.feature.profile.domain.model.AccountType.BUSINESS) {
                BrandProfileContent(
                    profile = profile,
                    userShorts = userShorts,
                    isOwnProfile = isOwnProfile,
                    viewerIsBrandMode = false,
                    profileViewModel = profileViewModel,
                    applyBottomNavPadding = applyBottomNavPadding
                )
                return@ProfileScreenContent
            }
            val snackbarHostState = remember { SnackbarHostState() }
            val scrollState = rememberScrollState()
            var pullOffset by remember { mutableStateOf(0f) }
            
            val nestedScrollConnection = remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (pullOffset > 0f && available.y < 0f) {
                            val consumed = available.y.coerceAtLeast(-pullOffset)
                            pullOffset += consumed
                            return Offset(0f, consumed)
                        }
                        return Offset.Zero
                    }

                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        if (scrollState.value == 0 && available.y > 0f) {
                            pullOffset += available.y * 0.5f
                            return Offset(0f, available.y)
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPreFling(available: Velocity): Velocity {
                        if (pullOffset > 0f) {
                            animate(
                                initialValue = pullOffset,
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) { value, _ ->
                                pullOffset = value
                            }
                        }
                        return Velocity.Zero
                    }
                }
            }
            
            // Show error snackbar
            LaunchedEffect(errorMessage) {
                errorMessage?.let { msg ->
                    snackbarHostState.showSnackbar(
                        message = msg,
                        duration = SnackbarDuration.Short
                    )
                    errorMessage = null
                }
            }
            
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KrietivaColors.Background)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(nestedScrollConnection)
                        .verticalScroll(scrollState),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header Area with Cover Image
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp + (pullOffset / 2f).dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        // Cover Banner - Display user banner or fallback
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(enabled = profile.coverPhotoUrl != null) {
                                    fullScreenImageUrl = profile.coverPhotoUrl
                                    showFullScreenImage = true
                                }
                        ) {
                            if (profile.coverPhotoUrl != null) {
                                AsyncImage(
                                    model = profile.coverPhotoUrl,
                                    contentDescription = "Cover photo",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            if (scrollState.value > 0) {
                                                translationY = scrollState.value * 0.5f
                                                scaleX = 1f + (scrollState.value * 0.0005f).coerceAtMost(0.1f)
                                                scaleY = 1f + (scrollState.value * 0.0005f).coerceAtMost(0.1f)
                                            } else if (pullOffset > 0f) {
                                                val scaleFactor = 1f + (pullOffset / 400f)
                                                scaleX = scaleFactor
                                                scaleY = scaleFactor
                                            }
                                        },
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    KrietivaColors.Primary.copy(alpha = 0.2f),
                                                    KrietivaColors.BackgroundElevated
                                                )
                                            )
                                        )
                                )
                            }
                            
                            // Bottom fade
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                KrietivaColors.Background
                                            )
                                        )
                                    )
                            )
                        }
                        
                        // Top App Bar / Actions over Cover
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.4f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, end = 16.dp, start = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isOwnProfile) {
                                IconButton(
                                    onClick = { navigator.pop() },
                                    modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                ) {
                                    Icon(painterResource(Res.drawable.ic_arrow_back), contentDescription = "Back", tint = Color.White)
                                }
                            } else {
                                Spacer(Modifier.width(48.dp))
                            }
                            if (isOwnProfile) {
                                Box {
                                    IconButton(
                                        onClick = { menuExpanded = true },
                                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                    ) {
                                        Icon(painterResource(Res.drawable.ic_more_vert), contentDescription = "Menu", tint = Color.White)
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false },
                                        modifier = Modifier.background(KrietivaColors.SurfaceVariant)
                                    ) {
                                        val httpClientForAdmin = org.koin.compose.koinInject<io.ktor.client.HttpClient>()
                                        var showAdminItem by remember { mutableStateOf(false) }
                                        LaunchedEffect(profile.id) {
                                            try {
                                                val settingsText = httpClientForAdmin
                                                    .get("${com.krietiva.com.core.network.ApiConstants.USERS_ME}/settings")
                                                    .bodyAsText()
                                                showAdminItem = settingsText.contains("\"email\":\"admin@krietiva.com\"", ignoreCase = true) ||
                                                    settingsText.contains("\"isAdmin\":true")
                                            } catch (_: Exception) {
                                                showAdminItem = false
                                            }
                                        }
                                        if (showAdminItem) {
                                            DropdownMenuItem(
                                                text = { Text("Admin", color = KrietivaColors.Primary, fontWeight = FontWeight.Bold) },
                                                onClick = {
                                                    menuExpanded = false
                                                    navigator.push(AdminDashboardScreen())
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Profile Views", color = KrietivaColors.OnSurface) },
                                            onClick = {
                                                menuExpanded = false
                                                navigator.push(ProfileViewsScreen())
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Analytics", color = KrietivaColors.OnSurface) },
                                            onClick = {
                                                menuExpanded = false
                                                navigator.push(com.krietiva.feature.analytics.presentation.screen.AnalyticsScreen())
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Settings", color = KrietivaColors.OnSurface) },
                                            onClick = {
                                                menuExpanded = false
                                                navigator.push(SettingsScreen())
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Log Out", color = Color.Red) },
                                            onClick = {
                                                menuExpanded = false
                                                profileViewModel.logout {
                                                    rootNavigator.replaceAll(LoginScreen())
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Wipe Local Cache", color = Color.Red) },
                                            onClick = {
                                                menuExpanded = false
                                                profileViewModel.wipeCache {
                                                    rootNavigator.replaceAll(LoginScreen())
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Profile Details Card Container (Floating Card overlapping cover banner)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset(y = (-40).dp)
                            .shadow(12.dp, RoundedCornerShape(24.dp)),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = KrietivaColors.BackgroundElevated),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            // Avatar, Display Name, and Verified Badge row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Avatar
                                Box(
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(CircleShape)
                                        .background(KrietivaColors.Background)
                                        .clickable(enabled = profile.avatarUrl != null) {
                                            fullScreenImageUrl = profile.avatarUrl
                                            showFullScreenImage = true
                                        }
                                ) {
                                    if (profile.avatarUrl != null) {
                                        AsyncImage(
                                            model = profile.avatarUrl,
                                            contentDescription = "${profile.displayName}'s avatar",
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .border(2.dp, KrietivaColors.Primary, CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .background(KrietivaColors.SurfaceVariant)
                                                .border(2.dp, KrietivaColors.Primary, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                profile.username.firstOrNull()?.uppercase() ?: "?",
                                                fontSize = 32.sp,
                                                color = KrietivaColors.Primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(16.dp))

                                // User Details stack
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = profile.displayName,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 20.sp,
                                            color = KrietivaColors.OnBackground,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                        if (profile.isVerified) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                painter = painterResource(Res.drawable.ic_verified),
                                                contentDescription = "Verified",
                                                tint = KrietivaColors.Primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "@${profile.username}",
                                        fontSize = 14.sp,
                                        color = KrietivaColors.OnSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    // Account Type Badge
                                    val isCreator = profile.accountType.name == "CREATOR"
                                    val badgeText = if (isCreator) "★ Creator" else "💼 Business"
                                    Box(
                                        modifier = Modifier
                                            .background(KrietivaColors.Primary, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KrietivaColors.OnPrimary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Bio
                            Text(
                                text = profile.bio ?: "No bio yet",
                                fontSize = 14.sp,
                                color = KrietivaColors.OnSurface,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Niches
                            if (profile.selectedNiches.isNotEmpty() || profile.customNiches.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                androidx.compose.foundation.layout.FlowRow(
                                    horizontalArrangement = Arrangement.Start,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    (profile.selectedNiches + profile.customNiches).forEach { niche ->
                                        Box(
                                            modifier = Modifier
                                                .padding(end = 6.dp)
                                                .background(KrietivaColors.Primary.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                                                .border(1.dp, KrietivaColors.Primary.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = niche,
                                                fontSize = 11.sp,
                                                color = KrietivaColors.Primary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 16.dp),
                                color = Color.White.copy(alpha = 0.06f),
                                thickness = 1.dp
                            )

                            // 4-Column Stats Dashboard
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Column 1: Admirers
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            navigator.push(SocialListScreen(userId = profile.id, title = "Admirers"))
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${profile.stats.admirers}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = KrietivaColors.OnBackground
                                    )
                                    Text(
                                        text = "Admirers",
                                        fontSize = 11.sp,
                                        color = KrietivaColors.OnSurfaceVariant
                                    )
                                }

                                Box(modifier = Modifier.width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.08f)))

                                // Column 2: Admiring
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            navigator.push(SocialListScreen(userId = profile.id, title = "Admiring"))
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${profile.stats.admiring}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = KrietivaColors.OnBackground
                                    )
                                    Text(
                                        text = "Admiring",
                                        fontSize = 11.sp,
                                        color = KrietivaColors.OnSurfaceVariant
                                    )
                                }

                                Box(modifier = Modifier.width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.08f)))

                                // Column 3: Lovers
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            navigator.push(SocialListScreen(userId = profile.id, title = "Lovers"))
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${profile.stats.lovers}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = KrietivaColors.OnBackground
                                    )
                                    Text(
                                        text = "Lovers",
                                        fontSize = 11.sp,
                                        color = KrietivaColors.OnSurfaceVariant
                                    )
                                }

                                Box(modifier = Modifier.width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.08f)))

                                // Column 4: Contests Won
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${profile.stats.contestsWon}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = KrietivaColors.OnBackground
                                    )
                                    Text(
                                        text = "Won",
                                        fontSize = 11.sp,
                                        color = KrietivaColors.OnSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Content layout flow shifted vertically to match card offset
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = (-40).dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Action buttons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (isOwnProfile) {
                                Button(
                                    onClick = { navigator.push(EditProfileScreen()) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KrietivaColors.SurfaceVariant,
                                        contentColor = KrietivaColors.OnSurface
                                    )
                                ) {
                                    Text("Edit Profile", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                Button(
                                    onClick = { navigator.push(WalletScreen()) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KrietivaColors.Primary,
                                        contentColor = KrietivaColors.OnPrimary
                                    )
                                ) {
                                    Text("Wallet", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            } else {
                                val relationship = profile.relationshipStatus
                                val buttonText = when (relationship.name) {
                                    "ADMIRING" -> "Unadmire"
                                    "ADMIRED_BY" -> "Admire"
                                    "LOVERS" -> "Unlove"
                                    else -> "Admire"
                                }
                                val isActionPositive = relationship.name == "NONE" || relationship.name == "ADMIRED_BY"

                                Button(
                                    onClick = { profileViewModel.toggleAdmire() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isActionPositive) KrietivaColors.Accent else KrietivaColors.SurfaceVariant,
                                        contentColor = if (isActionPositive) KrietivaColors.OnAccent else KrietivaColors.OnSurface
                                    )
                                ) {
                                    if (profileState.isRelationshipLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = KrietivaColors.OnBackground
                                        )
                                    } else {
                                        Text(buttonText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                }
                                Button(
                                    onClick = { profileViewModel.initiateChat(chatRepository) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KrietivaColors.SurfaceVariant,
                                        contentColor = KrietivaColors.OnSurface
                                    )
                                ) {
                                    Text("Message", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                        }

                        // Milestones and Bio Link Section
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (isOwnProfile) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { navigator.push(MilestonesScreen()) },
                                    color = KrietivaColors.Surface,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(Res.drawable.ic_emoji_events),
                                            contentDescription = null,
                                            tint = KrietivaColors.Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Milestones",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = KrietivaColors.OnSurface
                                        )
                                    }
                                }
                            }
                            
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showBioLinkSheet = true },
                                color = KrietivaColors.Surface,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(Res.drawable.ic_link),
                                        contentDescription = null,
                                        tint = KrietivaColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Bio Links",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KrietivaColors.OnSurface
                                    )
                                }
                            }
                        }

                        // Tabs Configuration
                        Spacer(modifier = Modifier.height(24.dp))
                        var selectedTab by remember { mutableStateOf(0) }
                        val tabs = listOf("Videos", "Challenges", "Liked")
                        
                        HorizontalDivider(
                            modifier = Modifier.fillMaxWidth(),
                            thickness = 1.dp,
                            color = Color.White.copy(alpha = 0.06f)
                        )
                        
                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = KrietivaColors.Background,
                            contentColor = KrietivaColors.Primary,
                            indicator = { /* No default underline indicator */ },
                            divider = { /* No divider */ }
                        ) {
                            tabs.forEachIndexed { index, title ->
                                val isSelected = selectedTab == index
                                val tabIcon = when (index) {
                                    0 -> Res.drawable.ic_videocam
                                    1 -> Res.drawable.ic_emoji_events
                                    else -> Res.drawable.ic_favorite
                                }
                                
                                Tab(
                                    selected = isSelected,
                                    onClick = { selectedTab = index },
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 8.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isSelected) KrietivaColors.Primary.copy(alpha = 0.08f)
                                            else Color.Transparent
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) KrietivaColors.Primary.copy(alpha = 0.2f)
                                            else Color.Transparent,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .height(40.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(tabIcon),
                                            contentDescription = null,
                                            tint = if (isSelected) KrietivaColors.Primary else KrietivaColors.OnSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (isSelected) KrietivaColors.Primary else KrietivaColors.OnSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Tab Content
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (selectedTab == 0 && userShorts.isNotEmpty()) 4.dp else 24.dp,
                                    vertical = if (selectedTab == 0 && userShorts.isNotEmpty()) 8.dp else 32.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            when (selectedTab) {
                                0 -> when {
                                    isShortsLoading && userShorts.isEmpty() -> {
                                        CircularProgressIndicator(
                                            color = KrietivaColors.Primary,
                                            modifier = Modifier.padding(vertical = 32.dp)
                                        )
                                    }
                                    userShorts.isEmpty() -> {
                                        TabEmptyState(
                                            icon = Res.drawable.ic_videocam,
                                            title = "No Videos Yet",
                                            description = if (isOwnProfile) "Upload short videos to showcase your talent, engage with fans, and monetize your content!" else "This creator hasn't uploaded any videos yet.",
                                            buttonText = if (isOwnProfile) "Upload Video" else null,
                                            onButtonClick = {
                                                rootNavigator.push(com.krietiva.feature.shorts.presentation.screen.CreateShortScreen())
                                            }
                                        )
                                    }
                                    else -> {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            userShorts.chunked(3).forEachIndexed { rowIndex, rowItems ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    rowItems.forEachIndexed { colIndex, short ->
                                                        val shortIndex = rowIndex * 3 + colIndex
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .aspectRatio(9f / 16f)
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(KrietivaColors.BackgroundElevated)
                                                                .clickable {
                                                                    rootNavigator.push(
                                                                        com.krietiva.feature.shorts.presentation.screen.ProfileShortsPlayerScreen(
                                                                            shorts = userShorts,
                                                                            initialIndex = shortIndex
                                                                        )
                                                                    )
                                                                }
                                                        ) {
                                                            AsyncImage(
                                                                model = short.thumbnailUrl ?: short.videoUrl,
                                                                contentDescription = short.caption.ifBlank { "Short video" },
                                                                modifier = Modifier.fillMaxSize(),
                                                                contentScale = ContentScale.Crop
                                                            )
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .background(
                                                                        Brush.verticalGradient(
                                                                            colors = listOf(
                                                                                Color.Transparent,
                                                                                Color.Black.copy(alpha = 0.55f)
                                                                            )
                                                                        )
                                                                    )
                                                            )
                                                            Icon(
                                                                painter = painterResource(Res.drawable.ic_play_arrow),
                                                                contentDescription = "Play short",
                                                                tint = Color.White.copy(alpha = 0.9f),
                                                                modifier = Modifier
                                                                    .align(Alignment.Center)
                                                                    .size(28.dp)
                                                                    .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                                                                    .padding(4.dp)
                                                            )
                                                            Row(
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomStart)
                                                                    .padding(6.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                            ) {
                                                                Icon(
                                                                    painter = painterResource(Res.drawable.ic_play_arrow),
                                                                    contentDescription = null,
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(12.dp)
                                                                )
                                                                Text(
                                                                    text = when {
                                                                        short.views >= 1_000_000 -> "${short.views / 1_000_000}M"
                                                                        short.views >= 1_000 -> "${short.views / 1_000}K"
                                                                        else -> short.views.toString()
                                                                    },
                                                                    color = Color.White,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            }
                                                        }
                                                    }
                                                    repeat(3 - rowItems.size) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                1 -> TabEmptyState(
                                    icon = Res.drawable.ic_emoji_events,
                                    title = "No Challenges Entered",
                                    description = if (isOwnProfile) "Join live challenges, compete with other creators, win cash prizes, and build your reputation!" else "This user hasn't participated in any challenges yet.",
                                    buttonText = "Explore Challenges",
                                    onButtonClick = {
                                        navigator.push(com.krietiva.feature.contests.presentation.screen.ContestFeedScreen())
                                    }
                                )
                                2 -> TabEmptyState(
                                    icon = Res.drawable.ic_favorite,
                                    title = "No Liked Content",
                                    description = if (isOwnProfile) "Content you admire or love across the platform will appear here in your private archive." else "Liked contents are kept private.",
                                    buttonText = "Browse Feed",
                                    onButtonClick = {
                                        rootNavigator.replaceAll(com.krietiva.feature.feed.presentation.screen.HomeScreen())
                                    }
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(100.dp))
                    }
                }
                
                // Snackbar host
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                )
            }
        }

        if (showBioLinkSheet) {
            BioLinkBottomSheet(
                isOwnProfile = isOwnProfile,
                links = if (isOwnProfile) bioLinksState.links else profile?.bioLinks ?: emptyList(),
                onDismiss = { showBioLinkSheet = false },
                onAddLink = { label, url -> bioLinksViewModel.addLink(label, url) },
                onDeleteLink = { id -> bioLinksViewModel.deleteLink(id) }
            )
        }
        
        if (showFullScreenImage && fullScreenImageUrl != null) {
            FullScreenImageViewer(
                imageUrl = fullScreenImageUrl!!,
                onDismiss = { 
                    showFullScreenImage = false
                    fullScreenImageUrl = null
                }
            )
        }
    }

@Composable
private fun FullScreenImageViewer(imageUrl: String, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = "Full screen image",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
        
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
        ) {
            Icon(
                painterResource(Res.drawable.ic_close),
                contentDescription = "Close",
                tint = Color.White
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BioLinkBottomSheet(
    isOwnProfile: Boolean,
    links: List<BioLink>,
    onDismiss: () -> Unit,
    onAddLink: (String, String) -> Unit,
    onDeleteLink: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    var showAddLinkField by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = KrietivaColors.BackgroundElevated,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    text = if (isOwnProfile) "Manage Bio Links" else "Connect with Me",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = KrietivaColors.OnSurface,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                if (isOwnProfile && !showAddLinkField) {
                    IconButton(
                        onClick = { showAddLinkField = true },
                        modifier = Modifier.align(Alignment.CenterEnd).background(KrietivaColors.Primary.copy(alpha = 0.1f), CircleShape)
                    ) {
                        Icon(painterResource(Res.drawable.ic_add), contentDescription = "Add", tint = KrietivaColors.Primary)
                    }
                }
            }

            if (links.isEmpty() && !showAddLinkField) {
                Text(
                    "No links added yet.",
                    color = KrietivaColors.OnSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    textAlign = TextAlign.Center
                )
            }

            links.forEach { link ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                        try {
                            val url = if (link.url.startsWith("http://") || link.url.startsWith("https://")) {
                                link.url
                            } else {
                                "https://${link.url}"
                            }
                            uriHandler.openUri(url)
                        } catch (_: Exception) {}
                    },
                    color = KrietivaColors.SurfaceVariant,
                    border = BorderStroke(1.dp, KrietivaColors.Outline.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = link.label, 
                                fontWeight = FontWeight.Bold, 
                                fontSize = 16.sp,
                                color = KrietivaColors.OnSurface
                            )
                            Text(
                                text = link.url, 
                                fontSize = 12.sp, 
                                color = KrietivaColors.Primary.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        
                        if (isOwnProfile) {
                            IconButton(onClick = { onDeleteLink(link.id) }) {
                                Icon(painterResource(Res.drawable.ic_delete), contentDescription = "Delete", tint = Color.Red.copy(alpha = 0.6f))
                            }
                        } else {
                            Icon(
                                painter = painterResource(Res.drawable.ic_list),
                                contentDescription = "Visit",
                                tint = KrietivaColors.OnSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (isOwnProfile && showAddLinkField) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .background(KrietivaColors.Surface, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Text("Add New Link", fontWeight = FontWeight.Bold, color = KrietivaColors.Primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Title (e.g. My Website)", color = KrietivaColors.OnSurfaceVariant) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KrietivaColors.Primary,
                            unfocusedBorderColor = KrietivaColors.Outline,
                            focusedTextColor = KrietivaColors.OnBackground,
                            unfocusedTextColor = KrietivaColors.OnBackground,
                            cursorColor = KrietivaColors.Primary,
                            focusedLabelColor = KrietivaColors.Primary,
                            unfocusedLabelColor = KrietivaColors.OnSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("URL (https://...)", color = KrietivaColors.OnSurfaceVariant) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KrietivaColors.Primary,
                            unfocusedBorderColor = KrietivaColors.Outline,
                            focusedTextColor = KrietivaColors.OnBackground,
                            unfocusedTextColor = KrietivaColors.OnBackground,
                            cursorColor = KrietivaColors.Primary,
                            focusedLabelColor = KrietivaColors.Primary,
                            unfocusedLabelColor = KrietivaColors.OnSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(
                            onClick = { showAddLinkField = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel", color = KrietivaColors.OnSurfaceVariant)
                        }
                        Button(
                            onClick = {
                                if (newTitle.isNotBlank() && newUrl.isNotBlank()) {
                                    onAddLink(newTitle, newUrl)
                                    newTitle = ""
                                    newUrl = ""
                                    showAddLinkField = false
                                }
                            },
                            modifier = Modifier.weight(2f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = KrietivaColors.Primary)
                        ) {
                            Text("Save Link", color = KrietivaColors.Background, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStat(count: String, label: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(count, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = KrietivaColors.OnBackground)
        Text(label, fontSize = 13.sp, color = KrietivaColors.OnSurfaceVariant)
    }
}

@Composable
private fun TabEmptyState(
    icon: org.jetbrains.compose.resources.DrawableResource,
    title: String,
    description: String,
    buttonText: String? = null,
    onButtonClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.02f))
                .border(1.dp, Color.White.copy(alpha = 0.05f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = KrietivaColors.OnSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(28.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = KrietivaColors.OnBackground,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = KrietivaColors.OnSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        
        if (buttonText != null && onButtonClick != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onButtonClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KrietivaColors.Primary.copy(alpha = 0.15f),
                    contentColor = KrietivaColors.Primary
                ),
                border = BorderStroke(1.dp, KrietivaColors.Primary.copy(alpha = 0.3f)),
                modifier = Modifier.height(40.dp)
            ) {
                Text(
                    text = buttonText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}


