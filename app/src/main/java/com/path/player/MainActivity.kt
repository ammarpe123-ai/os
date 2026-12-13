package com.path.player

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.content.Context
import android.content.ComponentName
import android.net.Uri
import android.provider.OpenableColumns
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.common.util.concurrent.ListenableFuture
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.path.player.engine.playback.OsPlaybackService
import com.path.player.feature.player.PlaybackErrorClassifier
import com.path.player.feature.player.TrackOption
import com.path.player.feature.player.TrackSelectionPanel
import com.path.player.feature.player.PlaybackSpeedPanel
import com.path.player.feature.player.PlaybackOverlayActions
import com.path.player.feature.player.PlaybackProgressPanel
import com.path.player.feature.player.PlaybackUiState
import com.path.player.feature.player.PlaybackRecoveryPolicy
import com.path.player.feature.player.MediaRequestGate
import com.path.player.feature.player.PlaybackHistoryCoordinator
import com.path.player.feature.library.MediaFolderScanGate
import com.path.player.feature.player.trackOptions
import com.path.player.feature.player.selectedTrackFormat
import com.path.player.feature.player.trackPreferenceKey
import com.path.player.feature.player.trackPreferenceDisabledKey
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.core.model.ActiveMedia
import com.path.player.app.OsApplication
import com.path.player.app.OsAppContainer
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsTheme
import com.path.player.domain.library.MediaLibraryRepository
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaFolderScanner
import com.path.player.library.MediaStoreVideoScanner
import com.path.player.library.MediaAccessScope
import com.path.player.library.MediaLibraryReconciler
import com.path.player.library.MediaLibraryIndex
import com.path.player.library.MediaFileAvailability
import com.path.player.library.MediaFileAvailabilityProbe
import com.path.player.library.MediaStoreSyncPolicy
import com.path.player.library.MediaStorageEvent
import com.path.player.library.MediaStorageLifecycleReceiver
import com.path.player.library.MediaPreviewExtractor
import com.path.player.library.MediaPreviewFormatter
import com.path.player.feature.player.PlaybackResumePolicy
import com.path.player.services.OnlineSubtitleSearchPanel
import com.path.player.services.OsSubtitleTranslationPanel
import com.path.player.services.OsSpeechRecognitionPanel
import com.path.player.subtitles.SubtitleDocumentParser
import com.path.player.subtitles.SubtitleFormat
import com.path.player.subtitles.SubtitleTiming
import com.path.player.subtitles.SrtWriter
import com.path.player.subtitles.WebVttWriter
import java.io.File
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Background = OsPalette.background
private val SurfaceDark = OsPalette.surface
private val SurfaceRaised = OsPalette.surfaceRaised
private val Accent = OsPalette.accent
private val AccentSoft = OsPalette.accentPressed
private val TextMain = OsPalette.textPrimary
private val TextMuted = OsPalette.textSecondary
private val Danger = OsPalette.error

