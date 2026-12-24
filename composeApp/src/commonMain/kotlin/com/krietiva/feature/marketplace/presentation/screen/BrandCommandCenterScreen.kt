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

class BrandCommandCenterScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        val scope = rememberCoroutineScope()
        val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

        var wallet by remember { mutableStateOf(DualWalletDto()) }
        var reinvestInput by remember { mutableStateOf("") }
        var message by remember { mutableStateOf<String?>(null) }

        suspend fun loadWallet() {
            try {
                val text = httpClient.get("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/wallet/dual").bodyAsText()
                wallet = json.decodeFromString(DualWalletDto.serializer(), text)
            } catch (e: Exception) {
                message = e.message
            }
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
                            Text("Analytics Tiers", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                            Text("• Tier 1 (Basic Real-Time): Total verified + unpaid views, escrow burn, eCPM, participation funnel.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            Text("• Tier 2 (Intermediate): Platform split (TikTok / IG / YT / FB / X / WhatsApp), CTR, top creators leaderboard.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            Text("• Tier 3 (Advanced 15,000+ Kr): Geo/niche heatmap, fraud savings, creative hook ROI, reusable UGC asset library.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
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
