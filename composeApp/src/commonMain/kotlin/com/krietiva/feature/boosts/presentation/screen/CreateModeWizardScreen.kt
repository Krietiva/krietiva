package com.krietiva.feature.boosts.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.krietiva.com.core.location.UserCurrencyProvider
import com.krietiva.com.core.network.ApiConstants
import com.krietiva.com.core.theme.KrietivaColors
import com.krietiva.com.core.util.KrCurrencyFormatter
import com.krietiva.com.core.util.KrietivaRules
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

enum class CreationMode(val label: String, val emoji: String, val minKr: Double, val subtitle: String) {
    CAMPAIGN(
        label = "Challenge",
        emoji = "🏆",
        minKr = KrietivaRules.CAMPAIGN_MIN_DEPOSIT_KR,
        subtitle = "Open competition: 20% Votes / 30% Tasks / 50% Brand Judge."
    ),
    BOOST(
        label = "Amplify",
        emoji = "🚀",
        minKr = KrietivaRules.BOOST_MIN_DEPOSIT_KR,
        subtitle = "Pay-Per-View media distribution: 200 Kr per 1,000 verified views."
    ),
    GIG(
        label = "Campaign",
        emoji = "💼",
        minKr = KrietivaRules.GIG_MIN_DEPOSIT_KR,
        subtitle = "Custom UGC deals: review creator pitches/bids and lock escrow."
    )
}

@Serializable
private data class CreateBoostPayload(
    val title: String,
    val mediaUrl: String,
    val mediaType: String = "video",
    val mandatoryCaption: String,
    val ctaLink: String,
    val niches: List<String> = emptyList(),
    val location: String,
    val grossDepositKr: Double,
    val targetCountries: List<String> = emptyList(),
    val targetCities: List<String> = emptyList(),
    val targetTowns: List<String> = emptyList(),
    val targetPinLabel: String? = null,
    val targetRadiusKm: Double? = null,
    val targetAgeMin: Int? = null,
    val targetAgeMax: Int? = null,
    val targetGender: String = "ALL"
)

