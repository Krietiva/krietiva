package com.krietiva.feature.chat.presentation.room
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale


import org.jetbrains.compose.resources.painterResource
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.krietiva.feature.chat.presentation.media.MediaPickerBottomSheet
import com.krietiva.feature.chat.presentation.media.MediaPreviewDialog
import com.krietiva.feature.chat.presentation.media.rememberImagePicker
import com.krietiva.feature.chat.presentation.media.rememberVideoPicker
import com.krietiva.feature.chat.presentation.media.rememberDocumentPicker
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import org.koin.core.parameter.parametersOf

class ChatRoomScreen(private val chatId: String, private val chatTitle: String) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<ChatRoomViewModel> { parametersOf(chatId) }
        val state by viewModel.state.collectAsState()
        
        var messageText by remember(chatId) {
            mutableStateOf(com.krietiva.feature.chat.presentation.ChatDraftStore.getDraft(chatId))
        }
        DisposableEffect(chatId) {
            onDispose {
                com.krietiva.feature.chat.presentation.ChatDraftStore.saveDraft(chatId, messageText)
            }
        }
        var showMediaPicker by remember { mutableStateOf(false) }
        val listState = rememberLazyListState()
        val coroutineScope = rememberCoroutineScope()
        
        val imagePicker = rememberImagePicker { mediaFile ->
            viewModel.onMediaSelected(
                uri = mediaFile.uri,
                type = "image",
                fileName = mediaFile.fileName,
                fileSize = mediaFile.fileSize,
                bytes = mediaFile.bytes
            )
        }
        
        val videoPicker = rememberVideoPicker { mediaFile ->
            viewModel.onMediaSelected(
                uri = mediaFile.uri,
                type = "video",
                fileName = mediaFile.fileName,
                fileSize = mediaFile.fileSize,
                bytes = mediaFile.bytes
            )
        }
        
        val documentPicker = rememberDocumentPicker { mediaFile ->
            viewModel.onMediaSelected(
                uri = mediaFile.uri,
                type = "document",
                fileName = mediaFile.fileName,
                fileSize = mediaFile.fileSize,
                bytes = mediaFile.bytes
            )
        }

        // For direct chats, always resolve the OTHER participant (never self)
        val otherParticipant = if (state.chatType == com.krietiva.feature.chat.domain.model.ChatType.DIRECT && state.currentUserId.isNotEmpty()) {
            state.chat?.participants?.firstOrNull {
                it.userId != state.currentUserId && it.user?.id != state.currentUserId
            }
        } else null

        val otherUserId = otherParticipant?.user?.id ?: otherParticipant?.userId
        val httpClient = org.koin.compose.koinInject<io.ktor.client.HttpClient>()
        val currencyProvider = org.koin.compose.koinInject<com.krietiva.com.core.location.UserCurrencyProvider>()
        val lockJson = remember { kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true } }
        val isDealScopedChat = remember(state.chat?.description, chatTitle) {
            val desc = state.chat?.description.orEmpty()
            desc.startsWith("DEAL_SCOPED:") ||
                chatTitle.startsWith("[Task]") ||
                chatTitle.startsWith("[Deal]") ||
                chatTitle.startsWith("[Campaign]") ||
                chatTitle.startsWith("[Challenge]") ||
                chatTitle.startsWith("[Amplify]")
        }
        var chatLockRequired by remember { mutableStateOf(false) }
        var chatLockAmountKr by remember { mutableStateOf(0.0) }
        var chatLockDuration by remember { mutableStateOf("MONTH") }
        var chatLockBusy by remember { mutableStateOf(false) }
        var chatLockError by remember { mutableStateOf<String?>(null) }
        var chatLockNeedsTopUp by remember { mutableStateOf(false) }

        LaunchedEffect(otherUserId, state.currentUserId, isDealScopedChat, state.chatType, chatId) {
            // Deal-scoped chats (Gigs, Amplify, Service Tasks, Campaigns, Challenges) bypass personal chat lock
            if (isDealScopedChat) return@LaunchedEffect
            if (state.chatType == com.krietiva.feature.chat.domain.model.ChatType.GROUP) {
                try {
                    val raw = httpClient.get(
                        "${com.krietiva.com.core.network.ApiConstants.BASE_URL}${com.krietiva.com.core.network.ApiConstants.API_VERSION}/chat/$chatId/lock-settings"
                    ).bodyAsText()
                    val obj = lockJson.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject
                    val isLocked = (obj?.get("is_locked") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBoolean() ?: false
                    val amount = (obj?.get("entry_fee_kr") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
                    val billing = (obj?.get("billing_type") as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "ONE_OFF"
                    // Only enforce lock gate if the current user is NOT the group admin/owner
                    val myRole = state.chat?.participants?.firstOrNull { it.userId == state.currentUserId }?.role
                    val isAdmin = myRole.equals("admin", ignoreCase = true)
                    if (isLocked && amount > 0.0 && !isAdmin) {
                        chatLockAmountKr = amount
                        chatLockDuration = billing
                        chatLockRequired = true
                    }
                } catch (_: Exception) {
                }
            } else if (otherUserId != null && otherUserId != state.currentUserId) {
                try {
                    val raw = httpClient.get(
                        "${com.krietiva.com.core.network.ApiConstants.BASE_URL}${com.krietiva.com.core.network.ApiConstants.API_VERSION}/chat/lock-settings?userId=$otherUserId"
                    ).bodyAsText()
                    val obj = lockJson.parseToJsonElement(raw) as? kotlinx.serialization.json.JsonObject
                    val isLocked = (obj?.get("is_locked") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBoolean() ?: false
                    val amount = (obj?.get("lock_amount_kr") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
                    val unlockedForCaller = (obj?.get("is_unlocked_for_caller") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBoolean() ?: true
                    val duration = (obj?.get("duration") as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "MONTH"
                    chatLockAmountKr = amount
                    chatLockDuration = duration
                    chatLockRequired = isLocked && amount > 0.0 && !unlockedForCaller
                } catch (_: Exception) {
                }
            }
        }

        val displayTitle = if (state.chatType == com.krietiva.feature.chat.domain.model.ChatType.DIRECT && otherParticipant?.user != null) {
            otherParticipant.user.displayName.ifBlank { otherParticipant.user.username }
        } else {
            chatTitle
        }
        val dealPeerSubtitle = remember(isDealScopedChat, state.chat?.participants, state.currentUserId) {
            if (!isDealScopedChat) null
            else {
                val peer = state.chat?.participants?.firstOrNull {
                    it.userId != state.currentUserId && it.user?.id != state.currentUserId
                }?.user
                peer?.let { "with ${it.displayName.ifBlank { it.username }}" }
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { 
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                if (state.chatType == com.krietiva.feature.chat.domain.model.ChatType.GROUP) {
                                    navigator.push(com.krietiva.feature.chat.presentation.info.GroupInfoScreen(chatId))
                                }
                            }
                        ) {
                            if (state.chatType == com.krietiva.feature.chat.domain.model.ChatType.DIRECT && otherParticipant?.user?.avatarUrl != null) {
                                AsyncImage(
                                    model = otherParticipant.user.avatarUrl,
                                    contentDescription = displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(36.dp).clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column {
                                Text(displayTitle, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                if (state.typingUsers.isNotEmpty()) {
                                    Text(
                                        text = when (state.typingUsers.size) {
                                            1 -> "${state.typingUsers[0].displayName} is typing..."
                                            2 -> "${state.typingUsers[0].displayName} and ${state.typingUsers[1].displayName} are typing..."
                                            else -> "${state.typingUsers.size} people are typing..."
                                        },
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else if (dealPeerSubtitle != null) {
                                    Text(
                                        text = dealPeerSubtitle,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                } else if (state.chatType == com.krietiva.feature.chat.domain.model.ChatType.DIRECT && otherParticipant?.user?.username != null) {
                                    Text(
                                        text = "@${otherParticipant.user.username}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_arrow_back), contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (state.chatType == com.krietiva.feature.chat.domain.model.ChatType.GROUP) {
                            var menuOpen by remember { mutableStateOf(false) }
                            val isGroupAdmin = state.chat?.participants?.any {
                                (it.userId == state.currentUserId || it.user?.id == state.currentUserId) && it.role == "admin"
                            } == true
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(painterResource(Res.drawable.ic_more_vert), contentDescription = "Group options")
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Group Info") },
                                        onClick = {
                                            menuOpen = false
                                            navigator.push(com.krietiva.feature.chat.presentation.info.GroupInfoScreen(chatId))
                                        }
                                    )
                                    if (isGroupAdmin) {
                                        DropdownMenuItem(
                                            text = { Text("Manage Group & Members") },
                                            onClick = {
                                                menuOpen = false
                                                navigator.push(com.krietiva.feature.chat.presentation.settings.GroupSettingsScreen(chatId))
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Paid Lock & Join Form") },
                                            onClick = {
                                                menuOpen = false
                                                navigator.push(com.krietiva.feature.chat.presentation.settings.GroupLockSettingsScreen(chatId))
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Report / Leave Group") },
                                        onClick = {
                                            menuOpen = false
                                            navigator.push(com.krietiva.feature.chat.presentation.info.GroupInfoScreen(chatId))
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Column(modifier = Modifier.imePadding().navigationBarsPadding()) {
                    // Reply bar
                    val replyingToMessage = state.replyingTo
                    if (replyingToMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 1.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("↩", fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Replying to ${replyingToMessage.sender?.displayName ?: "Unknown"}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = replyingToMessage.payload,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                                IconButton(onClick = { viewModel.setReplyTo(null) }) {
                                    Icon(painterResource(Res.drawable.ic_close), contentDescription = "Cancel reply")
                                }
                            }
                        }
                    }
                    
                    if (chatLockRequired) {
                        val isGroupLock = state.chatType == com.krietiva.feature.chat.domain.model.ChatType.GROUP
                        val localText = currencyProvider.formatLocalCurrency(currencyProvider.krToFiat(chatLockAmountKr))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isGroupLock) "🔒 This group is locked" else "🔒 This chat is locked",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pay ${com.krietiva.com.core.util.KrCurrencyFormatter.formatKr(chatLockAmountKr)} to ${if (isGroupLock) "join" else "unlock"} ($chatLockDuration)",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "≈ $localText",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (isGroupLock) "30% platform fee • 70% goes to the group owner" else "30% platform fee • 70% goes to the creator",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                chatLockError?.let { err ->
                                    Text(err, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                }
                                if (chatLockNeedsTopUp) {
                                    OutlinedButton(
                                        onClick = { navigator.push(com.krietiva.feature.wallet.presentation.screen.TopupScreen()) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Top Up Wallet", fontWeight = FontWeight.Bold)
                                    }
                                }
                                Button(
                                    enabled = !chatLockBusy,
                                    onClick = {
                                        coroutineScope.launch {
                                            chatLockBusy = true
                                            chatLockError = null
                                            chatLockNeedsTopUp = false
                                            try {
                                                val resp = if (isGroupLock) {
                                                    httpClient.post(
                                                        "${com.krietiva.com.core.network.ApiConstants.BASE_URL}${com.krietiva.com.core.network.ApiConstants.API_VERSION}/chat/$chatId/join-request"
                                                    ) {
                                                        contentType(ContentType.Application.Json)
                                                        setBody("{\"answers\":[]}")
                                                    }
                                                } else {
                                                    httpClient.post(
                                                        "${com.krietiva.com.core.network.ApiConstants.BASE_URL}${com.krietiva.com.core.network.ApiConstants.API_VERSION}/chat/lock-unlock"
                                                    ) {
                                                        contentType(ContentType.Application.Json)
                                                        setBody("{\"ownerUserId\":\"$otherUserId\"}")
                                                    }
                                                }
                                                if (resp.status.value in 200..299) {
                                                    chatLockRequired = false
                                                } else if (resp.status.value == 402) {
                                                    chatLockNeedsTopUp = true
                                                    chatLockError = "Insufficient Kr balance. Top up your wallet to ${if (isGroupLock) "join this group" else "unlock this chat"}."
                                                } else {
                                                    chatLockError = "Payment failed. Please try again."
                                                }
                                            } catch (e: Exception) {
                                                chatLockError = e.message ?: "Unable to unlock."
                                            } finally {
                                                chatLockBusy = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (chatLockBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(
                                            "Pay ${com.krietiva.com.core.util.KrCurrencyFormatter.formatKr(chatLockAmountKr)} to ${if (isGroupLock) "Join" else "Unlock"}",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        ChatInputBar(
                            text = messageText,
                            onTextChange = {
                                messageText = it
                                com.krietiva.feature.chat.presentation.ChatDraftStore.saveDraft(chatId, it)
                                viewModel.onTextChanged(it)
                            },
                            onSend = {
                                viewModel.sendMessage(messageText)
                                messageText = ""
                                com.krietiva.feature.chat.presentation.ChatDraftStore.clearDraft(chatId)
                            },
                            onAttachClick = { showMediaPicker = true },
                            enabled = true
                        )
                    }
                }
            }
        ) { padding ->
            val errorMsg = state.error
            when {
                chatLockRequired -> {
                    Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🔒", fontSize = 44.sp)
                            Text(
                                text = if (state.chatType == com.krietiva.feature.chat.domain.model.ChatType.GROUP)
                                    "Pay to join this locked group"
                                else "Pay to unlock this chat",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Messages remain hidden until payment is completed.",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                errorMsg != null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                        Text(errorMsg, color = MaterialTheme.colorScheme.error)
                    }
                }
                state.isLoading && state.messages.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                        if (isDealScopedChat) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "🛡️ Keep all drafts, negotiations, and approvals inside Krietiva to stay covered by Protected Escrow.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
                            reverseLayout = true,
                            contentPadding = PaddingValues(vertical = 16.dp)
                        ) {
                        items(state.messages, key = { it.id }) { message ->
                            val isMine = message.senderId == state.currentUserId
                            ChatBubble(
                                message = message,
                                isMine = isMine,
                                onReply = { viewModel.setReplyTo(message) },
                                onDelete = { viewModel.deleteMessage(message.id) },
                                onForward = { /* Show chat selector dialog */ },
                                onNavigateToReply = { messageId ->
                                    val index = state.messages.indexOfFirst { it.id == messageId }
                                    if (index != -1) {
                                        coroutineScope.launch {
                                            listState.animateScrollToItem(index)
                                        }
                                    }
                                }
                            )
                        }
                    }
                    }
                }
            }
        }
        
        // Media picker bottom sheet
        if (showMediaPicker) {
            MediaPickerBottomSheet(
                onImagePick = imagePicker,
                onVideoPick = videoPicker,
                onDocumentPick = documentPicker,
                onDismiss = { showMediaPicker = false }
            )
        }
        
        // Media preview dialog
        if (state.selectedMedia != null) {
            MediaPreviewDialog(
                mediaUri = state.selectedMedia?.uri,
                mediaType = state.selectedMedia?.type ?: "image",
                fileName = state.selectedMedia?.fileName ?: "file",
                fileSize = state.selectedMedia?.fileSize ?: 0,
                uploadProgress = state.uploadProgress,
                onSend = { viewModel.sendMediaMessage(messageText) },
                onCancel = { viewModel.cancelMediaSelection() }
            )
        }
    }
}

@Composable
fun ChatBubble(
    message: com.krietiva.feature.chat.domain.model.ChatMessage,
    isMine: Boolean,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onForward: () -> Unit,
    onNavigateToReply: (String) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    
    val backgroundColor = if (isMine) Color(0xFF4CAF50) else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val alignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
    val shape = if (isMine) {
        RoundedCornerShape(16.dp, 16.dp, 0.dp, 16.dp)
    } else {
        RoundedCornerShape(16.dp, 16.dp, 16.dp, 0.dp)
    }

    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = alignment
    ) {
        Column(
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            // Nested reply chain (up to 2 levels)
            if (message.replyTo != null) {
                ReplyChain(
                    replyTo = message.replyTo,
                    textColor = textColor,
                    onNavigateToReply = onNavigateToReply
                )
            }
            
            // Forwarded indicator
            if (message.forwardedFrom != null) {
                Text(
                    text = "Forwarded from ${message.forwardedFrom.displayName}",
                    fontSize = 11.sp,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    color = textColor.copy(alpha = 0.7f),
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(backgroundColor)
                    .padding(12.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { showMenu = true }
                    )
            ) {
                Column {
                    // Media content
                    if (message.mediaUrl != null) {
                        when (message.mediaType) {
                            "image" -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Gray.copy(alpha = 0.2f))
                                ) {
                                    // AsyncImage would go here
                                    Text("🖼️", fontSize = 36.sp, modifier = Modifier.align(Alignment.Center))
                                }
                                if (message.payload.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                            "video" -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Gray.copy(alpha = 0.2f))
                                ) {
                                    Text("▶️", fontSize = 36.sp, modifier = Modifier.align(Alignment.Center))
                                }
                                if (message.payload.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                            "document" -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Gray.copy(alpha = 0.2f))
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("📎", fontSize = 18.sp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Document",
                                        color = textColor,
                                        fontSize = 14.sp
                                    )
                                }
                                if (message.payload.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                    
                    // Text content
                    if (message.payload.isNotEmpty()) {
                        Text(
                            text = message.payload,
                            color = textColor,
                            fontSize = 15.sp
                        )
                        
                        // Link preview if URL detected
                        if (UrlUtils.containsUrl(message.payload)) {
                            val urls = UrlUtils.extractUrls(message.payload)
                            if (urls.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinkPreview(
                                    url = urls.first(),
                                    textColor = textColor
                                )
                            }
                        }
                    }
                    
                    // Show replies count if any
                    if (message.repliesCount > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${message.repliesCount} ${if (message.repliesCount == 1) "reply" else "replies"}",
                            fontSize = 11.sp,
                            color = textColor.copy(alpha = 0.6f),
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                    }

                    // Timestamp + delivery/read receipt indicator
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val timeText = message.createdAt.toString().substringAfter('T', "").take(5)
                        if (timeText.isNotEmpty()) {
                            Text(
                                text = timeText,
                                fontSize = 10.sp,
                                color = textColor.copy(alpha = 0.7f)
                            )
                        }
                        if (isMine) {
                            val (statusSymbol, statusColor) = when (message.status.lowercase()) {
                                "read" -> "✓✓ Read" to Color(0xFF64B5F6)
                                "delivered" -> "✓✓" to Color(0xFFFFCC00)
                                else -> "✓" to textColor.copy(alpha = 0.7f)
                            }
                            Text(
                                text = statusSymbol,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }
                }
            }
            
            // Context menu
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Reply") },
                    onClick = {
                        onReply()
                        showMenu = false
                    },
                    leadingIcon = { Text("↩", fontSize = 16.sp) }
                )
                if (isMine) {
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        onClick = {
                            onDelete()
                            showMenu = false
                        },
                        leadingIcon = { Text("🗑️", fontSize = 16.sp) }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Forward") },
                    onClick = {
                        onForward()
                        showMenu = false
                    },
                    leadingIcon = { Text("↪", fontSize = 16.sp) }
                )
            }
        }
    }
}

@Composable
fun ReplyChain(
    replyTo: com.krietiva.feature.chat.domain.model.ChatMessage,
    textColor: Color,
    onNavigateToReply: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
    ) {
        // Show parent reply if exists (nested reply)
        if (replyTo.replyTo != null) {
            ReplyPreview(
                message = replyTo.replyTo,
                textColor = textColor,
                isNested = true,
                onNavigateToReply = onNavigateToReply
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
        
        // Show immediate reply
        ReplyPreview(
            message = replyTo,
            textColor = textColor,
            isNested = false,
            onNavigateToReply = onNavigateToReply
        )
    }
}

@Composable
fun ReplyPreview(
    message: com.krietiva.feature.chat.domain.model.ChatMessage,
    textColor: Color,
    isNested: Boolean,
    onNavigateToReply: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = if (isNested) 0.05f else 0.1f))
            .clickable { onNavigateToReply(message.id) }
            .padding(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(32.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isNested) 0.5f else 1f))
            )
            Spacer(modifier = Modifier.width(8.dp))
            
            // Media thumbnail if present
            if (message.mediaUrl != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Gray.copy(alpha = 0.3f))
                ) {
                    when (message.mediaType) {
                        "image" -> Text("🖼️", fontSize = 16.sp, modifier = Modifier.align(Alignment.Center))
                        "video" -> Text("▶️", fontSize = 16.sp, modifier = Modifier.align(Alignment.Center))
                        else -> Text("📎", fontSize = 16.sp, modifier = Modifier.align(Alignment.Center))
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.sender?.displayName ?: "Unknown",
                    fontSize = if (isNested) 10.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor.copy(alpha = 0.7f)
                )
                Text(
                    text = if (message.mediaUrl != null && message.payload.isEmpty()) {
                        when (message.mediaType) {
                            "image" -> "📷 Photo"
                            "video" -> "🎥 Video"
                            "document" -> "📎 Document"
                            else -> message.payload
                        }
                    } else message.payload,
                    fontSize = if (isNested) 9.sp else 11.sp,
                    maxLines = 1,
                    color = textColor.copy(alpha = 0.6f)
                )
            }
            Text("›", fontSize = 18.sp, color = textColor.copy(alpha = 0.5f))
        }
    }
}

@Composable
fun ChatInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttachClick: () -> Unit,
    enabled: Boolean = true
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)
                .windowInsetsPadding(WindowInsets.navigationBars),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onAttachClick, enabled = enabled) {
                Text("📎", fontSize = 20.sp)
            }
            TextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text(if (enabled) "Message..." else "Locked") },
                shape = RoundedCornerShape(24.dp),
                enabled = enabled,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onSend,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(
                    if (enabled && text.isNotBlank()) MaterialTheme.colorScheme.primary 
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
                enabled = enabled && text.isNotBlank()
            ) {
                Icon(
                    painterResource(Res.drawable.ic_send), 
                    contentDescription = "Send", 
                    tint = if (enabled && text.isNotBlank()) MaterialTheme.colorScheme.onPrimary 
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
