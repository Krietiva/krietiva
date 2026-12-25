package com.krietiva.feature.chat.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import com.krietiva.com.core.util.ImagePicker
import com.krietiva.feature.chat.domain.model.ChatParticipant
import org.koin.core.parameter.parametersOf
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.contentType
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class GroupSettingsScreen(val chatId: String) : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val viewModel = koinScreenModel<GroupSettingsViewModel> { parametersOf(chatId) }
        val state by viewModel.state.collectAsState()
        val navigator = LocalNavigator.currentOrThrow

        var showEditDialog by remember { mutableStateOf(false) }
        var showMemberOptions by remember { mutableStateOf<ChatParticipant?>(null) }
        var showTransferOwnership by remember { mutableStateOf(false) }
        var showLeaveConfirm by remember { mutableStateOf(false) }
        var showReportDialog by remember { mutableStateOf(false) }
        var showAddMemberDialog by remember { mutableStateOf(false) }
        var removeReasonTarget by remember { mutableStateOf<Pair<ChatParticipant, String>?>(null) }
        var inviteLinkText by remember { mutableStateOf<String?>(null) }
        var inviteCopied by remember { mutableStateOf(false) }
        val clipboardManager = LocalClipboardManager.current
        val httpClientForReport = org.koin.compose.koinInject<io.ktor.client.HttpClient>()
        val scopeForReport = rememberCoroutineScope()
        val imagePicker = remember { ImagePicker() }
        
        imagePicker.registerPicker { imageBytes ->
            viewModel.uploadAndUpdateGroupPhoto(imageBytes)
        }

        LaunchedEffect(Unit) {
            viewModel.loadChat()
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Group Settings") },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                        }
                    },
                    actions = {
                        if (state.isAdmin) {
                            IconButton(onClick = { showEditDialog = true }) {
                                Icon(Icons.Default.Edit, "Edit")
                            }
                        }
                    }
                )
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(16.dp)
                    ) {
                        // Group Photo
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier.size(120.dp).clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable(enabled = state.isAdmin) {
                                            imagePicker.pickImage()
                                        }
                                ) {
                                    if (state.chat?.avatarUrl != null) {
                                        AsyncImage(
                                            model = state.chat?.avatarUrl,
                                            contentDescription = "Group Photo",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Group,
                                            contentDescription = null,
                                            modifier = Modifier.size(60.dp).align(Alignment.Center),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (state.isAdmin) {
                                        Icon(
                                            Icons.Default.CameraAlt,
                                            contentDescription = "Change Photo",
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                                .padding(4.dp),
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = state.chat?.name ?: "Group",
                                    style = MaterialTheme.typography.headlineSmall
                                )

                                if (state.chat?.description != null) {
                                    Text(
                                        text = state.chat?.description ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(24.dp))
                            }
                        }

                        // Members Section
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${state.chat?.participants?.size ?: 0} members",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (state.isAdmin) {
                                    IconButton(onClick = { showAddMemberDialog = true }) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = "Add Members")
                                    }
                                }
                            }
                        }

                        // Member List
                        items(state.chat?.participants ?: emptyList()) { participant ->
                            MemberListItem(
                                participant = participant,
                                isCurrentUserAdmin = state.isAdmin,
                                isOwner = participant.role == "admin",
                                onClick = {
                                    if (state.isAdmin && participant.userId != state.currentUserId) {
                                        showMemberOptions = participant
                                    }
                                }
                            )
                        }

                        // Actions Section
                        if (state.isAdmin) {
                            item {
                                Spacer(modifier = Modifier.height(24.dp))
                                Text(
                                    text = "Admin Actions",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }

                            item {
                                ListItem(
                                    headlineContent = { Text("Share Invite Link") },
                                    supportingContent = {
                                        Text(
                                            when {
                                                inviteCopied && inviteLinkText != null -> "Copied: $inviteLinkText"
                                                inviteLinkText != null -> inviteLinkText!!
                                                else -> "Generate a shareable link with group preview card"
                                            }
                                        )
                                    },
                                    leadingContent = {
                                        Icon(Icons.Default.Share, "Share Invite Link")
                                    },
                                    trailingContent = if (inviteLinkText != null && inviteLinkText!!.startsWith("http")) {
                                        {
                                            IconButton(onClick = {
                                                clipboardManager.setText(AnnotatedString(inviteLinkText!!))
                                                inviteCopied = true
                                            }) {
                                                Icon(
                                                    if (inviteCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                                    contentDescription = "Copy invite link"
                                                )
                                            }
                                        }
                                    } else null,
                                    modifier = Modifier.clickable {
                                        if (inviteLinkText != null && inviteLinkText!!.startsWith("http")) {
                                            clipboardManager.setText(AnnotatedString(inviteLinkText!!))
                                            inviteCopied = true
                                        } else {
                                            scopeForReport.launch {
                                                try {
                                                    val body = httpClientForReport.post("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId/invite-link").bodyAsText()
                                                    val match = Regex("\"inviteUrl\":\"([^\"]+)\"").find(body)
                                                    val generated = match?.groupValues?.getOrNull(1)
                                                    if (generated != null) {
                                                        inviteLinkText = generated
                                                        clipboardManager.setText(AnnotatedString(generated))
                                                        inviteCopied = true
                                                    } else {
                                                        inviteLinkText = "Invite link created"
                                                    }
                                                } catch (e: Exception) {
                                                    inviteLinkText = e.message ?: "Failed to generate link"
                                                }
                                            }
                                        }
                                    }
                                )
                            }

                            item {
                                ListItem(
                                    headlineContent = { Text("Paid Lock & Join Form") },
                                    supportingContent = { Text("Charge entry fee (30% fee) & ask join questions") },
                                    leadingContent = {
                                        Icon(Icons.Default.Lock, "Paid Lock")
                                    },
                                    modifier = Modifier.clickable {
                                        navigator.push(GroupLockSettingsScreen(chatId))
                                    }
                                )
                            }

                            item {
                                ListItem(
                                    headlineContent = { Text("Transfer Ownership") },
                                    leadingContent = {
                                        Icon(Icons.Default.SwapHoriz, "Transfer")
                                    },
                                    modifier = Modifier.clickable { showTransferOwnership = true }
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(24.dp))
                            ListItem(
                                headlineContent = { Text("Report Group") },
                                leadingContent = {
                                    Icon(Icons.Default.Flag, "Report")
                                },
                                modifier = Modifier.clickable { showReportDialog = true }
                            )
                            ListItem(
                                headlineContent = { Text("Leave Group", color = MaterialTheme.colorScheme.error) },
                                leadingContent = {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, "Leave", tint = MaterialTheme.colorScheme.error)
                                },
                                modifier = Modifier.clickable { showLeaveConfirm = true }
                            )
                        }
                    }
                }

                state.error?.let { error ->
                    Snackbar(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                    ) {
                        Text(error)
                    }
                    LaunchedEffect(error) {
                        kotlinx.coroutines.delay(3000)
                        viewModel.clearMessages()
                    }
                }

                state.successMessage?.let { message ->
                    Snackbar(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(message)
                    }
                    LaunchedEffect(message) {
                        kotlinx.coroutines.delay(2000)
                        viewModel.clearMessages()
                    }
                }
            }
        }

        if (showEditDialog) {
            EditGroupDialog(
                currentName = state.chat?.name ?: "",
                currentDescription = state.chat?.description,
                onDismiss = { showEditDialog = false },
                onSave = { name, description ->
                    viewModel.updateGroupDetails(name, description, state.chat?.avatarUrl)
                    showEditDialog = false
                }
            )
        }

        if (showAddMemberDialog) {
            var searchQuery by remember { mutableStateOf("") }
            var searchResults by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }
            var selectedUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
            var isSearching by remember { mutableStateOf(false) }
            var isAdding by remember { mutableStateOf(false) }
            val existingIds = state.chat?.participants?.map { it.userId }?.toSet() ?: emptySet()

            AlertDialog(
                onDismissRequest = { showAddMemberDialog = false },
                title = { Text("Add Members") },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { q ->
                                searchQuery = q
                                if (q.trim().length >= 2) {
                                    scopeForReport.launch {
                                        isSearching = true
                                        try {
                                            val raw = httpClientForReport.get("${com.krietiva.com.core.network.ApiConstants.CHAT}/search/users?q=${q.trim()}").bodyAsText()
                                            val root = Json.parseToJsonElement(raw).jsonObject
                                            val arr = root["users"]?.jsonArray ?: root["data"]?.jsonArray ?: kotlinx.serialization.json.JsonArray(emptyList())
                                            searchResults = arr.mapNotNull { el ->
                                                val obj = el.jsonObject
                                                val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                                                if (id in existingIds) return@mapNotNull null
                                                val uname = obj["username"]?.jsonPrimitive?.content ?: ""
                                                val dname = obj["displayName"]?.jsonPrimitive?.content
                                                    ?: obj["display_name"]?.jsonPrimitive?.content
                                                    ?: uname
                                                Triple(id, dname, uname)
                                            }
                                        } catch (_: Exception) {
                                            searchResults = emptyList()
                                        } finally {
                                            isSearching = false
                                        }
                                    }
                                } else {
                                    searchResults = emptyList()
                                }
                            },
                            label = { Text("Search users by name or @username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).size(24.dp))
                        } else if (searchResults.isEmpty() && searchQuery.trim().length >= 2) {
                            Text("No matching users found", style = MaterialTheme.typography.bodySmall)
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                                items(searchResults) { (uid, dname, uname) ->
                                    val checked = uid in selectedUserIds
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            selectedUserIds = if (checked) selectedUserIds - uid else selectedUserIds + uid
                                        }.padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = {
                                                selectedUserIds = if (it) selectedUserIds + uid else selectedUserIds - uid
                                            }
                                        )
                                        Column {
                                            Text(dname, style = MaterialTheme.typography.bodyMedium)
                                            if (uname.isNotBlank()) {
                                                Text("@$uname", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = selectedUserIds.isNotEmpty() && !isAdding,
                        onClick = {
                            isAdding = true
                            scopeForReport.launch {
                                try {
                                    httpClientForReport.post("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId/add-members") {
                                        contentType(io.ktor.http.ContentType.Application.Json)
                                        setBody(mapOf("userIds" to selectedUserIds.toList()))
                                    }
                                    viewModel.loadChat()
                                    showAddMemberDialog = false
                                } catch (_: Exception) {
                                } finally {
                                    isAdding = false
                                }
                            }
                        }
                    ) {
                        Text(if (isAdding) "Adding…" else "Add (${selectedUserIds.size})")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddMemberDialog = false }) { Text("Cancel") }
                }
            )
        }

        showMemberOptions?.let { member ->
            MemberOptionsDialog(
                member = member,
                onDismiss = { showMemberOptions = null },
                onPromote = {
                    viewModel.promoteMember(member.userId)
                    showMemberOptions = null
                },
                onDemote = {
                    viewModel.demoteMember(member.userId)
                    showMemberOptions = null
                },
                onKick = {
                    removeReasonTarget = member to "REMOVE"
                    showMemberOptions = null
                }
            )
        }

        removeReasonTarget?.let { (target, modAction) ->
            var reason by remember { mutableStateOf("") }
            var submitting by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = { if (!submitting) removeReasonTarget = null },
                title = { Text(if (modAction == "BAN") "Ban Member" else "Remove Member") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Provide a reason for removing ${target.user?.displayName ?: "this member"}. They may appeal once.")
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
                        enabled = !submitting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            submitting = true
                            scopeForReport.launch {
                                try {
                                    httpClientForReport.post("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId/ban-or-remove") {
                                        contentType(io.ktor.http.ContentType.Application.Json)
                                        setBody(
                                            mapOf(
                                                "userId" to target.userId,
                                                "action" to modAction,
                                                "reason" to reason.trim()
                                            )
                                        )
                                    }
                                    removeReasonTarget = null
                                    viewModel.loadChat()
                                } catch (_: Exception) {
                                    removeReasonTarget = null
                                } finally {
                                    submitting = false
                                }
                            }
                        }
                    ) { Text(if (submitting) "Removing…" else "Remove") }
                },
                dismissButton = {
                    TextButton(enabled = !submitting, onClick = { removeReasonTarget = null }) { Text("Cancel") }
                }
            )
        }

        if (showTransferOwnership) {
            TransferOwnershipDialog(
                members = state.chat?.participants?.filter { it.userId != state.currentUserId } ?: emptyList(),
                onDismiss = { showTransferOwnership = false },
                onTransfer = { newOwnerId ->
                    viewModel.transferOwnership(newOwnerId)
                    showTransferOwnership = false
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
                            scopeForReport.launch {
                                try {
                                    httpClientForReport.post("${com.krietiva.com.core.network.ApiConstants.CHAT}/$chatId/report") {
                                        contentType(io.ktor.http.ContentType.Application.Json)
                                        setBody(mapOf("reason" to reason.trim(), "details" to details.trim()))
                                    }
                                } catch (_: Exception) {}
                            }
                        }
                    ) { Text("Submit Report") }
                },
                dismissButton = {
                    TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
                }
            )
        }

        if (showLeaveConfirm) {
            AlertDialog(
                onDismissRequest = { showLeaveConfirm = false },
                title = { Text("Leave Group?") },
                text = { Text("Are you sure you want to leave this group?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.leaveGroup()
                            showLeaveConfirm = false
                            navigator.pop()
                        }
                    ) {
                        Text("Leave", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showLeaveConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
fun MemberListItem(
    participant: ChatParticipant,
    isCurrentUserAdmin: Boolean,
    isOwner: Boolean,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(participant.user?.displayName ?: "Unknown") },
        supportingContent = {
            Text(
                text = if (isOwner) "Admin" else "Member",
                style = MaterialTheme.typography.bodySmall
            )
        },
        leadingContent = {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (participant.user?.avatarUrl != null) {
                    AsyncImage(
                        model = participant.user?.avatarUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).align(Alignment.Center)
                    )
                }
            }
        },
        trailingContent = {
            if (isOwner) {
                Icon(Icons.Default.Star, "Admin", tint = MaterialTheme.colorScheme.primary)
            }
        },
        modifier = Modifier.clickable(enabled = isCurrentUserAdmin) { onClick() }
    )
}

