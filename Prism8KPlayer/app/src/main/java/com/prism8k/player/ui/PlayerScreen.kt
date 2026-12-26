package com.prism8k.player.ui

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.prism8k.player.engine.PrismPlayerFactory
import com.prism8k.player.model.ActivePlaybackStats
import com.prism8k.player.model.AspectMode
import com.prism8k.player.model.DecoderMode
import kotlinx.coroutines.delay
import kotlin.math.abs

private enum class GestureHudType { NONE, BRIGHTNESS, VOLUME, SEEK }

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    mediaUri: Uri,
    mediaTitle: String,
    initialDecoderMode: DecoderMode,
    isInPipMode: Boolean,
    onBack: () -> Unit,
    onEnterPip: (width: Int, height: Int) -> Unit,
    onDecoderModeChanged: (DecoderMode) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var decoderMode by remember { mutableStateOf(initialDecoderMode) }
    var aspectMode by remember { mutableStateOf(AspectMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var isPlaying by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var stats by remember { mutableStateOf(ActivePlaybackStats()) }
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }

    // Dialog states
    var showTrackDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showDecoderDialog by remember { mutableStateOf(false) }

    // Gesture HUD states
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var hudType by remember { mutableStateOf(GestureHudType.NONE) }
    var hudLabel by remember { mutableStateOf("") }
    var seekPreviewDeltaMs by remember { mutableLongStateOf(0L) }
    var controlsHideNonce by remember { mutableIntStateOf(0) }

    // Rebuild player cleanly if user switches HW+ / HW / SW decoder mode
    var resumePositionMs by remember { mutableLongStateOf(0L) }
    val player: ExoPlayer = remember(mediaUri, decoderMode) {
        PrismPlayerFactory.create(context, decoderMode).apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            if (resumePositionMs > 0L) seekTo(resumePositionMs)
            prepare()
            playWhenReady = true
        }
    }

    // External subtitle picker (.srt, .vtt, .ass)
    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { subUri ->
        if (subUri != null) {
            val path = subUri.toString().lowercase()
            val mime = when {
                path.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                path.endsWith(".ass") || path.endsWith(".ssa") -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val pos = player.currentPosition
            val wasPlaying = player.isPlaying
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(mime)
                .setLanguage("und")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val updated = MediaItem.Builder()
                .setUri(mediaUri)
                .setSubtitleConfigurations(listOf(subConfig))
                .build()
            player.setMediaItem(updated, pos)
            player.prepare()
            player.playWhenReady = wasPlaying
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                stats = stats.copy(width = videoSize.width, height = videoSize.height)
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
                val vFmt = player.videoFormat
                val aFmt = player.audioFormat
                stats = stats.copy(
                    width = vFmt?.width?.takeIf { it > 0 } ?: stats.width,
                    height = vFmt?.height?.takeIf { it > 0 } ?: stats.height,
                    frameRate = vFmt?.frameRate?.takeIf { it > 0f } ?: stats.frameRate,
                    videoMime = vFmt?.sampleMimeType.orEmpty(),
                    hdrFormat = detectHdrLabel(vFmt),
                    audioCodec = shortCodecLabel(aFmt?.sampleMimeType),
                    bitrateBps = vFmt?.bitrate?.takeIf { it > 0 } ?: 0
                )
            }
        }

        val analytics = object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                stats = stats.copy(decoderName = decoderName)
            }
        }

        player.addListener(listener)
        player.addAnalyticsListener(analytics)
        onDispose {
            resumePositionMs = player.currentPosition
            player.removeListener(listener)
            player.removeAnalyticsListener(analytics)
            player.release()
        }
    }

    // Periodic progress poll
    LaunchedEffect(player) {
        while (true) {
            currentPosMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            delay(350L)
        }
    }

    // Auto-hide controls after 4 seconds
    LaunchedEffect(showControls, controlsHideNonce, isPlaying) {
        if (showControls && isPlaying && !isLocked) {
            delay(4000L)
            showControls = false
        }
    }

    val resizeMode = when (aspectMode) {
        AspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        AspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        AspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        AspectMode.FIXED_WIDTH -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
        AspectMode.FIXED_HEIGHT -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
    ) {
        // SurfaceView-backed PlayerView (MANDATORY for true 10-bit HDR10+ & Dolby Vision output)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    this.player = player
                    this.resizeMode = resizeMode
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.resizeMode = resizeMode
            }
        )

        // VLC-style touch gesture layer (brightness, volume, horizontal scrub, double-tap seek)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, containerSize) {
                        detectTapGestures(
                            onTap = {
                                showControls = !showControls
                                controlsHideNonce++
                            },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val halfW = containerSize.width / 2f
                                val delta = if (offset.x < halfW) -10_000L else 10_000L
                                val target = (player.currentPosition + delta)
                                    .coerceIn(0L, player.duration.coerceAtLeast(0L))
                                player.seekTo(target)
                                hudType = GestureHudType.SEEK
                                hudLabel = if (delta > 0) "+10s" else "-10s"
                            }
                        )
                    }
                    .pointerInput(isLocked, containerSize) {
                        var dragMode = GestureHudType.NONE
                        var startBrightness = 0.5f
                        var startVolume = 0
                        var maxVolume = 15
                        var accumulatedX = 0f
                        var accumulatedY = 0f

                        detectDragGestures(
                            onDragStart = { startOffset ->
                                if (isLocked) return@detectDragGestures
                                dragMode = GestureHudType.NONE
                                accumulatedX = 0f
                                accumulatedY = 0f
                                seekPreviewDeltaMs = 0L
                                startBrightness = activity?.window?.attributes?.screenBrightness
                                    ?.takeIf { it >= 0f } ?: 0.5f
                                maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            },
                            onDragEnd = {
                                if (dragMode == GestureHudType.SEEK && seekPreviewDeltaMs != 0L) {
                                    val target = (player.currentPosition + seekPreviewDeltaMs)
                                        .coerceIn(0L, player.duration.coerceAtLeast(0L))
                                    player.seekTo(target)
                                }
                                dragMode = GestureHudType.NONE
                                hudType = GestureHudType.NONE
                                seekPreviewDeltaMs = 0L
                            },
                            onDragCancel = {
                                dragMode = GestureHudType.NONE
                                hudType = GestureHudType.NONE
                            },
                            onDrag = { change, dragAmount ->
                                if (isLocked || containerSize.width == 0 || containerSize.height == 0) {
                                    return@detectDragGestures
                                }
                                change.consume()
                                accumulatedX += dragAmount.x
                                accumulatedY += dragAmount.y

                                if (dragMode == GestureHudType.NONE &&
                                    (abs(accumulatedX) > 24f || abs(accumulatedY) > 24f)
                                ) {
                                    dragMode = if (abs(accumulatedX) > abs(accumulatedY)) {
                                        GestureHudType.SEEK
                                    } else if (change.position.x < containerSize.width / 2f) {
                                        GestureHudType.BRIGHTNESS
                                    } else {
                                        GestureHudType.VOLUME
                                    }
                                }

                                when (dragMode) {
                                    GestureHudType.BRIGHTNESS -> {
                                        val delta = -accumulatedY / (containerSize.height * 0.65f)
                                        val next = (startBrightness + delta).coerceIn(0.02f, 1.0f)
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = next
                                            win.attributes = lp
                                        }
                                        hudType = GestureHudType.BRIGHTNESS
                                        hudLabel = "Brightness ${(next * 100).toInt()}%"
                                    }

                                    GestureHudType.VOLUME -> {
                                        val delta = -accumulatedY / (containerSize.height * 0.65f)
                                        val nextVol = (startVolume + (delta * maxVolume).toInt())
                                            .coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        val pct = (nextVol * 100) / maxVolume
                                        hudType = GestureHudType.VOLUME
                                        hudLabel = "Volume $pct%"
                                    }

                                    GestureHudType.SEEK -> {
                                        val fraction = accumulatedX / containerSize.width.toFloat()
                                        seekPreviewDeltaMs = (fraction * 90_000L).toLong()
                                        hudType = GestureHudType.SEEK
                                        hudLabel = formatSeekDelta(seekPreviewDeltaMs)
                                    }

                                    GestureHudType.NONE -> Unit
                                }
                            }
                        )
                    }
            )
        }

        // Gesture HUD Pill
        if (hudType != GestureHudType.NONE && !isInPipMode) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                color = Color(0xCC111622),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = when (hudType) {
                        GestureHudType.BRIGHTNESS -> Icons.Default.Brightness6
                        GestureHudType.VOLUME -> Icons.Default.VolumeUp
                        else -> Icons.Default.FastForward
                    }
                    Icon(icon, contentDescription = null, tint = Color(0xFF4CC9F0))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = hudLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Auto-clear double-tap seek HUD
        LaunchedEffect(hudType, hudLabel) {
            if (hudType == GestureHudType.SEEK && (hudLabel == "+10s" || hudLabel == "-10s")) {
                delay(700L)
                hudType = GestureHudType.NONE
            }
        }

        // VLC-style OSD Controls
        AnimatedVisibility(
            visible = showControls && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (isLocked) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                    Surface(
                        modifier = Modifier.align(Alignment.CenterStart),
                        shape = CircleShape,
                        color = Color(0xAA0A0C10)
                    ) {
                        IconButton(onClick = { isLocked = false }) {
                            Icon(Icons.Default.Lock, contentDescription = "Unlock", tint = Color(0xFF4CC9F0))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xCC06080D),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color(0xDD06080D)
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top bar: Title + HDR/8K/Decoder live badges + PiP
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mediaTitle,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (stats.decoderName.isNotBlank()) {
                                    Text(
                                        text = "${stats.decoderName} • ${stats.audioCodec}",
                                        color = Color(0xFFB4C0D3),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    onEnterPip(
                                        stats.width.takeIf { it > 0 } ?: 16,
                                        stats.height.takeIf { it > 0 } ?: 9
                                    )
                                }
                            ) {
                                Icon(Icons.Default.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                            }
                        }

                        // Live Resolution / HDR / Codec Badges
                        Row(
                            modifier = Modifier.padding(start = 48.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val resLabel = resolutionBadge(stats.width, stats.height)
                            if (resLabel.isNotBlank()) {
                                StatusBadge(resLabel, Color(0xFF2563EB))
                            }
                            val hdrColor = when {
                                stats.hdrFormat.contains("Dolby") -> Color(0xFF7C3AED)
                                stats.hdrFormat.contains("HDR") || stats.hdrFormat.contains("HLG") -> Color(0xFFD97706)
                                else -> Color(0xFF334155)
                            }
                            StatusBadge(stats.hdrFormat, hdrColor)
                            if (stats.videoMime.isNotBlank()) {
                                StatusBadge(shortCodecLabel(stats.videoMime), Color(0xFF0F766E))
                            }
                            if (stats.frameRate > 0f) {
                                StatusBadge("${stats.frameRate.toInt()} fps", Color(0xFF1E293B))
                            }
                        }
                    }

                    // Center playback transport buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                                controlsHideNonce++
                            },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(Icons.Default.FastRewind, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        Spacer(Modifier.width(28.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF4CC9F0),
                            modifier = Modifier.size(68.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (player.isPlaying) player.pause() else player.play()
                                    controlsHideNonce++
                                }
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color(0xFF06080D),
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(28.dp))
                        IconButton(
                            onClick = {
                                val next = (player.currentPosition + 10_000L)
                                    .coerceAtMost(player.duration.coerceAtLeast(0L))
                                player.seekTo(next)
                                controlsHideNonce++
                            },
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(Icons.Default.FastForward, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }

                    // Bottom bar: Timeline scrubber + VLC action buttons
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(formatDuration(currentPosMs), color = Color.White, style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                                onValueChange = { frac ->
                                    if (durationMs > 0L) {
                                        val target = (frac * durationMs).toLong()
                                        currentPosMs = target
                                        player.seekTo(target)
                                        controlsHideNonce++
                                    }
                                },
                                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF4CC9F0),
                                    activeTrackColor = Color(0xFF4CC9F0),
                                    inactiveTrackColor = Color(0x55FFFFFF)
                                )
                            )
                            Text(formatDuration(durationMs), color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { isLocked = true }) {
                                Icon(Icons.Default.LockOpen, contentDescription = "Lock", tint = Color.White)
                            }
                            AssistChip(
                                onClick = { showTrackDialog = true },
                                label = { Text("Audio / Sub", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Default.Subtitles, contentDescription = null, tint = Color(0xFF4CC9F0), modifier = Modifier.size(18.dp))
                                },
                                colors = AssistChipDefaults.assistChipColors(containerColor = Color(0x551E293B))
                            )
                            AssistChip(
                                onClick = { showSpeedDialog = true },
                                label = { Text("${playbackSpeed}x", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Default.Speed, contentDescription = null, tint = Color(0xFF4CC9F0), modifier = Modifier.size(18.dp))
                                },
                                colors = AssistChipDefaults.assistChipColors(containerColor = Color(0x551E293B))
                            )
                            AssistChip(
                                onClick = { showDecoderDialog = true },
                                label = { Text(decoderMode.name.substringBefore("_"), color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Default.Memory, contentDescription = null, tint = Color(0xFF4CC9F0), modifier = Modifier.size(18.dp))
                                },
                                colors = AssistChipDefaults.assistChipColors(containerColor = Color(0x551E293B))
                            )
                            IconButton(
                                onClick = {
                                    val values = AspectMode.entries
                                    aspectMode = values[(aspectMode.ordinal + 1) % values.size]
                                    hudType = GestureHudType.SEEK
                                    hudLabel = "Aspect: ${aspectMode.label}"
                                    controlsHideNonce++
                                }
                            ) {
                                Icon(Icons.Default.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    // Track Selector Dialog (Audio + Subtitles + Load External .srt/.vtt/.ass)
    if (showTrackDialog) {
        TrackSelectionDialog(
            tracks = currentTracks,
            onSelectTrack = { group, trackIndex ->
                val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex))
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(override)
                    .setTrackTypeDisabled(group.type, false)
                    .build()
                showTrackDialog = false
            },
            onDisableSubtitles = {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                showTrackDialog = false
            },
            onPickExternalSubtitle = {
                showTrackDialog = false
                subtitlePicker.launch(arrayOf("*/*"))
            },
            onDismiss = { showTrackDialog = false }
        )
    }

    // Speed Selector Dialog
    if (showSpeedDialog) {
        val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Playback Speed") },
            text = {
                LazyColumn {
                    items(speeds) { spd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    playbackSpeed = spd
                                    player.playbackParameters = PlaybackParameters(spd)
                                    showSpeedDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = playbackSpeed == spd, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text("${spd}x")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text("Close") }
            }
        )
    }

    // Hardware / Software Decoder Dialog
    if (showDecoderDialog) {
        AlertDialog(
            onDismissRequest = { showDecoderDialog = false },
            title = { Text("Decoder Engine") },
            text = {
                Column {
                    DecoderMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    resumePositionMs = player.currentPosition
                                    decoderMode = mode
                                    onDecoderModeChanged(mode)
                                    showDecoderDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = decoderMode == mode, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(mode.label, fontWeight = FontWeight.SemiBold)
                                Text(mode.subtitle, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDecoderDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun StatusBadge(text: String, bgColor: Color) {
    Surface(color = bgColor, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TrackSelectionDialog(
    tracks: Tracks,
    onSelectTrack: (Tracks.Group, Int) -> Unit,
    onDisableSubtitles: () -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onDismiss: () -> Unit
) {
    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audio & Subtitles") },
        text = {
            LazyColumn(modifier = Modifier.height(320.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Audiotrack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Audio Tracks", fontWeight = FontWeight.Bold)
                    }
                }
                if (audioGroups.isEmpty()) {
                    item { Text("No alternate audio tracks", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp)) }
                } else {
                    audioGroups.forEach { group ->
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val label = buildString {
                                append(fmt.label ?: fmt.language?.uppercase() ?: "Track ${i + 1}")
                                append(" • ")
                                append(shortCodecLabel(fmt.sampleMimeType))
                                if (fmt.channelCount > 0) append(" (${fmt.channelCount}ch)")
                            }
                            val selected = group.isTrackSelected(i)
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectTrack(group, i) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selected, onClick = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(label, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Subtitles", fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    TextButton(onClick = onDisableSubtitles) { Text("Disable Subtitles") }
                }
                textGroups.forEach { group ->
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val label = fmt.label ?: fmt.language?.uppercase() ?: "Subtitle ${i + 1}"
                        val selected = group.isTrackSelected(i)
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTrack(group, i) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onPickExternalSubtitle) {
                        Text("+ Load External Subtitle (.srt / .vtt / .ass)")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
