package com.krietiva.feature.marketplace.presentation.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import org.jetbrains.compose.resources.painterResource
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.*
import com.krietiva.com.core.util.SafeConversion
import com.krietiva.com.core.util.currentTimeMillis
import com.krietiva.com.core.util.formatString
import com.krietiva.com.core.util.KrCurrencyFormatter
import com.krietiva.feature.marketplace.domain.model.InfluencerTier
import com.krietiva.feature.marketplace.presentation.viewmodel.CreateCampaignViewModel
import com.krietiva.feature.marketplace.presentation.viewmodel.CreateCampaignState
import com.krietiva.feature.sponsored.domain.model.CreateSponsoredCampaignRequest
import com.krietiva.feature.sponsored.domain.model.PricingModel
import com.krietiva.feature.sponsored.domain.model.SponsoredContentType
import com.krietiva.feature.sponsored.domain.model.SponsoredTargeting
import com.krietiva.feature.sponsored.data.remote.SponsoredApi
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Unified Brand-Creator Hub Campaign Creation Screen.
 * Supports both Sponsored Content Promotion (Ads) and Influencer Collaboration Campaigns.
 */
class CreateCampaignScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var selectedTabIndex by remember { mutableStateOf(0) }

        Scaffold(
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text("Create Campaign", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(onClick = { navigator.pop() }) {
                                Icon(painterResource(Res.drawable.ic_arrow_back), "Back")
                            }
                        }
                    )
                    SecondaryTabRow(selectedTabIndex = selectedTabIndex) {
                        Tab(
                            selected = selectedTabIndex == 0,
                            onClick = { selectedTabIndex = 0 },
                            text = { Text("Promote Content") }
                        )
                        Tab(
                            selected = selectedTabIndex == 1,
                            onClick = { selectedTabIndex = 1 },
                            text = { Text("Hire Influencer") }
                        )
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (selectedTabIndex == 0) {
                    SponsoredContentCampaignForm(onSuccess = { navigator.pop() })
                } else {
                    InfluencerCampaignForm(onSuccess = { navigator.pop() })
                }
            }
        }
    }
}