class CreateModeWizardScreen(
    private val initialMode: CreationMode = CreationMode.CAMPAIGN
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val currencyProvider = koinInject<UserCurrencyProvider>()
        val httpClient = koinInject<HttpClient>()
        val scope = rememberCoroutineScope()

        var isBrandOrAdmin by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            currencyProvider.start()
            try {
                val settings = httpClient.get("${ApiConstants.USERS_ME}/settings").bodyAsText()
                isBrandOrAdmin = settings.contains("\"accountType\":\"BUSINESS\"") ||
                    settings.contains("\"accountType\":\"SUPER_ADMIN\"") ||
                    settings.contains("\"isAdmin\":true")
            } catch (_: Exception) {}
        }

        var step by remember { mutableStateOf(1) }
        var mode by remember { mutableStateOf(initialMode) }
        var title by remember { mutableStateOf("") }
        var brief by remember { mutableStateOf("") }
        var mediaUrl by remember { mutableStateOf("") }
        var ctaLink by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("Kenya") }
        var targetCountries by remember { mutableStateOf("Kenya") }
        var targetCities by remember { mutableStateOf("") }
        var targetTowns by remember { mutableStateOf("") }
        var targetPinLabel by remember { mutableStateOf("") }
        var targetRadius by remember { mutableStateOf("5 km") }
        var targetAgeMin by remember { mutableStateOf("18") }
        var targetAgeMax by remember { mutableStateOf("45") }
        var targetGender by remember { mutableStateOf("ALL") }
        var niche by remember { mutableStateOf("General") }
        var localDepositInput by remember {
            mutableStateOf(currencyProvider.krToFiat(initialMode.minKr).toInt().coerceAtLeast(initialMode.minKr.toInt()).toString())
        }
        var winnerCount by remember { mutableStateOf(1) }
        var targetCreators by remember { mutableStateOf(5) }
        var error by remember { mutableStateOf<String?>(null) }
        var isSubmitting by remember { mutableStateOf(false) }

        val localDeposit = localDepositInput.toDoubleOrNull() ?: 0.0
        val grossDepositKr = currencyProvider.convertLocalToKr(localDeposit)
        val escrowSplit = KrietivaRules.calculateEscrowSplit(grossDepositKr)
        val complianceError = KrietivaRules.checkComplianceError("$title $brief $ctaLink")

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("${mode.label} Wizard • Step $step/4", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { if (step > 1) step-- else navigator.pop() }) {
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LinearProgressIndicator(
                    progress = { step / 4f },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = KrietivaColors.Primary
                )

                when (step) {
                    1 -> {
                        Text("Select Mode", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                        CreationMode.entries
                            .filter { it != CreationMode.GIG || isBrandOrAdmin }
                            .forEach { option ->
                            val selected = mode == option
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    mode = option
                                    val minLocal = currencyProvider.krToFiat(option.minKr).toInt().coerceAtLeast(option.minKr.toInt())
                                    localDepositInput = minLocal.toString()
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) KrietivaColors.PrimaryContainer else KrietivaColors.SurfaceVariant
                                ),
                                border = if (selected) BorderStroke(2.dp, KrietivaColors.Primary) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(option.emoji, fontSize = 30.sp)
                                    Column(Modifier.weight(1f)) {
                                        Text(option.label, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = KrietivaColors.OnSurface)
                                        Text(option.subtitle, fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                        Spacer(Modifier.height(4.dp))
                                        Text("Min deposit: ${KrCurrencyFormatter.formatKr(option.minKr)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = KrietivaColors.Primary)
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        Text("Brief, Assets & Guardrails", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                        OutlinedTextField(value = title, onValueChange = { title = it; error = null }, label = { Text("${mode.label} Title") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = brief,
                            onValueChange = { brief = it; error = null },
                            label = { Text(if (mode == CreationMode.BOOST) "Mandatory Social Caption" else "Brief & Deliverable Tasks") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
                        )
                        OutlinedTextField(value = ctaLink, onValueChange = { ctaLink = it; error = null }, label = { Text("CTA Link (Shop / Website / App)") }, placeholder = { Text("https://stokika.com") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = mediaUrl, onValueChange = { mediaUrl = it; error = null }, label = { Text(if (mode == CreationMode.BOOST) "Promo Media URL (R2 video/flyer/audio)" else "Example Media URL (optional)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = niche, onValueChange = { niche = it }, label = { Text("Target Niche") }, modifier = Modifier.fillMaxWidth())

                        Text("Hyper-Local & Demographic Targeting", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface, fontSize = 14.sp)
                        OutlinedTextField(value = targetCountries, onValueChange = { targetCountries = it; location = it.ifBlank { "Global" } }, label = { Text("Countries (comma-separated)") }, placeholder = { Text("Kenya, Uganda, Nigeria, UK") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = targetCities, onValueChange = { targetCities = it }, label = { Text("Cities (comma-separated)") }, placeholder = { Text("Nairobi, Mombasa, Kampala") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = targetTowns, onValueChange = { targetTowns = it }, label = { Text("Towns / Estates (comma-separated)") }, placeholder = { Text("Kilimani, Ongata Rongai, Westlands") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = targetPinLabel,
                            onValueChange = { targetPinLabel = it },
                            label = { Text("Street / Estate Center-Pin (optional)") },
                            placeholder = { Text("e.g. Galana Road, Kilimani") },
                            supportingText = { Text("Matches viewers by foreground approximate (~500m–1km) area + profile demographics. No continuous house-level GPS tracking.") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("1 km", "3 km", "5 km", "10 km", "City", "Country").forEach { r ->
                                FilterChip(
                                    selected = targetRadius == r,
                                    onClick = { targetRadius = r },
                                    label = { Text(r, fontSize = 11.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = targetAgeMin, onValueChange = { targetAgeMin = it }, label = { Text("Min Age") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = targetAgeMax, onValueChange = { targetAgeMax = it }, label = { Text("Max Age") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL" to "All", "FEMALE" to "Women", "MALE" to "Men").forEach { (code, label) ->
                                FilterChip(
                                    selected = targetGender == code,
                                    onClick = { targetGender = code },
                                    label = { Text(label) }
                                )
                            }
                        }

                        if (complianceError != null) {
                            Surface(color = Color(0xFF3A1616), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(complianceError, color = Color(0xFFFF6B6B), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }

                    3 -> {
                        Text("Budget, Escrow & Allocation", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                        OutlinedTextField(
                            value = localDepositInput,
                            onValueChange = { localDepositInput = it; error = null },
                            label = { Text("Gross Deposit (${currencyProvider.currencyCode})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                EscrowLine("Gross Deposit", KrCurrencyFormatter.formatKr(escrowSplit.grossDepositKr))
                                EscrowLine("Krietiva Platform Fee (30%)", KrCurrencyFormatter.formatKr(escrowSplit.platformFeeKr))
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                                EscrowLine("Creator Escrow Pool (70%)", KrCurrencyFormatter.formatKr(escrowSplit.creatorPoolKr), highlight = true)
                            }
                        }

                        when (mode) {
                            CreationMode.CAMPAIGN -> {
                                val bracket = KrietivaRules.getCampaignWinnerBracket(grossDepositKr)
                                LaunchedEffect(bracket) { winnerCount = winnerCount.coerceIn(bracket.first, bracket.last) }
                                Text("Winner Bracket: ${bracket.first}–${bracket.last} Winner(s)", fontWeight = FontWeight.SemiBold, color = KrietivaColors.OnSurface)
                                Text("Scoring: 20% Votes • 30% Tasks • 50% Brand Judge", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                Text("Est. Avg Prize / Winner: ${KrCurrencyFormatter.formatKr(escrowSplit.creatorPoolKr / winnerCount.coerceAtLeast(1))}", color = KrietivaColors.Primary, fontWeight = FontWeight.Bold)
                            }
                            CreationMode.BOOST -> {
                                val maxSlots = KrietivaRules.calculateBoostMaxSlots(escrowSplit.creatorPoolKr)
                                Text("Max Concurrent Creator Slots: $maxSlots", fontWeight = FontWeight.Bold, color = KrietivaColors.Primary)
                                Text("200 Kr per 1,000 verified views • Strict 2,000-view (400 Kr) cap • 24h claim timer • 72h brand review (no revisions) • 72h clearance hold", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            }
                            CreationMode.GIG -> {
                                Text("Target Creators: $targetCreators • Community Voting: Disabled (0%)", fontWeight = FontWeight.SemiBold, color = KrietivaColors.OnSurface)
                                Text("Est. Budget / Creator: ${KrCurrencyFormatter.formatKr(escrowSplit.creatorPoolKr / targetCreators.coerceAtLeast(1))}", color = KrietivaColors.Primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    4 -> {
                        Text("Escrow Checkout & Publish", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                        Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${mode.emoji} ${title.ifBlank { mode.label }}", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                Text("Location: $location • Niche: $niche", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                Text("CTA: $ctaLink", fontSize = 12.sp, color = KrietivaColors.Primary)
                                Spacer(Modifier.height(6.dp))
                                EscrowLine("Total Deposit", KrCurrencyFormatter.formatKr(escrowSplit.grossDepositKr))
                                EscrowLine("Platform Fee (30%)", KrCurrencyFormatter.formatKr(escrowSplit.platformFeeKr))
                                EscrowLine("Creator Escrow Pool (70%)", KrCurrencyFormatter.formatKr(escrowSplit.creatorPoolKr), highlight = true)
                            }
                        }
                    }
                }

                error?.let { Text(it, color = KrietivaColors.Error, fontSize = 13.sp) }

                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    onClick = {
                        when (step) {
                            1 -> {
                                when (mode) {
                                    CreationMode.CAMPAIGN -> navigator.push(com.krietiva.feature.contests.presentation.screen.CreateContestScreen())
                                    CreationMode.GIG -> navigator.push(com.krietiva.feature.marketplace.presentation.screen.CreateCampaignScreen())
                                    CreationMode.BOOST -> step = 2
                                }
                            }
                            2 -> {
                                if (title.isBlank() || brief.isBlank()) {
                                    error = "Title and brief/caption are required."
                                } else if (complianceError != null) {
                                    error = complianceError
                                } else step = 3
                            }
                            3 -> {
                                if (grossDepositKr < mode.minKr) {
                                    error = "Minimum deposit for ${mode.label} is ${KrCurrencyFormatter.formatKr(mode.minKr)}."
                                } else step = 4
                            }
                            4 -> {
                                when (mode) {
                                    CreationMode.CAMPAIGN -> navigator.push(com.krietiva.feature.contests.presentation.screen.CreateContestScreen())
                                    CreationMode.GIG -> navigator.push(com.krietiva.feature.marketplace.presentation.screen.CreateCampaignScreen())
                                    CreationMode.BOOST -> {
                                        scope.launch {
                                            isSubmitting = true
                                            error = null
                                            try {
                                                httpClient.post(ApiConstants.BOOSTS) {
                                                    contentType(ContentType.Application.Json)
                                                    setBody(
                                                        CreateBoostPayload(
                                                            title = title.trim(),
                                                            mediaUrl = mediaUrl.ifBlank { "https://media.stokika.com/boosts/placeholder.mp4" },
                                                            mandatoryCaption = brief.trim(),
                                                            ctaLink = ctaLink.trim().let {
                                                                if (it.isBlank()) "https://krietiva.com"
                                                                else if (it.startsWith("http://", true) || it.startsWith("https://", true)) it
                                                                else "https://$it"
                                                            },
                                                            niches = listOf(niche.trim()).filter { it.isNotBlank() },
                                                            location = listOf(targetPinLabel, targetTowns, targetCities, targetCountries)
                                                                .filter { it.isNotBlank() }
                                                                .joinToString(", ")
                                                                .ifBlank { location.trim().ifBlank { "Global" } },
                                                            grossDepositKr = grossDepositKr,
                                                            targetCountries = targetCountries.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                                            targetCities = targetCities.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                                            targetTowns = targetTowns.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                                            targetPinLabel = targetPinLabel.trim().ifBlank { null },
                                                            targetRadiusKm = when (targetRadius) {
                                                                "1 km" -> 1.0
                                                                "3 km" -> 3.0
                                                                "5 km" -> 5.0
                                                                "10 km" -> 10.0
                                                                "City" -> 50.0
                                                                else -> 500.0
                                                            },
                                                            targetAgeMin = targetAgeMin.toIntOrNull(),
                                                            targetAgeMax = targetAgeMax.toIntOrNull(),
                                                            targetGender = targetGender
                                                        )
                                                    )
                                                }
                                                navigator.replace(BoostsScreen())
                                            } catch (e: Exception) {
                                                error = e.message ?: "Failed to publish Gig"
                                            } finally {
                                                isSubmitting = false
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(
                            if (step == 1 && mode != CreationMode.BOOST) "Open ${mode.label} Form"
                            else if (step < 4) "Continue"
                            else "Publish ${mode.label}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EscrowLine(label: String, value: String, highlight: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = if (highlight) KrietivaColors.OnSurface else KrietivaColors.OnSurfaceVariant, fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontSize = 13.sp, color = if (highlight) KrietivaColors.Primary else KrietivaColors.OnSurface, fontWeight = FontWeight.Bold)
    }
}
