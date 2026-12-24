package com.krietiva.feature.chat.presentation.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.compose.koinInject

@Serializable
private data class GroupLockSettingsDto(
    val is_locked: Boolean = false,
    val billing_type: String = "ONE_OFF",
    val billing_interval: String = "MONTHLY",
    val entry_fee_kr: Double = 0.0,
    val owner_currency: String = "KES",
    val owner_local_amount: Double = 0.0,
    val questions: List<String> = emptyList()
)

@Serializable
private data class SaveGroupLockPayload(
    val isLocked: Boolean,
    val billingType: String,
    val billingInterval: String,
    val entryFeeKr: Double,
    val ownerCurrency: String,
    val ownerLocalAmount: Double,
    val questions: List<String>
)

@Serializable
private data class JoinRequestItemDto(
    val id: String,
    val user_id: String,
    val paid_kr: Double = 0.0,
    val owner_credited_kr: Double = 0.0,
    val status: String = "PENDING"
)

@Serializable
private data class JoinRequestsResponseDto(
    val items: List<JoinRequestItemDto> = emptyList()
)

data class GroupLockSettingsScreen(val chatId: String) : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        val currencyProvider = koinInject<UserCurrencyProvider>()
        val scope = rememberCoroutineScope()
        val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

        var isLocked by remember { mutableStateOf(false) }
        var billingType by remember { mutableStateOf("ONE_OFF") }
        var billingInterval by remember { mutableStateOf("MONTHLY") }
        var localFeeInput by remember { mutableStateOf("0") }
        var questionsText by remember { mutableStateOf("") }
        var joinRequests by remember { mutableStateOf<List<JoinRequestItemDto>>(emptyList()) }
        var statusMsg by remember { mutableStateOf<String?>(null) }
        var isSaving by remember { mutableStateOf(false) }

        LaunchedEffect(chatId) {
            currencyProvider.start()
            try {
                val settingsText = httpClient.get("${ApiConstants.CHAT}/$chatId/lock-settings").bodyAsText()
                val dto = json.decodeFromString(GroupLockSettingsDto.serializer(), settingsText)
                isLocked = dto.is_locked
                billingType = dto.billing_type
                billingInterval = dto.billing_interval
                localFeeInput = if (dto.owner_local_amount > 0) dto.owner_local_amount.toString() else dto.entry_fee_kr.toString()
                questionsText = dto.questions.joinToString("\n")
            } catch (_: Exception) {}
            try {
                val reqText = httpClient.get("${ApiConstants.CHAT}/$chatId/join-requests").bodyAsText()
                joinRequests = json.decodeFromString(JoinRequestsResponseDto.serializer(), reqText).items
            } catch (_: Exception) {}
        }

        val localAmount = localFeeInput.toDoubleOrNull() ?: 0.0
        val convertedKr = currencyProvider.convertLocalToKr(localAmount)
        val platformFeeKr = convertedKr * 0.30
        val ownerNetKr = convertedKr - platformFeeKr

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Paid Lock & Join Form", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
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
                    Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Lock Group (Paid Entry)", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                Text("Platform retains 30% fee. 70% goes to your wallet (non-withdrawable Ad Wallet if Business).", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            }
                            Switch(checked = isLocked, onCheckedChange = { isLocked = it })
                        }
                    }
                }

                if (isLocked) {
                    item {
                        Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Billing Frequency", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = billingType == "ONE_OFF",
                                        onClick = { billingType = "ONE_OFF" },
                                        label = { Text("One-Off") }
                                    )
                                    FilterChip(
                                        selected = billingType == "RECURRING",
                                        onClick = { billingType = "RECURRING" },
                                        label = { Text("Recurring") }
                                    )
                                }
                                if (billingType == "RECURRING") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("WEEKLY", "MONTHLY", "QUARTERLY").forEach { iv ->
                                            FilterChip(
                                                selected = billingInterval == iv,
                                                onClick = { billingInterval = iv },
                                                label = { Text(iv.lowercase().replaceFirstChar { it.uppercase() }) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = localFeeInput,
                        onValueChange = { localFeeInput = it },
                        label = { Text("Entry Fee (${currencyProvider.currencyCode})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = {
                            Text("≈ ${KrCurrencyFormatter.formatKr(convertedKr)}  •  Fee (30%): ${KrCurrencyFormatter.formatKr(platformFeeKr)}  •  You get (70%): ${KrCurrencyFormatter.formatKr(ownerNetKr)}")
                        }
                    )
                }

                if (isLocked) {
                    item {
                        Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Billing Frequency", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = billingType == "ONE_OFF",
                                        onClick = { billingType = "ONE_OFF" },
                                        label = { Text("One-Off") }
                                    )
                                    FilterChip(
                                        selected = billingType == "RECURRING",
                                        onClick = { billingType = "RECURRING" },
                                        label = { Text("Recurring") }
                                    )
                                }
                                if (billingType == "RECURRING") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("WEEKLY", "MONTHLY", "QUARTERLY").forEach { iv ->
                                            FilterChip(
                                                selected = billingInterval == iv,
                                                onClick = { billingInterval = iv },
                                                label = { Text(iv.lowercase().replaceFirstChar { it.uppercase() }) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = questionsText,
                        onValueChange = { questionsText = it },
                        label = { Text("Join Questions (one per line)") },
                        placeholder = { Text("Why do you want to join?\nWhat is your niche?") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Button(
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        onClick = {
                            scope.launch {
                                isSaving = true
                                statusMsg = null
                                try {
                                    val questions = questionsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                                    httpClient.put("${ApiConstants.CHAT}/$chatId/lock-settings") {
                                        contentType(ContentType.Application.Json)
                                        setBody(
                                            SaveGroupLockPayload(
                                                isLocked = isLocked,
                                                billingType = billingType,
                                                billingInterval = billingInterval,
                                                entryFeeKr = convertedKr,
                                                ownerCurrency = currencyProvider.currencyCode,
                                                ownerLocalAmount = localAmount,
                                                questions = questions
                                            )
                                        )
                                    }
                                    statusMsg = "Group lock settings saved."
                                } catch (e: Exception) {
                                    statusMsg = e.message ?: "Failed to save settings"
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    ) {
                        Text(if (isSaving) "Saving..." else "Save Lock Settings", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }

                statusMsg?.let { msg ->
                    item { Text(msg, color = KrietivaColors.Primary, fontSize = 13.sp) }
                }

                item {
                    Text("Pending Join Requests (${joinRequests.size})", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface, modifier = Modifier.padding(top = 8.dp))
                }

                items(joinRequests, key = { it.id }) { req ->
                    Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("User: ${req.user_id.take(10)}…  •  Status: ${req.status}", fontWeight = FontWeight.SemiBold, color = KrietivaColors.OnSurface)
                            Text("Paid: ${KrCurrencyFormatter.formatKr(req.paid_kr)}  •  Net to owner: ${KrCurrencyFormatter.formatKr(req.owner_credited_kr)}", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            if (req.status == "PENDING") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        scope.launch {
                                            try {
                                                httpClient.post("${ApiConstants.CHAT}/$chatId/join-requests/${req.id}/review") {
                                                    contentType(ContentType.Application.Json)
                                                    setBody(mapOf("decision" to "APPROVED"))
                                                }
                                                joinRequests = joinRequests.map { if (it.id == req.id) it.copy(status = "APPROVED") else it }
                                            } catch (e: Exception) {
                                                statusMsg = e.message
                                            }
                                        }
                                    }) { Text("Approve", color = Color.Black) }
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            try {
                                                httpClient.post("${ApiConstants.CHAT}/$chatId/join-requests/${req.id}/review") {
                                                    contentType(ContentType.Application.Json)
                                                    setBody(mapOf("decision" to "DECLINED"))
                                                }
                                                joinRequests = joinRequests.map { if (it.id == req.id) it.copy(status = "DECLINED") else it }
                                            } catch (e: Exception) {
                                                statusMsg = e.message
                                            }
                                        }
                                    }) { Text("Decline") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
