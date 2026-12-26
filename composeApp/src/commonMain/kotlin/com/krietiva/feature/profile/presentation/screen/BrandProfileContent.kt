package com.krietiva.feature.profile.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import Krietiva.composeapp.generated.resources.ic_more_vert
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import com.krietiva.com.core.network.ApiConstants
import com.krietiva.com.core.theme.KrietivaColors
import com.krietiva.com.core.util.KrCurrencyFormatter
import com.krietiva.feature.auth.presentation.screen.LoginScreen
import com.krietiva.feature.boosts.presentation.screen.CreateModeWizardScreen
import com.krietiva.feature.boosts.presentation.screen.CreationMode
import com.krietiva.feature.boosts.presentation.screen.JudgingPortalScreen
import com.krietiva.feature.marketplace.presentation.screen.BrandCommandCenterScreen
import com.krietiva.feature.profile.domain.model.AccountType
import com.krietiva.feature.profile.domain.model.UserProfile
import com.krietiva.feature.profile.presentation.viewmodel.ProfileViewModel
import com.krietiva.feature.shorts.domain.model.Short
import com.krietiva.feature.wallet.presentation.screen.WalletScreen
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

@Serializable
data class BrandOpportunityDto(
    val id: String = "",
    val type: String = "CHALLENGE",
    val title: String = "",
    val rewardKr: Double = 0.0,
    val category: String = "General",
    val deadline: String? = null
)

@Serializable
data class BrandTrustScorecardDto(
    val escrowReliabilityPct: Int = 100,
    val totalKrPaidOut: Double = 0.0,
    val avgApprovalHours: Int? = null
)

@Serializable
data class BrandProfileSummaryDto(
    val businessName: String = "",
    val category: String = "Business & Brand",
    val verifiedTier: String = "Registered Business",
    val trustScorecard: BrandTrustScorecardDto = BrandTrustScorecardDto(),
    val opportunities: List<BrandOpportunityDto> = emptyList()
)

