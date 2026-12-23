package com.krietiva.com.core.ui.components

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.krietiva.com.core.theme.KrietivaColors
import java.io.File

@OptIn(UnstableApi::class)
private object VideoDiskCache {
    private var simpleCache: SimpleCache? = null
    private const val MAX_CACHE_BYTES = 150L * 1024L * 1024L // 150 MB LRU disk cache

    @Synchronized
    fun get(context: Context): SimpleCache {
        return simpleCache ?: SimpleCache(
            File(context.cacheDir, "krietiva_video_cache"),
            LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
            StandaloneDatabaseProvider(context)
        ).also { simpleCache = it }
    }
}

@OptIn(UnstableApi::class)
@Composable
actual fun VideoPlayer(
    url: String,
    isPlaying: Boolean,
    modifier: Modifier,
    onPlaybackStateChanged: (Boolean) -> Unit,
    onProgressUpdate: (currentPosition: Long, duration: Long) -> Unit,
    seekToPosition: Long?
) {
    val context = LocalContext.current
    var isBuffering by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    // Dynamically choose ZOOM only for vertical 9:16-ish videos; FIT for 1:1, 4:4, 4:5, 16:9
    var shouldZoomToFill by remember { mutableStateOf(false) }

    val exoPlayer = remember(url) {
        val isLocalUri = url.startsWith("content://") || url.startsWith("file://") || url.startsWith("/")
        val mediaSourceFactory = if (isLocalUri) {
            DefaultMediaSourceFactory(DefaultDataSource.Factory(context))
        } else {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(30_000)
            val cacheFactory = CacheDataSource.Factory()
                .setCache(VideoDiskCache.get(context))
                .setUpstreamDataSourceFactory(httpFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            DefaultMediaSourceFactory(cacheFactory)
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs */ 2_000,
                /* maxBufferMs */ 25_000,
                /* bufferForPlaybackMs */ 800,
                /* bufferForPlaybackAfterRebufferMs */ 1_500
            )
            .build()

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(url))
                prepare()
                playWhenReady = isPlaying
                repeatMode = Player.REPEAT_MODE_ONE

                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        onPlaybackStateChanged(playing)
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            val ratio = videoSize.height.toFloat() / videoSize.width.toFloat()
                            // Only force edge-to-edge zoom for tall portrait (~9:16) videos.
                            // 1:1 (1.0), 4:4 (1.0), 4:5 (1.25), and 16:9 (0.56) fit without cropping.
                            shouldZoomToFill = ratio >= 1.55f
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        isBuffering = playbackState == Player.STATE_BUFFERING
                        hasError = playbackState == Player.STATE_IDLE && errorMessage.isNotEmpty()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        hasError = true
                        errorMessage = error.message ?: "Video playback error"
                        println("ExoPlayer Error: ${error.message}")
                    }
                })
            }
    }

    LaunchedEffect(isPlaying) {
        if (!hasError) {
            exoPlayer.playWhenReady = isPlaying
        }
    }

    LaunchedEffect(seekToPosition) {
        seekToPosition?.let {
            exoPlayer.seekTo(it)
        }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            kotlinx.coroutines.delay(100)
            onProgressUpdate(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0))
        }
    }

    LaunchedEffect(url) {
        hasError = false
        errorMessage = ""
        isBuffering = true
    }

    DisposableEffect(url) {
        onDispose {
            exoPlayer.release()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    resizeMode = if (shouldZoomToFill) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                view.resizeMode = if (shouldZoomToFill) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && !hasError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = KrietivaColors.Primary)
            }
        }

        if (hasError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Failed to load video",
                    color = Color.White
                )
            }
        }
    }
}
