package com.krietiva.feature.profile.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.krietiva.feature.auth.domain.repository.AuthRepository
import com.krietiva.feature.auth.presentation.screen.LoginScreen
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

class SettingsScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var rootNavigator = navigator
        while (rootNavigator.parent != null) {
            rootNavigator = rootNavigator.parent!!
        }

        val httpClient = koinInject<HttpClient>()
        val authRepository = koinInject<AuthRepository>()
        val scope = rememberCoroutineScope()

        var notificationsEnabled by remember { mutableStateOf(true) }
        var autoplayVideos by remember { mutableStateOf(true) }
        var dataSaverMode by remember { mutableStateOf(false) }
        var showDeleteConfirm by remember { mutableStateOf(false) }
        var isDeleting by remember { mutableStateOf(false) }
        var statusMessage by remember { mutableStateOf<String?>(null) }

        Scaffold(
            containerColor = KrietivaColors.Background,
            topBar = {
                TopAppBar(
                    title = { Text("Settings", fontWeight = FontWeight.Bold) },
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Preferences", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurfaceVariant, fontSize = 13.sp)

                SettingToggleRow(
                    title = "Push Notifications",
                    subtitle = "Receive likes, comments, and message alerts",
                    checked = notificationsEnabled,
                    onCheckedChange = { notificationsEnabled = it }
                )
                SettingToggleRow(
                    title = "Autoplay Videos",
                    subtitle = "Automatically play shorts and contest videos",
                    checked = autoplayVideos,
                    onCheckedChange = { autoplayVideos = it }
                )
                SettingToggleRow(
                    title = "Data Saver",
                    subtitle = "Reduce video bandwidth on mobile data",
                    checked = dataSaverMode,
                    onCheckedChange = { dataSaverMode = it }
                )

                Spacer(Modifier.height(8.dp))
                Text("Account", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurfaceVariant, fontSize = 13.sp)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = KrietivaColors.SurfaceVariant,
                    modifier = Modifier.fillMaxWidth().clickable { navigator.push(EditProfileScreen()) }
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Edit Profile", fontWeight = FontWeight.SemiBold, color = KrietivaColors.OnSurface)
                        Text("Update your bio, avatar, and banner", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF3A1616),
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !isDeleting) { showDeleteConfirm = true }
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Delete Account", fontWeight = FontWeight.Bold, color = Color(0xFFFF6B6B))
                        Text(
                            "Permanently delete your account and all data from the backend",
                            fontSize = 12.sp,
                            color = Color(0xFFFFB3B3)
                        )
                    }
                }

                if (statusMessage != null) {
                    Text(statusMessage!!, color = KrietivaColors.Error, fontSize = 13.sp)
                }
            }
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { if (!isDeleting) showDeleteConfirm = false },
                title = { Text("Delete Account?") },
                text = { Text("This action is permanent and cannot be undone. Your profile and all associated data will be deleted from the server.") },
                confirmButton = {
                    Button(
                        enabled = !isDeleting,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                        onClick = {
                            scope.launch {
                                isDeleting = true
                                statusMessage = null
                                try {
                                    httpClient.delete(ApiConstants.USERS_ME)
                                    authRepository.logout()
                                    showDeleteConfirm = false
                                    rootNavigator.replaceAll(LoginScreen())
                                } catch (e: Exception) {
                                    statusMessage = e.message ?: "Failed to delete account. Please try again."
                                    isDeleting = false
                                    showDeleteConfirm = false
                                }
                            }
                        }
                    ) {
                        if (isDeleting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Delete Permanently", color = Color.White)
                        }
                    }
                },
                dismissButton = {
                    TextButton(enabled = !isDeleting, onClick = { showDeleteConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = KrietivaColors.SurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, color = KrietivaColors.OnSurface)
                Text(subtitle, fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