@Composable
private fun SponsoredContentCampaignForm(onSuccess: () -> Unit) {
    val api = koinInject<SponsoredApi>()
    val currencyProvider = koinInject<com.krietiva.com.core.location.UserCurrencyProvider>()
    val scope = rememberCoroutineScope()

    val exchangeRate by currencyProvider.exchangeRate.collectAsState()
    val currencyCode = currencyProvider.currencyCode

    LaunchedEffect(Unit) {
        currencyProvider.start()
    }

    var campaignName by remember { mutableStateOf("") }
    var contentType by remember { mutableStateOf("short") }
    var contentId by remember { mutableStateOf("") }
    var budgetFiat by remember { mutableStateOf("") }
    var pricingModel by remember { mutableStateOf("CPM") }
    var bidAmountFiat by remember { mutableStateOf("") }
    var ageMin by remember { mutableStateOf("18") }
    var ageMax by remember { mutableStateOf("45") }
    var targetGender by remember { mutableStateOf("ALL") }
    var targetCountries by remember { mutableStateOf("") }
    var targetCities by remember { mutableStateOf("") }
    var targetPinLabel by remember { mutableStateOf("") }
    var targetRadius by remember { mutableStateOf("5 km") }
    var isCreating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val budgetKr = remember(budgetFiat, exchangeRate) {
        budgetFiat.toDoubleOrNull()?.let {
            KrCurrencyFormatter.fiatToKr(it, exchangeRate?.baseRate ?: 0.0)
        } ?: 0.0
    }
    val bidAmountKr = remember(bidAmountFiat, exchangeRate) {
        bidAmountFiat.toDoubleOrNull()?.let {
            KrCurrencyFormatter.fiatToKr(it, exchangeRate?.baseRate ?: 0.0)
        } ?: 0.0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = campaignName,
            onValueChange = { campaignName = it },
            label = { Text("Campaign Name") },
            modifier = Modifier.fillMaxWidth()
        )

        Text("Content Type", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = contentType == "short",
                onClick = { contentType = "short" },
                label = { Text("Short Video") }
            )
            FilterChip(
                selected = contentType == "post",
                onClick = { contentType = "post" },
                label = { Text("Feed Post") }
            )
        }

        OutlinedTextField(
            value = contentId,
            onValueChange = { contentId = it },
            label = { Text("Content ID") },
            modifier = Modifier.fillMaxWidth(),
            supportingText = { Text("ID of the short or post to promote") }
        )

        OutlinedTextField(
            value = budgetFiat,
            onValueChange = { budgetFiat = it },
            label = { Text("Budget ($currencyCode)") },
            modifier = Modifier.fillMaxWidth(),
            supportingText = {
                Text(
                    "≈ ${formatString("%.2f", budgetKr)} KR",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        )

        Text("Pricing Model", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("CPM", "CPV", "CPE", "CPC").forEach { model ->
                FilterChip(
                    selected = pricingModel == model,
                    onClick = { pricingModel = model },
                    label = { Text(model) }
                )
            }
        }

        OutlinedTextField(
            value = bidAmountFiat,
            onValueChange = { bidAmountFiat = it },
            label = { Text("Bid Amount ($currencyCode)") },
            modifier = Modifier.fillMaxWidth(),
            supportingText = {
                Column {
                    Text(
                        "≈ ${formatString("%.4f", bidAmountKr)} KR",
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(when (pricingModel) {
                        "CPM" -> "Cost per 1000 impressions"
                        "CPV" -> "Cost per view (3+ seconds)"
                        "CPE" -> "Cost per engagement"
                        "CPC" -> "Cost per click"
                        else -> ""
                    })
                }
            }
        )

        Text("Hyper-Local & Demographic Targeting", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = ageMin,
                onValueChange = { ageMin = it },
                label = { Text("Min Age") },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = ageMax,
                onValueChange = { ageMax = it },
                label = { Text("Max Age") },
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All", "FEMALE" to "Women", "MALE" to "Men").forEach { (code, label) ->
                FilterChip(
                    selected = targetGender == code,
                    onClick = { targetGender = code },
                    label = { Text(label) }
                )
            }
        }
        OutlinedTextField(
            value = targetCountries,
            onValueChange = { targetCountries = it },
            label = { Text("Countries (comma-separated)") },
            placeholder = { Text("Kenya, Uganda, Nigeria, UK") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = targetCities,
            onValueChange = { targetCities = it },
            label = { Text("Cities / Towns (comma-separated)") },
            placeholder = { Text("Nairobi, Mombasa, Kisumu, Lagos") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = targetPinLabel,
            onValueChange = { targetPinLabel = it },
            label = { Text("Street / Estate Pin (optional)") },
            placeholder = { Text("e.g. Galana Road, Kilimani") },
            modifier = Modifier.fillMaxWidth(),
            supportingText = { Text("Matches viewers using approximate (~500m–1km) foreground area only — privacy & App Store safe.") }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("1 km", "3 km", "5 km", "10 km", "City").forEach { r ->
                FilterChip(
                    selected = targetRadius == r,
                    onClick = { targetRadius = r },
                    label = { Text(r) }
                )
            }
        }

        errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                scope.launch {
                    isCreating = true
                    errorMessage = null
                    try {
                        val now = currentTimeMillis()
                        val request = CreateSponsoredCampaignRequest(
                            contentType = SponsoredContentType.valueOf(contentType.uppercase()),
                            contentId = contentId,
                            campaignName = campaignName,
                            budget = budgetKr,
                            pricingModel = PricingModel.valueOf(pricingModel),
                            bidAmount = bidAmountKr,
                            startDate = now.toString(),
                            endDate = (now + 30L * 24 * 60 * 60 * 1000).toString(),
                            targeting = SponsoredTargeting(
                                ageMin = ageMin.toIntOrNull(),
                                ageMax = ageMax.toIntOrNull(),
                                gender = if (targetGender == "ALL") null else listOf(targetGender),
                                countries = targetCountries.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { null },
                                cities = listOf(targetCities, targetPinLabel)
                                    .flatMap { it.split(",") }
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .ifEmpty { null }
                            )
                        )
                        api.createCampaign(request)
                        onSuccess()
                    } catch (e: Exception) {
                        errorMessage = e.message ?: "Failed to create campaign"
                    } finally {
                        isCreating = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isCreating && campaignName.isNotBlank() && contentId.isNotBlank() && budgetFiat.isNotBlank() && bidAmountFiat.isNotBlank()
        ) {
            if (isCreating) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
            } else {
                Text("Promote Content")
            }
        }
    }
}

@Composable
private fun InfluencerCampaignForm(onSuccess: () -> Unit) {
    val viewModel: CreateCampaignViewModel = koinInject()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf("") }
    var requirements by remember { mutableStateOf("") }
    var deliverables by remember { mutableStateOf("") }
    var selectedTier by remember { mutableStateOf<InfluencerTier?>(null) }

    val createState by viewModel.createState.collectAsState()

    LaunchedEffect(createState) {
        if (createState is CreateCampaignState.Success) {
            onSuccess()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Campaign Title") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )

        OutlinedTextField(
            value = budget,
            onValueChange = { budget = it },
            label = { Text("Budget ($)") },
            modifier = Modifier.fillMaxWidth()
        )

        Text("Target Influencer Tier", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedTier == null,
                onClick = { selectedTier = null },
                label = { Text("ALL") }
            )
            InfluencerTier.entries.forEach { tier ->
                FilterChip(
                    selected = selectedTier == tier,
                    onClick = { selectedTier = tier },
                    label = { Text(tier.name) }
                )
            }
        }

        OutlinedTextField(
            value = requirements,
            onValueChange = { requirements = it },
            label = { Text("Requirements") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )

        OutlinedTextField(
            value = deliverables,
            onValueChange = { deliverables = it },
            label = { Text("Deliverables") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3
        )

        Button(
            onClick = {
                val now = currentTimeMillis()
                val startDate = now.toString()
                val endDate = (now + 30L * 24 * 60 * 60 * 1000).toString()

                viewModel.createCampaign(
                    title,
                    description,
                    SafeConversion.toDoubleOrDefaultWithValidation(budget, "campaignBudget", 0.0, defaultValue = 0.0) ?: 0.0,
                    selectedTier,
                    emptyList(),
                    requirements,
                    deliverables,
                    startDate,
                    endDate
                )
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = createState !is CreateCampaignState.Loading && title.isNotBlank() && budget.isNotBlank()
        ) {
            if (createState is CreateCampaignState.Loading) {
                CircularProgressIndicator(Modifier.size(24.dp))
            } else {
                Text("Create Campaign")
            }
        }

        if (createState is CreateCampaignState.Error) {
            Text(
                (createState as CreateCampaignState.Error).message,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