@Composable
internal fun BrandProfileContent(
    profile: UserProfile,
    userShorts: List<Short>,
    isOwnProfile: Boolean,
    viewerIsBrandMode: Boolean,
    profileViewModel: ProfileViewModel,
    applyBottomNavPadding: Boolean = false
) {
    val navigator = LocalNavigator.currentOrThrow
    var rootNavigator = navigator
    while (rootNavigator.parent != null) {
        rootNavigator = rootNavigator.parent!!
    }
    val httpClient = koinInject<HttpClient>()
    val chatRepository = koinInject<com.krietiva.feature.chat.domain.repository.ChatRepository>()
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

    var brandSummary by remember { mutableStateOf<BrandProfileSummaryDto?>(null) }
    var selectedTab by remember { mutableStateOf(0) } // 0 = Live Opportunities, 1 = Brand Shorts & Wins
    var menuExpanded by remember { mutableStateOf(false) }
    var switchingRole by remember { mutableStateOf(false) }
    var infoDialogTitle by remember { mutableStateOf<String?>(null) }
    var infoDialogBody by remember { mutableStateOf("") }
    var fullScreenImageUrl by remember { mutableStateOf<String?>(null) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    // Brand Shorts must NOT leak shorts created under the user's personal Creator account.
    val brandShorts = remember(userShorts) {
        userShorts.filter { it.caption.contains("#brand", ignoreCase = true) || it.caption.contains("[Brand]", ignoreCase = true) }
    }

    LaunchedEffect(profile.id) {
        try {
            val raw = httpClient.get("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/users/${profile.id}/brand-profile").bodyAsText()
            brandSummary = json.decodeFromString(BrandProfileSummaryDto.serializer(), raw)
        } catch (_: Exception) {
        }
    }

    val trust = brandSummary?.trustScorecard ?: BrandTrustScorecardDto()
    val opportunities = brandSummary?.opportunities ?: emptyList()

    Box(modifier = Modifier.fillMaxSize().background(KrietivaColors.Background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = if (applyBottomNavPadding) 96.dp else 28.dp)
        ) {
            // ── Non-Sticky Cover Banner (scrolls naturally with page, clear & vibrant) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clickable(enabled = profile.coverPhotoUrl != null) {
                        fullScreenImageUrl = profile.coverPhotoUrl
                    }
            ) {
                if (profile.coverPhotoUrl != null) {
                    AsyncImage(
                        model = profile.coverPhotoUrl,
                        contentDescription = "Brand Cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF1E3A5F), Color(0xFF0F172A))
                            )
                        )
                    )
                }
                // Subtle bottom-only vignette so banner stays vivid and stands out
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, KrietivaColors.Background.copy(alpha = 0.55f))
                            )
                        )
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isOwnProfile) {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_arrow_back), "Back", tint = Color.White)
                        }
                    } else {
                        Spacer(Modifier.size(48.dp))
                    }

                    if (isOwnProfile) {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(painterResource(Res.drawable.ic_more_vert), "Menu", tint = Color.White)
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("Brand Command Center") },
                                    onClick = {
                                        menuExpanded = false
                                        navigator.push(BrandCommandCenterScreen())
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Judging Portal") },
                                    onClick = {
                                        menuExpanded = false
                                        navigator.push(JudgingPortalScreen())
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Ad Wallet") },
                                    onClick = {
                                        menuExpanded = false
                                        navigator.push(WalletScreen())
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    onClick = {
                                        menuExpanded = false
                                        navigator.push(SettingsScreen())
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Log Out", color = KrietivaColors.Error) },
                                    onClick = {
                                        menuExpanded = false
                                        profileViewModel.logout {
                                            rootNavigator.replaceAll(LoginScreen())
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // ── Top Header: Public Trust Identity ──────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KrietivaColors.Background, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .offset(y = (-42).dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(KrietivaColors.SurfaceVariant)
                        .border(3.dp, KrietivaColors.Primary, RoundedCornerShape(22.dp))
                        .clickable(enabled = profile.avatarUrl != null) {
                            fullScreenImageUrl = profile.avatarUrl
                        },
                    contentAlignment = Alignment.Center
                ) {
                if (profile.avatarUrl != null) {
                    AsyncImage(
                        model = profile.avatarUrl,
                        contentDescription = "Brand Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.Business, null, modifier = Modifier.size(44.dp), tint = KrietivaColors.Primary)
                }
            }

            Column(
                modifier = Modifier.offset(y = (-30).dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = brandSummary?.businessName?.ifBlank { profile.displayName } ?: profile.displayName,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = KrietivaColors.OnSurface
                    )
                    if (profile.isVerified) {
                        Icon(Icons.Default.Verified, "Verified Business", tint = KrietivaColors.Primary, modifier = Modifier.size(20.dp))
                    }
                }

                Spacer(Modifier.height(4.dp))
                Surface(
                    color = KrietivaColors.Primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, KrietivaColors.Primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "💼 ${brandSummary?.verifiedTier ?: "Registered Business"} • ${brandSummary?.category ?: (profile.selectedNiches.firstOrNull() ?: "Brand")}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KrietivaColors.Primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "@${profile.username} • ${profile.country}",
                    fontSize = 12.sp,
                    color = KrietivaColors.OnSurfaceVariant
                )

                if (!profile.bio.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = profile.bio,
                        fontSize = 14.sp,
                        color = KrietivaColors.OnSurface.copy(alpha = 0.9f),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                // Saved Default CTA & Bio Links (retained!)
                if (profile.bioLinks.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        profile.bioLinks.take(3).forEach { link ->
                            AssistChip(
                                onClick = { runCatching { uriHandler.openUri(link.url) } },
                                label = { Text(link.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Default.Link, null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // ── Brand Trust Scorecard (Visible to Creators & Visitors) ──
                Surface(
                    color = KrietivaColors.SurfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, KrietivaColors.Primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TrustStatColumn("Escrow Reliability", "${trust.escrowReliabilityPct}% Funded")
                        TrustStatColumn("Total Paid Out", KrCurrencyFormatter.formatKr(trust.totalKrPaidOut))
                        TrustStatColumn(
                            "Approval Speed",
                            trust.avgApprovalHours?.let { "Avg. $it hrs" } ?: "New"
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Primary action buttons
                if (isOwnProfile) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { navigator.push(BrandCommandCenterScreen()) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = KrietivaColors.Primary)
                        ) {
                            Text("Command Center", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { navigator.push(EditProfileScreen()) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Edit Brand Profile", fontSize = 13.sp)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { profileViewModel.toggleAdmire() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = KrietivaColors.Primary)
                        ) {
                            Text(
                                text = when (profile.relationshipStatus.name) {
                                    "ADMIRING", "LOVERS" -> "Admiring"
                                    else -> "Admire Brand"
                                },
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { profileViewModel.initiateChat(chatRepository) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Message")
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── Middle Public Tabs ─────────────────────────────────
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = KrietivaColors.Background,
                    contentColor = KrietivaColors.Primary
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Live Opportunities (${opportunities.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Brand Shorts (${brandShorts.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (selectedTab == 0) {
                    if (viewerIsBrandMode && !isOwnProfile) {
                        Surface(
                            color = KrietivaColors.Error.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        ) {
                            Text(
                                "Switch to Creator Mode to claim Gig slots, submit Challenge entries, or bid on Campaigns.",
                                fontSize = 12.sp,
                                color = KrietivaColors.Error,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (opportunities.isEmpty()) {
                        Surface(
                            color = KrietivaColors.SurfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "No active opportunities right now.",
                                fontSize = 13.sp,
                                color = KrietivaColors.OnSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            opportunities.forEach { opp ->
                                Surface(
                                    color = KrietivaColors.SurfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${opp.type} • ${opp.category}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = KrietivaColors.Primary
                                            )
                                            Text(opp.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                            Text(KrCurrencyFormatter.formatKr(opp.rewardKr), fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                        }
                                        val canApply = !viewerIsBrandMode && !isOwnProfile
                                        Button(
                                            enabled = canApply,
                                            onClick = {
                                                when (opp.type.uppercase()) {
                                                    "CHALLENGE", "CONTEST" -> {
                                                        navigator.push(
                                                            com.krietiva.feature.contests.presentation.screen.ContestDetailScreen(opp.id)
                                                        )
                                                    }
                                                    else -> {
                                                        navigator.push(com.krietiva.feature.boosts.presentation.screen.GigsHubScreen())
                                                    }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                when (opp.type) {
                                                    "AMPLIFY", "GIG" -> "Claim"
                                                    "CAMPAIGN" -> "Bid"
                                                    else -> "Join"
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (brandShorts.isEmpty()) {
                        Surface(
                            color = KrietivaColors.SurfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "No brand shorts yet. Shorts created in your personal Creator account stay separate from your Business profile.",
                                fontSize = 13.sp,
                                color = KrietivaColors.OnSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            brandShorts.chunked(3).forEachIndexed { rowIndex, rowItems ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowItems.forEachIndexed { colIndex, short ->
                                        val globalIndex = rowIndex * 3 + colIndex
                                        AsyncImage(
                                            model = short.thumbnailUrl ?: short.videoUrl,
                                            contentDescription = short.caption,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(9f / 16f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(KrietivaColors.SurfaceVariant)
                                                .clickable { viewerStartIndex = globalIndex }
                                        )
                                    }
                                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                // ── Bottom Private Owner Drawer (Owner Only) ───────────
                if (isOwnProfile) {
                    Spacer(Modifier.height(22.dp))
                    Text(
                        "Brand Owner Shortcuts",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = KrietivaColors.OnSurface,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    )

                    Surface(
                        color = KrietivaColors.SurfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            BrandShortcutRow(
                                icon = Icons.Default.AddCircleOutline,
                                title = "Launch Challenge / Amplify / Campaign",
                                subtitle = "Open the 3-mode creation wizard"
                            ) { navigator.push(CreateModeWizardScreen(CreationMode.BOOST)) }
                            HorizontalDivider()
                            BrandShortcutRow(
                                icon = Icons.Default.FolderOpen,
                                title = "Saved Brand Media Kit",
                                subtitle = "Reusable logos, product photos & promo videos"
                            ) {
                                infoDialogTitle = "Saved Brand Media Kit"
                                infoDialogBody = "Upload your logos, product photos, and default promo videos inside the 3-Mode Creation Wizard to reuse them across Gigs and Campaigns."
                            }
                            HorizontalDivider()
                            BrandShortcutRow(
                                icon = Icons.Default.Description,
                                title = "Saved Brand Voice & Do's/Don'ts",
                                subtitle = "Pre-saved brief templates for faster launches"
                            ) {
                                infoDialogTitle = "Brand Voice & Guidelines"
                                infoDialogBody = "Keep your core talking points, CTA links, and compliance guidelines ready in your brand bio and launch briefs."
                            }
                            HorizontalDivider()
                            BrandShortcutRow(
                                icon = Icons.Default.Group,
                                title = "Team / Manager Access",
                                subtitle = "Invite judges without wallet refund permissions"
                            ) { navigator.push(JudgingPortalScreen()) }
                            HorizontalDivider()
                            BrandShortcutRow(
                                icon = Icons.Default.SwapHoriz,
                                title = if (switchingRole) "Switching to Creator Mode…" else "Switch to Creator Mode",
                                subtitle = "Dual wallet stays separate & untouched"
                            ) {
                                if (!switchingRole) {
                                    switchingRole = true
                                    scope.launch {
                                        try {
                                            httpClient.patch("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/users/me/settings") {
                                                contentType(ContentType.Application.Json)
                                                setBody(mapOf("accountType" to "CREATOR"))
                                            }
                                            profileViewModel.refreshProfile()
                                        } catch (_: Exception) {
                                        } finally {
                                            switchingRole = false
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Creator-only tools (Earnings Withdrawal Hub, KRTV-XXXX bio verification, and Referral Booster Card) are hidden in Brand Mode.",
                        fontSize = 11.sp,
                        color = KrietivaColors.OnSurfaceVariant
                    )
                }
            }
        }
        }
    }

    if (fullScreenImageUrl != null) {
        Dialog(
            onDismissRequest = { fullScreenImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { fullScreenImageUrl = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = fullScreenImageUrl,
                    contentDescription = "Full screen image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { fullScreenImageUrl = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, "Close", tint = Color.White)
                }
            }
        }
    }

    if (viewerStartIndex != null && brandShorts.isNotEmpty()) {
        val pagerState = rememberPagerState(initialPage = viewerStartIndex!!.coerceIn(0, brandShorts.lastIndex)) {
            brandShorts.size
        }
        Dialog(
            onDismissRequest = { viewerStartIndex = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val s = brandShorts[page]
                    Box(modifier = Modifier.fillMaxSize()) {
                        com.krietiva.com.core.ui.components.VideoPlayer(
                            url = s.videoUrl,
                            isPlaying = pagerState.currentPage == page,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(
                            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
                        ) {
                            Text(
                                "@${profile.username}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            if (s.caption.isNotBlank()) {
                                Text(s.caption, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                            }
                        }
                    }
                }
                IconButton(
                    onClick = { viewerStartIndex = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, "Close", tint = Color.White)
                }
            }
        }
    }

    if (infoDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { infoDialogTitle = null },
            title = { Text(infoDialogTitle!!) },
            text = { Text(infoDialogBody) },
            confirmButton = {
                TextButton(onClick = { infoDialogTitle = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun TrustStatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = KrietivaColors.Primary)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.sp, color = KrietivaColors.OnSurfaceVariant)
    }
}

@Composable
private fun BrandShortcutRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = KrietivaColors.Primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = KrietivaColors.OnSurface)
            Text(subtitle, fontSize = 11.sp, color = KrietivaColors.OnSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, null, tint = KrietivaColors.OnSurfaceVariant)
    }
}
