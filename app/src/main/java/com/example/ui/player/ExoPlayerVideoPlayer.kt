package com.example.ui.player

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.SignalWifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.SirTvNetworkClient
import com.example.data.StreamServer
import com.example.ui.theme.DarkBackground
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun ExoPlayerVideoPlayer(
    server: StreamServer?,
    isResolving: Boolean,
    errorMessage: String?,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val allCandidates = remember(server) {
        if (server == null) emptyList()
        else listOf(server.streamUrl) + server.fallbackUrls
    }

    var candidateIndex by remember(server) { mutableIntStateOf(0) }
    var isWaitingForFirstFrame by remember(server) { mutableStateOf(true) }
    var isRebuffering by remember(server) { mutableStateOf(false) }
    var isPlayingNow by remember(server) { mutableStateOf(false) }
    var playbackFailedAll by remember(server) { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }

    val activeUrl = allCandidates.getOrNull(candidateIndex)

    val exoPlayer = remember(context) {
        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowMultipleAdaptiveSelections(true)
                .build()
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 6_000,
                /* maxBufferMs = */ 25_000,
                /* bufferForPlaybackMs = */ 1_200,
                /* bufferForPlaybackAfterRebufferMs = */ 2_500
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                isWaitingForFirstFrame = false
                isRebuffering = false
                playbackFailedAll = false
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingNow = isPlaying
                if (isPlaying) {
                    isWaitingForFirstFrame = false
                    isRebuffering = false
                    playbackFailedAll = false
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> {
                        isWaitingForFirstFrame = false
                        isRebuffering = false
                        playbackFailedAll = false
                    }
                    Player.STATE_BUFFERING -> {
                        if (!exoPlayer.isPlaying) {
                            isRebuffering = true
                        }
                    }
                    Player.STATE_ENDED, Player.STATE_IDLE -> {
                        isRebuffering = false
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (candidateIndex + 1 < allCandidates.size) {
                    candidateIndex += 1
                } else {
                    isWaitingForFirstFrame = false
                    isRebuffering = false
                    isPlayingNow = false
                    playbackFailedAll = true
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> if (activeUrl != null && !playbackFailedAll) exoPlayer.play()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Entering fullscreen starts with zero UI immediately
    LaunchedEffect(isFullscreen) {
        if (isFullscreen) {
            controlsVisible = false
        }
    }

    // Auto-hide controls after 2.8 seconds of playback
    LaunchedEffect(controlsVisible, isPlayingNow, isFullscreen) {
        if (controlsVisible && isPlayingNow) {
            delay(2_800L)
            controlsVisible = false
        }
    }

    // Load active candidate stream into ExoPlayer via OkHttpDataSource
    LaunchedEffect(activeUrl, server) {
        if (activeUrl != null && server != null) {
            isWaitingForFirstFrame = true
            isRebuffering = false
            isPlayingNow = false
            playbackFailedAll = false

            val headers = buildMap {
                if (server.referer.isNotBlank()) put("Referer", server.referer)
                if (server.origin.isNotBlank()) put("Origin", server.origin)
            }

            val dataSourceFactory = OkHttpDataSource.Factory(SirTvNetworkClient.okHttpClient)
                .setUserAgent(SirTvNetworkClient.DEFAULT_USER_AGENT)
                .setDefaultRequestProperties(headers)

            val mediaItemBuilder = MediaItem.Builder()
                .setUri(activeUrl)
                .apply {
                    if (server.isHls) {
                        setMimeType(MimeTypes.APPLICATION_M3U8)
                        setLiveConfiguration(
                            MediaItem.LiveConfiguration.Builder()
                                .setTargetOffsetMs(4_000)
                                .setMinOffsetMs(2_000)
                                .setMaxOffsetMs(12_000)
                                .build()
                        )
                    }
                }

            val mediaItem = mediaItemBuilder.build()

            val mediaSource = if (server.isHls) {
                HlsMediaSource.Factory(dataSourceFactory)
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(mediaItem)
            } else {
                DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(mediaItem)
            }

            exoPlayer.setMediaSource(mediaSource)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    val containerModifier = if (isFullscreen) {
        modifier
            .fillMaxSize()
            .background(Color.Black)
    } else {
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
    }

    val showLoading = isResolving || (
        !playbackFailedAll &&
            activeUrl != null &&
            !isPlayingNow &&
            (isWaitingForFirstFrame || isRebuffering)
        )

    val tapSource = remember { MutableInteractionSource() }

    Box(
        modifier = containerModifier.clickable(
            interactionSource = tapSource,
            indication = null,
            enabled = activeUrl != null && !playbackFailedAll
        ) {
            controlsVisible = !controlsVisible
        },
        contentAlignment = Alignment.Center
    ) {
        if (activeUrl != null && !playbackFailedAll) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        keepScreenOn = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player != exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("native_exoplayer_view")
            )
        }

        // Compose tap-to-reveal overlay: completely hidden (zero UI) during fullscreen and idle playback
        AnimatedVisibility(
            visible = controlsVisible && activeUrl != null && !playbackFailedAll,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
            ) {
                // Center Play / Pause
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlayingNow) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlayingNow) "إيقاف مؤقت" else "تشغيل",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Bottom-end minimalist glass control strip (48dp touch targets)
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                exoPlayer.volume = if (isMuted) 0f else 1f
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "تشغيل الصوت" else "كتم الصوت",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (!isFullscreen) {
                            IconButton(
                                onClick = {
                                    candidateIndex = 0
                                    onRetry()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "تحديث",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                controlsVisible = false
                                onToggleFullscreen()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                contentDescription = if (isFullscreen) "إنهاء ملء الشاشة" else "ملء الشاشة",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // Minimal loading indicator only while resolving or waiting for first frame
        if (showLoading) {
            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp
                    )
                    if (isResolving) {
                        Text(
                            text = "جاري الاتصال...",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Error state
        if (!isResolving && (server == null || playbackFailedAll)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkBackground)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.SignalWifiOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = errorMessage ?: "البث غير متاح حالياً",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.size(12.dp))
                Button(
                    onClick = {
                        candidateIndex = 0
                        onRetry()
                    },
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("player_retry_button")
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
