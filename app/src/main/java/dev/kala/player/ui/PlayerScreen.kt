package dev.kala.player.ui

import androidx.activity.ComponentActivity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.core.app.PictureInPictureModeChangedInfo
import android.app.PictureInPictureParams
import android.media.audiofx.AudioEffect
import android.os.Build
import android.util.Rational
import androidx.core.util.Consumer
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.core.content.ContextCompat
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.ConcatenatingMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.SilenceMediaSource
import androidx.media3.ui.CaptionStyleCompat
import dev.kala.player.util.AudioSupport
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import dev.kala.player.LibraryViewModel
import dev.kala.player.model.VideoItem
import dev.kala.player.PlaybackService
import dev.kala.player.util.EnhanceFx
import dev.kala.player.util.SoundEnhanceController
import dev.kala.player.util.SubtitleTools
import dev.kala.player.util.formatDuration
import dev.kala.player.util.formatSeekDelta
import dev.kala.player.util.seekDragTarget
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.math.abs

private val RESIZE_MODES = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT,
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
    AspectRatioFrameLayout.RESIZE_MODE_FILL
)
private val RESIZE_LABELS = listOf("Fit", "Crop", "Stretch")
private val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)

private sealed class GestureHud {
    data class Seek(val targetMs: Long, val deltaMs: Long, val durationMs: Long) : GestureHud()
    data class Level(val isVolume: Boolean, val fraction: Float) : GestureHud()
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(vm: LibraryViewModel, videos: List<VideoItem>, startIndex: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val prefs by vm.prefsState.collectAsState()
    val history by vm.history.collectAsState()
    val scope = rememberCoroutineScope()

    var showControls by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var currentIndex by remember { mutableIntStateOf(startIndex) }
    var inPip by remember { mutableStateOf(false) }
    var resizeIndex by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(prefs.defaultSpeed) }
    var subsEnabled by remember { mutableStateOf(true) }
    var decoderLabel by remember { mutableStateOf<String?>(null) }
    var hud by remember { mutableStateOf<GestureHud?>(null) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var tracksRevision by remember { mutableIntStateOf(0) }
    var swVideo by remember { mutableStateOf(false) }
    var swAudio by remember { mutableStateOf(false) }
    var stereoMode by remember { mutableIntStateOf(0) }
    var extAudioUri by remember { mutableStateOf<String?>(null) }
    var extAudioName by remember { mutableStateOf<String?>(null) }
    var audioSyncMs by remember { mutableLongStateOf(0L) }
    var selectExternalAudio by remember { mutableStateOf(false) }
    var audioOnly by remember { mutableStateOf(false) }
    var abA by remember { mutableLongStateOf(-1L) }
    var abB by remember { mutableLongStateOf(-1L) }
    var sleepDeadlineMs by remember { mutableLongStateOf(-1L) }
    var sleepEndOfVideo by remember { mutableStateOf(false) }
    var subDelayMs by remember { mutableLongStateOf(0L) }
    var subStyleIndex by remember { mutableIntStateOf(1) }
    var extSubName by remember { mutableStateOf<String?>(null) }
    var extSubFile by remember { mutableStateOf<File?>(null) }
    var extSubMime by remember { mutableStateOf("application/x-subrip") }
    var extSubRaw by remember { mutableStateOf<String?>(null) }
    var extSubExt by remember { mutableStateOf("srt") }
    var selectExternalSub by remember { mutableStateOf(false) }
    var audioWarned by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAudioPanel by remember { mutableStateOf(false) }
    var showSubsDialog by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var topMenu by remember { mutableStateOf(false) }

    fun interact() { interactionTick++; showControls = true }

    val msFactory = remember { DefaultMediaSourceFactory(DefaultDataSource.Factory(context)) }
    var exo by remember { mutableStateOf(newPlayer(context, false, false, 0)) }

    fun buildSources(): List<MediaSource> = videos.mapIndexed { i, v ->
        val b = MediaItem.Builder().setUri(v.uri)
        val subFile = if (i == currentIndex) extSubFile else null
        if (subFile != null) {
            b.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(subFile))
                        .setMimeType(extSubMime)
                        .setLabel("External file")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                )
            )
        }
        val base = msFactory.createMediaSource(b.build())
        val audioUri = extAudioUri
        if (i == currentIndex && audioUri != null) {
            val ab = MediaItem.Builder().setUri(Uri.parse(audioUri))
            if (audioSyncMs < 0) {
                ab.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(-audioSyncMs).build())
            }
            var audioSrc: MediaSource = msFactory.createMediaSource(ab.build())
            if (audioSyncMs > 0) audioSrc = ConcatenatingMediaSource(SilenceMediaSource(audioSyncMs * 1000), audioSrc)
            MergingMediaSource(base, audioSrc)
        } else base
    }

    var enhanceOn by remember { mutableStateOf(false) }

    fun applyEnhance(on: Boolean) {
        runCatching { exo.setVideoEffects(if (on) EnhanceFx.effects() else emptyList()) }.onFailure {
            enhanceOn = false
            scope.launch { vm.prefs.setEnhance(false) }
            Toast.makeText(context, "Enhance not supported on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun rebuildPlayer() {
        val pos = exo.currentPosition
        val idx = exo.currentMediaItemIndex
        val wasPlaying = exo.playWhenReady
        exo.release()
        exo = newPlayer(context, swVideo, swAudio, stereoMode)
        if (enhanceOn) applyEnhance(true)
        exo.setMediaSources(buildSources(), idx, pos)
        exo.setPlaybackSpeed(speed)
        exo.prepare()
        exo.playWhenReady = wasPlaying
    }

    fun toggleEnhance() {
        enhanceOn = !enhanceOn
        scope.launch { vm.prefs.setEnhance(enhanceOn) }
        rebuildPlayer()
        Toast.makeText(
            context,
            if (enhanceOn) "Enhance on - richer colour, crisper picture" else "Enhance off",
            Toast.LENGTH_SHORT
        ).show()
    }

    // Pick up the persisted Enhance setting once DataStore loads
    LaunchedEffect(prefs.enhance) {
        if (prefs.enhance != enhanceOn) {
            enhanceOn = prefs.enhance
            applyEnhance(enhanceOn)
        }
    }

    // Sound enhance: stock Android effects on the player's audio session
    val soundEnhance = remember { SoundEnhanceController() }
    var soundEnhanceOn by remember { mutableStateOf(false) }

    fun toggleSoundEnhance() {
        soundEnhanceOn = !soundEnhanceOn
        scope.launch { vm.prefs.setSoundEnhance(soundEnhanceOn) }
        soundEnhance.setEnabled(soundEnhanceOn)
        if (soundEnhanceOn && !soundEnhance.supported) {
            soundEnhanceOn = false
            scope.launch { vm.prefs.setSoundEnhance(false) }
            Toast.makeText(context, "Sound enhance not supported on this device", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(
            context,
            if (soundEnhanceOn) "Sound enhance on - fuller, wider sound" else "Sound enhance off",
            Toast.LENGTH_SHORT
        ).show()
    }

    LaunchedEffect(prefs.soundEnhance) {
        if (prefs.soundEnhance != soundEnhanceOn) {
            soundEnhanceOn = prefs.soundEnhance
            soundEnhance.setEnabled(soundEnhanceOn)
        }
    }

    fun toggleDecoder() {
        swVideo = !swVideo
        rebuildPlayer()
        Toast.makeText(context, if (swVideo) "Software decoder" else "Hardware decoder", Toast.LENGTH_SHORT).show()
    }

    fun seekBack() {
        exo.seekTo((exo.currentPosition - prefs.seekIntervalSec * 1000L).coerceAtLeast(0L))
    }
    fun seekForward() {
        val d = exo.duration
        val t = exo.currentPosition + prefs.seekIntervalSec * 1000L
        exo.seekTo(if (d > 0) t.coerceAtMost(d) else t)
    }

    // Build playlist + resume
    LaunchedEffect(Unit) {
        val startVideo = videos.getOrNull(startIndex)
        val resumeMs = startVideo?.let { vm.resumePosition(it, prefs) } ?: 0L
        exo.setMediaSources(buildSources(), startIndex, resumeMs)
        exo.setPlaybackSpeed(speed)
        exo.prepare()
        exo.playWhenReady = true
    }

    // Listeners
    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onAudioSessionIdChanged(audioSessionId: Int) { soundEnhance.attach(audioSessionId) }
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    if (sleepEndOfVideo) {
                        sleepEndOfVideo = false
                        Toast.makeText(context, "Sleep timer - stopped at end of video", Toast.LENGTH_SHORT).show()
                    } else if (videos.size <= 1) onClose()
                }
            }
            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                val prev = currentIndex
                val prevVideo = videos.getOrNull(prev)
                if (prevVideo != null) vm.saveProgress(prevVideo, position, duration)
                currentIndex = exo.currentMediaItemIndex.coerceAtLeast(0)
                position = 0L
                tracksRevision++
                decoderLabel = null
                abA = -1; abB = -1
                extSubName = null; subDelayMs = 0
                extSubFile = null; extSubRaw = null
                extAudioUri = null; extAudioName = null; audioSyncMs = 0
                audioWarned = false
                if (sleepEndOfVideo && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    sleepEndOfVideo = false
                    exo.pause()
                    Toast.makeText(context, "Sleep timer - stopped at end of video", Toast.LENGTH_SHORT).show()
                }
            }
            override fun onTracksChanged(tracks: Tracks) {
                tracksRevision++
                val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                val msg = AudioSupport.silentAudioMessage(
                    hasAudioTracks = audioGroups.any { it.length > 0 },
                    anyAudioSupported = audioGroups.any { it.isSupported },
                    anyAudioSelected = audioGroups.any { it.isSelected })
                if (msg != null && !audioWarned) {
                    audioWarned = true
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                if (selectExternalAudio) {
                    val groups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                    if (groups.size >= 2) {
                        selectExternalAudio = false
                        val g = groups.last()
                        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                            .addOverride(TrackSelectionOverride(g.mediaTrackGroup, 0))
                            .build()
                    }
                }
                if (selectExternalSub) {
                    selectExternalSub = false
                    val groups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                    outer@ for (g in groups) {
                        for (ti in 0 until g.length) {
                            if (g.getTrackFormat(ti).label == "External file") {
                                exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    .addOverride(TrackSelectionOverride(g.mediaTrackGroup, ti))
                                    .build()
                                subsEnabled = true
                                break@outer
                            }
                        }
                    }
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                if (enhanceOn) {
                    // The GL effect pipeline may refuse some videos; retry without Enhance
                    enhanceOn = false
                    scope.launch { vm.prefs.setEnhance(false) }
                    rebuildPlayer()
                    Toast.makeText(context, "Enhance couldn't process this video - turned off", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, AudioSupport.unsupportedErrorMessage(error.errorCode) ?: "Can't play this file: ${error.errorCodeName}", Toast.LENGTH_LONG).show()
                }
            }
        }
        val analytics = object : AnalyticsListener {
            override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
                val sw = decoderName.startsWith("OMX.google.") || decoderName.startsWith("c2.android.")
                decoderLabel = if (sw) "SW" else "HW"
            }
        }
        exo.addListener(listener)
        exo.addAnalyticsListener(analytics)
        onDispose {
            exo.removeListener(listener)
            exo.removeAnalyticsListener(analytics)
            soundEnhance.release()
        }
    }

    // Poll position + periodic progress save
    LaunchedEffect(exo) {
        var ticks = 0
        while (true) {
            position = exo.currentPosition.coerceAtLeast(0)
            duration = exo.duration.coerceAtLeast(0)
            if (abB >= 0 && abA >= 0 && position > abB) exo.seekTo(abA)
            if (sleepDeadlineMs > 0 && System.currentTimeMillis() >= sleepDeadlineMs) {
                sleepDeadlineMs = -1
                exo.pause()
                Toast.makeText(context, "Sleep timer - paused", Toast.LENGTH_SHORT).show()
            }
            if (++ticks % 25 == 0) {
                videos.getOrNull(currentIndex)?.let { vm.saveProgress(it, position, duration) }
            }
            delay(200)
        }
    }

    // Pause when app goes to background
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exo, audioOnly) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !audioOnly) exo.pause()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // PiP state
    DisposableEffect(Unit) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { info -> inPip = info.isInPictureInPictureMode }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity.removeOnPictureInPictureModeChangedListener(listener) }
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= 26) {
            runCatching {
                val params = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                activity.enterPictureInPictureMode(params)
            }.onFailure { Toast.makeText(context, "Picture-in-picture not available", Toast.LENGTH_SHORT).show() }
        }
    }

    fun applyExternalSub() {
        val pos = exo.currentPosition
        val idx = exo.currentMediaItemIndex
        val wasPlaying = exo.playWhenReady
        selectExternalSub = true
        exo.setMediaSources(buildSources(), idx, pos)
        exo.prepare()
        exo.playWhenReady = wasPlaying
    }

    fun setSubDelay(deltaMs: Long) {
        val raw = extSubRaw ?: return
        subDelayMs = (subDelayMs + deltaMs).coerceIn(-10000, 10000)
        val f = File(context.cacheDir, "ext_sub.$extSubExt")
        f.writeText(SubtitleTools.shiftTimestamps(raw, extSubExt, subDelayMs), Charsets.UTF_8)
        extSubFile = f
        applyExternalSub()
    }

    fun setAudioSync(deltaMs: Long) {
        if (extAudioUri == null) return
        audioSyncMs = (audioSyncMs + deltaMs).coerceIn(-10000, 10000)
        val pos = exo.currentPosition
        val idx = exo.currentMediaItemIndex
        val wasPlaying = exo.playWhenReady
        selectExternalAudio = true
        exo.setMediaSources(buildSources(), idx, pos)
        exo.prepare()
        exo.playWhenReady = wasPlaying
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var name = "audio file"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) name = c.getString(i)
            }
            extAudioUri = uri.toString()
            extAudioName = name
            audioSyncMs = 0
            selectExternalAudio = true
            val pos = exo.currentPosition
            val idx = exo.currentMediaItemIndex
            val wasPlaying = exo.playWhenReady
            exo.setMediaSources(buildSources(), idx, pos)
            exo.prepare()
            exo.playWhenReady = wasPlaying
            Toast.makeText(context, "External audio: $name", Toast.LENGTH_SHORT).show()
        }
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val subPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    var name = "subtitle.srt"
                    context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (i >= 0 && c.moveToFirst()) name = c.getString(i)
                    }
                    val ext = name.substringAfterLast('.', "srt").lowercase().filter { it.isLetterOrDigit() }.ifEmpty { "srt" }
                    val bytes = context.contentResolver.openInputStream(uri)!!.readBytes()
                    if (bytes.size > 5_000_000) error("too large")
                    val text = SubtitleTools.decodeToUtf8(bytes)
                    if (!SubtitleTools.looksLikeSubtitles(text, ext)) error("not a subtitle file")
                    extSubRaw = text
                    extSubExt = ext
                    extSubMime = SubtitleTools.mimeTypeFor(ext)
                    subDelayMs = 0
                    val f = File(context.cacheDir, "ext_sub.$ext")
                    f.writeText(text, Charsets.UTF_8)
                    extSubFile = f
                    extSubName = name
                    withContext(Dispatchers.Main) {
                        applyExternalSub()
                        Toast.makeText(context, "Subtitle loaded: $name", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "That file does not look like a subtitle (.srt, .ass, .ssa, .vtt, .ttml)", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    fun setAudioOnly(on: Boolean) {
        audioOnly = on
        if (on) {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            PlaybackService.start(context)
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            PlaybackService.stop(context)
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Auto-hide controls
    LaunchedEffect(showControls, interactionTick, locked) {
        if (showControls && !locked) {
            delay(prefs.controlsTimeoutSec * 1000L)
            showControls = false
        }
    }

    // Window setup / restore
    DisposableEffect(Unit) {
        val window = activity.window
        val oldBrightness = window.attributes.screenBrightness
        val oldOrientation = activity.requestedOrientation
        val insets = WindowInsetsControllerCompat(window, window.decorView)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        activity.requestedOrientation =
            if (prefs.autoRotate) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            videos.getOrNull(currentIndex)?.let { vm.saveProgress(it, position, duration) }
            PlaybackService.stop(context)
            exo.release()
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val attrs = window.attributes
            attrs.screenBrightness = oldBrightness
            window.attributes = attrs
            activity.requestedOrientation = oldOrientation
            insets.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun setBrightness(f: Float) {
        val attrs = activity.window.attributes
        attrs.screenBrightness = f.coerceIn(0.01f, 1f)
        activity.window.attributes = attrs
    }
    fun currentBrightness(): Float {
        val b = activity.window.attributes.screenBrightness
        return if (b < 0) 0.5f else b
    }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    fun setVolumeFraction(f: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (f.coerceIn(0f, 1f) * max).toInt(), 0)
    }
    fun currentVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    BackHandler {
        when {
            locked -> Toast.makeText(context, "Screen locked - tap the lock to unlock", Toast.LENGTH_SHORT).show()
            else -> onClose()
        }
    }

    val currentVideo = videos.getOrNull(currentIndex)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exo
                    resizeMode = RESIZE_MODES[resizeIndex]
                    setKeepContentOnPlayerReset(true)
                }
            },
            update = { view ->
                view.resizeMode = RESIZE_MODES[resizeIndex]
                if (view.player !== exo) view.player = exo
                view.subtitleView?.apply {
                    val sizeFrac = when (subStyleIndex) { 0 -> 0.04f; 2 -> 0.075f; else -> 0.0533f }
                    val bgColor = if (subStyleIndex == 2) 0xCC000000.toInt() else 0x75000000.toInt()
                    setFractionalTextSize(sizeFrac)
                    setStyle(CaptionStyleCompat(android.graphics.Color.WHITE, bgColor, android.graphics.Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_OUTLINE, android.graphics.Color.BLACK, null))
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (audioOnly) {
            Box(Modifier.fillMaxSize().background(Color(0xFF060709)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(AppIcons.Headphones, null, tint = KalaText2, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Audio only", color = KalaText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("Video hidden - keeps playing in background", color = KalaText2, fontSize = 13.sp)
                }
            }
        }

        // Gesture layer
        if (!locked && !inPip) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(prefs.doubleTapSeek) {
                        detectTapGestures(
                            onTap = { if (showControls) showControls = false else interact() },
                            onDoubleTap = { offset ->
                                if (prefs.doubleTapSeek) {
                                    val w = size.width
                                    when {
                                        offset.x < w * 0.4f -> seekBack()
                                        offset.x > w * 0.6f -> seekForward()
                                        else -> { if (exo.isPlaying) exo.pause() else exo.play() }
                                    }
                                } else { if (exo.isPlaying) exo.pause() else exo.play() }
                                interact()
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            var accDx = 0f
                            var accDy = 0f
                            var mode: String? = null
                            val startPos = exo.currentPosition
                            val dur = exo.duration
                            val startBright = currentBrightness()
                            val startVol = currentVolumeFraction()
                            var zoomAccum = 1f
                            val slop = viewConfiguration.touchSlop
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    if (mode == "seek") {
                                        val target = seekDragTarget(startPos, accDx, size.width, dur)
                                        exo.seekTo(target)
                                    }
                                    if (mode == "zoom") {
                                        if (zoomAccum > 1.2f) resizeIndex = 1 else if (zoomAccum < 0.8f) resizeIndex = 0
                                    }
                                    hud = null
                                    break
                                }
                                if (pressed.size >= 2) {
                                    mode = "zoom"
                                    zoomAccum *= event.calculateZoom()
                                    pressed.forEach { it.consume() }
                                    continue
                                }
                                val change = pressed[0]
                                val pc = change.positionChange()
                                if (mode != "zoom") {
                                    accDx += pc.x
                                    accDy += pc.y
                                }
                                if (mode == null) {
                                    if (abs(accDx) > slop || abs(accDy) > slop) {
                                        mode = when {
                                            abs(accDx) > abs(accDy) -> "seek"
                                            down.position.x < w / 2f -> "bright"
                                            else -> "vol"
                                        }
                                    }
                                }
                                when (mode) {
                                    "seek" -> {
                                        val target = seekDragTarget(startPos, accDx, size.width, dur)
                                        hud = GestureHud.Seek(target, target - startPos, dur)
                                        change.consume()
                                    }
                                    "bright" -> {
                                        val f = (startBright - accDy / h).coerceIn(0.01f, 1f)
                                        setBrightness(f)
                                        hud = GestureHud.Level(isVolume = false, fraction = f)
                                        change.consume()
                                    }
                                    "vol" -> {
                                        val f = (startVol - accDy / h).coerceIn(0f, 1f)
                                        setVolumeFraction(f)
                                        hud = GestureHud.Level(isVolume = true, fraction = f)
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
            )
        }

        // Gesture HUD
        if (!inPip) hud?.let { g ->
            when (g) {
                is GestureHud.Seek -> Box(
                    Modifier.align(Alignment.Center).background(Color(0xB3000000), RoundedCornerShape(14.dp)).padding(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatSeekDelta(g.deltaMs), color = KalaText, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text("${formatDuration(g.targetMs)} / ${formatDuration(g.durationMs)}", color = KalaText2, fontSize = 14.sp)
                    }
                }
                is GestureHud.Level -> Box(
                    Modifier.align(if (g.isVolume) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(10.dp).height(220.dp).background(KalaSurface2, RoundedCornerShape(6.dp))) {
                            Box(
                                Modifier.align(Alignment.BottomStart).fillMaxWidth().fillMaxSize(g.fraction.coerceIn(0f, 1f) * 0.999f)
                                    .background(KalaAccent, RoundedCornerShape(6.dp))
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Icon(if (g.isVolume) AppIcons.VolumeUp else AppIcons.Sun, null, tint = KalaText, modifier = Modifier.size(22.dp))
                        Text("${(g.fraction * 100).toInt()}%", color = KalaText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (buffering && !locked && !inPip) {
            CircularProgressIndicator(color = KalaAccent, modifier = Modifier.align(Alignment.Center))
        }

        // Controls
        if (showControls && !locked && !inPip) {
            // Top
            Column(
                Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                    .safeDrawingPadding()
                    .padding(horizontal = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = KalaText) }
                    Text(
                        currentVideo?.name ?: "", color = KalaText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { toggleEnhance(); interact() }) {
                        Box(
                            Modifier.size(width = 34.dp, height = 24.dp)
                                .border(2.dp, KalaText, RoundedCornerShape(4.dp))
                                .background(if (enhanceOn) KalaText else Color.Transparent, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("ENH", color = if (enhanceOn) Color(0xFF08080A) else KalaText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = { showAudioPanel = true; interact() }) { Icon(AppIcons.MusicNote, "Audio track", tint = KalaText) }
                    IconButton(onClick = { showSubsDialog = true; interact() }) { Icon(AppIcons.Subtitles, "Subtitles", tint = if (subsEnabled) KalaText else KalaText2) }
                    Text(
                        decoderLabel ?: if (swVideo) "SW" else "HW",
                        color = KalaText, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { toggleDecoder(); interact() }.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    val fav = currentVideo?.let { history[it.uri]?.favourite } == true
                    val queued = currentVideo?.let { history[it.uri]?.queued } == true
                    Box {
                        IconButton(onClick = { topMenu = true; interact() }) { Icon(Icons.Default.MoreVert, "Menu", tint = KalaText) }
                        DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                            DropdownMenuItem(text = { Text("Video info") }, onClick = { topMenu = false; showInfoDialog = true })
                            DropdownMenuItem(text = { Text(if (fav) "Remove favourite" else "Favourite") }, onClick = { topMenu = false; currentVideo?.let(vm::toggleFavourite) })
                            DropdownMenuItem(text = { Text(if (queued) "Remove from queue" else "Add to queue") }, onClick = { topMenu = false; currentVideo?.let(vm::toggleQueue) })
                            DropdownMenuItem(text = { Text("Share") }, onClick = { topMenu = false; currentVideo?.let { shareVideo(context, it) } })
                            DropdownMenuItem(text = { Text("Open with...") }, onClick = { topMenu = false; currentVideo?.let { openWith(context, it) } })
                        }
                    }
                }
                // Tool row: plain icons, MX style
                Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 20.dp), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { toggleSoundEnhance(); interact() }) {
                        Box(
                            Modifier.size(width = 32.dp, height = 22.dp)
                                .border(2.dp, KalaText, RoundedCornerShape(4.dp))
                                .background(if (soundEnhanceOn) KalaText else Color.Transparent, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("EQ", color = if (soundEnhanceOn) Color(0xFF08080A) else KalaText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x",
                        color = KalaText, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { showSpeedDialog = true; interact() }.padding(8.dp)
                    )
                    IconButton(onClick = {
                        interact()
                        currentVideo?.let { v ->
                            scope.launch {
                                val ok = vm.repo.saveFrame(v, position)
                                Toast.makeText(context, if (ok) "Saved to Pictures/Kala Player" else "Could not capture frame", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) { Icon(AppIcons.Camera, "Screenshot", tint = KalaText, modifier = Modifier.size(26.dp)) }
                    IconButton(onClick = { setAudioOnly(!audioOnly); interact() }) { Icon(AppIcons.Headphones, "Audio only", tint = if (audioOnly) KalaAccent else KalaText, modifier = Modifier.size(26.dp)) }
                    IconButton(onClick = {
                        interact()
                        activity.requestedOrientation =
                            if (activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                                (if (prefs.autoRotate) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
                            else (if (prefs.autoRotate) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
                    }) { Icon(AppIcons.Rotate, "Rotate", tint = KalaText, modifier = Modifier.size(26.dp)) }
                    IconButton(onClick = { showMoreDialog = true; interact() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "More", tint = KalaText, modifier = Modifier.size(28.dp)) }
                    Text(
                        "A/B", color = if (abA >= 0) KalaAccent else KalaText, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            when {
                                abA < 0 -> { abA = position; Toast.makeText(context, "A set at ${formatDuration(abA)}", Toast.LENGTH_SHORT).show() }
                                abB < 0 -> if (position - abA > 400) {
                                    abB = position
                                    Toast.makeText(context, "Repeating A ${formatDuration(abA)} - B ${formatDuration(abB)}", Toast.LENGTH_SHORT).show()
                                } else Toast.makeText(context, "Play a bit further, then tap for B", Toast.LENGTH_SHORT).show()
                                else -> { abA = -1; abB = -1; Toast.makeText(context, "Repeat cleared", Toast.LENGTH_SHORT).show() }
                            }
                            interact()
                        }.padding(8.dp)
                    )
                    IconButton(onClick = {
                        val on = !prefs.nightMode
                        scope.launch { vm.prefs.setNightMode(on) }
                        Toast.makeText(context, if (on) "Night mode on" else "Night mode off", Toast.LENGTH_SHORT).show()
                        interact()
                    }) { Icon(AppIcons.Moon, "Night mode", tint = if (prefs.nightMode) KalaAccent else KalaText, modifier = Modifier.size(26.dp)) }
                }
            }

            // Bottom
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp)
            ) {
                if (abA >= 0 && abB >= 0) {
                    Text(
                        "Repeating A ${formatDuration(abA)}  -  B ${formatDuration(abB)}",
                        color = KalaText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatDuration(position), color = KalaText, fontSize = 13.sp)
                    KalaSeekBar(
                        position = position, duration = duration,
                        aFrac = if (abA >= 0 && duration > 0) abA.toFloat() / duration else null,
                        bFrac = if (abB >= 0 && duration > 0) abB.toFloat() / duration else null,
                        onSeek = { exo.seekTo(it); interact() },
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                    )
                    Text(formatDuration(duration), color = KalaText2, fontSize = 13.sp)
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { locked = true; hud = null }) { Icon(Icons.Default.Lock, "Lock", tint = KalaText, modifier = Modifier.size(24.dp)) }
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                        if (isPlaying) {
                            IconButton(onClick = { exo.seekToPreviousMediaItem(); interact() }) { Icon(AppIcons.SkipPrevious, "Previous", tint = KalaText, modifier = Modifier.size(34.dp)) }
                        } else {
                            IconButton(onClick = { seekBack(); interact() }) { SeekBadge(AppIcons.ReplayBack, prefs.seekIntervalSec) }
                        }
                        IconButton(onClick = { if (exo.isPlaying) exo.pause() else exo.play(); interact() }) {
                            Icon(if (isPlaying) AppIcons.Pause else Icons.Default.PlayArrow, "Play/Pause", tint = KalaText, modifier = Modifier.size(56.dp))
                        }
                        if (isPlaying) {
                            IconButton(onClick = { exo.seekToNextMediaItem(); interact() }) { Icon(AppIcons.SkipNext, "Next", tint = KalaText, modifier = Modifier.size(34.dp)) }
                        } else {
                            IconButton(onClick = { seekForward(); interact() }) { SeekBadge(AppIcons.ReplayForward, prefs.seekIntervalSec) }
                        }
                    }
                    IconButton(onClick = { resizeIndex = (resizeIndex + 1) % RESIZE_MODES.size; Toast.makeText(context, RESIZE_LABELS[resizeIndex], Toast.LENGTH_SHORT).show(); interact() }) {
                        Icon(AppIcons.AspectRatio, "Aspect ratio", tint = KalaText, modifier = Modifier.size(24.dp))
                    }
                    IconButton(onClick = { enterPip(); interact() }) { Icon(AppIcons.Pip, "Picture in picture", tint = KalaText, modifier = Modifier.size(24.dp)) }
                }
            }
        }

        // Audio track panel (MX-style right panel)
        if (showAudioPanel && !inPip && !locked) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().clickable { showAudioPanel = false })
                Column(
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(360.dp)
                        .background(Color(0xF20E0F12)).padding(horizontal = 28.dp, vertical = 24.dp)
                ) {
                    Text("Audio Track", color = KalaText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    val audioGroups = exo.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                    val audioDisabled = exo.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO)
                    audioGroups.forEachIndexed { gi, group ->
                        for (ti in 0 until group.length) {
                            val format = group.getTrackFormat(ti)
                            val label = format.label ?: format.language ?: "Audio track #${gi + 1}"
                            val selected = !audioDisabled && group.isTrackSelected(ti)
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                        .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                        .addOverride(TrackSelectionOverride(group.mediaTrackGroup, ti))
                                        .build()
                                }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selected, onClick = null)
                                Spacer(Modifier.width(6.dp))
                                Text(label, color = KalaText, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = audioDisabled, onClick = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Disable", color = KalaText, fontSize = 16.sp)
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            swAudio = !swAudio
                            rebuildPlayer()
                            Toast.makeText(context, if (swAudio) "SW audio decoder on (AAC, MP3, FLAC, Vorbis, Opus)" else "SW audio decoder off", Toast.LENGTH_SHORT).show()
                        }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = swAudio, onCheckedChange = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Use SW audio decoder", color = KalaText, fontSize = 16.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF46484E)))
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().clickable { audioPicker.launch(arrayOf("audio/*")) }.padding(vertical = 12.dp)
                    ) {
                        Text("Open", color = KalaText, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(extAudioName ?: "external audio file", color = KalaText2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(130.dp))
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            stereoMode = (stereoMode + 1) % STEREO_LABELS.size
                            rebuildPlayer()
                        }.padding(vertical = 12.dp)
                    ) {
                        Text("Stereo mode", color = KalaText, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(STEREO_LABELS[stereoMode], color = KalaText2, fontSize = 14.sp)
                    }
                    if (extAudioUri != null) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Synchronization", color = KalaText, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text("-", color = KalaAccent, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { setAudioSync(-100) }.padding(horizontal = 14.dp))
                            Text((if (audioSyncMs >= 0) "+" else "") + String.format("%.1f", audioSyncMs / 1000f) + "s", color = KalaText, fontSize = 16.sp)
                            Text("+", color = KalaAccent, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { setAudioSync(100) }.padding(horizontal = 14.dp))
                        }
                    } else {
                        Text("Synchronization works with an external audio file", color = KalaText2, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }

        // Locked overlay
        if (locked && !inPip) {
            Box(Modifier.fillMaxSize().clickable { }) {
                Box(
                    Modifier.align(Alignment.BottomStart).padding(28.dp).background(KalaSurface2, CircleShape).clickable { locked = false }.padding(12.dp)
                ) { Icon(Icons.Default.Lock, "Unlock", tint = KalaAccent) }
            }
        }

        // Night mode: fixed eye-comfort filter (dim + warm tint), touches pass through
        if (prefs.nightMode) {
            Box(Modifier.fillMaxSize().background(Color(0x5F000000)))
            Box(Modifier.fillMaxSize().background(Color(0x1AFF8C3C)))
        }
    }

    // Dialogs
    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Playback speed") },
            text = {
                Column {
                    SPEEDS.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                speed = s; exo.setPlaybackSpeed(s); showSpeedDialog = false
                                scope.launch { vm.prefs.setSpeed(s) }
                            }.padding(vertical = 10.dp)
                        ) {
                            Text("${s}x", color = if (s == speed) KalaAccent else KalaText, fontSize = 16.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("Close") } }
        )
    }
    if (showSubsDialog) {
        val textGroups = exo.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        AlertDialog(
            onDismissRequest = { showSubsDialog = false },
            title = { Text("Subtitles") },
            text = {
                Column {
                    if (textGroups.isEmpty()) {
                        Text("No subtitles embedded in this video.", color = KalaText2, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
                    } else {
                        textGroups.forEachIndexed { gi, group ->
                            for (ti in 0 until group.length) {
                                val format = group.getTrackFormat(ti)
                                val label = format.label ?: format.language ?: "Track ${gi + 1}"
                                val selected = group.isTrackSelected(ti)
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, ti))
                                            .build()
                                        subsEnabled = true
                                    }.padding(vertical = 10.dp)
                                ) { Text(label, color = if (selected) KalaAccent else KalaText, fontSize = 16.sp) }
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { subPicker.launch(arrayOf("*/*")) }.padding(vertical = 12.dp)
                    ) { Text("Open subtitle file (.srt, .ass, .vtt)", color = KalaAccent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                    if (extSubName != null && SubtitleTools.canShift(extSubExt)) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Delay", color = KalaText, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text("-", color = KalaAccent, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { setSubDelay(-100) }.padding(horizontal = 14.dp))
                            Text((if (subDelayMs >= 0) "+" else "") + String.format("%.1f", subDelayMs / 1000f) + "s", color = KalaText, fontSize = 16.sp)
                            Text("+", color = KalaAccent, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { setSubDelay(100) }.padding(horizontal = 14.dp))
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { subStyleIndex = (subStyleIndex + 1) % 3 }.padding(vertical = 10.dp)
                    ) {
                        Text("Style", color = KalaText, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(listOf("Small", "Normal", "Large")[subStyleIndex] + " >", color = KalaText2, fontSize = 16.sp)
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                            subsEnabled = false
                            showSubsDialog = false
                        }.padding(vertical = 10.dp)
                    ) { Text("Subtitles off", color = KalaText2, fontSize = 16.sp) }
                }
            },
            confirmButton = { TextButton(onClick = { showSubsDialog = false }) { Text("Close") } }
        )
    }
    if (showSleepDialog) {
        val minsLeft = if (sleepDeadlineMs > 0) (sleepDeadlineMs - System.currentTimeMillis()) / 60000 + 1 else 0
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text(if (sleepDeadlineMs > 0) "Sleep timer - about $minsLeft min left" else "Sleep timer") },
            text = {
                Column {
                    listOf("Off", "15 minutes", "30 minutes", "45 minutes", "60 minutes", "End of video").forEach { opt ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                when (opt) {
                                    "Off" -> { sleepDeadlineMs = -1; sleepEndOfVideo = false }
                                    "End of video" -> { sleepDeadlineMs = -1; sleepEndOfVideo = true }
                                    else -> { sleepDeadlineMs = System.currentTimeMillis() + opt.split(" ")[0].toLong() * 60000L; sleepEndOfVideo = false }
                                }
                                showSleepDialog = false
                            }.padding(vertical = 10.dp)
                        ) { Text(opt, color = KalaText, fontSize = 16.sp) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepDialog = false }) { Text("Close") } }
        )
    }
    if (showMoreDialog) {
        AlertDialog(
            onDismissRequest = { showMoreDialog = false },
            title = { Text("Tools") },
            text = {
                Column {
                    MoreRow("-${prefs.seekIntervalSec} seconds") { seekBack(); showMoreDialog = false }
                    MoreRow("+${prefs.seekIntervalSec} seconds") { seekForward(); showMoreDialog = false }
                    MoreRow("Playback speed") { showMoreDialog = false; showSpeedDialog = true }
                    MoreRow("Subtitles") { showMoreDialog = false; showSubsDialog = true }
                    MoreRow("Audio track") { showMoreDialog = false; showAudioPanel = true }
                    MoreRow("Video info") { showMoreDialog = false; showInfoDialog = true }
                    MoreRow(if (sleepDeadlineMs > 0) "Sleep timer (${(sleepDeadlineMs - System.currentTimeMillis()) / 60000 + 1} min left)" else "Sleep timer") { showMoreDialog = false; showSleepDialog = true }
                    MoreRow(if (currentVideo?.let { history[it.uri]?.queued } == true) "Remove from queue" else "Add to queue") {
                        currentVideo?.let(vm::toggleQueue); showMoreDialog = false
                    }
                    MoreRow("Share") { showMoreDialog = false; currentVideo?.let { shareVideo(context, it) } }
                    MoreRow("Open with...") { showMoreDialog = false; currentVideo?.let { openWith(context, it) } }
                }
            },
            confirmButton = { TextButton(onClick = { showMoreDialog = false }) { Text("Close") } }
        )
    }
    if (showInfoDialog && currentVideo != null) {
        VideoInfoDialog(currentVideo) { showInfoDialog = false }
    }
}

@Composable
private fun KalaSeekBar(position: Long, duration: Long, aFrac: Float?, bFrac: Float?, onSeek: (Long) -> Unit, modifier: Modifier = Modifier) {
    val frac = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.height(28.dp)) {
        val wPx = constraints.maxWidth.toFloat()
        fun xToMs(x: Float): Long = ((x / wPx) * duration).toLong().coerceIn(0L, duration)
        Box(
            Modifier.fillMaxSize().pointerInput(duration) {
                detectTapGestures { offset -> onSeek(xToMs(offset.x)) }
            }.pointerInput(duration) {
                detectDragGestures(
                    onDragStart = {},
                    onDrag = { change, _ -> change.consume(); onSeek(xToMs(change.position.x)) }
                )
            }
        ) {
            Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(3.dp).background(Color(0xFF787878), RoundedCornerShape(2.dp)))
            Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(frac).height(3.dp).background(KalaAccent, RoundedCornerShape(2.dp)))
            val thumbPx = with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx() }
            Box(
                Modifier.offset { IntOffset(((wPx - thumbPx) * frac).toInt(), 0) }
                    .align(Alignment.CenterStart)
                    .size(12.dp)
                    .background(KalaAccent, CircleShape)
            )
            aFrac?.let { f ->
                Box(Modifier.offset { IntOffset((wPx * f.coerceIn(0f, 1f)).toInt() - 10, 0) }.align(Alignment.CenterStart).size(10.dp).background(Color.White, CircleShape))
            }
            bFrac?.let { f ->
                Box(Modifier.offset { IntOffset((wPx * f.coerceIn(0f, 1f)).toInt() - 10, 0) }.align(Alignment.CenterStart).size(10.dp).background(Color(0xFFFF9800), CircleShape))
            }
        }
    }
}

@Composable
private fun SeekBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, seconds: Int) {
    Box(contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = KalaText, modifier = Modifier.size(30.dp))
        Text(seconds.toString(), color = KalaText, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun MoreRow(label: String, onClick: () -> Unit) {
    Text(label, color = KalaText, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp))
}

private fun openEqualiser(context: Context, audioSessionId: Int) {
    runCatching {
        val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            Toast.makeText(context, "No equaliser app found on this device", Toast.LENGTH_SHORT).show()
        }
    }.onFailure {
        Toast.makeText(context, "No equaliser available", Toast.LENGTH_SHORT).show()
    }
}


private val STEREO_LABELS = listOf("Stereo", "Left only", "Right only", "Swap channels")

@androidx.annotation.OptIn(UnstableApi::class)
private class KalaRenderersFactory(context: Context, private val stereoMode: Int) : DefaultRenderersFactory(context) {
    // FFmpeg software decoding (Dolby AC3/E-AC3, DTS core) appended AFTER the platform
    // renderers: hardware decode stays the default, FFmpeg only fires as a fallback.
    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: android.os.Handler,
        eventListener: androidx.media3.exoplayer.audio.AudioRendererEventListener,
        out: java.util.ArrayList<androidx.media3.exoplayer.Renderer>
    ) {
        super.buildAudioRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, audioSink, eventHandler, eventListener, out)
        if (FfmpegLibrary.isAvailable()) {
            out.add(FfmpegAudioRenderer(eventHandler, eventListener, audioSink))
        }
    }
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
        val processors: Array<AudioProcessor> = if (stereoMode == 0) emptyArray() else arrayOf(
            ChannelMixingAudioProcessor().apply {
                val coef = when (stereoMode) {
                    1 -> floatArrayOf(1f, 1f, 0f, 0f) // left channel to both ears
                    2 -> floatArrayOf(0f, 0f, 1f, 1f) // right channel to both ears
                    else -> floatArrayOf(0f, 1f, 1f, 0f) // swap
                }
                putChannelMixingMatrix(ChannelMixingMatrix(2, 2, coef))
            }
        )
        return DefaultAudioSink.Builder(context).setAudioProcessors(processors).build()
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun newPlayer(context: Context, swVideo: Boolean, swAudio: Boolean, stereoMode: Int): ExoPlayer {
    val rf = KalaRenderersFactory(context, stereoMode)
    if (swVideo || swAudio) {
        rf.setMediaCodecSelector { mimeType, reqSecure, reqTunneling ->
            val all = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, reqSecure, reqTunneling)
            val wantSw = if (mimeType.startsWith("audio/")) swAudio else swVideo
            if (!wantSw) all else {
                val sw = all.filter { !it.hardwareAccelerated }
                if (sw.isEmpty()) all else ArrayList(sw)
            }
        }
    }
    return ExoPlayer.Builder(context, rf).build()
}
