package com.example.ui.screens

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.example.data.model.Movie
import com.example.localization.LocalStrings
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDuration
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderNavy
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.DeepSlateNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    movie: Movie,
    preferredQuality: String,
    onQualitySelected: (String) -> Unit,
    onSavePlaybackPosition: (String, Long) -> Unit,
    onRecordView: (String) -> Unit,
    onRecordDownload: (Movie) -> Unit,
    onShareMovie: (Movie) -> Unit,
    onReportMovie: (Movie) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val activity = context as? Activity

    var isFullscreen by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableLongStateOf(movie.lastPositionMs) }
    var durationMs by remember { mutableLongStateOf(movie.durationMs.coerceAtLeast(1L)) }
    var volumeLevel by remember { mutableFloatStateOf(1f) }
    var isMuted by remember { mutableStateOf(false) }
    var subtitlesEnabled by remember { mutableStateOf(!movie.subtitleUrl.isNullOrBlank()) }
    var qualityLabel by remember { mutableStateOf(preferredQuality) }
    var qualityMenuOpen by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }

    val trackSelector = remember { DefaultTrackSelector(context) }

    val exoPlayer = remember(movie.id, movie.videoUrl) {
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                val mediaBuilder = MediaItem.Builder()
                    .setUri(movie.videoUrl)
                if (!movie.subtitleUrl.isNullOrBlank()) {
                    val subMime = if (movie.subtitleUrl.lowercase().contains(".vtt")) {
                        MimeTypes.TEXT_VTT
                    } else {
                        MimeTypes.APPLICATION_SUBRIP
                    }
                    val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(movie.subtitleUrl))
                        .setMimeType(subMime)
                        .setLanguage(movie.subtitleLanguage ?: "en")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                    mediaBuilder.setSubtitleConfigurations(listOf(subConfig))
                }
                setMediaItem(mediaBuilder.build())
                if (movie.lastPositionMs > 0L) {
                    seekTo(movie.lastPositionMs)
                }
                playWhenReady = true
                prepare()
            }
    }

    LaunchedEffect(qualityLabel) {
        val paramsBuilder = trackSelector.buildUponParameters()
        when (qualityLabel) {
            "1080p" -> paramsBuilder.setMaxVideoSize(1920, 1080)
            "720p" -> paramsBuilder.setMaxVideoSize(1280, 720)
            "480p" -> paramsBuilder.setMaxVideoSize(854, 480)
            else -> paramsBuilder.clearVideoSizeConstraints()
        }
        trackSelector.parameters = paramsBuilder.build()
    }

    LaunchedEffect(subtitlesEnabled) {
        trackSelector.parameters = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
            .build()
    }

    LaunchedEffect(movie.id) {
        onRecordView(movie.id)
    }

    LaunchedEffect(isFullscreen) {
        activity?.let { act ->
            val window = act.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(1L)
                    playerError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = error.localizedMessage ?: "Unable to stream video URL."
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            onSavePlaybackPosition(movie.id, exoPlayer.currentPosition)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            currentPositionMs = exoPlayer.currentPosition
            if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
            tick++
            if (tick % 5 == 0 && exoPlayer.currentPosition > 0L) {
                onSavePlaybackPosition(movie.id, exoPlayer.currentPosition)
            }
            delay(1000L)
        }
    }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .let { if (!isFullscreen) it.statusBarsPadding().navigationBarsPadding() else it }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .let { if (isFullscreen) it.fillMaxSize() else it.aspectRatio(16f / 9f) }
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showControls = !showControls }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering && playerError == null) {
                CircularProgressIndicator(
                    color = ElectricCyan,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            if (playerError != null) {
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                ) {
                    Text(
                        text = playerError ?: "",
                        color = CrimsonAlert,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(10.dp)
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (isFullscreen) isFullscreen = false else onBack()
                                },
                                modifier = Modifier.testTag("player_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary)
                            }
                            Text(
                                text = movie.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!movie.subtitleUrl.isNullOrBlank()) {
                                IconButton(
                                    onClick = { subtitlesEnabled = !subtitlesEnabled },
                                    modifier = Modifier.testTag("player_subtitle_toggle")
                                ) {
                                    Icon(
                                        Icons.Default.Subtitles,
                                        contentDescription = if (subtitlesEnabled) strings.playerSubtitlesOn else strings.playerSubtitlesOff,
                                        tint = if (subtitlesEnabled) ElectricCyan else TextSecondary
                                    )
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { qualityMenuOpen = true },
                                    modifier = Modifier.testTag("player_quality_button")
                                ) {
                                    Icon(Icons.Default.HighQuality, strings.playerQualityLabel, tint = ElectricCyan)
                                }
                                DropdownMenu(
                                    expanded = qualityMenuOpen,
                                    onDismissRequest = { qualityMenuOpen = false },
                                    containerColor = ElevatedNavy
                                ) {
                                    listOf("Auto", "1080p", "720p", "480p").forEach { q ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (q == "1080p") "1080p Full HD" else if (q == "720p") "720p HD" else q,
                                                    color = if (qualityLabel == q) ElectricCyan else TextPrimary
                                                )
                                            },
                                            onClick = {
                                                qualityLabel = q
                                                onQualitySelected(q)
                                                qualityMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { isFullscreen = !isFullscreen },
                                modifier = Modifier.testTag("player_fullscreen_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                    contentDescription = if (isFullscreen) strings.playerExitFullscreen else strings.playerFullscreen,
                                    tint = TextPrimary
                                )
                            }
                        }
                    }

                    // Center transport controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(ObsidianBlack.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.Replay10, "Rewind 10s", tint = TextPrimary)
                        }

                        IconButton(
                            onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier
                                .size(60.dp)
                                .background(CobaltBlue.copy(alpha = 0.9f), CircleShape)
                                .testTag("player_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = TextPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(ObsidianBlack.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(Icons.Default.Forward10, "Forward 10s", tint = TextPrimary)
                        }
                    }

                    // Bottom scrub bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDuration(currentPositionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = formatDuration(durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                        Slider(
                            value = (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { fraction ->
                                val target = (fraction * durationMs).toLong()
                                currentPositionMs = target
                                exoPlayer.seekTo(target)
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricCyan,
                                activeTrackColor = CobaltBlue,
                                inactiveTrackColor = BorderNavy
                            ),
                            modifier = Modifier.testTag("player_seek_slider")
                        )
                    }
                }
            }
        }

        if (!isFullscreen) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(movie.title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text(
                            text = "${movie.category} • ${movie.resolutionLabel} • ${formatBytes(movie.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    Surface(
                        color = ElevatedNavy,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderNavy)
                    ) {
                        Text(
                            text = qualityLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Volume Control Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepSlateNavy),
                    border = BorderStroke(1.dp, BorderNavy),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                exoPlayer.volume = if (isMuted) 0f else volumeLevel
                            }
                        ) {
                            Icon(
                                imageVector = if (isMuted || volumeLevel == 0f) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = strings.playerVolumeLabel,
                                tint = ElectricCyan
                            )
                        }
                        Text(
                            text = strings.playerVolumeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Slider(
                            value = if (isMuted) 0f else volumeLevel,
                            onValueChange = { v ->
                                volumeLevel = v
                                isMuted = v == 0f
                                exoPlayer.volume = v
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricCyan,
                                activeTrackColor = CobaltBlue
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_volume_slider")
                        )
                    }
                }

                if (movie.description.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MidnightNavy),
                        border = BorderStroke(1.dp, BorderNavy),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = movie.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onShareMovie(movie) },
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltBlue),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.shareMovie)
                    }

                    OutlinedButton(
                        onClick = {
                            onRecordDownload(movie)
                            try {
                                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                val req = DownloadManager.Request(Uri.parse(movie.videoUrl))
                                    .setTitle(movie.title)
                                    .setDescription("Downloading from 24GB Cloud Vault")
                                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, movie.fileName)
                                dm.enqueue(req)
                                Toast.makeText(context, "Download started...", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, e.localizedMessage ?: "Download queued", Toast.LENGTH_SHORT).show()
                            }
                        },
                        border = BorderStroke(1.dp, BorderNavy),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.playerDownloadOrStream, color = TextPrimary, maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = { onReportMovie(movie) },
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Flag, null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.reportCopyright, color = AmberWarning)
                }
            }
        }
    }
}
