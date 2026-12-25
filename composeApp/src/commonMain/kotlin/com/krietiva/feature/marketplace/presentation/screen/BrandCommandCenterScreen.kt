package com.krietiva.feature.marketplace.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.krietiva.com.core.network.ApiConstants
import com.krietiva.com.core.theme.KrietivaColors
import com.krietiva.com.core.util.KrCurrencyFormatter
import com.krietiva.feature.boosts.presentation.screen.CreateModeWizardScreen
import com.krietiva.feature.boosts.presentation.screen.CreationMode
import com.krietiva.feature.boosts.presentation.screen.JudgingPortalScreen
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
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
private data class DualWalletDto(
    val accountType: String = "CREATOR",
    val isAdmin: Boolean = false,
    val creatorKrBalance: Double = 0.0,
    val brandAdKrBalance: Double = 0.0,
    val canWithdraw: Boolean = true,
    val minWithdrawKr: Double = 500.0
)

@Serializable
private data class ReinvestPayload(val amountKr: Double)

@Serializable
private data class BrandFunnelDto(val claimed: Int = 0, val submitted: Int = 0, val approved: Int = 0)

@Serializable
private data class BrandTier1Dto(
    val activeOpportunities: Int = 0,
    val lockedEscrowKr: Double = 0.0,
    val totalKrSpent: Double = 0.0,
    val totalVerifiedViews: Int = 0,
    val unpaidViews: Int = 0,
    val effectiveCpmKr: Double = 0.0,
    val funnel: BrandFunnelDto = BrandFunnelDto()
)

@Serializable
private data class BrandTier3Dto(
    val unlocked: Boolean = false,
    val fraudBlockedSubmissions: Int = 0,
    val fraudSavingsKr: Double = 0.0
)

@Serializable
private data class BrandAnalyticsDto(
    val tier1: BrandTier1Dto = BrandTier1Dto(),
    val tier3: BrandTier3Dto = BrandTier3Dto()
)

@Serializable
private data class BrandCommandProfileDto(
    val analytics: BrandAnalyticsDto = BrandAnalyticsDto()
)

class BrandCommandCenterScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        val scope = rememberCoroutineScope()
        val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

        var wallet by remember { mutableStateOf(DualWalletDto()) }
        var analytics by remember { mutableStateOf(BrandAnalyticsDto()) }
        var reinvestInput by remember { mutableStateOf("") }
        var message by remember { mutableStateOf<String?>(null) }

        suspend fun loadWallet() {
            try {
                val text = httpClient.get("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/wallet/dual").bodyAsText()
                wallet = json.decodeFromString(DualWalletDto.serializer(), text)
            } catch (e: Exception) {
                message = e.message
            }
            try {
                val profileRaw = httpClient.get("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/users/me/brand-profile").bodyAsText()
                analytics = json.decodeFromString(BrandCommandProfileDto.serializer(), profileRaw).analytics
            } catch (_: Exception) {}
        }

        LaunchedEffect(Unit) { loadWallet() }

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Brand Command Center", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_arrow_back), "Back")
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
                    Surface(color = KrietivaColors.PrimaryContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Dual Wallet Ledger", fontWeight = FontWeight.Bold, color = KrietivaColors.OnPrimaryContainer)
                            Text("Brand Ad Wallet (non-withdrawable): ${KrCurrencyFormatter.formatKr(wallet.brandAdKrBalance)}", fontWeight = FontWeight.Bold, color = KrietivaColors.OnPrimaryContainer)
                            Text("Creator Earnings Wallet (untouched): ${KrCurrencyFormatter.formatKr(wallet.creatorKrBalance)}", fontSize = 12.sp, color = KrietivaColors.OnPrimaryContainer.copy(alpha = 0.85f))
                            Text("Brand Mode funds can only be spent on Challenges, Gigs, Campaigns, and ads — never withdrawn as cash.", fontSize = 11.sp, color = KrietivaColors.OnPrimaryContainer.copy(alpha = 0.8f))
                        }
                    }
                }

                item {
                    Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("One-Way Reinvest (Creator → Brand Ad Wallet)", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                            OutlinedTextField(
                                value = reinvestInput,
                                onValueChange = { reinvestInput = it },
                                label = { Text("Amount (Kr)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val amt = reinvestInput.toDoubleOrNull() ?: 0.0
                                    if (amt > 0) {
                                        scope.launch {
                                            try {
                                                httpClient.post("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/wallet/reinvest") {
                                                    contentType(ContentType.Application.Json)
                                                    setBody(ReinvestPayload(amt))
                                                }
                                                reinvestInput = ""
                                                message = "Reinvested ${KrCurrencyFormatter.formatKr(amt)} into Brand Ad Wallet."
                                                loadWallet()
                                            } catch (e: Exception) {
                                                message = e.message ?: "Transfer failed"
                                            }
                                        }
                                    }
                                }
                            ) { Text("Transfer to Brand Ad Wallet", color = Color.Black, fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                message?.let { msg -> item { Text(msg, color = KrietivaColors.Primary, fontSize = 13.sp) } }

                item {
                    Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tier 1 • Live Real-Time Analytics", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                            Text("Active Opportunities: ${analytics.tier1.activeOpportunities}  •  Locked Escrow: ${KrCurrencyFormatter.formatKr(analytics.tier1.lockedEscrowKr)}", fontSize = 12.sp, color = KrietivaColors.Primary, fontWeight = FontWeight.SemiBold)
                            Text("Verified Views: ${analytics.tier1.totalVerifiedViews}  •  Unpaid Views: ${analytics.tier1.unpaidViews}  •  eCPM: ${KrCurrencyFormatter.formatKr(analytics.tier1.effectiveCpmKr)}", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            Text("Funnel: ${analytics.tier1.funnel.claimed} Claimed → ${analytics.tier1.funnel.submitted} Submitted → ${analytics.tier1.funnel.approved} Approved", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                        }
                    }
                }

                item {
                    Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tier 2 & 3 • Platform & Fraud Protection", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                            Text("• Tier 2: Platform split across TikTok, Reels, Shorts, Status Updates, FB/X & CTA clicks.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            Text(
                                if (analytics.tier3.unlocked)
                                    "• Tier 3 Unlocked: ${analytics.tier3.fraudBlockedSubmissions} fake/sub-1k posts blocked (${KrCurrencyFormatter.formatKr(analytics.tier3.fraudSavingsKr)} saved)."
                                else
                                    "• Tier 3 unlocks automatically at 15,000+ Kr total budget or 3+ campaigns.",
                                fontSize = 12.sp,
                                color = if (analytics.tier3.unlocked) KrietivaColors.Primary else KrietivaColors.OnSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = { navigator.push(CreateModeWizardScreen(CreationMode.BOOST)) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("+ Launch Challenge / Gig / Campaign", color = Color.Black, fontWeight = FontWeight.Bold) }
                }

                item {
                    OutlinedButton(
                        onClick = { navigator.push(JudgingPortalScreen()) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Open Submission Review & Judging Portal") }
                }
            }
        }
    }
}
