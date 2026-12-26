package com.krietiva.feature.shorts.presentation.screen

import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.ic_arrow_back
import Krietiva.composeapp.generated.resources.ic_bookmark
import Krietiva.composeapp.generated.resources.ic_bookmark_border
import Krietiva.composeapp.generated.resources.ic_comment
import Krietiva.composeapp.generated.resources.ic_favorite
import Krietiva.composeapp.generated.resources.ic_favorite_border
import Krietiva.composeapp.generated.resources.ic_pause
import Krietiva.composeapp.generated.resources.ic_play_arrow
import Krietiva.composeapp.generated.resources.ic_share
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import com.krietiva.com.core.network.NetworkResult
import com.krietiva.com.core.security.TokenManager
import com.krietiva.com.core.ui.components.HashtagMentionText
import com.krietiva.com.core.ui.components.VideoPlayer
import com.krietiva.com.core.util.ShareManager
import com.krietiva.feature.comments.domain.model.ContentType
import com.krietiva.feature.comments.presentation.screen.CommentsBottomSheet
import com.krietiva.feature.comments.presentation.viewmodel.CommentsViewModel
import com.krietiva.feature.shorts.domain.model.Short
import com.krietiva.feature.shorts.domain.repository.ShortsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/**
 * Full-screen swipeable vertical player for viewing a user's uploaded shorts from their Profile.
 */