class MainActivity : ComponentActivity() {
    private var incomingMedia by mutableStateOf<Pair<Uri, Long>?>(null)
    private val appContainer: OsAppContainer
        get() = (application as OsApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingMedia = extractMediaUri(intent)?.let { it to System.currentTimeMillis() }
        setContent { OsPlayerApp(incomingMedia, appContainer.mediaLibraryRepository) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingMedia = extractMediaUri(intent)?.let { it to System.currentTimeMillis() }
    }

    private fun extractMediaUri(intent: Intent?): Uri? {
        intent ?: return null
        val candidate = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                val shared = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                shared ?: intent.clipData?.getItemAt(0)?.uri ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.let {
                    runCatching { Uri.parse(it.trim()) }.getOrNull()
                }
            }
            else -> intent.data
        } ?: return null
        return candidate.takeIf { it.scheme in setOf("content", "file") }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun OsPlayerApp(
    incomingMedia: Pair<Uri, Long>?,
    libraryRepository: MediaLibraryRepository
) {
    val context = LocalContext.current
    var activeMedia by remember { mutableStateOf<ActiveMedia?>(null) }
    val currentMediaUri = activeMedia?.let { Uri.parse(it.uri) }
    val currentMediaDisplayName = activeMedia?.displayName ?: "Video"
    var selectedSubtitleUri by remember { mutableStateOf<Uri?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var playbackErrorCode by remember { mutableStateOf<Int?>(null) }
    var recoveryAttemptsForCurrentMedia by remember { mutableIntStateOf(0) }
    val recoveryHistoryStore = remember {
        PlaybackRecoveryHistory(context.getSharedPreferences("os_playback_recovery", Context.MODE_PRIVATE))
    }
    var recoveryEvents by remember { mutableStateOf(recoveryHistoryStore.all()) }
    var activeAudioSessionId by remember { mutableIntStateOf(0) }
    var sourceDescription by remember { mutableStateOf("آماده برای پخش") }
    var playbackSpeed by remember { mutableStateOf(1f) }
    var playbackUiState by remember { mutableStateOf(PlaybackUiState()) }
    var isFullscreen by remember { mutableStateOf(false) }
    var selectedDestination by remember { mutableStateOf(OsMainDestination.LIBRARY) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var seekFeedbackVersion by remember { mutableStateOf(0) }
    var isControlsLocked by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var subtitleOffsetMs by remember { mutableStateOf(0) }
    var isApplyingSubtitleOffset by remember { mutableStateOf(false) }
    val subtitleAppearancePreferences = remember {
        context.getSharedPreferences("os_subtitle_appearance", Context.MODE_PRIVATE)
    }
    var subtitleAppearance by remember {
        mutableStateOf(SubtitleAppearance.load(subtitleAppearancePreferences))
    }

    fun updateSubtitleAppearance(next: SubtitleAppearance) {
        val normalized = next.normalized()
        subtitleAppearance = normalized
        normalized.save(subtitleAppearancePreferences)
    }
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = isFullscreen) { isFullscreen = false }
    BackHandler(enabled = !isFullscreen && selectedDestination != OsMainDestination.LIBRARY) {
        selectedDestination = OsMainDestination.LIBRARY
    }
    LaunchedEffect(seekFeedbackVersion) {
        if (seekFeedback != null) {
            delay(850)
            seekFeedback = null
        }
    }
    DisposableEffect(isFullscreen) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        if (isFullscreen) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (isFullscreen) controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    val supportsSubtitleOffset = selectedSubtitleUri?.lastPathSegment?.substringAfterLast('.', "")?.lowercase() in setOf("srt", "vtt")
    val historyCoordinator = remember(libraryRepository) {
        PlaybackHistoryCoordinator(libraryRepository)
    }
    val folderPreferences = remember { context.getSharedPreferences("os_media_folder", Context.MODE_PRIVATE) }
    val folderScanGate = remember { MediaFolderScanGate() }
    var selectedFolderUri by remember {
        mutableStateOf(folderPreferences.getString("tree_uri", null)?.let(Uri::parse))
    }
    var folderVideos by remember { mutableStateOf(emptyList<LibraryVideo>()) }
    var isFolderScanning by remember { mutableStateOf(false) }
    var folderScanError by remember { mutableStateOf<String?>(null) }
    val deviceLibraryIndex = remember(context) {
        MediaLibraryIndex(context.applicationContext)
    }
    var deviceVideos by remember { mutableStateOf(emptyList<LibraryVideo>()) }
    var isDeviceIndexLoading by remember { mutableStateOf(true) }
    var isDeviceScanning by remember { mutableStateOf(false) }
    var deviceScanCompleted by remember { mutableStateOf(false) }
    var deviceScanError by remember { mutableStateOf<String?>(null) }
    var storageLifecycleStatus by remember { mutableStateOf<String?>(null) }
    val deviceScanGate = remember { MediaFolderScanGate() }

    LaunchedEffect(deviceLibraryIndex) {
        try {
            deviceVideos = withContext(Dispatchers.IO) { deviceLibraryIndex.loadSnapshot() }
            deviceScanCompleted = deviceVideos.isNotEmpty()
        } catch (error: Exception) {
            deviceScanError = "بازیابی فهرست ذخیره‌شده ناموفق بود: ${error.message ?: "خطای پایگاه داده"}"
        } finally {
            isDeviceIndexLoading = false
        }
    }
    val allLibraryVideos = remember(deviceVideos, folderVideos) {
        (deviceVideos + folderVideos).distinctBy { it.uri }
            .sortedWith(compareByDescending<LibraryVideo> { it.lastModified }
                .thenBy { it.displayName.lowercase(java.util.Locale.ROOT) })
    }
    var audioTrackOptions by remember { mutableStateOf(emptyList<TrackOption>()) }
    var textTrackOptions by remember { mutableStateOf(emptyList<TrackOption>()) }
    var currentVideoFormat by remember { mutableStateOf<Format?>(null) }
    var currentAudioFormat by remember { mutableStateOf<Format?>(null) }
    var preflightReport by remember { mutableStateOf<MediaPreflightReport?>(null) }
    var preflightLoading by remember { mutableStateOf(false) }
    var preflightError by remember { mutableStateOf<String?>(null) }
    val mediaRequestGate = remember { MediaRequestGate() }
    var restoredAudioPreferencesFor by remember { mutableStateOf<String?>(null) }
    var restoredSubtitlePreferencesFor by remember { mutableStateOf<String?>(null) }
    val trackPreferences = remember { context.getSharedPreferences("os_track_preferences", Context.MODE_PRIVATE) }

    fun mediaDisplayName(uri: Uri): String {
        val providerName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        return providerName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.takeIf { it.isNotBlank() }
            ?: "Video"
    }

    // Connect to the process-level MediaSessionService. The service is now the
    // sole ExoPlayer owner; the Activity controls it only through MediaController.
    val sessionToken = remember(context) {
        SessionToken(context, ComponentName(context, OsPlaybackService::class.java))
    }
    val activityLifecycle = (context as? ComponentActivity)?.lifecycle
    var controllerFuture by remember(sessionToken) {
        mutableStateOf<ListenableFuture<MediaController>?>(
            MediaController.Builder(context, sessionToken).buildAsync()
        )
    }
    var mediaController by remember { mutableStateOf<MediaController?>(null) }
    var controllerConnectionError by remember { mutableStateOf<String?>(null) }

    // Media3 requires Activity-owned controllers to be released while the
    // Activity is stopped. Recreate the connection when the Activity resumes.
    DisposableEffect(activityLifecycle, sessionToken) {
        if (activityLifecycle == null) {
            onDispose { }
        } else {
            val lifecycleObserver = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        // Persist the last checkpoint while the Activity-owned
                        // controller is still valid, then release the connection.
                        mediaController?.let { activeController ->
                            val playerUri = activeController.currentMediaItem
                                ?.localConfiguration?.uri?.toString()
                            historyCoordinator.save(
                                activeMedia = activeMedia,
                                playerMediaUri = playerUri,
                                positionMs = PlaybackResumePolicy.positionForHistory(
                                    activeController.currentPosition,
                                    playbackEnded = activeController.playbackState == Player.STATE_ENDED
                                ),
                                durationMs = activeController.duration.coerceAtLeast(0L)
                            )
                        }
                        controllerFuture?.let(MediaController::releaseFuture)
                        controllerFuture = null
                        mediaController = null
                    }
                    Lifecycle.Event.ON_START -> {
                        if (controllerFuture == null) {
                            controllerConnectionError = null
                            controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
                        }
                    }
                    else -> Unit
                }
            }
            activityLifecycle.addObserver(lifecycleObserver)
            onDispose {
                activityLifecycle.removeObserver(lifecycleObserver)
            }
        }
    }

    DisposableEffect(controllerFuture) {
        val future = controllerFuture
        if (future == null) {
            onDispose { }
        } else {
            var active = true
            val connectionListener = Runnable {
                if (active && controllerFuture === future) {
                    try {
                        mediaController = future.get()
                        controllerConnectionError = null
                    } catch (error: Exception) {
                        controllerConnectionError = error.cause?.message
                            ?: error.message
                            ?: "اتصال به موتور پخش برقرار نشد."
                    }
                }
            }
            future.addListener(connectionListener, ContextCompat.getMainExecutor(context))
            onDispose {
                active = false
                if (controllerFuture === future) {
                    MediaController.releaseFuture(future)
                }
                mediaController = null
            }
        }
    }

    val player = mediaController
    if (player == null) {
        OsTheme {
            Surface(modifier = Modifier.fillMaxSize(), color = Background) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        controllerConnectionError ?: "در حال اتصال به موتور پخش OS Ultimate…",
                        color = TextMuted
                    )
                }
            }
        }
        return
    }

    fun saveCurrentToHistory(positionMs: Long, durationMs: Long, refreshUi: Boolean = true) {
        // The selected UI item can change before asynchronous media preflight
        // replaces the service player's current item. Never attribute the old
        // player's progress to the newly selected media.
        historyCoordinator.save(
            activeMedia = activeMedia,
            playerMediaUri = player.currentMediaItem?.localConfiguration?.uri?.toString(),
            positionMs = positionMs,
            durationMs = durationMs,
            publishState = refreshUi
        )
    }

    LaunchedEffect(player, currentMediaUri) {
        while (true) {
            playbackUiState = PlaybackUiState.from(player)
            delay(500)
        }
    }

    val playbackListener = remember(player) {
        object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                playbackUiState = playbackUiState.copy(isBuffering = playbackState == Player.STATE_BUFFERING)
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                    playbackErrorCode = null
                }
                if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                    saveCurrentToHistory(
                        PlaybackResumePolicy.positionForHistory(
                            player.currentPosition,
                            playbackEnded = playbackState == Player.STATE_ENDED
                        ),
                        player.duration
                    )
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playbackUiState = playbackUiState.copy(isPlaying = isPlaying)
                if (!isPlaying && player.playbackState == Player.STATE_READY) {
                    saveCurrentToHistory(player.currentPosition, player.duration)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val audioOptions = trackOptions(tracks, C.TRACK_TYPE_AUDIO)
                val subtitleOptions = trackOptions(tracks, C.TRACK_TYPE_TEXT)
                audioTrackOptions = audioOptions
                textTrackOptions = subtitleOptions
                currentVideoFormat = selectedTrackFormat(tracks, C.TRACK_TYPE_VIDEO)
                currentAudioFormat = selectedTrackFormat(tracks, C.TRACK_TYPE_AUDIO)

                val mediaKey = currentMediaUri?.toString()
                if (mediaKey != null && player.currentMediaItem?.localConfiguration?.uri?.toString() == mediaKey) {
                    var parameters = player.trackSelectionParameters.buildUpon()
                    var changed = false
                    if (audioOptions.isNotEmpty() && restoredAudioPreferencesFor != mediaKey) {
                        restoredAudioPreferencesFor = mediaKey
                        val fingerprint = trackPreferences.getString(trackPreferenceKey(mediaKey, C.TRACK_TYPE_AUDIO), null)
                        val preferred = audioOptions.firstOrNull { it.fingerprint == fingerprint }
                        if (preferred != null) {
                            parameters.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                .setOverrideForType(TrackSelectionOverride(preferred.group.mediaTrackGroup, preferred.trackIndex))
                            changed = true
                        }
                    }
                    if (subtitleOptions.isNotEmpty() && restoredSubtitlePreferencesFor != mediaKey) {
                        restoredSubtitlePreferencesFor = mediaKey
                        val fingerprint = trackPreferences.getString(trackPreferenceKey(mediaKey, C.TRACK_TYPE_TEXT), null)
                        val subtitlesDisabled = trackPreferences.getBoolean(trackPreferenceDisabledKey(mediaKey), false)
                        val preferred = subtitleOptions.firstOrNull { it.fingerprint == fingerprint }
                        if (subtitlesDisabled) {
                            parameters.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            changed = true
                        } else if (preferred != null) {
                            parameters.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(TrackSelectionOverride(preferred.group.mediaTrackGroup, preferred.trackIndex))
                            changed = true
                        }
                    }
                    if (changed) player.trackSelectionParameters = parameters.build()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                activeAudioSessionId = audioSessionId
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackErrorCode = error.errorCode
                playbackError = PlaybackErrorClassifier.describe(error.errorCode).toUserMessage()
            }
        }
    }
    DisposableEffect(player, playbackListener) {
        player.addListener(playbackListener)
        onDispose { player.removeListener(playbackListener) }
    }

    val audioStudioController = remember(activeAudioSessionId) { AudioStudioController(activeAudioSessionId) }
    val audioStudioPreferences = remember {
        context.getSharedPreferences("os_audio_studio", Context.MODE_PRIVATE)
    }
    var audioStudioSettings by remember(currentMediaUri) {
        mutableStateOf(
            currentMediaUri?.let {
                AudioStudioSettingsStore.load(audioStudioPreferences, it.toString(), audioStudioController.bands)
            } ?: AudioStudioSettings().normalized(audioStudioController.bands)
        )
    }
    LaunchedEffect(audioStudioController, audioStudioSettings, currentMediaUri) {
        if (currentMediaUri != null) {
            val normalized = audioStudioSettings.normalized(audioStudioController.bands)
            audioStudioController.apply(normalized)
            AudioStudioSettingsStore.save(audioStudioPreferences, currentMediaUri.toString(), normalized)
        }
    }
    DisposableEffect(audioStudioController) {
        onDispose { audioStudioController.release() }
    }

    fun subtitleMimeType(uri: Uri): String? =
        when (uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            "vtt" -> MimeTypes.TEXT_VTT
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "ttml", "xml" -> MimeTypes.APPLICATION_TTML
            else -> null
        }

    fun startPlayback(mediaUri: Uri, subtitleUri: Uri?, description: String, resumeAtMs: Long? = null, sourceSubtitleUri: Uri? = subtitleUri) {
        // Save the outgoing item before replacing it; a user may switch videos
        // before the five-second autosave checkpoint runs.
        if (currentMediaUri != null && currentMediaUri != mediaUri && player.mediaItemCount > 0) {
            saveCurrentToHistory(
                PlaybackResumePolicy.positionForHistory(
                    player.currentPosition,
                    playbackEnded = player.playbackState == Player.STATE_ENDED
                ),
                player.duration.coerceAtLeast(0L)
            )
        }
        val resumePosition = PlaybackResumePolicy.initialPosition(
            requestedResumePositionMs = resumeAtMs,
            currentMediaPositionMs = player.currentPosition,
            isSameMedia = currentMediaUri == mediaUri
        )
        val builder = MediaItem.Builder().setUri(mediaUri)

        if (subtitleUri != null) {
            val mimeType = subtitleMimeType(subtitleUri)
            if (mimeType == null) {
                playbackError = "فرمت زیرنویس پشتیبانی نمی‌شود. SRT، VTT، ASS یا TTML انتخاب کن."
                return
            }
            val subtitle = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
                .setMimeType(mimeType)
                .setLanguage("und")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subtitle))
        }

        playbackError = null
        playbackErrorCode = null
        recoveryAttemptsForCurrentMedia = 0
        activeMedia = ActiveMedia(mediaUri.toString(), mediaDisplayName(mediaUri))
        selectedSubtitleUri = sourceSubtitleUri
        sourceDescription = description
        // Track overrides belong to the previous media item. Reset them and re-enable
        // subtitle selection so one video's "off" state cannot leak into the next.
        restoredAudioPreferencesFor = null
        restoredSubtitlePreferencesFor = null
        val subtitlesWereDisabled = trackPreferences.getBoolean(trackPreferenceDisabledKey(mediaUri.toString()), false)
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitlesWereDisabled)
            .build()
        val mediaItem = builder.build()
        val requestId = mediaRequestGate.begin()
        val inspectableLocalMedia = mediaUri.scheme == "content" || mediaUri.scheme == "file"
        if (inspectableLocalMedia) {
            preflightReport = null
            preflightError = null
            preflightLoading = true
            coroutineScope.launch {
                try {
                    val availability = withContext(Dispatchers.IO) {
                        MediaFileAvailabilityProbe.probe(context.contentResolver, mediaUri)
                    }
                    if (!mediaRequestGate.isCurrent(requestId)) return@launch
                    when (availability) {
                        MediaFileAvailability.MISSING -> {
                            preflightError = "فایل پیدا نشد یا جابه‌جا شده است. فایل را دوباره انتخاب یا کتابخانه را تازه‌سازی کن."
                            return@launch
                        }
                        MediaFileAvailability.ACCESS_DENIED -> {
                            preflightError = "دسترسی این فایل لغو شده است. آن را دوباره از انتخاب‌گر گوشی باز کن تا مجوز صادر شود."
                            return@launch
                        }
                        MediaFileAvailability.IO_ERROR -> {
                            preflightError = "بررسی دسترسی فایل با خطای موقت خواندن روبه‌رو شد؛ پخش را بدون پیش‌بررسی ادامه می‌دهیم."
                        }
                        MediaFileAvailability.UNKNOWN -> {
                            preflightError = "وضعیت دسترسی فایل مشخص نشد؛ پخش را بدون پیش‌بررسی ادامه می‌دهیم."
                        }
                        MediaFileAvailability.AVAILABLE -> Unit
                    }
                    if (availability == MediaFileAvailability.MISSING ||
                        availability == MediaFileAvailability.ACCESS_DENIED) return@launch
                    val report = MediaFileAnalyzer.analyze(context, mediaUri)
                    if (!mediaRequestGate.isCurrent(requestId)) return@launch
                    preflightReport = report
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (mediaRequestGate.isCurrent(requestId)) {
                        preflightError = "تحلیل پیش از پخش ممکن نشد؛ پخش بدون پیش‌تحلیل ادامه می‌یابد."
                    }
                } finally {
                    if (mediaRequestGate.isCurrent(requestId)) preflightLoading = false
                }
                if (!mediaRequestGate.isCurrent(requestId)) return@launch
                player.setMediaItem(mediaItem, resumePosition)
                player.prepare()
                player.playWhenReady = true
                saveCurrentToHistory(resumePosition, player.duration.coerceAtLeast(0L))
            }
        } else {
            preflightReport = null
            preflightLoading = false
            preflightError = "پیش‌تحلیل فقط برای فایل‌های محلی انجام می‌شود؛ اطلاعات استریم پس از اتصال نمایش داده خواهد شد."
            player.setMediaItem(mediaItem, resumePosition)
            player.prepare()
            player.playWhenReady = true
            saveCurrentToHistory(resumePosition, player.duration.coerceAtLeast(0L))
        }
    }

    fun retryPlaybackFromCurrentPosition() {
        val errorCode = playbackErrorCode ?: return
        if (player.mediaItemCount == 0) return
        val plan = PlaybackRecoveryPolicy.createPlan(
            errorCode = errorCode,
            attemptsForCurrentMedia = recoveryAttemptsForCurrentMedia,
            positionMs = player.currentPosition,
            durationMs = player.duration,
            resumePlayback = player.playWhenReady
        ) ?: return

        saveCurrentToHistory(plan.resumePositionMs, player.duration.coerceAtLeast(0L))
        recoveryAttemptsForCurrentMedia = plan.nextAttempt
        recoveryHistoryStore.append(
            PlaybackRecoveryEvent(
                errorCode = errorCode,
                positionMs = plan.resumePositionMs,
                timestampMs = System.currentTimeMillis()
            )
        )
        recoveryEvents = recoveryHistoryStore.all()
        playbackErrorCode = null
        playbackError = "تلاش مجدد از موقعیت ${plan.resumePositionMs / 1000} ثانیه…"
        player.seekTo(plan.resumePositionMs)
        player.prepare()
        player.playWhenReady = plan.resumePlayback
    }

    // Persist playback progress periodically so force-closing the app does not
    // lose the last several minutes of viewing history. Avoid a UI refresh on
    // every checkpoint; the visible history is refreshed on normal state changes.
    LaunchedEffect(currentMediaUri) {
        if (currentMediaUri != null) {
            while (true) {
                delay(5_000)
                if (player.mediaItemCount > 0 &&
                    (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_ENDED)
                ) {
                    saveCurrentToHistory(
                        PlaybackResumePolicy.positionForHistory(
                            player.currentPosition,
                            playbackEnded = player.playbackState == Player.STATE_ENDED
                        ),
                        player.duration.coerceAtLeast(0L),
                        refreshUi = false
                    )
                }
            }
        }
    }

    fun applySubtitleOffset() {
        val mediaUri = currentMediaUri ?: return
        val sourceUri = selectedSubtitleUri ?: return
        val offsetMs = subtitleOffsetMs.toLong()
        val resumePosition = player.currentPosition
        isApplyingSubtitleOffset = true
        playbackError = null
        coroutineScope.launch {
            val result = try {
                Result.success(withContext(Dispatchers.IO) {
                    val extension = sourceUri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
                    val format = when (extension) {
                        "srt" -> SubtitleFormat.SRT
                        "vtt" -> SubtitleFormat.WEBVTT
                        else -> throw IllegalArgumentException("تنظیم زمان فقط برای زیرنویس‌های SRT و VTT فعال است.")
                    }
                    val input = context.contentResolver.openInputStream(sourceUri)
                        ?: throw IllegalStateException("فایل زیرنویس قابل خواندن نیست.")
                    val sourceBytes = input.use { stream ->
                        ByteArrayOutputStream().use { output ->
                            val buffer = ByteArray(8192)
                            var totalBytes = 0
                            while (true) {
                                val count = stream.read(buffer)
                                if (count < 0) break
                                totalBytes += count
                                require(totalBytes <= 10 * 1024 * 1024) { "حجم زیرنویس نباید بیشتر از ۱۰ مگابایت باشد." }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        }
                    }
                    val sourceText = String(sourceBytes, Charsets.UTF_8)
                    val document = SubtitleDocumentParser.parse(sourceText, format)
                    val shiftedCues = SubtitleTiming.applyOffset(document.cues, offsetMs)
                    require(shiftedCues.isNotEmpty()) { "با این میزان جابه‌جایی، هیچ جمله‌ای در بازهٔ زمانی معتبر باقی نمی‌ماند." }
                    val outputText = when (format) {
                        SubtitleFormat.SRT -> SrtWriter.write(shiftedCues)
                        SubtitleFormat.WEBVTT -> WebVttWriter.write(shiftedCues, document.headerBlocks)
                    }
                    val outputSuffix = if (format == SubtitleFormat.WEBVTT) ".vtt" else ".srt"
                    val outputFile = File.createTempFile("os-subtitle-offset-", outputSuffix, context.cacheDir)
                    outputFile.writeText(outputText, Charsets.UTF_8)
                    val expiry = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
                    context.cacheDir.listFiles()?.filter { it.name.startsWith("os-subtitle-offset-") && it.lastModified() < expiry }?.forEach { it.delete() }
                    Uri.fromFile(outputFile)
                })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
            result.onSuccess { processedUri ->
                startPlayback(mediaUri, processedUri, sourceDescription, resumePosition, sourceUri)
            }.onFailure { error ->
                playbackError = error.message ?: "اعمال زمان‌بندی زیرنویس ناموفق بود."
            }
            isApplyingSubtitleOffset = false
        }
    }

    fun keepReadPermission(uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some document providers do not grant persistable access.
        }
    }

    fun currentDeviceMediaAccessScope(): MediaAccessScope {
        if (Build.VERSION.SDK_INT >= 34) {
            val full = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
            val selected = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
            return when {
                full -> MediaAccessScope.FULL
                selected -> MediaAccessScope.PARTIAL
                else -> MediaAccessScope.UNAVAILABLE
            }
        }
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            MediaAccessScope.FULL
        } else {
            MediaAccessScope.UNAVAILABLE
        }
    }

    fun hasDeviceVideoPermission(): Boolean =
        currentDeviceMediaAccessScope() != MediaAccessScope.UNAVAILABLE

    fun scanDeviceMedia() {
        if (isDeviceIndexLoading) {
            deviceScanError = "در حال بازیابی کتابخانه ذخیره‌شده هستیم؛ لحظه‌ای صبر کن."
            return
        }
        val initialScope = currentDeviceMediaAccessScope()
        if (initialScope == MediaAccessScope.UNAVAILABLE) {
            deviceScanCompleted = false
            deviceScanError = "برای اسکن ویدیوهای دستگاه، دسترسی رسانه لازم است. فهرست قبلی پاک نمی‌شود."
            return
        }
        val requestId = deviceScanGate.begin()
        coroutineScope.launch {
            isDeviceScanning = true
            deviceScanError = null
            try {
                val sync = withContext(Dispatchers.IO) {
                    val tokens = MediaStoreSyncPolicy.capture(context.applicationContext)
                    val previousTokens = deviceLibraryIndex.loadVolumeTokens()
                    val plan = MediaStoreSyncPolicy.plan(
                        tokens, previousTokens, deviceLibraryIndex.hasSuccessfulFullSnapshot(), initialScope
                    )
                    val videos = if (plan.canSkipQuery) null else MediaStoreVideoScanner.scan(context.applicationContext)
                    Triple(plan, videos, tokens)
                }
                val currentScope = currentDeviceMediaAccessScope()
                if (deviceScanGate.isCurrent(requestId)) {
                    if (currentScope == MediaAccessScope.UNAVAILABLE) {
                        deviceScanCompleted = false
                        deviceScanError = "دسترسی هنگام اسکن تغییر کرد؛ نتایج قبلی حفظ شدند."
                    } else if (sync.second == null && currentScope == MediaAccessScope.FULL) {
                        deviceScanCompleted = true
                        deviceScanError = "کتابخانه به‌روز است؛ تغییری در فهرست رسانه‌ها ثبت نشده."
                    } else {
                        val safeScope = if (currentScope == MediaAccessScope.FULL && sync.first.volumeTopologyChanged)
                            MediaAccessScope.PARTIAL else currentScope
                        val reconciled = MediaLibraryReconciler.reconcile(
                            previous = deviceVideos,
                            discovered = sync.second.orEmpty(),
                            accessScope = safeScope
                        )
                        val fullSyncTokens = sync.third
                        withContext(Dispatchers.IO) {
                            deviceLibraryIndex.persistSnapshot(reconciled, safeScope)
                            if (currentScope == MediaAccessScope.FULL && fullSyncTokens != null) {
                                deviceLibraryIndex.persistFullSyncTokens(
                                    fullSyncTokens,
                                    fullSnapshotAuthoritative = !sync.first.volumeTopologyChanged
                                )
                            }
                        }
                        deviceVideos = reconciled
                        deviceScanCompleted = true
                        deviceScanError = when {
                            currentScope == MediaAccessScope.PARTIAL -> "دسترسی محدود است؛ موارد خارج از انتخاب فعلی حذف نشده‌اند."
                            sync.first.volumeTopologyChanged -> "وضعیت حافظه‌ها تغییر کرده؛ فایل‌های حافظهٔ جداشده برای جلوگیری از حذف اشتباه حفظ شدند."
                            else -> null
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: SecurityException) {
                if (deviceScanGate.isCurrent(requestId)) {
                    deviceScanCompleted = false
                    deviceScanError = "دسترسی رسانه تغییر کرده است؛ فهرست قبلی حفظ شد."
                }
            } catch (error: Exception) {
                if (deviceScanGate.isCurrent(requestId)) {
                    deviceScanError = error.message ?: "اسکن رسانه‌های دستگاه ناموفق بود؛ فهرست قبلی حفظ شد."
                }
            } finally {
                if (deviceScanGate.isCurrent(requestId)) isDeviceScanning = false
            }
        }
    }

    DisposableEffect(context) {
        val receiver = MediaStorageLifecycleReceiver { event, volumePath ->
            when (event) {
                MediaStorageEvent.MOUNTED -> {
                    storageLifecycleStatus = "حافظه متصل شد؛ کتابخانه در حال به‌روزرسانی است."
                    scanDeviceMedia()
                }
                MediaStorageEvent.SCAN_FINISHED -> {
                    storageLifecycleStatus = "اسکن رسانه‌های سیستم پایان یافت؛ کتابخانه بررسی می‌شود."
                    scanDeviceMedia()
                }
                MediaStorageEvent.UNMOUNTED, MediaStorageEvent.EJECTED -> {
                    storageLifecycleStatus = "حافظه موقتاً جدا شده است؛ ویدئوهای ثبت‌شده حذف نمی‌شوند."
                    deviceScanError = storageLifecycleStatus
                }
                MediaStorageEvent.REMOVED, MediaStorageEvent.BAD_REMOVAL -> {
                    storageLifecycleStatus = "یک حافظه از دستگاه خارج شد؛ اطلاعات آن برای جلوگیری از حذف اشتباه نگه داشته شده است."
                    deviceScanError = storageLifecycleStatus
                }
                MediaStorageEvent.UNKNOWN -> Unit
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
            addAction(Intent.ACTION_MEDIA_SCANNER_FINISHED)
            addDataScheme("file")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    fun scanSelectedMediaFolder(uri: Uri) {
        val requestId = folderScanGate.begin()
        coroutineScope.launch {
            isFolderScanning = true
            folderScanError = null
            try {
                val scannedVideos = withContext(Dispatchers.IO) {
                    MediaFolderScanner.scan(context, uri, maxDepth = 8, maxItems = 1000)
                }
                if (folderScanGate.isCurrent(requestId)) {
                    folderVideos = scannedVideos
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (folderScanGate.isCurrent(requestId)) {
                    folderVideos = emptyList()
                    folderScanError = error.message ?: "خواندن پوشهٔ رسانه ناموفق بود؛ دسترسی پوشه را دوباره بررسی کن."
                }
            } finally {
                if (folderScanGate.isCurrent(requestId)) {
                    isFolderScanning = false
                }
            }
        }
    }

    LaunchedEffect(incomingMedia) {
        incomingMedia?.first?.let { uri ->
            keepReadPermission(uri)
            startPlayback(uri, null, "ویدیوی دریافتی")
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            keepReadPermission(uri)
            startPlayback(uri, selectedSubtitleUri, "ویدیوی محلی")
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            keepReadPermission(uri)
            selectedSubtitleUri = uri
            subtitleOffsetMs = 0
            val mediaUri = currentMediaUri
            if (mediaUri != null) {
                startPlayback(mediaUri, uri, sourceDescription)
            } else {
                playbackError = null
                sourceDescription = "زیرنویس انتخاب شد؛ حالا ویدیو را انتخاب کن."
            }
        }
    }

    val mediaFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            keepReadPermission(uri)
            folderScanGate.invalidate()
            folderPreferences.edit().putString("tree_uri", uri.toString()).apply()
            selectedFolderUri = uri
            folderVideos = emptyList()
        }
    }

    val deviceMediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it } || hasDeviceVideoPermission()) {
            scanDeviceMedia()
        } else {
            deviceScanCompleted = false
            deviceScanError = "دسترسی ویدیو داده نشد. فهرست قبلی حفظ شد؛ می‌توانی از انتخاب پوشه استفاده کنی."
        }
    }

    fun requestOrScanDeviceMedia() {
        if (hasDeviceVideoPermission()) {
            scanDeviceMedia()
        } else {
            val permissions = when {
                Build.VERSION.SDK_INT >= 34 -> arrayOf(
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                )
                Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
                else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            deviceMediaPermissionLauncher.launch(permissions)
        }
    }

    LaunchedEffect(selectedFolderUri) {
        selectedFolderUri?.let { scanSelectedMediaFolder(it) }
    }

    var pendingDownloadedSubtitle by remember { mutableStateOf<ByteArray?>(null) }
    val subtitleSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        val bytes = pendingDownloadedSubtitle
        if (uri != null && bytes != null) {
            coroutineScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri, "wt")
                            ?: throw IllegalStateException("فایل مقصد برای ذخیره‌سازی باز نشد.")
                        output.use { it.write(bytes) }
                    }
                    keepReadPermission(uri)
                    selectedSubtitleUri = uri
                    subtitleOffsetMs = 0
                    playbackError = null
                    val mediaUri = currentMediaUri
                    if (mediaUri != null) startPlayback(mediaUri, uri, sourceDescription)
                    else sourceDescription = "زیرنویس دانلود و ذخیره شد؛ حالا ویدیو را انتخاب کن."
                } catch (error: Exception) {
                    playbackError = error.message ?: "ذخیرهٔ زیرنویس ناموفق بود."
                } finally {
                    pendingDownloadedSubtitle = null
                }
            }
        } else {
            pendingDownloadedSubtitle = null
        }
    }

    var pendingTranslatedSubtitle by remember { mutableStateOf<ByteArray?>(null) }
    fun saveTranslatedSubtitle(uri: Uri?, bytes: ByteArray?) {
        if (uri == null || bytes == null) {
            pendingTranslatedSubtitle = null
            return
        }
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IllegalStateException("فایل مقصد برای ذخیرهٔ ترجمه باز نشد.")
                    output.use { it.write(bytes) }
                }
                keepReadPermission(uri)
                selectedSubtitleUri = uri
                subtitleOffsetMs = 0
                playbackError = null
                val mediaUri = currentMediaUri
                if (mediaUri != null) startPlayback(mediaUri, uri, sourceDescription)
                else sourceDescription = "زیرنویس ترجمه‌شده ذخیره شد؛ حالا ویدیو را انتخاب کن."
            } catch (failure: Exception) {
                playbackError = failure.message ?: "ذخیرهٔ زیرنویس ترجمه‌شده ناموفق بود."
            } finally {
                pendingTranslatedSubtitle = null
            }
        }
    }
    val translatedSrtSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri -> saveTranslatedSubtitle(uri, pendingTranslatedSubtitle) }
    val translatedVttSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri -> saveTranslatedSubtitle(uri, pendingTranslatedSubtitle) }

    OsTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Background) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF17152A), Background, Background)
                        )
                    )
            ) {
                if (!isFullscreen) {
                    if (selectedDestination == OsMainDestination.LIBRARY) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFFD8CCFF), AccentSoft)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("OS", color = Color(0xFF11101A), fontSize = 19.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.width(13.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("OS PLAYER", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
                            Text("A BETTER WAY TO WATCH", color = TextMuted, fontSize = 9.sp, letterSpacing = 1.7.sp)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF202638))
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Text("BETA 01", color = Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("هر چیزی، با تجربه‌ای بهتر.", color = TextMain, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("فیلم و سریال‌هایت را با زیرنویس دلخواه تماشا کن.", color = TextMuted, fontSize = 12.sp)
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(25.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0D111A)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF28283A))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF25213A), Color(0xFF101722), Color(0xFF090B11))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (currentMediaUri != null) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { viewContext ->
                                        OsGesturePlayerView(viewContext, player) { message ->
                                            seekFeedback = message
                                            seekFeedbackVersion++
                                        }.apply {
                                            this.player = player
                                            useController = !isControlsLocked
                                            this.resizeMode = resizeMode
                                            this.isInteractionLocked = isControlsLocked
                                            applySubtitleAppearance(subtitleAppearance)
                                        }
                                    },
                                    update = {
                                        it.player = player
                                        it.useController = !isControlsLocked
                                        it.resizeMode = resizeMode
                                        it.isInteractionLocked = isControlsLocked
                                        it.applySubtitleAppearance(subtitleAppearance)
                                    }
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF29243F)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Movie, contentDescription = null, tint = Accent, modifier = Modifier.size(27.dp))
                                    }
                                    Text("YOUR SCREEN. YOUR STORY.", color = TextMain, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
                                    Text("برای شروع، یک ویدیو انتخاب کن", color = TextMuted, fontSize = 11.sp)
                                }
                            }
                            if (seekFeedback != null) {
                                Box(
                                    modifier = Modifier.align(Alignment.Center)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color(0xCC171522))
                                        .border(1.dp, Color(0x66B9A5FF), RoundedCornerShape(18.dp))
                                        .padding(horizontal = 16.dp, vertical = 11.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Icon(
                                            when {
                                                seekFeedback!!.startsWith("−") -> Icons.Default.FastRewind
                                                seekFeedback!!.startsWith("روشنایی") -> Icons.Default.BrightnessHigh
                                                seekFeedback!!.startsWith("صدا") -> Icons.Default.VolumeUp
                                                else -> Icons.Default.FastForward
                                            },
                                            contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp)
                                        )
                                        Text(seekFeedback!!, color = TextMain, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                            if (currentMediaUri != null) {
                                IconButton(
                                    onClick = { isFullscreen = true },
                                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                                        .clip(CircleShape).background(Color(0x990B0D14))
                                ) {
                                    Icon(Icons.Default.Fullscreen, contentDescription = "تمام صفحه", tint = TextMain)
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(if (currentMediaUri != null) Color(0xFF72D6A0) else Accent))
                        Spacer(Modifier.width(8.dp))
                        Text(sourceDescription, color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (currentMediaUri != null) {
                        PlaybackSpeedPanel(
                            selectedSpeed = playbackSpeed,
                            onSpeedSelected = { speed ->
                                playbackSpeed = speed
                                player.setPlaybackSpeed(speed)
                            }
                        )
                    }
                    if (currentMediaUri != null) {
                        PlaybackProgressPanel(
                            positionMs = playbackUiState.positionMs,
                            durationMs = playbackUiState.durationMs,
                            isPlaying = playbackUiState.isPlaying,
                            isBuffering = playbackUiState.isBuffering,
                            onSeek = { targetPosition ->
                                player.seekTo(targetPosition)
                                playbackUiState = playbackUiState.copy(positionMs = targetPosition).normalized()
                            },
                            onTogglePlayback = {
                                if (player.isPlaying) player.pause() else player.play()
                            }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        SectionHeading("شروع تماشا", "PLAY")
                        Button(
                            onClick = { videoPicker.launch(arrayOf("video/*")) },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            shape = RoundedCornerShape(17.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF11101A))
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text("انتخاب ویدیو از گوشی", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }

                    }

                    LocalMediaLibraryPanel(
                        videos = allLibraryVideos,
                        historyEntries = historyCoordinator.entries,
                        folderSelected = selectedFolderUri != null,
                        isScanning = isFolderScanning,
                        errorMessage = folderScanError,
                        deviceAccessGranted = hasDeviceVideoPermission(),
                        deviceScanCompleted = deviceScanCompleted,
                        isDeviceScanning = isDeviceScanning,
                        deviceErrorMessage = deviceScanError,
                        storageStatus = storageLifecycleStatus,
                        onScanDevice = { requestOrScanDeviceMedia() },
                        onChooseFolder = { mediaFolderPicker.launch(selectedFolderUri) },
                        onRescan = { selectedFolderUri?.let { scanSelectedMediaFolder(it) } },
                        onClearFolder = {
                            folderScanGate.invalidate()
                            isFolderScanning = false
                            selectedFolderUri?.let { uri ->
                                runCatching {
                                    context.contentResolver.releasePersistableUriPermission(
                                        uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    )
                                }
                            }
                            folderPreferences.edit().remove("tree_uri").apply()
                            selectedFolderUri = null
                            folderVideos = emptyList()
                            folderScanError = null
                        },
                        onPlay = { video ->
                            startPlayback(Uri.parse(video.uri), selectedSubtitleUri, "کتابخانهٔ محلی")
                        }
                    )

                    if (historyCoordinator.entries.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SectionHeading("ادامهٔ تماشا", "RECENT")
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = {
                                    historyCoordinator.clear()
                                }) {
                                    Text("پاک‌کردن تاریخچه", color = Danger, fontSize = 10.sp)
                                }
                            }
                            historyCoordinator.entries.take(5).forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val savedUri = Uri.parse(entry.uri)
                                            startPlayback(savedUri, null, entry.displayName, entry.lastPositionMs)
                                        },
                                        modifier = Modifier.weight(1f).height(52.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C3042))
                                    ) {
                                        Column(Modifier.fillMaxWidth()) {
                                            Text(entry.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                            Text(if (entry.durationMs > 0L) "ادامه از ${entry.lastPositionMs / 1000} ثانیه" else "ویدیوی اخیر", color = TextMuted, fontSize = 9.sp)
                                        }
                                    }
                                    IconButton(onClick = {
                                        historyCoordinator.remove(entry.uri)
                                    }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "حذف از تاریخچه", tint = TextMuted)
                                    }
                                }
                            }
                        }
                    }

                    if (currentMediaUri != null) {
                        MediaPreflightPanel(
                            report = preflightReport,
                            loading = preflightLoading,
                            error = preflightError
                        )
                        MediaTechnicalInfoPanel(
                            videoFormat = currentVideoFormat,
                            audioFormat = currentAudioFormat,
                            durationMs = player.duration.takeIf { it > 0L }
                        )
                        AudioStudioPanel(
                            settings = audioStudioSettings,
                            bands = audioStudioController.bands,
                            equalizerAvailable = audioStudioController.equalizerAvailable,
                            bassBoostAvailable = audioStudioController.bassBoostAvailable,
                            loudnessAvailable = audioStudioController.loudnessAvailable,
                            onSettingsChange = { audioStudioSettings = it.normalized(audioStudioController.bands) }
                        )
                    }

                    DeviceCodecInventoryPanel()

                    if (currentMediaUri != null) {
                        TrackSelectionPanel(
                            audioTracks = audioTrackOptions,
                            subtitleTracks = textTrackOptions,
                            onSelectAudio = { option ->
                                currentMediaUri?.toString()?.let { mediaKey ->
                                    trackPreferences.edit().putString(trackPreferenceKey(mediaKey, C.TRACK_TYPE_AUDIO), option.fingerprint).apply()
                                }
                                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                    .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex))
                                    .build()
                            },
                            onSelectSubtitle = { option ->
                                currentMediaUri?.toString()?.let { mediaKey ->
                                    trackPreferences.edit()
                                        .putString(trackPreferenceKey(mediaKey, C.TRACK_TYPE_TEXT), option.fingerprint)
                                        .putBoolean(trackPreferenceDisabledKey(mediaKey), false)
                                        .apply()
                                }
                                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex))
                                    .build()
                            },
                            onDisableSubtitles = {
                                currentMediaUri?.toString()?.let { mediaKey ->
                                    trackPreferences.edit().putBoolean(trackPreferenceDisabledKey(mediaKey), true).apply()
                                }
                                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                    .build()
                            },
                            onResetAutomatic = {
                                currentMediaUri?.toString()?.let { mediaKey ->
                                    trackPreferences.edit()
                                        .remove(trackPreferenceKey(mediaKey, C.TRACK_TYPE_AUDIO))
                                        .remove(trackPreferenceKey(mediaKey, C.TRACK_TYPE_TEXT))
                                        .remove(trackPreferenceDisabledKey(mediaKey))
                                        .apply()
                                }
                                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                    .clearOverrides()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .build()
                            }
                        )
                    }

                    if (currentMediaUri != null) {
                        SubtitleAppearancePanel(
                            appearance = subtitleAppearance,
                            onChange = { updateSubtitleAppearance(it) },
                            onReset = { updateSubtitleAppearance(SubtitleAppearance.DEFAULT) }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        SectionHeading("زیرنویس", "SUBTITLES")
                        OutlinedButton(
                            onClick = {
                                subtitlePicker.launch(
                                    arrayOf("application/x-subrip", "text/vtt", "text/x-ssa", "application/octet-stream", "*/*")
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF343247))
                        ) {
                            Icon(Icons.Default.Subtitles, contentDescription = null, tint = Accent)
                            Spacer(Modifier.width(9.dp))
                            Text(if (selectedSubtitleUri == null) "افزودن زیرنویس از گوشی" else "تغییر فایل زیرنویس", fontWeight = FontWeight.SemiBold)
                        }
                        if (selectedSubtitleUri != null) {
                            Text(
                                "فایل انتخاب‌شده: ${selectedSubtitleUri?.lastPathSegment ?: "زیرنویس"}",
                                color = TextMuted,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OsSpeechRecognitionPanel(
                            onSave = { fileName, bytes ->
                                pendingTranslatedSubtitle = bytes
                                translatedSrtSaveLauncher.launch(fileName)
                            }
                        )
                        OsSubtitleTranslationPanel(
                            sourceUri = selectedSubtitleUri,
                            onSave = { fileName, bytes ->
                                pendingTranslatedSubtitle = bytes
                                if (fileName.endsWith(".vtt", ignoreCase = true)) {
                                    translatedVttSaveLauncher.launch(fileName)
                                } else {
                                    translatedSrtSaveLauncher.launch(fileName)
                                }
                            }
                        )
                        OnlineSubtitleSearchPanel(
                            currentVideoTitle = currentMediaUri?.lastPathSegment ?: "",
                            onDownload = { fileName, bytes ->
                                val safeName = fileName.substringAfterLast('/').substringAfterLast('\\')
                                    .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                                    .let { if (it.endsWith(".srt", ignoreCase = true)) it else "$it.srt" }
                                    .take(100)
                                pendingDownloadedSubtitle = bytes
                                subtitleSaveLauncher.launch(safeName.ifBlank { "os-subtitle.srt" })
                            }
                        )
                        if (selectedSubtitleUri != null && currentMediaUri != null && supportsSubtitleOffset) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("هماهنگی زیرنویس", color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        (if (subtitleOffsetMs > 0) "+" else "") + "${subtitleOffsetMs} ms",
                                        color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                                Slider(
                                    value = subtitleOffsetMs.toFloat(),
                                    onValueChange = { subtitleOffsetMs = it.toInt() },
                                    valueRange = -10000f..10000f,
                                    steps = 79
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(onClick = { subtitleOffsetMs = (subtitleOffsetMs - 250).coerceAtLeast(-10000) }, enabled = subtitleOffsetMs > -10000) { Text("− 250 ms") }
                                    OutlinedButton(onClick = { subtitleOffsetMs = (subtitleOffsetMs + 250).coerceAtMost(10000) }, enabled = subtitleOffsetMs < 10000) { Text("+ 250 ms") }
                                    Spacer(Modifier.weight(1f))
                                    Button(
                                        onClick = { applySubtitleOffset() },
                                        enabled = !isApplyingSubtitleOffset,
                                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF15111F))
                                    ) { Text(if (isApplyingSubtitleOffset) "در حال اعمال…" else "اعمال") }
                                }
                                Text("مثبت: نمایش دیرتر  •  منفی: نمایش زودتر  •  بازه: ±۱۰ ثانیه", color = TextMuted, fontSize = 9.sp)
                            }
                        } else if (selectedSubtitleUri != null && currentMediaUri != null) {
                            Text("تنظیم زمان در حال حاضر برای فایل‌های SRT و VTT پشتیبانی می‌شود.", color = TextMuted, fontSize = 10.sp)
                        }
                    }

                    if (playbackError != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF321D28)),
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Text(playbackError.orEmpty(), color = Danger, fontSize = 12.sp)
                                val errorCode = playbackErrorCode
                                if (errorCode != null &&
                                    PlaybackRecoveryPolicy.canRetry(errorCode, recoveryAttemptsForCurrentMedia)
                                ) {
                                    OutlinedButton(
                                        onClick = { retryPlaybackFromCurrentPosition() },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("تلاش مجدد از همین موقعیت")
                                    }
                                } else if (errorCode != null && recoveryAttemptsForCurrentMedia > 0) {
                                    Text(
                                        "تلاش مجدد این رسانه قبلاً انجام شده؛ برای جلوگیری از حلقهٔ خطا، تکرار خودکار متوقف است.",
                                        color = TextMuted,
                                        fontSize = 9.sp
                                    )
                                }
                                recoveryEvents.lastOrNull()?.let { event ->
                                    Text(
                                        "آخرین گزارش بازیابی: خطای ${event.errorCode} • موقعیت ${event.positionMs / 1000} ثانیه",
                                        color = TextMuted,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        "OS PLAYER  •  BUILT FOR THE WAY YOU WATCH",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        color = Color(0xFF626B7C),
                        fontSize = 8.sp,
                        letterSpacing = 1.1.sp
                    )
                }
                    } else {
                        OsDestinationPage(
                            destination = selectedDestination,
                            videos = folderVideos,
                            historyEntries = historyCoordinator.entries,
                            folderSelected = selectedFolderUri != null,
                            isScanning = isFolderScanning,
                            errorMessage = folderScanError,
                            storageStatus = storageLifecycleStatus,
                            onChooseFolder = { mediaFolderPicker.launch(selectedFolderUri) },
                            onRescan = { selectedFolderUri?.let { scanSelectedMediaFolder(it) } },
                            onClearFolder = {
                                folderScanGate.invalidate()
                                isFolderScanning = false
                                selectedFolderUri?.let { uri ->
                                    runCatching {
                                        context.contentResolver.releasePersistableUriPermission(
                                            uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        )
                                    }
                                }
                                folderPreferences.edit().remove("tree_uri").apply()
                                selectedFolderUri = null
                                folderVideos = emptyList()
                                folderScanError = null
                            },
                            onPlay = { video ->
                                selectedDestination = OsMainDestination.LIBRARY
                                startPlayback(Uri.parse(video.uri), selectedSubtitleUri, "کتابخانهٔ محلی")
                            },
                            onResume = { entry ->
                                selectedDestination = OsMainDestination.LIBRARY
                                startPlayback(Uri.parse(entry.uri), null, entry.displayName, entry.lastPositionMs)
                            },
                            onRemoveHistory = { entry -> historyCoordinator.remove(entry.uri) },
                            onClearHistory = { historyCoordinator.clear() }
                        )
                    }
                    OsBottomNavigationBar(
                        selected = selectedDestination,
                        onSelect = { selectedDestination = it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { viewContext ->
                                OsGesturePlayerView(viewContext, player) { message ->
                                            seekFeedback = message
                                            seekFeedbackVersion++
                                        }.apply {
                                    this.player = player
                                    useController = !isControlsLocked
                                    this.resizeMode = resizeMode
                                    this.isInteractionLocked = isControlsLocked
                                    applySubtitleAppearance(subtitleAppearance)
                                }
                            },
                            update = {
                                it.player = player
                                it.useController = !isControlsLocked
                                it.resizeMode = resizeMode
                                it.isInteractionLocked = isControlsLocked
                                it.applySubtitleAppearance(subtitleAppearance)
                            }
                        )
                        if (seekFeedback != null) {
                            Box(
                                modifier = Modifier.align(Alignment.Center)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xCC171522))
                                    .border(1.dp, Color(0x66B9A5FF), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 22.dp, vertical = 16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Icon(
                                        when {
                                                seekFeedback!!.startsWith("−") -> Icons.Default.FastRewind
                                                seekFeedback!!.startsWith("روشنایی") -> Icons.Default.BrightnessHigh
                                                seekFeedback!!.startsWith("صدا") -> Icons.Default.VolumeUp
                                                else -> Icons.Default.FastForward
                                            },
                                        contentDescription = null, tint = Accent
                                    )
                                    Text(seekFeedback!!, color = TextMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                        }
                        PlaybackOverlayActions(
                            mediaTitle = currentMediaDisplayName,
                            controlsLocked = isControlsLocked,
                            resizeMode = resizeMode,
                            onResizeModeChange = { resizeMode = it },
                            onToggleLock = { isControlsLocked = !isControlsLocked },
                            onExitFullscreen = { isFullscreen = false },
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalMediaLibraryPanel(
    videos: List<com.path.player.library.LibraryVideo>,
    historyEntries: List<MediaLibraryEntry>,
    folderSelected: Boolean,
    isScanning: Boolean,
    errorMessage: String?,
    deviceAccessGranted: Boolean,
    deviceScanCompleted: Boolean,
    isDeviceScanning: Boolean,
    deviceErrorMessage: String?,
    storageStatus: String?,
    onScanDevice: () -> Unit,
    onChooseFolder: () -> Unit,
    onRescan: () -> Unit,
    onClearFolder: () -> Unit,
    onPlay: (com.path.player.library.LibraryVideo) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf("همه") }
    var sortMode by remember { mutableStateOf("جدیدترین") }
    var expandedSeasonKeys by remember { mutableStateOf(emptySet<String>()) }
    val favoritesPreferences = remember(context) {
        context.getSharedPreferences("os_library_favorites", android.content.Context.MODE_PRIVATE)
    }
    var favoriteUris by remember {
        mutableStateOf(favoritesPreferences.getStringSet("uris", emptySet())?.toSet() ?: emptySet())
    }
    var gridMode by remember { mutableStateOf(false) }
    fun toggleFavorite(uri: String) {
        val updated = if (uri in favoriteUris) favoriteUris - uri else favoriteUris + uri
        favoriteUris = updated
        favoritesPreferences.edit().putStringSet("uris", updated.toSet()).apply()
    }
    val classified = remember(videos) {
        videos.map {
            com.path.player.library.ClassifiedLibraryVideo(
                it,
                com.path.player.library.MediaTitleParser.parse(it.displayName)
            )
        }
    }
    val filtered = remember(classified, query, selectedKind, sortMode, favoriteUris) {
        val matching = classified.filter { entry ->
            val video = entry.video
            val parsed = entry.parsed
            val textMatches = query.isBlank() ||
                video.displayName.contains(query.trim(), ignoreCase = true) ||
                parsed.title.contains(query.trim(), ignoreCase = true)
            val kindMatches = when (selectedKind) {
                "سریال" -> parsed.kind == com.path.player.library.MediaKind.SERIES_EPISODE
                "فیلم" -> parsed.kind == com.path.player.library.MediaKind.MOVIE
                "علاقه‌مندی‌ها" -> video.uri in favoriteUris
                else -> true
            }
            textMatches && kindMatches
        }
        when (sortMode) {
            "نام" -> matching.sortedBy { it.parsed.title.lowercase(java.util.Locale.ROOT) }
            "حجم" -> matching.sortedByDescending { it.video.sizeBytes }
            else -> matching.sortedByDescending { it.video.lastModified }
        }
    }
    val seriesGroups = remember(filtered, selectedKind) {
        if (selectedKind == "سریال") com.path.player.library.MediaLibraryGrouping.groupSeries(filtered)
        else emptyList()
    }
    val nextEpisodeBySeries = remember(classified, historyEntries) {
        com.path.player.library.SeriesProgressResolver.suggestions(classified, historyEntries)
            .associateBy { it.seriesTitle.lowercase(java.util.Locale.ROOT) }
    }
    val seriesCount = classified.count { it.parsed.kind == com.path.player.library.MediaKind.SERIES_EPISODE }
    val movieCount = classified.count { it.parsed.kind == com.path.player.library.MediaKind.MOVIE }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF292D40))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("کتابخانهٔ ویدیو", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (storageStatus != null) Text(storageStatus, color = Accent, fontSize = 10.sp)
                    Text(
                        if (videos.isNotEmpty()) "${videos.size} ویدیو • ${seriesCount} قسمت سریال • ${movieCount} فیلم"
                        else if (deviceScanCompleted) "اسکن دستگاه انجام شد؛ ویدیویی در رسانه‌های قابل‌دسترسی پیدا نشد"
                        else "ویدیوهای دستگاه یا پوشهٔ انتخابی را اسکن کن",
                        color = TextMuted, fontSize = 9.sp
                    )
                }
                if (folderSelected) {
                    TextButton(onClick = onRescan, enabled = !isScanning) {
                        Text(if (isScanning) "در حال اسکن…" else "بازخوانی", color = Accent, fontSize = 10.sp)
                    }
                }
            }
            Button(
                onClick = onScanDevice,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                enabled = !isDeviceScanning,
                shape = RoundedCornerShape(11.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceRaised, contentColor = Accent)
            ) {
                Text(
                    when {
                        isDeviceScanning -> "در حال اسکن ویدیوهای دستگاه…"
                        deviceScanCompleted -> "اسکن دوبارهٔ دستگاه"
                        deviceAccessGranted -> "اسکن ویدیوهای دستگاه"
                        else -> "اجازه و اسکن ویدیوهای دستگاه"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onChooseFolder,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF15111F))
                ) { Text(if (folderSelected) "تغییر پوشه" else "انتخاب پوشه", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                if (folderSelected) {
                    OutlinedButton(
                        onClick = onClearFolder,
                        modifier = Modifier.height(42.dp),
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)
                    ) { Text("حذف", fontSize = 10.sp) }
                }
            }
            if (errorMessage != null) Text(errorMessage, color = Danger, fontSize = 10.sp)
            if (deviceErrorMessage != null) Text(deviceErrorMessage, color = Danger, fontSize = 10.sp)
            if (folderSelected && isScanning) Text("در حال خواندن پوشهٔ انتخابی…", color = AccentSoft, fontSize = 9.sp)
            if (videos.isNotEmpty()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("جست‌وجو در کتابخانه") },
                    shape = RoundedCornerShape(11.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Color(0xFF394154),
                        focusedLabelColor = Accent,
                        cursorColor = Accent,
                        focusedTextColor = TextMain,
                        unfocusedTextColor = TextMain
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("همه", "فیلم", "سریال", "علاقه‌مندی‌ها").forEach { kind ->
                        TextButton(onClick = { selectedKind = kind }) {
                            Text(kind, color = if (selectedKind == kind) Accent else TextMuted, fontSize = 9.sp,
                                fontWeight = if (selectedKind == kind) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("مرتب‌سازی", color = TextMuted, fontSize = 9.sp)
                    listOf("جدیدترین", "نام", "حجم").forEach { mode ->
                        TextButton(onClick = { sortMode = mode }) {
                            Text(mode, color = if (sortMode == mode) Accent else TextMuted, fontSize = 9.sp)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { gridMode = !gridMode }) {
                        Text(if (gridMode) "نمای فهرست" else "نمای شبکه‌ای", color = Accent, fontSize = 9.sp)
                    }
                }
                if (filtered.isEmpty()) {
                    Text("موردی با این فیلتر پیدا نشد.", color = TextMuted, fontSize = 10.sp)
                } else if (selectedKind == "سریال") {
                    seriesGroups.take(50).forEach { group ->
                        val expanded = group.key in expandedSeasonKeys
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF171D2A)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF30334A))
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = {
                                        expandedSeasonKeys = if (expanded) expandedSeasonKeys - group.key
                                        else expandedSeasonKeys + group.key
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(group.title, color = TextMain, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "فصل ${group.season}  •  ${group.episodes.size} قسمت  •  ${if (expanded) "بستن" else "نمایش قسمت‌ها"}",
                                            color = Accent, fontSize = 9.sp
                                        )
                                    }
                                }
                                val nextSuggestion = nextEpisodeBySeries[group.title.lowercase(java.util.Locale.ROOT)]
                                    ?.takeIf { it.nextEpisode.parsed.season == group.season }
                                if (nextSuggestion != null) {
                                    OutlinedButton(
                                        onClick = { onPlay(nextSuggestion.nextEpisode.video) },
                                        modifier = Modifier.fillMaxWidth().height(42.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent)
                                    ) {
                                        Text(
                                            "ادامهٔ تماشا: قسمت ${nextSuggestion.nextEpisode.parsed.episode}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (expanded) {
                                    group.episodes.forEach { episode ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Box(Modifier.weight(1f)) {
                                                LibraryVideoRow(
                                                    video = episode.video,
                                                    onPlay = { onPlay(episode.video) },
                                                    episodeLabel = episode.parsed.episodeLabel()
                                                )
                                            }
                                            TextButton(onClick = { toggleFavorite(episode.video.uri) }) {
                                                Text(if (episode.video.uri in favoriteUris) "★" else "☆",
                                                    color = if (episode.video.uri in favoriteUris) Accent else TextMuted, fontSize = 18.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (seriesGroups.size > 50) {
                        Text("۵۰ فصل اول نمایش داده شده‌اند؛ برای محدودکردن نتایج جست‌وجو کن.", color = TextMuted, fontSize = 9.sp)
                    }
                } else {
                    if (gridMode) {
                        filtered.take(50).chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { entry ->
                                    LibraryVideoGridCard(
                                        video = entry.video,
                                        isFavorite = entry.video.uri in favoriteUris,
                                        onFavorite = { toggleFavorite(entry.video.uri) },
                                        onPlay = { onPlay(entry.video) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    } else {
                        filtered.take(50).forEach { entry ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.weight(1f)) {
                                    LibraryVideoRow(
                                        video = entry.video,
                                        onPlay = { onPlay(entry.video) },
                                        episodeLabel = entry.parsed.episodeLabel()
                                    )
                                }
                                TextButton(onClick = { toggleFavorite(entry.video.uri) }) {
                                    Text(if (entry.video.uri in favoriteUris) "★" else "☆",
                                        color = if (entry.video.uri in favoriteUris) Accent else TextMuted, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                    if (filtered.size > 50) {
                        Text("۵۰ نتیجهٔ اول نمایش داده شده‌اند؛ برای محدودکردن نتایج جست‌وجو کن.", color = TextMuted, fontSize = 9.sp)
                    }
                }
            } else if (deviceScanCompleted && !isDeviceScanning && !isScanning && deviceErrorMessage == null) {
                Text("در حافظه‌های رسانه‌ای قابل‌دسترسی ویدیویی پیدا نشد.", color = TextMuted, fontSize = 10.sp)
            } else if (folderSelected && !isScanning && errorMessage == null && !deviceScanCompleted) {
                Text("در پوشهٔ انتخابی ویدیویی پیدا نشد؛ می‌توانی پوشه را دوباره اسکن کنی.", color = TextMuted, fontSize = 10.sp)
            }
            Text(
                "ویدیوهای MediaStore با مجوز رسانه و فایل‌های پوشهٔ انتخابی با دسترسی SAF نمایش داده می‌شوند؛ فایل‌های خصوصی برنامه یا رسانه‌های ثبت‌نشده ممکن است در اسکن دستگاه دیده نشوند.",
                color = TextMuted, fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun LibraryVideoGridCard(
    video: com.path.player.library.LibraryVideo,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.height(112.dp),
        shape = RoundedCornerShape(13.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceRaised),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF303648))
    ) {
        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ویدیو", color = Accent, fontSize = 9.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onFavorite, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text(if (isFavorite) "★" else "☆", color = if (isFavorite) Accent else TextMuted, fontSize = 17.sp)
                }
            }
            Text(video.displayName, color = TextMain, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatLibraryFileSize(video.sizeBytes), color = TextMuted, fontSize = 9.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onPlay, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                    Text("پخش", color = Accent, fontSize = 10.sp)
                }
            }
        }
    }
}


private fun formatLibraryFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "${bytes.coerceAtLeast(0L)} B"
}

@Composable
internal fun LibraryVideoRow(
    video: com.path.player.library.LibraryVideo,
    onPlay: () -> Unit,
    episodeLabel: String? = null
) {
    val context = LocalContext.current
    var preview by remember(video.uri) { mutableStateOf<com.path.player.library.MediaPreview?>(null) }
    var previewLoaded by remember(video.uri) { mutableStateOf(false) }
    LaunchedEffect(video.uri) {
        preview = MediaPreviewExtractor.load(context.applicationContext, video.uri)
        previewLoaded = true
    }
    OutlinedButton(
        onClick = onPlay,
        modifier = Modifier.fillMaxWidth().height(82.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF303648)),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(width = 104.dp, height = 62.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF202638)),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = preview?.thumbnail
                if (bitmap != null && !bitmap.isRecycled) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "تصویر بندانگشتی ${video.displayName}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Filled.Movie, contentDescription = null, tint = Accent, modifier = Modifier.size(26.dp))
                }
                val duration = MediaPreviewFormatter.duration(preview?.durationMs)
                if (duration != null) {
                    Box(
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC080A10))
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(duration, color = TextMain, fontSize = 8.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    video.displayName,
                    color = TextMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    listOfNotNull(
                        formatLibraryFileSize(video.sizeBytes),
                        MediaPreviewFormatter.resolution(preview?.width, preview?.height)
                    ).joinToString(" • "),
                    color = TextMuted,
                    fontSize = 9.sp,
                    maxLines = 1
                )
                if (episodeLabel != null) {
                    Text("سریال • $episodeLabel", color = AccentSoft, fontSize = 8.sp, maxLines = 1)
                }
                if (!previewLoaded) {
                    Text("در حال استخراج اطلاعات رسانه…", color = AccentSoft, fontSize = 8.sp)
                } else if (preview?.thumbnail == null && preview?.durationMs == null && preview?.width == null) {
                    Text("پیش‌نمایش در دسترس نیست", color = TextMuted, fontSize = 8.sp)
                }
            }
        }
    }
}

