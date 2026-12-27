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
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

@Serializable
private data class UserSettingsDto(
    val pushNotifications: Boolean = true,
    val autoplayVideos: Boolean = true,
    val dataSaver: Boolean = false,
    val accountType: String = "CREATOR",
    val isAdmin: Boolean = false
)

@Serializable
private data class UpdateSettingsPayload(
    val pushNotifications: Boolean? = null,
    val autoplayVideos: Boolean? = null,
    val dataSaver: Boolean? = null,
    val accountType: String? = null
)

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
        var accountType by remember { mutableStateOf("CREATOR") }
        var isAdmin by remember { mutableStateOf(false) }
        var showDeleteConfirm by remember { mutableStateOf(false) }
        var showChangePasswordDialog by remember { mutableStateOf(false) }
        var isDeleting by remember { mutableStateOf(false) }
        var statusMessage by remember { mutableStateOf<String?>(null) }

        fun persistSettings(payload: UpdateSettingsPayload) {
            scope.launch {
                try {
                    val saved = httpClient.patch("${ApiConstants.USERS_ME}/settings") {
                        contentType(ContentType.Application.Json)
                        setBody(payload)
                    }.body<UserSettingsDto>()
                    notificationsEnabled = saved.pushNotifications
                    autoplayVideos = saved.autoplayVideos
                    dataSaverMode = saved.dataSaver
                    accountType = saved.accountType
                    statusMessage = "Settings saved"
                } catch (e: Exception) {
                    statusMessage = e.message ?: "Failed to save settings"
                }
            }
        }

        LaunchedEffect(Unit) {
            try {
                val loaded = httpClient.get("${ApiConstants.USERS_ME}/settings").body<UserSettingsDto>()
                notificationsEnabled = loaded.pushNotifications
                autoplayVideos = loaded.autoplayVideos
                dataSaverMode = loaded.dataSaver
                accountType = loaded.accountType
                isAdmin = loaded.isAdmin
            } catch (_: Exception) {
            }
        }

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
                Text("Appearance", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    val currentTheme by com.krietiva.com.core.theme.ThemeModeController.themeMode.collectAsState()
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Theme: ${currentTheme.label}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.krietiva.com.core.theme.ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = currentTheme == mode,
                                    onClick = { com.krietiva.com.core.theme.ThemeModeController.setThemeMode(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }

                Text("Account Mode", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Surface(shape = RoundedCornerShape(14.dp), color = KrietivaColors.SurfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isAdmin) "Admin Mode (Full Access)" else if (accountType == "BUSINESS") "Brand / Business Mode" else "Creator Mode",
                            fontWeight = FontWeight.Bold,
                            color = KrietivaColors.Primary
                        )
                        Text(
                            text = if (accountType == "BUSINESS") "Can create & judge Challenges, Gigs, and Campaigns." else "Can create & judge Challenges, join Gigs & Campaigns. Switch to Brand Mode to launch Gigs or Campaigns.",
                            fontSize = 12.sp,
                            color = KrietivaColors.OnSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = accountType == "CREATOR",
                                onClick = {
                                    accountType = "CREATOR"
                                    persistSettings(UpdateSettingsPayload(accountType = "CREATOR"))
                                },
                                label = { Text("Creator") }
                            )
                            FilterChip(
                                selected = accountType == "BUSINESS",
                                onClick = {
                                    accountType = "BUSINESS"
                                    persistSettings(UpdateSettingsPayload(accountType = "BUSINESS"))
                                },
                                label = { Text("Brand / Business") }
                            )
                        }
                    }
                }

                Text("Preferences", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurfaceVariant, fontSize = 13.sp)

                SettingToggleRow(
                    title = "Push Notifications",
                    subtitle = "Receive likes, comments, and message alerts",
                    checked = notificationsEnabled,
                    onCheckedChange = {
                        notificationsEnabled = it
                        persistSettings(UpdateSettingsPayload(pushNotifications = it))
                    }
                )
                SettingToggleRow(
                    title = "Autoplay Videos",
                    subtitle = "Automatically play shorts and challenge videos",
                    checked = autoplayVideos,
                    onCheckedChange = {
                        autoplayVideos = it
                        persistSettings(UpdateSettingsPayload(autoplayVideos = it))
                    }
                )
                SettingToggleRow(
                    title = "Data Saver",
                    subtitle = "Reduce video bandwidth on mobile data",
                    checked = dataSaverMode,
                    onCheckedChange = {
                        dataSaverMode = it
                        persistSettings(UpdateSettingsPayload(dataSaver = it))
                    }
                )

                Spacer(Modifier.height(8.dp))
                Text("Account", fontWeight = FontWeight.Bold, color = KrietivaColors.OnSurfaceVariant, fontSize = 13.sp)

                if (accountType != "BUSINESS") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = KrietivaColors.SurfaceVariant,
                        modifier = Modifier.fillMaxWidth().clickable {
                            navigator.push(com.krietiva.feature.chat.presentation.settings.ChatLockSettingsScreen())
                        }
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Lock My Chat (Kr)", fontWeight = FontWeight.SemiBold, color = KrietivaColors.OnSurface)
                            Text("Charge Kr to unlock direct chat (day/week/month/quarter/year)", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
                        }
                    }
                }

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
                    color = KrietivaColors.SurfaceVariant,
                    modifier = Modifier.fillMaxWidth().clickable { showChangePasswordDialog = true }
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Change Password", fontWeight = FontWeight.SemiBold, color = KrietivaColors.OnSurface)
                        Text("Update your account password (Creator & Business)", fontSize = 12.sp, color = KrietivaColors.OnSurfaceVariant)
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
                    Text(statusMessage!!, color = KrietivaColors.Primary, fontSize = 13.sp)
                }
            }
        }

        if (showChangePasswordDialog) {
            var currentPassword by remember { mutableStateOf("") }
            var newPassword by remember { mutableStateOf("") }
            var confirmPassword by remember { mutableStateOf("") }
            var pwError by remember { mutableStateOf<String?>(null) }
            var isUpdatingPw by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { if (!isUpdatingPw) showChangePasswordDialog = false },
                title = { Text("Change Password") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = currentPassword,
                            onValueChange = { currentPassword = it },
                            label = { Text("Current Password") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                        )
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = { Text("New Password (min 8 chars)") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            label = { Text("Confirm New Password") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                        )
                        if (pwError != null) {
                            Text(pwError!!, color = KrietivaColors.Error, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isUpdatingPw,
                        onClick = {
                            if (currentPassword.isBlank() || newPassword.length < 8) {
                                pwError = "Enter current password and a new password of at least 8 characters."
                                return@Button
                            }
                            if (newPassword != confirmPassword) {
                                pwError = "New passwords do not match."
                                return@Button
                            }
                            isUpdatingPw = true
                            pwError = null
                            scope.launch {
                                try {
                                    val resp = httpClient.post("${ApiConstants.BASE_URL}${ApiConstants.API_VERSION}/auth/change-password") {
                                        contentType(ContentType.Application.Json)
                                        setBody(mapOf("currentPassword" to currentPassword, "newPassword" to newPassword))
                                    }
                                    if (resp.status.isSuccess()) {
                                        statusMessage = "Password changed successfully"
                                        showChangePasswordDialog = false
                                    } else {
                                        pwError = resp.bodyAsText().ifBlank { "Failed to change password" }
                                    }
                                } catch (e: Exception) {
                                    pwError = e.message ?: "Failed to change password"
                                } finally {
                                    isUpdatingPw = false
                                }
                            }
                        }
                    ) { Text(if (isUpdatingPw) "Saving…" else "Update") }
                },
                dismissButton = {
                    TextButton(enabled = !isUpdatingPw, onClick = { showChangePasswordDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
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