class ProfileShortsPlayerScreen(
    private val shorts: List<Short>,
    private val initialIndex: Int = 0
) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val shortsRepository = koinInject<ShortsRepository>()
        val tokenManager = koinInject<TokenManager>()
        val shareManager = koinInject<ShareManager>()
        val scope = rememberCoroutineScope()

        var items by remember { mutableStateOf(shorts) }
        var currentUserId by remember { mutableStateOf<String?>(null) }
        var showCommentsFor by remember { mutableStateOf<Short?>(null) }

        LaunchedEffect(Unit) {
            currentUserId = tokenManager.getUserId()
        }

        val safeInitialIndex = initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        val pagerState = rememberPagerState(
            initialPage = safeInitialIndex,
            pageCount = { items.size }
        )

        LaunchedEffect(pagerState.currentPage, items) {
            items.getOrNull(pagerState.currentPage)?.let { short ->
                scope.launch { shortsRepository.incrementView(short.id) }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (items.isNotEmpty()) {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val short = items.getOrNull(page) ?: return@VerticalPager
                    ProfileShortPage(
                        short = short,
                        isActive = page == pagerState.currentPage,
                        isCommentsOpen = showCommentsFor != null,
                        onLike = {
                            scope.launch {
                                val prev = short
                                items = items.map {
                                    if (it.id == short.id) it.copy(
                                        isLiked = !it.isLiked,
                                        likesCount = (it.likesCount + if (it.isLiked) -1 else 1).coerceAtLeast(0)
                                    ) else it
                                }
                                when (val result = shortsRepository.toggleLike(short.id)) {
                                    is NetworkResult.Success -> {
                                        items = items.map {
                                            if (it.id == short.id) it.copy(
                                                isLiked = result.data.liked,
                                                likesCount = result.data.likesCount ?: it.likesCount
                                            ) else it
                                        }
                                    }
                                    is NetworkResult.Error -> {
                                        items = items.map { if (it.id == short.id) prev else it }
                                    }
                                    else -> {}
                                }
                            }
                        },
                        onComment = {
                            if (currentUserId != null) {
                                showCommentsFor = short
                            }
                        },
                        onBookmark = {
                            scope.launch {
                                val prev = short
                                items = items.map {
                                    if (it.id == short.id) it.copy(isBookmarked = !it.isBookmarked) else it
                                }
                                when (val result = shortsRepository.toggleBookmark(short.id)) {
                                    is NetworkResult.Success -> {
                                        items = items.map {
                                            if (it.id == short.id) it.copy(isBookmarked = result.data.liked) else it
                                        }
                                    }
                                    is NetworkResult.Error -> {
                                        items = items.map { if (it.id == short.id) prev else it }
                                    }
                                    else -> {}
                                }
                            }
                        },
                        onShare = {
                            scope.launch {
                                shareManager.share(
                                    text = "Check out this short by @${short.creator.username}: ${short.caption}",
                                    url = "https://Krietiva.com/shorts/${short.id}"
                                )
                            }
                        }
                    )
                }
            }

            // Top back button overlay
            IconButton(
                onClick = { navigator.pop() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_arrow_back),
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            showCommentsFor?.let { short ->
                currentUserId?.let { userId ->
                    val commentsViewModel = koinScreenModel<CommentsViewModel> {
                        parametersOf(ContentType.SHORT, short.id, userId)
                    }
                    CommentsBottomSheet(
                        viewModel = commentsViewModel,
                        onDismiss = { showCommentsFor = null },
                        onProfileClick = { showCommentsFor = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileShortPage(
    short: Short,
    isActive: Boolean,
    isCommentsOpen: Boolean,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onBookmark: () -> Unit,
    onShare: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(isActive) }
    var showPlayPauseIcon by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }

    LaunchedEffect(isActive, isCommentsOpen) {
        isPlaying = isActive && !isCommentsOpen
    }

    LaunchedEffect(showPlayPauseIcon) {
        if (showPlayPauseIcon) {
            delay(1500)
            showPlayPauseIcon = false
        }
    }

    DisposableEffect(short.id) {
        onDispose { isPlaying = false }
    }

    val imageUrls = remember(short.id, short.mediaType, short.mediaUrls, short.videoUrl) {
        val fromMedia = short.mediaUrls.filter { it.isNotBlank() }
        val isImgType = short.mediaType.equals("PHOTO", true) ||
            short.mediaType.equals("IMAGE", true) ||
            short.mediaType.equals("CAROUSEL", true)
        fun looksLikeImage(url: String): Boolean {
            val clean = url.substringBefore("?").lowercase()
            return clean.endsWith(".jpg") || clean.endsWith(".jpeg") || clean.endsWith(".png") ||
                clean.endsWith(".webp") || clean.endsWith(".gif") || clean.endsWith(".heic")
        }
        when {
            fromMedia.isNotEmpty() && (isImgType || fromMedia.any { looksLikeImage(it) }) -> fromMedia
            isImgType && short.videoUrl.isNotBlank() -> listOf(short.videoUrl)
            short.videoUrl.isNotBlank() && looksLikeImage(short.videoUrl) ->
                short.videoUrl.split(",").map { it.trim() }.filter { it.isNotBlank() }
            else -> emptyList()
        }
    }
    val isPhoto = imageUrls.isNotEmpty()
    val isLandscape = (short.aspectRatio ?: 0f) > 1.1f

    Box(modifier = Modifier.fillMaxSize()) {
        if (isPhoto) {
            val pagerState = androidx.compose.foundation.pager.rememberPagerState(
                initialPage = 0,
                pageCount = { imageUrls.size }
            )
            androidx.compose.foundation.pager.VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val imgUrl = imageUrls[page]
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    AsyncImage(
                        model = imgUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().blur(28.dp),
                        contentScale = ContentScale.Crop
                    )
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                    AsyncImage(
                        model = imgUrl,
                        contentDescription = short.caption,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            }
            if (imageUrls.size > 1) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    repeat(imageUrls.size) { index ->
                        val selected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .width(if (selected) 5.dp else 4.dp)
                                .height(if (selected) 18.dp else 6.dp)
                                .background(
                                    if (selected) Color.White else Color.White.copy(alpha = 0.45f),
                                    RoundedCornerShape(3.dp)
                                )
                        )
                    }
                }
            }
        } else {
            if (isLandscape) {
                AsyncImage(
                    model = short.thumbnailUrl ?: short.videoUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().blur(24.dp),
                    contentScale = ContentScale.Crop
                )
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
            }

            VideoPlayer(
                url = short.videoUrl,
                isPlaying = isPlaying,
                modifier = if (isLandscape && short.aspectRatio != null)
                    Modifier.fillMaxWidth().aspectRatio(short.aspectRatio).align(Alignment.Center)
                else
                    Modifier.fillMaxSize(),
                onPlaybackStateChanged = { playing -> isPlaying = playing },
                onProgressUpdate = { pos, dur ->
                    currentPosition = pos
                    duration = dur
                },
                seekToPosition = null
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        isPlaying = !isPlaying
                        showPlayPauseIcon = true
                    },
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(visible = showPlayPauseIcon, enter = fadeIn(), exit = fadeOut()) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = if (isPlaying) painterResource(Res.drawable.ic_pause)
                            else painterResource(Res.drawable.ic_play_arrow),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }
        }

        // Bottom gradient + caption
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                    )
                )
                .padding(start = 16.dp, end = 80.dp, top = 60.dp, bottom = 36.dp)
        ) {
            Text(
                text = "@${short.creator.username}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            if (short.caption.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                HashtagMentionText(
                    text = short.caption,
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 3,
                    onHashtagClick = {},
                    onMentionClick = {}
                )
            }
            short.musicTrack?.let {
                Spacer(Modifier.height(6.dp))
                Text("🎵 $it", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }

        // Right action panel
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            AsyncImage(
                model = short.creator.avatarUrl,
                contentDescription = "Creator",
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color.White, CircleShape),
                contentScale = ContentScale.Crop
            )

            PlayerActionButton(
                icon = {
                    Icon(
                        painter = if (short.isLiked) painterResource(Res.drawable.ic_favorite)
                        else painterResource(Res.drawable.ic_favorite_border),
                        contentDescription = "Like",
                        tint = if (short.isLiked) Color.Red else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                },
                label = formatPlayerCount(short.likesCount),
                onClick = onLike
            )

            PlayerActionButton(
                icon = {
                    Icon(
                        painter = painterResource(Res.drawable.ic_comment),
                        contentDescription = "Comment",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                },
                label = formatPlayerCount(short.commentsCount),
                onClick = onComment
            )

            PlayerActionButton(
                icon = {
                    Icon(
                        painter = if (short.isBookmarked) painterResource(Res.drawable.ic_bookmark)
                        else painterResource(Res.drawable.ic_bookmark_border),
                        contentDescription = "Save",
                        tint = if (short.isBookmarked) Color(0xFFFFD700) else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                },
                label = "Save",
                onClick = onBookmark
            )

            PlayerActionButton(
                icon = {
                    Icon(
                        painter = painterResource(Res.drawable.ic_share),
                        contentDescription = "Share",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                },
                label = "Share",
                onClick = onShare
            )
        }

        if (!isPhoto && duration > 0) {
            LinearProgressIndicator(
                progress = { (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
        }
    }
}

@Composable
private fun PlayerActionButton(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = onClick
        )
    ) {
        icon()
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

private fun formatPlayerCount(count: Int): String {
    return when {
        count >= 1_000_000 -> "${count / 1_000_000}M"
        count >= 1_000 -> "${count / 1_000}K"
        else -> count.toString()
    }
}
