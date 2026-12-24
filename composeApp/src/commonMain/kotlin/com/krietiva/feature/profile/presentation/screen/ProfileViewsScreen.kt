package com.krietiva.feature.profile.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import com.krietiva.com.core.network.ApiConstants
import com.krietiva.com.core.theme.KrietivaColors
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

@Serializable
private data class ProfileViewItemDto(
    val viewerId: String,
    val username: String,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val isVerified: Boolean = false,
    val viewedAt: String
)

@Serializable
private data class ProfileViewsResponseDto(
    val totalViews: Int = 0,
    val items: List<ProfileViewItemDto> = emptyList()
)

class ProfileViewsScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val httpClient = koinInject<HttpClient>()
        var isLoading by remember { mutableStateOf(true) }
        var totalViews by remember { mutableStateOf(0) }
        var views by remember { mutableStateOf<List<ProfileViewItemDto>>(emptyList()) }
        var error by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            isLoading = true
            try {
                val res = httpClient.get("${ApiConstants.USERS_ME}/profile-views").body<ProfileViewsResponseDto>()
                totalViews = res.totalViews
                views = res.items
            } catch (e: Exception) {
                error = e.message ?: "Failed to load profile views"
            } finally {
                isLoading = false
            }
        }

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Profile Views ($totalViews)", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_arrow_back), contentDescription = "Back")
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
            when {
                isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = KrietivaColors.Primary)
                }
                error != null -> Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(error!!, color = KrietivaColors.Error, textAlign = TextAlign.Center)
                }
                views.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(20.dp), color = KrietivaColors.SurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("👁️", fontSize = 40.sp)
                            Text("No Profile Views Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                            Text("When users visit your profile, they will appear here automatically.", style = MaterialTheme.typography.bodyMedium, color = KrietivaColors.OnSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(views) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = KrietivaColors.SurfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable { navigator.push(UserProfileScreen(item.viewerId)) }
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (item.avatarUrl != null) {
                                    AsyncImage(model = item.avatarUrl, contentDescription = null, modifier = Modifier.size(44.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                                } else {
                                    Box(Modifier.size(44.dp).clip(CircleShape).background(KrietivaColors.PrimaryContainer), contentAlignment = Alignment.Center) {
                                        Text(item.username.firstOrNull()?.uppercase() ?: "?", fontWeight = FontWeight.Bold, color = KrietivaColors.OnPrimaryContainer)
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(item.displayName ?: item.username, fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurface)
                                    Text("@${item.username}", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                                }
                                Text(item.viewedAt.take(10), fontSize = 11.sp, color = KrietivaColors.OnSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
