package com.krietiva.feature.stories.presentation.screen
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape


import org.jetbrains.compose.resources.painterResource
import Krietiva.composeapp.generated.resources.Res
import Krietiva.composeapp.generated.resources.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import com.krietiva.com.core.upload.BackgroundUploader
import com.krietiva.com.core.upload.UploadType
import com.krietiva.feature.stories.domain.model.StoryPrivacy
import com.krietiva.com.core.ui.components.HashtagMentionVisualTransformation
import com.krietiva.com.core.ui.components.VideoPlayer
import io.github.vinceglb.filekit.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.core.PickerMode
import io.github.vinceglb.filekit.core.PickerType
import kotlinx.coroutines.launch

class CreateStoryScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        var mediaPath by remember { mutableStateOf<String?>(null) }
        var isVideo by remember { mutableStateOf(false) }
        var caption by remember { mutableStateOf("") }
        var selectedPrivacy by remember { mutableStateOf(StoryPrivacy.PUBLIC) }

        val launcher = rememberFilePickerLauncher(
            type = PickerType.ImageAndVideo,
            mode = PickerMode.Single,
            title = "Pick Media for Story"
        ) { file ->
            if (file != null) {
                mediaPath = com.krietiva.com.core.util.FileStreamer.getFilePathOrUri(file)
                isVideo = file.name.endsWith(".mp4", ignoreCase = true) ||
                    file.name.endsWith(".mov", ignoreCase = true) ||
                    file.name.endsWith(".mkv", ignoreCase = true) ||
                    file.name.endsWith(".webm", ignoreCase = true)
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Create Story", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(painterResource(Res.drawable.ic_close), contentDescription = "Close")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            bottomBar = {
                val storyRepository = org.koin.compose.koinInject<com.krietiva.feature.stories.domain.repository.StoryRepository>()
                val scope = rememberCoroutineScope()
                BottomAppBar(
                    modifier = Modifier.imePadding().navigationBarsPadding(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    TextField(
                        value = caption,
                        onValueChange = { caption = it },
                        placeholder = { Text("Add a caption or write a text story... (# @)") },
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        visualTransformation = HashtagMentionVisualTransformation(
                            baseColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    FloatingActionButton(
                        onClick = {
                            val path = mediaPath
                            if (path != null) {
                                BackgroundUploader.enqueueUpload(
                                    type = UploadType.STORY,
                                    filePath = path,
                                    caption = caption,
                                    additionalData = mapOf(
                                        "MEDIA_TYPE" to if (isVideo) "video" else "image",
                                        "PRIVACY" to selectedPrivacy.name,
                                        "EXPIRES_IN_HOURS" to "24"
                                    )
                                )
                                navigator.pop()
                            } else if (caption.isNotBlank()) {
                                // Text-only story without media
                                scope.launch {
                                    storyRepository.createStory(
                                        mediaUrl = "",
                                        mediaType = "text",
                                        text = caption.trim(),
                                        privacy = selectedPrivacy,
                                        expiresInHours = 24
                                    )
                                    navigator.pop()
                                }
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp)
                    ) {
                        Icon(painterResource(Res.drawable.ic_send), contentDescription = "Post Story")
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(Color.Black)
            ) {
                if (mediaPath != null) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (isVideo) {
                            VideoPlayer(
                                url = mediaPath!!,
                                isPlaying = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            AsyncImage(
                                model = mediaPath,
                                contentDescription = "Story Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        IconButton(
                            onClick = { mediaPath = null },
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                        ) {
                            Icon(painterResource(Res.drawable.ic_close), contentDescription = "Remove media", tint = Color.White)
                        }
                    }
                } else if (caption.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    listOf(Color(0xFF1F1C2C), Color(0xFF928DAB))
                                )
                            )
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = caption,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        IconButton(
                            onClick = { launcher.launch() },
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Icon(
                                painterResource(Res.drawable.ic_image), 
                                contentDescription = "Pick Media",
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Tap to pick a photo or video",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
