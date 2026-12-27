package com.krietiva.feature.chat.presentation.list

import org.jetbrains.compose.resources.painterResource
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.krietiva.feature.chat.domain.model.Chat
import com.krietiva.feature.chat.domain.model.ChatType
import com.krietiva.feature.chat.presentation.room.ChatRoomScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import com.krietiva.feature.stories.presentation.viewmodel.StoriesViewModel
import com.krietiva.feature.stories.presentation.components.StoriesRow
import com.krietiva.feature.stories.presentation.screen.StoryViewerScreen
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background


class ChatListScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<ChatListViewModel>()
        val storiesViewModel = koinScreenModel<StoriesViewModel>()
        val state by viewModel.state.collectAsState()
        val storiesState by storiesViewModel.state.collectAsState()
        val scope = rememberCoroutineScope()
        
        // Use LaunchedEffect with a key that changes when returning from other screens
        // This will re-trigger when the navigator changes
        LaunchedEffect(navigator.lastItem) {
            viewModel.refreshChats()
            storiesViewModel.refresh()
        }
        
        // Additional delayed refresh for stories uploaded in background
        LaunchedEffect(Unit) {
            delay(2000)
            storiesViewModel.refresh()
        }
        
        // currentUserId is loaded by the ViewModel on init — use it from state
        val currentUserId = state.currentUserId
        
        var showChatMenu by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var selectedTab by remember { mutableStateOf(ChatTab.ALL) }
        var isRefreshing by remember { mutableStateOf(false) }
        var isSearchExpanded by remember { mutableStateOf(false) }
        val searchFocusRequester = remember { FocusRequester() }
        
        // Collect IDs of users who have active stories for yellow ring indicator
        val storyCreatorIds = remember(storiesState.storyGroups) {
            storiesState.storyGroups.map { it.creator.id }.toSet()
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        AnimatedVisibility(
                            visible = isSearchExpanded,
                            enter = fadeIn() + slideInHorizontally { it / 2 },
                            exit = fadeOut() + slideOutHorizontally { it / 2 }
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 48.dp)
                                    .focusRequester(searchFocusRequester),
                                placeholder = { Text("Search chats, groups...", fontSize = 14.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                trailingIcon = {
                                    IconButton(onClick = {
                                        searchQuery = ""
                                        isSearchExpanded = false
                                    }) {
                                        Icon(painterResource(Res.drawable.ic_close), contentDescription = "Close search")
                                    }
                                },
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (!isSearchExpanded) {
                            Text("Chats", fontWeight = FontWeight.Bold)
                        }
                    },
                    actions = {
                        if (!isSearchExpanded) {
                            IconButton(
                                onClick = {
                                    navigator.push(com.krietiva.feature.chat.presentation.settings.ChatLockSettingsScreen())
                                }
                            ) {
                                Text("🔒", fontSize = 18.sp)
                            }
                            IconButton(
                                onClick = {
                                    isSearchExpanded = true
                                    scope.launch {
                                        delay(100)
                                        try { searchFocusRequester.requestFocus() } catch (_: Exception) {}
                                    }
                                }
                            ) {
                                Text("🔍", fontSize = 18.sp)
                            }
                        }
                        IconButton(
                            onClick = {
                                if (!isRefreshing) {
                                    isRefreshing = true
                                    viewModel.refreshChats()
                                    storiesViewModel.refresh()
                                    scope.launch {
                                        delay(1000)
                                        isRefreshing = false
                                    }
                                }
                            }
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("🔄", fontSize = 18.sp)
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                ChatFloatingActionMenu(
                    expanded = showChatMenu,
                    onExpandChange = { showChatMenu = it },
                    onNewStory = {
                        navigator.push(com.krietiva.feature.stories.presentation.screen.CreateStoryScreen())
                        showChatMenu = false
                    },
                    onNewDirectChat = {
                        navigator.push(com.krietiva.feature.chat.presentation.screen.UserSearchScreen())
                        showChatMenu = false
                    },
                    onNewGroup = {
                        navigator.push(com.krietiva.feature.chat.presentation.screen.CreateGroupScreen())
                        showChatMenu = false
                    }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                // Stories row always visible (WhatsApp Status-style)
                StoriesRow(
                    storyGroups = storiesState.storyGroups,
                    myStories = storiesState.myStories,
                    onStoryGroupClick = { group ->
                        val index = if (group == storiesState.myStories) {
                            -1
                        } else {
                            storiesState.storyGroups.indexOf(group)
                        }
                        
                        val allGroups = if (storiesState.myStories != null) {
                            listOf(storiesState.myStories!!) + storiesState.storyGroups
                        } else {
                            storiesState.storyGroups
                        }
                        
                        val actualIndex = if (index == -1) 0 else if (storiesState.myStories != null) index + 1 else index
                        
                        navigator.push(StoryViewerScreen(
                            initialGroupIndex = actualIndex,
                            storyGroups = allGroups,
                            onStoryViewed = { storyId ->
                                storiesViewModel.markStoryAsViewed(storyId)
                            },
                            onStoryDeleted = { storyId ->
                                storiesViewModel.deleteStory(storyId)
                            },
                            currentUserId = currentUserId
                        ))
                    },
                    onAddStoryClick = {
                        navigator.push(com.krietiva.feature.stories.presentation.screen.CreateStoryScreen())
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    modifier = Modifier.fillMaxWidth(),
                    edgePadding = 16.dp
                ) {
                    ChatTab.values().forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = { Text(tab.title) }
                        )
                    }
                }

                if (state.isLoading && state.chats.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (state.chats.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No chats yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    val allChats = state.chats.map { ChatListItem.RegularChat(it) }.sortedByDescending { item ->
                        when (item) {
                            is ChatListItem.RegularChat -> item.chat.updatedAt
                        }
                    }

                    val isDealChat: (Chat) -> Boolean = { c ->
                        val desc = c.description.orEmpty()
                        val nm = c.name.orEmpty()
                        desc.startsWith("DEAL_SCOPED:") ||
                            nm.startsWith("[Task]") ||
                            nm.startsWith("[Deal]") ||
                            nm.startsWith("[Campaign]") ||
                            nm.startsWith("[Challenge]") ||
                            nm.startsWith("[Amplify]")
                    }

                    val tabFilteredChats = when (selectedTab) {
                        ChatTab.ALL -> allChats
                        ChatTab.DIRECT -> allChats.filter { 
                            it is ChatListItem.RegularChat && it.chat.type == ChatType.DIRECT && !isDealChat(it.chat)
                        }
                        ChatTab.GROUP -> allChats.filter { 
                            it is ChatListItem.RegularChat && it.chat.type == ChatType.GROUP && !isDealChat(it.chat)
                        }
                        ChatTab.DEALS -> allChats.filter {
                            it is ChatListItem.RegularChat && isDealChat(it.chat)
                        }
                        ChatTab.UNREAD -> allChats.filter { item ->
                            when (item) {
                                is ChatListItem.RegularChat -> item.chat.unreadCount > 0
                            }
                        }
                        ChatTab.ARCHIVED -> allChats.filter { false }
                        ChatTab.FAVORITES -> allChats.filter { false }
                    }

                    val filteredChats = if (searchQuery.isBlank()) {
                        tabFilteredChats
                    } else {
                        tabFilteredChats.filter { item ->
                            when (item) {
                                is ChatListItem.RegularChat -> {
                                    val chat = item.chat
                                    val otherPart = if (chat.type == ChatType.DIRECT) {
                                        chat.participants.firstOrNull { it.userId != state.currentUserId && it.user?.id != state.currentUserId }
                                            ?: chat.participants.firstOrNull { it.userId != state.currentUserId }
                                    } else null
                                    val chatName = if (chat.type == ChatType.GROUP) (chat.name ?: "") else (otherPart?.user?.displayName ?: chat.name ?: "")
                                    val username = otherPart?.user?.username ?: ""
                                    chatName.contains(searchQuery, ignoreCase = true) || 
                                    username.contains(searchQuery, ignoreCase = true)
                                }
                            }
                        }
                    }

                    if (filteredChats.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    when (selectedTab) {
                                        ChatTab.ALL -> "No chats found"
                                        ChatTab.DIRECT -> "No direct chats found"
                                        ChatTab.GROUP -> "No groups found"
                                        ChatTab.DEALS -> "No active Gig, Campaign or Challenge chats yet"
                                        ChatTab.UNREAD -> "No unread chats"
                                        ChatTab.ARCHIVED -> "No archived chats"
                                        ChatTab.FAVORITES -> "No favorite chats"
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            items(filteredChats, key = { 
                                when (it) {
                                    is ChatListItem.RegularChat -> "chat_${it.chat.id}"
                                }
                            }) { item ->
                                when (item) {
                                    is ChatListItem.RegularChat -> {
                                        val otherParticipant = if (item.chat.type == ChatType.DIRECT) {
                                            item.chat.participants.firstOrNull { it.userId != state.currentUserId && it.user?.id != state.currentUserId }
                                                ?: item.chat.participants.firstOrNull { it.userId != state.currentUserId }
                                        } else null

                                        val title = if (item.chat.type == ChatType.GROUP) 
                                            (item.chat.name ?: "Group Chat") 
                                        else 
                                            (otherParticipant?.user?.displayName ?: item.chat.name ?: "Chat")

                                        val otherUserId = otherParticipant?.user?.id ?: otherParticipant?.userId
                                        val peerStoryGroup = if (item.chat.type == ChatType.DIRECT && otherUserId != null && otherUserId != state.currentUserId) {
                                            storiesState.storyGroups.firstOrNull { it.creator.id == otherUserId }
                                        } else null
                                        val hasUnviewedStory = peerStoryGroup?.stories?.any { !it.isViewed } == true
                                        val draftsMap by com.krietiva.feature.chat.presentation.ChatDraftStore.drafts.collectAsState()
                                        val chatDraft = draftsMap[item.chat.id]

                                        ChatItem(
                                            chat = item.chat,
                                            currentUserId = state.currentUserId,
                                            hasActiveStory = peerStoryGroup != null,
                                            hasUnviewedStory = hasUnviewedStory,
                                            draftText = chatDraft,
                                            onAvatarClick = if (peerStoryGroup != null) {
                                                {
                                                    val allGroups = if (storiesState.myStories != null) {
                                                        listOf(storiesState.myStories!!) + storiesState.storyGroups
                                                    } else storiesState.storyGroups
                                                    val idx = allGroups.indexOfFirst { it.creator.id == peerStoryGroup.creator.id }.coerceAtLeast(0)
                                                    navigator.push(
                                                        StoryViewerScreen(
                                                            initialGroupIndex = idx,
                                                            storyGroups = allGroups,
                                                            onStoryViewed = { storiesViewModel.markStoryAsViewed(it) },
                                                            onStoryDeleted = { storiesViewModel.deleteStory(it) },
                                                            currentUserId = currentUserId
                                                        )
                                                    )
                                                }
                                            } else null
                                        ) {
                                            navigator.push(ChatRoomScreen(
                                                item.chat.id, 
                                                title
                                            ))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

enum class ChatTab(val title: String) {
    ALL("All"),
    DIRECT("Direct"),
    GROUP("Groups"),
    DEALS("Deals"),
    UNREAD("Unread"),
    ARCHIVED("Archived"),
    FAVORITES("Favorites")
}

sealed class ChatListItem {
    data class RegularChat(val chat: Chat) : ChatListItem()
}

@Composable
fun ChatItem(
    chat: Chat,
    currentUserId: String,
    hasActiveStory: Boolean = false,
    hasUnviewedStory: Boolean = false,
    draftText: String? = null,
    onAvatarClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val storyRingColor = if (hasUnviewedStory) Color(0xFFFDE014) else Color(0xFF94A3B8) // Yellow if unviewed, grey if viewed
    val otherParticipant = if (chat.type == ChatType.DIRECT) {
        chat.participants.firstOrNull { it.userId != currentUserId && it.user?.id != currentUserId }
            ?: chat.participants.firstOrNull { it.userId != currentUserId }
    } else null

    val isDeal = chat.description.orEmpty().startsWith("DEAL_SCOPED:") ||
        chat.name.orEmpty().let {
            it.startsWith("[Task]") || it.startsWith("[Deal]") || it.startsWith("[Campaign]") ||
                it.startsWith("[Challenge]") || it.startsWith("[Amplify]")
        }
    val dealTypeLabel = when {
        chat.description.orEmpty().contains("SERVICE_TASK") || chat.name.orEmpty().startsWith("[Task]") -> "Service Task"
        chat.name.orEmpty().startsWith("[Campaign]") -> "Campaign"
        chat.name.orEmpty().startsWith("[Challenge]") -> "Challenge"
        chat.name.orEmpty().startsWith("[Amplify]") -> "Amplify"
        else -> "Deal"
    }
    val avatarUrl = if (chat.type == ChatType.GROUP) chat.avatarUrl else (otherParticipant?.user?.avatarUrl ?: chat.avatarUrl)
    val displayName = if (chat.type == ChatType.GROUP) (chat.name ?: "Group Chat") else (otherParticipant?.user?.displayName ?: chat.name ?: "Chat")
    val username = otherParticipant?.user?.username ?: ""
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isDeal) {
            // Dual overlapping avatars for Deals chats (task creator & requester)
            val firstUser = chat.participants.getOrNull(0)?.user
            val secondUser = chat.participants.getOrNull(1)?.user ?: firstUser
            Box(modifier = Modifier.width(56.dp).height(52.dp)) {
                Surface(
                    modifier = Modifier.size(34.dp).align(Alignment.TopStart).clip(CircleShape),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    if (firstUser?.avatarUrl != null) {
                        AsyncImage(
                            model = firstUser.avatarUrl,
                            contentDescription = firstUser.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text((firstUser?.displayName ?: "C").take(1).uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.BottomEnd)
                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    if (secondUser?.avatarUrl != null) {
                        AsyncImage(
                            model = secondUser.avatarUrl,
                            contentDescription = secondUser.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text((secondUser?.displayName ?: "R").take(1).uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Avatar with optional yellow story ring
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .then(
                        if (hasActiveStory) {
                            Modifier.border(2.5.dp, storyRingColor, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (onAvatarClick != null) Modifier.clickable(onClick = onAvatarClick) else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .size(if (hasActiveStory) 46.dp else 52.dp)
                        .clip(CircleShape),
                    color = if (chat.type == ChatType.GROUP)
                        MaterialTheme.colorScheme.secondaryContainer
                    else
                        MaterialTheme.colorScheme.surfaceVariant
                ) {
                    if (chat.type == ChatType.GROUP) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("👥", fontSize = 24.sp)
                        }
                    } else if (avatarUrl != null) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "$displayName avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = displayName.take(1).uppercase(),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                
                Text(
                    text = formatTime(chat.updatedAt),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val lastMsg = chat.latestMessage
                    if (lastMsg != null && lastMsg.senderId == currentUserId) {
                        val (tick, tickColor) = when (lastMsg.status.lowercase()) {
                            "read" -> "✓✓" to Color(0xFF64B5F6)
                            "delivered" -> "✓✓" to Color(0xFFFFCC00)
                            else -> "✓" to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(tick, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tickColor)
                    }
                    if (isDeal) {
                        Text(
                            "$dealTypeLabel •",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (chat.type == ChatType.GROUP) {
                        Text("👥", fontSize = 12.sp)
                    }
                    if (!draftText.isNullOrBlank()) {
                        Text(
                            text = "Draft: $draftText",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = lastMsg?.payload ?: "Started a chat",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (chat.unreadCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun formatTime(instant: Instant): String {
    if (instant == Instant.DISTANT_PAST) return ""
    val dateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    val hour = if (dateTime.hour % 12 == 0) 12 else dateTime.hour % 12
    val amPm = if (dateTime.hour < 12) "AM" else "PM"
    val minute = dateTime.minute.toString().padStart(2, '0')
    return "$hour:$minute $amPm"
}

@Composable
fun ChatFloatingActionMenu(
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onNewStory: () -> Unit,
    onNewDirectChat: () -> Unit,
    onNewGroup: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChatMenuOption(
                    icon = "📸",
                    label = "New Story",
                    onClick = onNewStory
                )

                ChatMenuOption(
                    icon = "👥",
                    label = "New Group",
                    onClick = onNewGroup
                )
                
                ChatMenuOption(
                    icon = "💬",
                    label = "New Chat",
                    onClick = onNewDirectChat
                )
            }
        }
        
        FloatingActionButton(
            onClick = { onExpandChange(!expanded) },
            containerColor = androidx.compose.ui.graphics.Color(0xFFFFCC00)
        ) {
            Icon(
                painter = painterResource(if (expanded) Res.drawable.ic_close else Res.drawable.ic_add),
                contentDescription = if (expanded) "Close menu" else "Open menu",
                tint = androidx.compose.ui.graphics.Color.Black
            )
        }
    }
}

@Composable
fun ChatMenuOption(
    icon: String,
    label: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp
        ) {
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
        }
        
        FloatingActionButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp),
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(icon, fontSize = 20.sp)
        }
    }
}
