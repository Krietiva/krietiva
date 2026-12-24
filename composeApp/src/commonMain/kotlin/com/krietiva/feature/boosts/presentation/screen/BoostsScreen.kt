package com.krietiva.feature.boosts.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.krietiva.com.core.network.ApiConstants
import com.krietiva.com.core.theme.KrietivaColors
import com.krietiva.com.core.util.KrCurrencyFormatter
import com.krietiva.com.core.util.KrietivaRules
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

@Serializable
data class BoostSummaryDto(
    val id: String,
    val title: String,
    val mediaUrl: String,
    val mediaType: String = "video",
    val mandatoryCaption: String,
    val ctaLink: String,
    val location: String,
    val grossDepositKr: Double,
    val creatorPoolKr: Double,
    val remainingPoolKr: Double,
    val maxConcurrentSlots: Int
)

@Serializable
data class BoostListResponseDto(
    val items: List<BoostSummaryDto> = emptyList()
)

class BoostsScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        val scope = rememberCoroutineScope()

        var boosts by remember { mutableStateOf<List<BoostSummaryDto>>(emptyList()) }
        var isLoading by remember { mutableStateOf(true) }
        var message by remember { mutableStateOf<String?>(null) }
        val bioCode = remember { KrietivaRules.generateBioVerificationCode() }

        LaunchedEffect(Unit) {
            isLoading = true
            try {
                boosts = httpClient.get(ApiConstants.BOOSTS).body<BoostListResponseDto>().items
            } catch (e: Exception) {
                message = e.message ?: "Unable to load Gigs"
            } finally {
                isLoading = false
            }
        }

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Amplify (Pay-Per-View)", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_arrow_back), "Back")
                        }
                    },
                    actions = {
                        TextButton(onClick = { navigator.push(CreateModeWizardScreen(CreationMode.BOOST)) }) {
                            Text("+ Create", color = KrietivaColors.Primary, fontWeight = FontWeight.Bold)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = KrietivaColors.BackgroundElevated,
                        titleContentColor = KrietivaColors.OnSurface,
                        navigationIconContentColor = KrietivaColors.OnSurface
                    )
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(color = KrietivaColors.PrimaryContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Bio Verification Code: $bioCode", fontWeight = FontWeight.Bold, color = KrietivaColors.OnPrimaryContainer)
                            Text("Earn 200 Kr per 1,000 verified views (capped at 2,000 views / 400 Kr). Whitelisted platforms only: TikTok, Instagram, YouTube Shorts, Facebook Reels, X, WhatsApp.", fontSize = 12.sp, color = KrietivaColors.OnPrimaryContainer.copy(alpha = 0.85f))
                        }
                    }
                }

                message?.let { msg ->
                    item { Text(msg, color = KrietivaColors.Primary, fontSize = 13.sp) }
                }

                if (isLoading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = KrietivaColors.Primary)
                        }
                    }
                } else if (boosts.isEmpty()) {
                    item {
                        Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No live Amplify tasks yet", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                Spacer(Modifier.height(6.dp))
                                Text("Launch an Amplify task (min 2,500 Kr) so creators distribute your media for verified views.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(boosts, key = { it.id }) { boost ->
                        Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(boost.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = KrietivaColors.OnSurface)
                                Text(boost.mandatoryCaption, fontSize = 13.sp, color = KrietivaColors.OnSurfaceVariant, maxLines = 2)
                                Text("Pool: ${KrCurrencyFormatter.formatKr(boost.remainingPoolKr)} / ${KrCurrencyFormatter.formatKr(boost.creatorPoolKr)} • Max slots: ${boost.maxConcurrentSlots}", fontSize = 12.sp, color = KrietivaColors.Primary, fontWeight = FontWeight.SemiBold)
                                Button(
                                    onClick = {
                                        scope.launch {
                                            try {
                                                httpClient.post("${ApiConstants.BOOSTS}/${boost.id}/claim")
                                                message = "Slot claimed (400 Kr reserved for 24h) for \"${boost.title}\""
                                            } catch (e: Exception) {
                                                message = e.message ?: "Failed to claim slot"
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Claim Slot (400 Kr / 24h)", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