@Composable
fun MemberOptionsDialog(
    member: ChatParticipant,
    onDismiss: () -> Unit,
    onPromote: () -> Unit,
    onDemote: () -> Unit,
    onKick: () -> Unit
) {
    val isAdmin = member.role == "admin"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(member.user?.displayName ?: "Unknown") },
        text = {
            Column {
                if (!isAdmin) {
                    TextButton(
                        onClick = onPromote,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Star, "Promote")
                        Spacer(Modifier.width(8.dp))
                        Text("Promote to Admin")
                    }
                } else {
                    TextButton(
                        onClick = onDemote,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.StarBorder, "Demote")
                        Spacer(Modifier.width(8.dp))
                        Text("Demote to Member")
                    }
                }

                TextButton(
                    onClick = onKick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PersonRemove, "Kick", tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text("Remove from Group", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun TransferOwnershipDialog(
    members: List<ChatParticipant>,
    onDismiss: () -> Unit,
    onTransfer: (String) -> Unit
) {
    var selectedMember by remember { mutableStateOf<ChatParticipant?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transfer Ownership") },
        text = {
            Column {
                Text(
                    "Select a member to transfer group ownership to:",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                members.forEach { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMember = member }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedMember == member,
                            onClick = { selectedMember = member }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(member.user?.displayName ?: "Unknown")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selectedMember?.let { onTransfer(it.userId) } },
                enabled = selectedMember != null
            ) {
                Text("Transfer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun EditGroupDialog(
    currentName: String,
    currentDescription: String?,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var description by remember { mutableStateOf(currentDescription ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Group") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Group Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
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
