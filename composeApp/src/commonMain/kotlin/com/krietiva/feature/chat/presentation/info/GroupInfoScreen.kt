package com.krietiva.feature.chat.presentation.info

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import com.krietiva.feature.chat.domain.model.Chat
import com.krietiva.feature.chat.domain.model.ChatParticipant
import org.jetbrains.compose.resources.painterResource
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.*
import org.koin.core.parameter.parametersOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.contentType

class GroupInfoScreen(private val chatId: String) : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<GroupInfoViewModel> { parametersOf(chatId) }
        val state by viewModel.state.collectAsState()
        val tokenManager = org.koin.compose.koinInject<com.krietiva.com.core.security.TokenManager>()
        val httpClientForMod = org.koin.compose.koinInject<io.ktor.client.HttpClient>()
        val uploadApi = org.koin.compose.koinInject<com.krietiva.com.core.upload.UploadApi>()
        val scopeForMod = rememberCoroutineScope()
        val groupImagePicker = remember { com.krietiva.com.core.util.ImagePicker() }
        var currentUserId by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            currentUserId = tokenManager.getUserId()
        }
        
        var showEditDialog by remember { mutableStateOf(false) }
        var showDeleteDialog by remember { mutableStateOf(false) }
        var showLeaveDialog by remember { mutableStateOf(false) }
        var showReportDialog by remember { mutableStateOf(false) }
        var modDialogTarget by remember { mutableStateOf<Pair<ChatParticipant, String>?>(null) }
        
        val snackbarHostState = remember { SnackbarHostState() }
        groupImagePicker.registerPicker { imageBytes ->
            scopeForMod.launch {
                try {
                    val tempFile = com.krietiva.com.core.util.FileStreamer.saveTempFile(imageBytes, "group_info_photo.jpg")
                    when (val uploaded = uploadApi.uploadImage(tempFile, com.krietiva.com.core.upload.CloudinaryFolders.CHAT_GROUP_AVATAR_IMAGES)) {
                        is com.krietiva.com.core.network.NetworkResult.Success -> {
                            httpClientForMod.put("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId") {
                                contentType(io.ktor.http.ContentType.Application.Json)
                                setBody(mapOf("avatarUrl" to uploaded.data))
                            }
                            snackbarHostState.showSnackbar("Group photo updated")
                            viewModel.loadGroupInfo()
                        }
                        is com.krietiva.com.core.network.NetworkResult.Error -> {
                            snackbarHostState.showSnackbar(uploaded.message)
                        }
                        else -> {}
                    }
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar(e.message ?: "Failed to update group photo")
                }
            }
        }
        LaunchedEffect(state.error, state.successMessage) {
            val msg = state.successMessage ?: state.error
            if (msg != null) {
                snackbarHostState.showSnackbar(msg)
                viewModel.clearMessages()
            }
        }
        
        LaunchedEffect(state.deleteSuccess) {
            if (state.deleteSuccess) {
                navigator.popUntilRoot()
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text("Group Info", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_arrow_back), contentDescription = "Back")
                        }
                    },
                    actions = {
                        val isCreator = state.chat?.participants?.find { it.userId == currentUserId }?.role == "admin"
                        if (isCreator) {
                            IconButton(onClick = { navigator.push(com.krietiva.feature.chat.presentation.settings.GroupSettingsScreen(chatId)) }) {
                                Icon(Icons.Default.Settings, contentDescription = "Group Settings")
                            }
                            IconButton(onClick = { showEditDialog = true }) {
                                Icon(painterResource(Res.drawable.ic_edit), contentDescription = "Edit")
                            }
                            IconButton(onClick = { showDeleteDialog = true }) {
                                Icon(painterResource(Res.drawable.ic_delete), contentDescription = "Delete", tint = Color(0xFFE74C3C))
                            }
                        }
                    }
                )
            }
        ) { padding ->
            if (state.isLoading && state.chat == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (state.chat != null) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        val isCreatorOwner = state.chat?.participants?.find { it.userId == currentUserId }?.role == "admin"
                        GroupHeader(
                            chat = state.chat!!,
                            isAdmin = isCreatorOwner,
                            onChangePhoto = { groupImagePicker.pickImage() },
                            onRemovePhoto = {
                                scopeForMod.launch {
                                    try {
                                        httpClientForMod.put("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId") {
                                            contentType(io.ktor.http.ContentType.Application.Json)
                                            setBody(mapOf("avatarUrl" to null))
                                        }
                                        snackbarHostState.showSnackbar("Group photo removed")
                                        viewModel.loadGroupInfo()
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Failed to remove photo")
                                    }
                                }
                            }
                        )
                    }
                    
                    if (!state.chat!!.description.isNullOrBlank()) {
                        item {
                            DescriptionCard(state.chat!!.description!!)
                        }
                    }
                    
                    item {
                        Text(
                            "Members (${state.chat!!.participants.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    
                    val isAdminUser = state.chat?.participants?.find { it.userId == currentUserId }?.role == "admin"
                    items(state.chat!!.participants) { participant ->
                        MemberItem(
                            participant = participant,
                            canModerate = isAdminUser && participant.userId != currentUserId,
                            onAction = { action ->
                                if (action == "ban" || action == "remove") {
                                    modDialogTarget = participant to if (action == "ban") "BAN" else "REMOVE"
                                } else {
                                    scopeForMod.launch {
                                        try {
                                            httpClientForMod.post("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId/manage-member") {
                                                contentType(io.ktor.http.ContentType.Application.Json)
                                                setBody(mapOf("userId" to participant.userId, "action" to action))
                                            }
                                            viewModel.loadGroupInfo()
                                        } catch (_: Exception) {}
                                    }
                                }
                            }
                        )
                    }

                    item {
                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showReportDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Report Group")
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { showLeaveDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Leave Group", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (modDialogTarget != null) {
                val (targetParticipant, modAction) = modDialogTarget!!
                var reason by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { modDialogTarget = null },
                    title = { Text(if (modAction == "BAN") "Ban Member" else "Remove Member") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Optionally give ${targetParticipant.user?.displayName ?: "this user"} a reason. They may appeal once.")
                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = { Text("Reason (optional)") },
                                minLines = 2
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C)),
                            onClick = {
                                modDialogTarget = null
                                scopeForMod.launch {
                                    try {
                                        httpClientForMod.post("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId/ban-or-remove") {
                                            contentType(io.ktor.http.ContentType.Application.Json)
                                            setBody(mapOf("userId" to targetParticipant.userId, "action" to modAction, "reason" to reason.trim()))
                                        }
                                        snackbarHostState.showSnackbar(if (modAction == "BAN") "Member banned." else "Member removed.")
                                        viewModel.loadGroupInfo()
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Action failed")
                                    }
                                }
                            }
                        ) { Text(if (modAction == "BAN") "Ban" else "Remove", color = Color.White) }
                    },
                    dismissButton = {
                        TextButton(onClick = { modDialogTarget = null }) { Text("Cancel") }
                    }
                )
            }

            if (showLeaveDialog) {
                AlertDialog(
                    onDismissRequest = { showLeaveDialog = false },
                    title = { Text("Leave Group") },
                    text = { Text("Are you sure you want to leave this group?") },
                    confirmButton = {
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C)),
                            onClick = {
                                showLeaveDialog = false
                                scopeForMod.launch {
                                    try {
                                        httpClientForMod.post("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId/leave")
                                        navigator.popUntilRoot()
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Failed to leave group")
                                    }
                                }
                            }
                        ) { Text("Leave", color = Color.White) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showLeaveDialog = false }) { Text("Cancel") }
                    }
                )
            }

            if (showReportDialog) {
                var reason by remember { mutableStateOf("Spam or scam") }
                var details by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showReportDialog = false },
                    title = { Text("Report Group") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, singleLine = true)
                            OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details (optional)") }, minLines = 2)
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = reason.isNotBlank(),
                            onClick = {
                                showReportDialog = false
                                scopeForMod.launch {
                                    try {
                                        httpClientForMod.post("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId/report") {
                                            contentType(io.ktor.http.ContentType.Application.Json)
                                            setBody(mapOf("reason" to reason.trim(), "details" to details.trim()))
                                        }
                                        snackbarHostState.showSnackbar("Report submitted. Thank you for keeping Krietiva safe.")
                                    } catch (e: Exception) {
                                        snackbarHostState.showSnackbar(e.message ?: "Failed to submit report")
                                    }
                                }
                            }
                        ) { Text("Submit Report") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
                    }
                )
            }
        }
        
        if (showEditDialog && state.chat != null) {
            EditGroupDialog(
                chat = state.chat!!,
                onDismiss = { showEditDialog = false },
                onSave = { name, description ->
                    viewModel.updateGroup(name, description)
                    showEditDialog = false
                }
            )
        }
        
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Delete Group?") },
                text = { Text("This action cannot be undone. All messages will be permanently deleted.") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteGroup()
                            showDeleteDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C))
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun GroupHeader(
    chat: Chat,
    isAdmin: Boolean = false,
    onChangePhoto: () -> Unit = {},
    onRemovePhoto: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable(enabled = isAdmin) { onChangePhoto() },
            contentAlignment = Alignment.Center
        ) {
            if (chat.avatarUrl != null) {
                AsyncImage(
                    model = chat.avatarUrl,
                    contentDescription = "Group Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("👥", fontSize = 48.sp)
            }
        }
        if (isAdmin) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onChangePhoto) {
                    Text(if (chat.avatarUrl != null) "Change Photo" else "Add Photo")
                }
                if (chat.avatarUrl != null) {
                    TextButton(onClick = onRemovePhoto) {
                        Text("Remove", color = Color(0xFFE74C3C))
                    }
                }
            }
        }
        
        Spacer(Modifier.height(12.dp))
        
        Text(
            text = chat.name ?: "Group Chat",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DescriptionCard(description: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    "Description",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                description,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MemberItem(
    participant: ChatParticipant,
    canModerate: Boolean = false,
    onAction: (String) -> Unit = {}
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (participant.user?.avatarUrl != null) {
                AsyncImage(
                    model = participant.user.avatarUrl,
                    contentDescription = "Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    participant.user?.displayName?.take(1)?.uppercase() ?: "?",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                participant.user?.displayName ?: "Unknown",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
            Text(
                "@${participant.user?.username ?: ""}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        if (participant.role == "admin") {
            Surface(
                color = Color(0xFFFFCC00).copy(alpha = 0.15f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    "Admin",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    color = Color(0xFFFFCC00),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (canModerate) {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Member actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (participant.role != "admin") {
                        DropdownMenuItem(
                            text = { Text("Make Admin") },
                            onClick = { menuOpen = false; onAction("promote") }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Remove from Group") },
                        onClick = { menuOpen = false; onAction("remove") }
                    )
                    DropdownMenuItem(
                        text = { Text("Ban (Block)", color = Color(0xFFE74C3C)) },
                        onClick = { menuOpen = false; onAction("ban") }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditGroupDialog(
    chat: Chat,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String?) -> Unit
) {
    var name by remember { mutableStateOf(chat.name ?: "") }
    var description by remember { mutableStateOf(chat.description ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Group Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, description.ifBlank { null }) },
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
