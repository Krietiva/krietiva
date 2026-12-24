package com.krietiva.feature.chat.presentation.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
private data class ChatLockDto(
    val is_locked: Boolean = false,
    val lock_amount_kr: Double = 0.0,
    val duration: String = "MONTH",
    val applies_to: String = "ALL_USERS",
    val target_user_id: String? = null,
    val target_account_type: String = "ALL"
)

@Serializable
private data class SaveChatLockPayload(
    val isLocked: Boolean,
    val lockAmountKr: Double,
    val duration: String,
    val appliesTo: String,
    val targetUserId: String? = null,
    val targetAccountType: String
)

class ChatLockSettingsScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        val currencyProvider = koinInject<UserCurrencyProvider>()
        val scope = rememberCoroutineScope()
        val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

        var isLocked by remember { mutableStateOf(false) }
        var amountKrInput by remember { mutableStateOf("0") }
        var duration by remember { mutableStateOf("MONTH") }
        var appliesTo by remember { mutableStateOf("ALL_USERS") }
        var targetUserId by remember { mutableStateOf("") }
        var targetAccountType by remember { mutableStateOf("ALL") }
        var statusMsg by remember { mutableStateOf<String?>(null) }
        var isSaving by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            currencyProvider.start()
            try {
                val text = httpClient.get("${ApiConstants.CHAT}/lock-settings").bodyAsText()
                val dto = json.decodeFromString(ChatLockDto.serializer(), text)
                isLocked = dto.is_locked
                amountKrInput = if (dto.lock_amount_kr > 0) dto.lock_amount_kr.toString() else "0"
                duration = dto.duration
                appliesTo = dto.applies_to
                targetUserId = dto.target_user_id.orEmpty()
                targetAccountType = dto.target_account_type
            } catch (_: Exception) {}
        }

        val amountKr = amountKrInput.toDoubleOrNull() ?: 0.0
        val localEquiv = currencyProvider.krToFiat(amountKr)

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Lock My Chat (Kr)", fontWeight = FontWeight.Bold) },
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
                                Text("Require Kr to Chat Me", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                Text("Others must pay your Kr lock fee to unlock a direct chat with you.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            }
                            Switch(checked = isLocked, onCheckedChange = { isLocked = it })
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = amountKrInput,
                        onValueChange = { amountKrInput = it },
                        label = { Text("Chat Lock Amount (Kr)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = {
                            Text("${KrCurrencyFormatter.formatKr(amountKr)}  ≈  ${currencyProvider.currencyCode} ${localEquiv.toInt()} (live conversion)")
                        }
                    )
                }

                item {
                    Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Unlock Duration", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("DAY", "WEEK", "MONTH").forEach { d ->
                                    FilterChip(selected = duration == d, onClick = { duration = d }, label = { Text(d.lowercase().replaceFirstChar { it.uppercase() }) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("QUARTERLY", "YEAR").forEach { d ->
                                    FilterChip(selected = duration == d, onClick = { duration = d }, label = { Text(d.lowercase().replaceFirstChar { it.uppercase() }) })
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Applies To", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = appliesTo == "ALL_USERS", onClick = { appliesTo = "ALL_USERS" }, label = { Text("All Users") })
                                FilterChip(selected = appliesTo == "ONE_USER", onClick = { appliesTo = "ONE_USER" }, label = { Text("One User") })
                            }
                            if (appliesTo == "ONE_USER") {
                                OutlinedTextField(
                                    value = targetUserId,
                                    onValueChange = { targetUserId = it },
                                    label = { Text("Target User ID") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                item {
                    Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Target Account Type", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("ALL", "CREATOR", "BUSINESS").forEach { t ->
                                    FilterChip(selected = targetAccountType == t, onClick = { targetAccountType = t }, label = { Text(t.lowercase().replaceFirstChar { it.uppercase() }) })
                                }
                            }
                        }
                    }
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
                                    httpClient.put("${ApiConstants.CHAT}/lock-settings") {
                                        contentType(ContentType.Application.Json)
                                        setBody(
                                            SaveChatLockPayload(
                                                isLocked = isLocked,
                                                lockAmountKr = amountKr,
                                                duration = duration,
                                                appliesTo = appliesTo,
                                                targetUserId = targetUserId.ifBlank { null },
                                                targetAccountType = targetAccountType
                                            )
                                        )
                                    }
                                    statusMsg = "Chat lock settings saved."
                                } catch (e: Exception) {
                                    statusMsg = e.message ?: "Failed to save chat lock settings"
                                } finally {
                                    isSaving = false
                                }
                            }
                        }
                    ) { Text(if (isSaving) "Saving..." else "Save Chat Lock", color = Color.Black, fontWeight = FontWeight.Bold) }
                }

                statusMsg?.let { msg -> item { Text(msg, color = KrietivaColors.Primary, fontSize = 13.sp) } }
            }
        }
    }
}
