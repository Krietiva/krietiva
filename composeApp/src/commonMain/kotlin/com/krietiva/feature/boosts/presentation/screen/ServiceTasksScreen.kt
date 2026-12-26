package com.krietiva.feature.boosts.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
private data class ServiceTaskDto(
    val id: String,
    val creatorId: String = "",
    val creatorName: String = "Creator",
    val creatorUsername: String = "",
    val title: String,
    val description: String,
    val category: String = "Events",
    val priceKr: Double = 0.0,
    val location: String = "Remote / Any"
)

@Serializable
private data class ServiceTasksResponseDto(
    val items: List<ServiceTaskDto> = emptyList()
)

@Serializable
private data class CreateServiceTaskPayload(
    val title: String,
    val description: String,
    val category: String,
    val priceKr: Double,
    val location: String
)

class ServiceTasksScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        val currencyProvider = koinInject<UserCurrencyProvider>()
        val scope = rememberCoroutineScope()
        val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

        var tasks by remember { mutableStateOf<List<ServiceTaskDto>>(emptyList()) }
        var isLoading by remember { mutableStateOf(true) }
        var message by remember { mutableStateOf<String?>(null) }
        var showCreateDialog by remember { mutableStateOf(false) }

        suspend fun loadTasks() {
            isLoading = true
            try {
                val text = httpClient.get(ApiConstants.SERVICE_TASKS).bodyAsText()
                tasks = json.decodeFromString(ServiceTasksResponseDto.serializer(), text).items
            } catch (e: Exception) {
                message = e.message ?: "Unable to load tasks"
            } finally {
                isLoading = false
            }
        }

        LaunchedEffect(Unit) {
            currencyProvider.start()
            loadTasks()
        }

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Service Tasks", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_arrow_back), "Back")
                        }
                    },
                    actions = {
                        TextButton(onClick = { showCreateDialog = true }) {
                            Text("+ Post Task", color = KrietivaColors.Primary, fontWeight = FontWeight.Bold)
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
                message?.let { msg -> item { Text(msg, color = KrietivaColors.Primary, fontSize = 13.sp) } }

                if (isLoading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = KrietivaColors.Primary)
                        }
                    }
                } else if (tasks.isEmpty()) {
                    item {
                        Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("No service tasks yet", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                Spacer(Modifier.height(6.dp))
                                Text("Post what you can do — singing at weddings, DJing, birthday shoutouts, editing — and get hired in Kr.", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(tasks, key = { it.id }) { task ->
                        val localPrice = currencyProvider.krToFiat(task.priceKr)
                        Surface(
                            color = KrietivaColors.SurfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    navigator.push(ServiceTaskDetailScreen(task))
                                }
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Column(Modifier.weight(1f)) {
                                        Text(task.title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = KrietivaColors.OnSurface)
                                        Text("by ${task.creatorName} • ${task.category} • ${task.location}", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(KrCurrencyFormatter.formatKr(task.priceKr), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = KrietivaColors.Primary)
                                        Text(
                                            "≈ ${currencyProvider.currencyCode} ${localPrice.toInt()}",
                                            fontSize = 11.sp,
                                            color = KrietivaColors.OnSurfaceVariant
                                        )
                                    }
                                }
                                Text(task.description, fontSize = 13.sp, color = KrietivaColors.OnSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (showCreateDialog) {
            var title by remember { mutableStateOf("") }
            var description by remember { mutableStateOf("") }
            var category by remember { mutableStateOf("Events") }
            var location by remember { mutableStateOf("Remote / Any") }
            var priceKrInput by remember { mutableStateOf("") }
            var isPosting by remember { mutableStateOf(false) }

            val priceKr = priceKrInput.toDoubleOrNull() ?: 0.0
            val localEquiv = currencyProvider.krToFiat(priceKr)

            AlertDialog(
                onDismissRequest = { if (!isPosting) showCreateDialog = false },
                title = { Text("Post What You Can Do") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title") }, placeholder = { Text("e.g. I can sing at weddings") }, singleLine = true)
                        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2)
                        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category (Events, DJ, Music...)") }, singleLine = true)
                        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, singleLine = true)
                        OutlinedTextField(
                            value = priceKrInput,
                            onValueChange = { priceKrInput = it },
                            label = { Text("Charge Amount (Kr)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            supportingText = {
                                Text("≈ ${currencyProvider.currencyCode} ${localEquiv.toInt()} (live conversion)")
                            }
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isPosting && title.isNotBlank() && description.isNotBlank() && priceKr > 0,
                        onClick = {
                            scope.launch {
                                isPosting = true
                                try {
                                    httpClient.post(ApiConstants.SERVICE_TASKS) {
                                        contentType(ContentType.Application.Json)
                                        setBody(
                                            CreateServiceTaskPayload(
                                                title = title.trim(),
                                                description = description.trim(),
                                                category = category.trim().ifBlank { "Events" },
                                                priceKr = priceKr,
                                                location = location.trim().ifBlank { "Remote / Any" }
                                            )
                                        )
                                    }
                                    showCreateDialog = false
                                    message = "Service task published!"
                                    loadTasks()
                                } catch (e: Exception) {
                                    message = e.message ?: "Failed to post task"
                                } finally {
                                    isPosting = false
                                }
                            }
                        }
                    ) { Text(if (isPosting) "Posting..." else "Publish", color = Color.Black, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

private class ServiceTaskDetailScreen(private val task: ServiceTaskDto) : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        val currencyProvider = koinInject<UserCurrencyProvider>()
        val scope = rememberCoroutineScope()
        val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

        var notes by remember { mutableStateOf("") }
        var isBusy by remember { mutableStateOf(false) }
        var statusMessage by remember { mutableStateOf<String?>(null) }
        var isError by remember { mutableStateOf(false) }

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Task Details", fontWeight = FontWeight.Bold) },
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(task.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                        Text("Creator: ${task.creatorName} (@${task.creatorUsername})", fontSize = 13.sp, color = KrietivaColors.OnSurfaceVariant)
                        Text("Category: ${task.category}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = KrietivaColors.OnSurface)
                        Text("Location: ${task.location}", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = KrietivaColors.OnSurface)
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        Text(task.description, fontSize = 14.sp, color = KrietivaColors.OnSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Charge Amount: ${KrCurrencyFormatter.formatKr(task.priceKr)}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = KrietivaColors.Primary
                        )
                        Text(
                            "≈ ${currencyProvider.currencyCode} ${currencyProvider.krToFiat(task.priceKr).toInt()}",
                            fontSize = 12.sp,
                            color = KrietivaColors.OnSurfaceVariant
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it; isError = false; statusMessage = null },
                    label = { Text("Details / Brief for Creator *") },
                    placeholder = { Text("Describe the event, date, venue, deliverables...") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    isError = isError && notes.isBlank()
                )

                Text(
                    "Sending a request opens a dedicated Task Brief chat inside Gigs & Deals (separate from social DMs). No funds are deducted until the creator accepts.",
                    fontSize = 12.sp,
                    color = KrietivaColors.OnSurfaceVariant
                )

                statusMessage?.let { msg ->
                    Text(msg, color = if (isError) KrietivaColors.Error else KrietivaColors.Primary, fontSize = 13.sp)
                }

                Button(
                    enabled = !isBusy,
                    onClick = {
                        if (notes.isBlank()) {
                            isError = true
                            statusMessage = "Please enter details / brief for the creator before requesting."
                            return@Button
                        }
                        scope.launch {
                            isBusy = true
                            isError = false
                            try {
                                val reqBody = "{\"notes\":${kotlinx.serialization.json.JsonPrimitive(notes.trim())}}"
                                val resp = httpClient.post("${ApiConstants.SERVICE_TASKS}/${task.id}/request") {
                                    contentType(ContentType.Application.Json)
                                    setBody(reqBody)
                                }
                                val text = resp.bodyAsText()
                                val obj = json.parseToJsonElement(text) as? kotlinx.serialization.json.JsonObject
                                val chatId = (obj?.get("chatId") as? kotlinx.serialization.json.JsonPrimitive)?.content
                                if (!chatId.isNullOrBlank()) {
                                    navigator.push(
                                        com.krietiva.feature.chat.presentation.room.ChatRoomScreen(
                                            chatId = chatId,
                                            chatTitle = "[Task] ${task.title}"
                                        )
                                    )
                                } else {
                                    isError = true
                                    statusMessage = (obj?.get("error") as? kotlinx.serialization.json.JsonPrimitive)?.content
                                        ?: "Failed to send request."
                                }
                            } catch (e: Exception) {
                                isError = true
                                statusMessage = e.message ?: "Failed to send request."
                            } finally {
                                isBusy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KrietivaColors.Primary)
                ) {
                    Text(if (isBusy) "Sending..." else "Request Task", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
