package com.krietiva.feature.profile.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.krietiva.feature.boosts.presentation.screen.BoostsScreen
import com.krietiva.feature.boosts.presentation.screen.CreateModeWizardScreen
import com.krietiva.feature.boosts.presentation.screen.CreationMode
import com.krietiva.feature.boosts.presentation.screen.JudgingPortalScreen
import com.krietiva.feature.contests.presentation.screen.ContestFeedScreen
import com.krietiva.feature.marketplace.presentation.screen.MarketplaceHomeScreen
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

class AdminDashboardScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        val json = remember { Json { ignoreUnknownKeys = true; isLenient = true } }

        var isLoading by remember { mutableStateOf(true) }
        var statusText by remember { mutableStateOf<String?>(null) }
        var overview by remember { mutableStateOf<JsonObject?>(null) }
        var modulesOverview by remember { mutableStateOf<JsonObject?>(null) }

        LaunchedEffect(Unit) {
            isLoading = true
            try {
                val body = httpClient.get("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/rar/dashboard").bodyAsText()
                overview = json.decodeFromString(JsonObject.serializer(), body)
            } catch (e: Exception) {
                statusText = e.message ?: "Unable to load admin overview"
            }
            try {
                val modBody = httpClient.get("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/rar/platform-modules").bodyAsText()
                modulesOverview = json.decodeFromString(JsonObject.serializer(), modBody)
            } catch (_: Exception) {}
            isLoading = false
        }

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Super Admin Dashboard", fontWeight = FontWeight.Bold) },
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
                    Surface(
                        color = KrietivaColors.PrimaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("SUPER_ADMIN Privileges Active", fontWeight = FontWeight.Bold, color = KrietivaColors.OnPrimaryContainer)
                            Text("Full access to Challenges, Gigs, Campaigns, Judging Portal, zero-balance creation, moderation, and platform oversight.", fontSize = 12.sp, color = KrietivaColors.OnPrimaryContainer.copy(alpha = 0.85f))
                        }
                    }
                }

                if (isLoading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = KrietivaColors.Primary)
                        }
                    }
                } else {
                    statusText?.let { msg ->
                        item { Text(msg, color = KrietivaColors.Error, fontSize = 13.sp) }
                    }
                    overview?.let { data ->
                        item {
                            Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Platform Metrics (RembrandtRAR)", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                    data.entries.take(8).forEach { (k, v) ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(k.replace("_", " ").replaceFirstChar { it.uppercase() }, fontSize = 13.sp, color = KrietivaColors.OnSurfaceVariant)
                                            Text(v.toString().trim('"'), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = KrietivaColors.Primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    modulesOverview?.let { mod ->
                        item {
                            Surface(color = KrietivaColors.SurfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Challenges, Gigs, Locked Groups & Dual Wallets", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                    mod.entries.forEach { (k, v) ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(k.replace(Regex("([A-Z])"), " $1").trim().replaceFirstChar { it.uppercase() }, fontSize = 13.sp, color = KrietivaColors.OnSurfaceVariant)
                                            Text(v.toString().trim('"'), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = KrietivaColors.Primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Admin Controls", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface, modifier = Modifier.padding(top = 8.dp))
                }
                item {
                    AdminActionButton("Open Judging Portal (All Modules)") { navigator.push(JudgingPortalScreen()) }
                }
                item {
                    AdminActionButton("Launch Challenge / Gig / Campaign (Kr. 0 Bypass)") {
                        navigator.push(CreateModeWizardScreen(CreationMode.CAMPAIGN))
                    }
                }
                item {
                    AdminActionButton("Manage Challenges") { navigator.push(ContestFeedScreen()) }
                }
                item {
                    AdminActionButton("Manage Gigs (Pay-Per-View)") { navigator.push(BoostsScreen()) }
                }
                item {
                    AdminActionButton("Manage Campaigns (Custom UGC)") { navigator.push(MarketplaceHomeScreen()) }
                }
            }
        }
    }

    @Composable
    private fun AdminActionButton(label: String, onClick: () -> Unit) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = KrietivaColors.SurfaceVariant, contentColor = KrietivaColors.OnSurface)
        ) {
            Text(label, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }
}