@Composable
private fun SubtitleAppearancePanel(
    appearance: SubtitleAppearance,
    onChange: (SubtitleAppearance) -> Unit,
    onReset: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF292D40))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("ظاهر زیرنویس", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("تنظیمات برای ویدیوهای محلی و آنلاین", color = TextMuted, fontSize = 9.sp)
                }
                TextButton(onClick = onReset) { Text("بازنشانی", color = Accent, fontSize = 10.sp) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("اندازهٔ نوشته", color = TextMain, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("${(appearance.fontScale * 100).toInt()}٪", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(value = appearance.fontScale, onValueChange = { onChange(appearance.copy(fontScale = it)) }, valueRange = 0.75f..1.50f)
            Text("رنگ نوشته", color = TextMain, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                SubtitleTextColor.values().forEach { color ->
                    OutlinedButton(
                        onClick = { onChange(appearance.copy(textColor = color)) },
                        modifier = Modifier.weight(1f).height(38.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (appearance.textColor == color) Color(0xFF302A49) else Color.Transparent,
                            contentColor = if (appearance.textColor == color) Accent else TextMain
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (appearance.textColor == color) AccentSoft else Color(0xFF303648))
                    ) { Text(color.label, fontSize = 10.sp) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("شفافیت پس‌زمینه", color = TextMain, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("${(appearance.backgroundOpacity * 100).toInt()}٪", color = Accent, fontSize = 11.sp)
            }
            Slider(value = appearance.backgroundOpacity, onValueChange = { onChange(appearance.copy(backgroundOpacity = it)) }, valueRange = 0f..0.90f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ارتفاع زیرنویس از پایین", color = TextMain, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("${(appearance.bottomPaddingFraction * 100).toInt()}٪", color = Accent, fontSize = 11.sp)
            }
            Slider(value = appearance.bottomPaddingFraction, onValueChange = { onChange(appearance.copy(bottomPaddingFraction = it)) }, valueRange = 0.02f..0.20f)
            Text("تنظیمات در حالت عادی و تمام‌صفحه یکسان‌اند و پس از بستن برنامه باقی می‌مانند.", color = TextMuted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun MediaTechnicalInfoPanel(
    videoFormat: Format?,
    audioFormat: Format?,
    durationMs: Long?
) {
    var expanded by remember { mutableStateOf(false) }
    val videoDetails = buildList {
        videoFormat?.let { format ->
            if (format.width > 0 && format.height > 0) add("تصویر" to "${format.width} × ${format.height}")
            if (format.frameRate > 0f) add("نرخ فریم" to String.format(java.util.Locale.US, "%.2f FPS", format.frameRate))
            format.sampleMimeType?.let { add("کدک تصویر" to it) }
            format.codecs?.takeIf { it.isNotBlank() }?.let { add("شناسه کدک" to it) }
            if (format.bitrate > 0) add("بیت‌ریت تصویر" to "${format.bitrate / 1000} kbps")
        }
    }
    val audioDetails = buildList {
        audioFormat?.let { format ->
            format.sampleMimeType?.let { add("کدک صدا" to it) }
            if (format.sampleRate > 0) add("نرخ نمونه‌برداری" to "${format.sampleRate} Hz")
            if (format.channelCount > 0) add("کانال صوتی" to if (format.channelCount == 1) "Mono" else if (format.channelCount == 2) "Stereo" else "${format.channelCount} کانال")
            format.language?.takeIf { it.isNotBlank() && it != "und" }?.let { add("زبان صدا" to it) }
            if (format.bitrate > 0) add("بیت‌ریت صدا" to "${format.bitrate / 1000} kbps")
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF292D40))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("اطلاعات فنی رسانه", color = TextMain, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("مشخصات واقعی گزارش‌شده توسط پلیر و کدک", color = TextMuted, fontSize = 9.sp)
                }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "بستن" else "جزئیات", color = Accent, fontSize = 10.sp)
                }
            }
            if (expanded) {
                if (durationMs != null) {
                    InfoLine("مدت رسانه", "${durationMs / 60000} دقیقه و ${(durationMs / 1000) % 60} ثانیه")
                }
                Text("تصویر", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (videoDetails.isEmpty()) Text("اطلاعات تصویر هنوز از پلیر دریافت نشده است.", color = TextMuted, fontSize = 10.sp)
                videoDetails.forEach { (label, value) -> InfoLine(label, value) }
                androidx.compose.material3.HorizontalDivider(color = Color(0xFF2A3040))
                Text("صدا", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (audioDetails.isEmpty()) Text("اطلاعات ترک صوتی هنوز در دسترس نیست.", color = TextMuted, fontSize = 10.sp)
                audioDetails.forEach { (label, value) -> InfoLine(label, value) }
                Text("مقادیر فقط در صورت گزارش کدک نمایش داده می‌شوند؛ مقدار ناموجود حدس زده نمی‌شود.", color = TextMuted, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextMuted, fontSize = 10.sp)
        Text(value, color = TextMain, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SectionHeading(title: String, eyebrow: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(9.dp))
        Text(eyebrow, color = AccentSoft, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
    }
}
