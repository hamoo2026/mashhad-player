@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package app.mashhad.player.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.util.TypedValue
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import app.mashhad.player.MashhadApplication
import app.mashhad.player.R
import app.mashhad.player.data.VideoItem
import app.mashhad.player.playback.PlaybackProbe
import app.mashhad.player.ui.theme.Amber
import app.mashhad.player.ui.theme.Ink
import app.mashhad.player.util.formatDuration
import app.mashhad.player.util.formatSpeed
import app.mashhad.player.util.westernDigits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

@Composable
fun PlayerScreen(mediaId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as MashhadApplication
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val scope = rememberCoroutineScope()

    val player = remember { ExoPlayer.Builder(context).build() }
    val playerView = remember {
        PlayerView(context).apply {
            useController = false
            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShutterBackgroundColor(android.graphics.Color.BLACK)
            subtitleView?.setStyle(
                CaptionStyleCompat(
                    android.graphics.Color.WHITE,
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                    CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                    android.graphics.Color.BLACK,
                    null,
                ),
            )
            subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            subtitleView?.setBottomPaddingFraction(0.12f)
        }
    }

    var video by remember { mutableStateOf<VideoItem?>(null) }
    var missing by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var buffering by remember { mutableStateOf(true) }
    var speed by remember { mutableFloatStateOf(1f) }
    var hasSubtitles by remember { mutableStateOf(false) }
    var subtitlesOn by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var gestureHint by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var resumeFrom by remember { mutableStateOf<Long?>(null) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it > 0f } ?: 0.5f,
        )
    }
    var volume by remember { mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var lastSavedPosition by remember { mutableLongStateOf(0L) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    fun seekTo(target: Long) {
        val limit = if (durationMs > 0L) durationMs else Long.MAX_VALUE
        val clamped = target.coerceIn(0L, limit)
        player.runOnPlayerThread { player.seekTo(clamped) }
        positionMs = clamped
    }

    fun applyBrightness(value: Float) {
        brightness = value.coerceIn(0.02f, 1f)
        activity?.let { act ->
            act.window.attributes = act.window.attributes.apply { screenBrightness = brightness }
        }
    }

    fun applyVolume(index: Int) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val clamped = index.coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
        volume = clamped.toFloat()
    }

    fun applySpeed(value: Float) {
        speed = value
        player.runOnPlayerThread { player.setPlaybackSpeed(value) }
        scope.launch { app.playback.setSpeed(value) }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        player.runOnPlayerThread {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
                .build()
        }
        subtitlesOn = enabled
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: Exception) {
            // Some providers do not grant persistable access; the track still loads now.
        }
        val current = player.currentMediaItem
        if (current == null) {
            message = context.getString(R.string.subtitle_failed)
            return@rememberLauncherForActivityResult
        }
        val config = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(subtitleMimeType(context, uri))
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val resumeAt = player.currentPosition
        player.setMediaItem(current.buildUpon().setSubtitleConfigurations(listOf(config)).build(), resumeAt)
        player.prepare()
        player.playWhenReady = true
        subtitlesOn = true
        message = context.getString(R.string.subtitle_added)
    }

    LaunchedEffect(mediaId) {
        val item = app.library.find(mediaId)
        if (item == null) {
            missing = true
            return@LaunchedEffect
        }
        video = item
        val saved = app.playback.positionFor(mediaId)
        val savedSpeed = app.playback.speed()
        speed = savedSpeed
        player.runOnPlayerThread {
            player.setMediaItem(MediaItem.fromUri(item.uri))
            player.prepare()
            if (saved > 3_000L) player.seekTo(saved)
            player.setPlaybackSpeed(savedSpeed)
            player.playWhenReady = true
        }
        if (saved > 3_000L) resumeFrom = saved
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) {
                    val checkpoint = player.currentPosition
                    lastSavedPosition = checkpoint
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        app.playback.savePosition(mediaId, checkpoint)
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = player.duration.coerceAtLeast(0L)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                hasSubtitles = tracks.groups.any { it.type == C.TRACK_TYPE_TEXT }
            }

            override fun onPlayerError(error: PlaybackException) {
                buffering = false
                val detail = error.cause?.message?.takeIf { it.isNotBlank() }
                playbackError = if (detail != null) error.errorCodeName + ": " + detail else error.errorCodeName
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player) {
        val handler = Handler(player.applicationLooper)
        while (true) {
            handler.post {
                positionMs = player.currentPosition
                PlaybackProbe.report(video?.title, player.isPlaying, positionMs)
            }
            if (abs(positionMs - lastSavedPosition) > 3_000L) {
                lastSavedPosition = positionMs
                val checkpoint = positionMs
                scope.launch { app.playback.savePosition(mediaId, checkpoint) }
            }
            delay(400L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(3_500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            delay(2_600L)
            message = null
        }
    }

    LaunchedEffect(gestureHint) {
        if (gestureHint != null) {
            delay(900L)
            gestureHint = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val lastPosition = player.currentPosition
            player.runOnPlayerThread { player.pause() }
            PlaybackProbe.reset()
            activity?.let { act ->
                act.window.attributes = act.window.attributes.apply {
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                app.playback.savePosition(mediaId, lastPosition)
            }
            player.runOnPlayerThread { player.release() }
        }
    }

    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).testTag("player_screen")) {
        AndroidView(
            factory = { playerView },
            update = { view -> view.player = player },
            modifier = Modifier.fillMaxSize(),
        )

        if (missing) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.video_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
            }
        } else {
            GestureLayer(
                onTap = {
                    controlsVisible = !controlsVisible
                },
                onSeekBy = { delta ->
                    seekTo(player.currentPosition + delta)
                    controlsVisible = true
                },
                onSeekPreview = { target -> seekPreview = target },
                onSeekCommit = { target ->
                    seekTo(target)
                    seekPreview = null
                },
                onBrightness = { delta ->
                    applyBrightness(brightness + delta)
                    gestureHint = "${(brightness * 100).toInt()}%".westernDigits()
                },
                onVolume = { delta ->
                    applyVolume(volume.toInt() + delta)
                    gestureHint = "${(volume / audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * 100).toInt()}%".westernDigits()
                },
                currentPosition = { player.currentPosition },
                duration = { durationMs },
            )

            if (buffering && video != null) {
                CircularProgressIndicator(
                    color = Amber,
                    modifier = Modifier.align(Alignment.Center).size(42.dp),
                )
            }

            gestureHint?.let { hint ->
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Text(
                        text = hint,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }

            seekPreview?.let { target ->
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Text(
                        text = "${formatDuration(target)} / ${formatDuration(durationMs)}",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                PlayerControls(
                    title = video?.title ?: "",
                    isPlaying = isPlaying,
                    positionMs = seekPreview ?: positionMs,
                    durationMs = durationMs,
                    speed = speed,
                    hasSubtitles = hasSubtitles,
                    subtitlesOn = subtitlesOn,
                    speedMenuOpen = speedMenuOpen,
                    onBack = onBack,
                    onTogglePlay = {
                        player.runOnPlayerThread {
                            if (player.isPlaying) player.pause() else player.play()
                        }
                    },
                    onSeekBarChange = { fraction ->
                        if (durationMs > 0L) {
                            seekPreview = (durationMs * fraction).toLong()
                        }
                    },
                    onSeekBarCommit = {
                        seekPreview?.let { seekTo(it) }
                        seekPreview = null
                    },
                    onSeekBy = { delta -> seekTo(player.currentPosition + delta) },
                    onSpeedMenuToggle = { speedMenuOpen = !speedMenuOpen },
                    onSpeedPicked = { picked ->
                        applySpeed(picked)
                        speedMenuOpen = false
                    },
                    onToggleSubtitles = { setSubtitlesEnabled(!subtitlesOn) },
                    onPickSubtitleFile = { subtitlePicker.launch(arrayOf("*/*")) },
                )
            }

            resumeFrom?.let { saved ->
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 72.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.resume_notice, formatDuration(saved)),
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = {
                            seekTo(0L)
                            resumeFrom = null
                        }) {
                            Text(stringResource(R.string.start_over), color = Amber)
                        }
                        TextButton(onClick = { resumeFrom = null }) {
                            Text("×", color = Color.White, fontSize = 18.sp)
                        }
                    }
                }
            }

            playbackError?.let { detail ->
                Surface(
                    color = Color.Black.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.playback_failed),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = detail,
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = onBack) {
                            Text(stringResource(R.string.back), color = Amber)
                        }
                    }
                }
            }

            message?.let { text ->
                Surface(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 132.dp),
                ) {
                    Text(
                        text = text,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerControls(
    title: String,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    speed: Float,
    hasSubtitles: Boolean,
    subtitlesOn: Boolean,
    speedMenuOpen: Boolean,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekBarChange: (Float) -> Unit,
    onSeekBarCommit: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSpeedMenuToggle: () -> Unit,
    onSpeedPicked: (Float) -> Unit,
    onToggleSubtitles: () -> Unit,
    onPickSubtitleFile: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.65f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.82f),
                    ),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("player_back")) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = Color.White,
                )
            }
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.weight(1f))

        Text(
            text = "${formatDuration(positionMs)} / ${formatDuration(durationMs)}",
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.bodySmall,
        )
        Slider(
            value = if (durationMs > 0L) positionMs.toFloat() / durationMs.toFloat() else 0f,
            onValueChange = onSeekBarChange,
            onValueChangeFinished = onSeekBarCommit,
            colors = SliderDefaults.colors(
                thumbColor = Amber,
                activeTrackColor = Amber,
                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
            ),
            modifier = Modifier.fillMaxWidth().testTag("player_seek"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CircleAction(
                label = "-10",
                description = stringResource(R.string.rewind),
                onClick = { onSeekBy(-10_000L) },
            )
            Spacer(Modifier.width(18.dp))
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(Color.White.copy(alpha = 0.14f), CircleShape)
                    .clickable(onClick = onTogglePlay)
                    .testTag("player_play_pause"),
                contentAlignment = Alignment.Center,
            ) {
                PlayPauseGlyph(playing = isPlaying)
            }
            Spacer(Modifier.width(18.dp))
            CircleAction(
                label = "+10",
                description = stringResource(R.string.forward),
                onClick = { onSeekBy(10_000L) },
            )
            Spacer(Modifier.width(18.dp))
            Box {
                CircleAction(
                    label = formatSpeed(speed),
                    description = stringResource(R.string.speed),
                    highlighted = speed != 1f,
                    onClick = onSpeedMenuToggle,
                    tag = "player_speed",
                )
                DropdownMenu(
                    expanded = speedMenuOpen,
                    onDismissRequest = onSpeedMenuToggle,
                ) {
                    SPEEDS.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = formatSpeed(option),
                                    color = if (option == speed) Amber else MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = { onSpeedPicked(option) },
                        )
                    }
                }
            }
            if (hasSubtitles || subtitlesOn) {
                Spacer(Modifier.width(18.dp))
                CircleAction(
                    label = "CC",
                    description = if (subtitlesOn) {
                        stringResource(R.string.subtitles_on)
                    } else {
                        stringResource(R.string.subtitles_off)
                    },
                    highlighted = subtitlesOn,
                    onClick = onToggleSubtitles,
                    tag = "player_cc",
                )
            }
            Spacer(Modifier.width(18.dp))
            CircleAction(
                label = "+CC",
                description = stringResource(R.string.open_subtitle_file),
                onClick = onPickSubtitleFile,
                tag = "player_subtitle_file",
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun CircleAction(
    label: String,
    description: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    tag: String? = null,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(
                color = if (highlighted) Amber.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.12f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (highlighted) Amber else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PlayPauseGlyph(playing: Boolean) {
    Canvas(Modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        if (playing) {
            val barWidth = w * 0.3f
            drawRect(Color.White, topLeft = Offset(0f, 0f), size = Size(barWidth, h))
            drawRect(Color.White, topLeft = Offset(w - barWidth, 0f), size = Size(barWidth, h))
        } else {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, h / 2f)
                lineTo(0f, h)
                close()
            }
            drawPath(path, Color.White)
        }
    }
}

@Composable
private fun GestureLayer(
    onTap: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    onBrightness: (Float) -> Unit,
    onVolume: (Int) -> Unit,
    currentPosition: () -> Long,
    duration: () -> Long,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastTapAt = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var mode = 0
                    var lastX = down.position.x
                    var lastY = down.position.y
                    var travelled = 0f
                    var seekTarget = currentPosition()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - lastX
                        val dy = change.position.y - lastY
                        lastX = change.position.x
                        lastY = change.position.y
                        travelled += abs(dx) + abs(dy)

                        if (mode == 0 && travelled > 24f) {
                            mode = when {
                                abs(lastX - down.position.x) > abs(lastY - down.position.y) -> 1
                                lastX < size.width / 2f -> 2
                                else -> 3
                            }
                            if (mode == 1) seekTarget = currentPosition()
                        }

                        when (mode) {
                            1 -> {
                                val span = duration().coerceAtLeast(1L)
                                seekTarget = (seekTarget + (dx / size.width.toFloat()) * 180_000f)
                                    .toLong()
                                    .coerceIn(0L, span)
                                onSeekPreview(seekTarget)
                            }

                            2 -> onBrightness((-dy / size.height.toFloat()) * 1.4f)

                            3 -> onVolume((-dy / size.height.toFloat() * 18f).toInt())
                        }
                        if (mode != 0) change.consume()
                    }

                    when (mode) {
                        0 -> {
                            val now = SystemClock.uptimeMillis()
                            if (now - lastTapAt < 300L) {
                                lastTapAt = 0L
                                val width = size.width.toFloat()
                                if (down.position.x < width / 2f) {
                                    onSeekBy(-10_000L)
                                } else {
                                    onSeekBy(10_000L)
                                }
                            } else {
                                lastTapAt = now
                                onTap()
                            }
                        }

                        1 -> onSeekCommit(seekTarget)
                    }
                }
            },
    )
}

private inline fun ExoPlayer.runOnPlayerThread(crossinline block: () -> Unit) {
    if (Looper.myLooper() == applicationLooper) {
        block()
    } else {
        Handler(applicationLooper).post { block() }
    }
}

private fun subtitleMimeType(context: Context, uri: Uri): String {
    val name = try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    } catch (_: Exception) {
        null
    } ?: ""
    return when {
        name.endsWith(".vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
        name.endsWith(".ssa", ignoreCase = true) || name.endsWith(".ass", ignoreCase = true) -> MimeTypes.TEXT_SSA
        name.endsWith(".ttml", ignoreCase = true) || name.endsWith(".xml", ignoreCase = true) -> MimeTypes.APPLICATION_TTML
        else -> MimeTypes.APPLICATION_SUBRIP
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
