package com.path.player

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.path.player.engine.playback.Media3PlaybackController
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.feature.player.requestedOrientationFor
import com.path.player.feature.library.LocalPlaylist
import com.path.player.feature.library.LocalPlaylistPolicy
import com.path.player.feature.library.PlaylistQueuePolicy
import com.path.player.data.library.SharedPreferencesLocalPlaylistStore
import com.path.player.subtitles.SubtitleImportGate
import com.path.player.subtitles.SubtitleImportValidator
import com.path.player.subtitles.SubtitleSourceResolver
import com.path.player.subtitles.SubtitleSourceDescriptor
import com.path.player.subtitles.SubtitleSourceReader
import com.path.player.subtitles.SubtitleDelayPreferenceKey
import com.path.player.subtitles.SubtitleDelayPolicy
import com.path.player.ui.LibraryActions
import com.path.player.ui.LibraryUiState
import com.path.player.ui.OsAppShell
import com.path.player.ui.OsMainDestination
import com.path.player.ui.PlayerActions
import com.path.player.ui.PlayerUiState
import com.path.player.ui.AddToPlaylistDialog
import com.path.player.ui.studio.StudioActions
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.playback.PlaybackCommand
import ir.masir.os.core.library.MediaLibraryRepository as CoreMediaLibraryRepository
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
import com.path.player.designsystem.OsAppearance
import com.path.player.designsystem.OsAppearanceStore
import com.path.player.designsystem.OsTheme
import com.path.player.designsystem.SharedPreferencesOsPreferenceStore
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
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.graphics.Rect
import android.os.SystemClock
import android.provider.Settings
import android.util.Rational
import androidx.compose.runtime.SideEffect
import com.path.player.studio.StudioStore
import com.path.player.studio.WatchTimeAccumulator
import java.io.File
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object PipController {
    var eligible = false

    fun enter(activity: Activity) {
        runCatching {
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(true)
            }
            val decor = activity.window.decorView
            val width = decor.width
            if (width > 0) {
                val height = width * 9 / 16
                val top = ((decor.height - height) / 2).coerceAtLeast(0)
                builder.setSourceRectHint(Rect(0, top, width, top + height))
            }
            activity.enterPictureInPictureMode(builder.build())
        }
    }
}

class MainActivity : ComponentActivity() {
    private var incomingMedia by mutableStateOf<Pair<Uri, Long>?>(null)
    private var inPipMode by mutableStateOf(false)
    private val appContainer: OsAppContainer
        get() = (application as OsApplication).container

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (PipController.eligible) PipController.enter(this)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingMedia = extractMediaUri(intent)?.let { it to System.currentTimeMillis() }
        setContent {
            OsPlayerApp(
                incomingMedia,
                appContainer.mediaLibraryRepository,
                appContainer.coreMediaLibraryRepository,
                inPipMode
            )
        }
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
        return candidate.takeIf { MediaIntentUriPolicy.acceptsScheme(it.scheme) }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun OsPlayerApp(
    incomingMedia: Pair<Uri, Long>?,
    libraryRepository: MediaLibraryRepository,
    coreLibraryRepository: CoreMediaLibraryRepository,
    inPipMode: Boolean
) {
    val context = LocalContext.current
    val appearancePreferences = remember {
        context.getSharedPreferences(OsAppearanceStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    val appearanceStore = remember(appearancePreferences) {
        OsAppearanceStore(SharedPreferencesOsPreferenceStore(appearancePreferences))
    }
    var appearance by remember { mutableStateOf(appearanceStore.load()) }
    fun updateAppearance(next: OsAppearance) {
        appearance = next
        appearanceStore.save(next)
    }
    val systemAnimatorScale = remember {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
    }
    var activeMedia by remember { mutableStateOf<ActiveMedia?>(null) }
    val currentMediaUri = activeMedia?.let { Uri.parse(it.uri) }
    val currentMediaDisplayName = activeMedia?.displayName ?: "Video"
    var selectedSubtitleUri by remember { mutableStateOf<Uri?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var queueLimitNoticeVisible by remember { mutableStateOf(false) }
    var playbackErrorCode by remember { mutableStateOf<Int?>(null) }
    var recoveryAttemptsForCurrentMedia by remember { mutableIntStateOf(0) }
    val recoveryHistoryStore = remember {
        PlaybackRecoveryHistory(context.getSharedPreferences("os_playback_recovery", Context.MODE_PRIVATE))
    }
    var recoveryEvents by remember { mutableStateOf(recoveryHistoryStore.all()) }
    var activeAudioSessionId by remember { mutableIntStateOf(0) }
    var sourceDescription by remember { mutableStateOf("آماده برای پخش") }
    val playerPreferences = remember {
        context.getSharedPreferences("os_player_settings", Context.MODE_PRIVATE)
    }
    var playbackSpeed by remember {
        mutableStateOf(playerPreferences.getFloat("speed", 1f).coerceIn(0.25f, 2f))
    }
    var playbackUiState by remember { mutableStateOf(PlaybackUiState()) }
    val studioStore = remember { StudioStore(context) }
    val watchAccumulator = remember { WatchTimeAccumulator() }
    LaunchedEffect(playbackUiState.isPlaying, currentMediaUri) {
        val media = currentMediaUri?.toString()
        if (!playbackUiState.isPlaying || media == null) {
            watchAccumulator.reset()
            return@LaunchedEffect
        }
        var pendingMs = 0L
        try {
            while (true) {
                pendingMs += watchAccumulator.sample(media, true, SystemClock.elapsedRealtime())
                if (pendingMs >= 10_000L) {
                    studioStore.recordWatch(media, pendingMs)
                    pendingMs = 0L
                }
                delay(1_000L)
            }
        } finally {
            if (pendingMs > 0L) studioStore.recordWatch(media, pendingMs)
        }
    }
    var isFullscreen by remember { mutableStateOf(false) }
    var selectedDestination by rememberSaveable { mutableStateOf(OsMainDestination.HOME) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var seekFeedbackVersion by remember { mutableStateOf(0) }
    var isControlsLocked by remember { mutableStateOf(false) }
    var resizeMode by remember {
        mutableStateOf(
            playerPreferences.getInt(
                "resize_mode",
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            )
        )
    }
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
    var selectedSubtitleSource by remember { mutableStateOf<SubtitleSourceDescriptor?>(null) }
    var isValidatingSubtitle by remember { mutableStateOf(false) }
    val subtitleImportGate = remember { SubtitleImportGate() }
    val subtitleDelayPreferences = remember {
        context.getSharedPreferences("os_subtitle_delay", Context.MODE_PRIVATE)
    }
    val orientationPreferences = remember {
        context.getSharedPreferences("os_player_orientation", Context.MODE_PRIVATE)
    }
    var orientationMode by remember {
        mutableStateOf(
            PlayerOrientationMode.fromStoredValue(orientationPreferences.getString("mode", null))
        )
    }
    var isPlayerOpen by rememberSaveable { mutableStateOf(false) }
    SideEffect {
        PipController.eligible = isPlayerOpen && playbackUiState.isPlaying && currentMediaUri != null
    }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val favoritesPreferences = remember {
        context.getSharedPreferences("os_library_favorites", Context.MODE_PRIVATE)
    }
    var favoriteUris by remember {
        mutableStateOf(
            favoritesPreferences.getStringSet("uris", emptySet())?.toSet() ?: emptySet()
        )
    }
    fun toggleFavorite(uri: String) {
        favoriteUris = if (uri in favoriteUris) favoriteUris - uri else favoriteUris + uri
        favoritesPreferences.edit().putStringSet("uris", favoriteUris).apply()
    }
    val playlistStore = remember(context) {
        SharedPreferencesLocalPlaylistStore(context.applicationContext)
    }
    val initialPlaylists = remember(playlistStore) {
        runCatching { playlistStore.all() }
    }
    var playlists by remember { mutableStateOf(initialPlaylists.getOrDefault(emptyList())) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var playlistError by remember {
        mutableStateOf(initialPlaylists.exceptionOrNull()?.let { "خواندن فهرست‌های پخش ناموفق بود." })
    }
    fun updatePlaylists(action: () -> Unit) {
        runCatching {
            action()
            playlistStore.all()
        }.onSuccess {
            playlists = it
            playlistError = null
        }.onFailure {
            playlistError = it.message ?: "ذخیرهٔ فهرست پخش ناموفق بود."
        }
    }
    var playbackController by remember { mutableStateOf<Media3PlaybackController?>(null) }
    var pendingPlaylistVideo by remember { mutableStateOf<LibraryVideo?>(null) }
    var hasAutoScanned by remember { mutableStateOf(false) }

    BackHandler(enabled = isFullscreen) { isFullscreen = false }
    BackHandler(enabled = !isFullscreen && isPlayerOpen) { isPlayerOpen = false }
    BackHandler(enabled = !isFullscreen && !isPlayerOpen && showHistory) { showHistory = false }
    BackHandler(enabled = !isFullscreen && !isPlayerOpen && !showHistory && selectedDestination != OsMainDestination.HOME) {
        selectedDestination = OsMainDestination.HOME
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
    val supportsSubtitleOffset = selectedSubtitleSource?.supportsTimingOffset == true
    LaunchedEffect(isFullscreen, orientationMode) {
        (context as? Activity)?.requestedOrientation =
            requestedOrientationFor(isFullscreen, orientationMode)
    }
    DisposableEffect(Unit) {
        onDispose {
            (context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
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

    LaunchedEffect(deviceLibraryIndex, coreLibraryRepository) {
        try {
            val probe = withContext(Dispatchers.IO) { coreLibraryRepository.search("", 1) }
            if (probe is OsResult.Failure) {
                deviceScanError = "دسترسی به فهرست رسانه ممکن نشد. اجازهٔ ویدیوها را بررسی کن."
            }
            deviceVideos = withContext(Dispatchers.IO) { deviceLibraryIndex.loadSnapshot() }
            deviceScanCompleted = withContext(Dispatchers.IO) {
                deviceLibraryIndex.hasSuccessfulFullSnapshot()
            }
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
        OsTheme(appearance = appearance, systemAnimatorScale = systemAnimatorScale) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        controllerConnectionError ?: "در حال اتصال به موتور پخش OS Ultimate…",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    DisposableEffect(player) {
        val controller = Media3PlaybackController(player)
        playbackController = controller
        player.setPlaybackSpeed(playbackSpeed)
        onDispose {
            controller.close()
            playbackController = null
        }
    }

    fun dispatchPlaybackCommand(command: PlaybackCommand) {
        coroutineScope.launch {
            val controller = playbackController ?: return@launch
            when (val result = controller.dispatch(command)) {
                is OsResult.Success -> playbackUiState = PlaybackUiState.from(player)
                is OsResult.Failure -> playbackError = "فرمان پخش اجرا نشد: ${result.error}"
            }
        }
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

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val uri = mediaItem?.localConfiguration?.uri ?: return
                if (activeMedia?.uri == uri.toString()) return
                activeMedia = ActiveMedia(uri.toString(), mediaDisplayName(uri))
                selectedSubtitleUri = null
                selectedSubtitleSource = null
                subtitleOffsetMs = 0
                playbackError = null
                playbackErrorCode = null
                recoveryAttemptsForCurrentMedia = 0
                restoredAudioPreferencesFor = null
                restoredSubtitlePreferencesFor = null
                preflightReport = null
                preflightError = null
                preflightLoading = false
                sourceDescription = "پخش از صف"
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .clearOverrides()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
                saveCurrentToHistory(0L, player.duration.coerceAtLeast(0L))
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

    fun startPlayback(
        mediaUri: Uri,
        subtitleUri: Uri?,
        description: String,
        resumeAtMs: Long? = null,
        sourceSubtitleUri: Uri? = subtitleUri,
        subtitleSource: SubtitleSourceDescriptor? = selectedSubtitleSource,
        queuedMediaUris: List<Uri> = emptyList()
    ) {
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
            val mimeType = subtitleSource?.media3MimeType ?: subtitleMimeType(subtitleUri)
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
        queueLimitNoticeVisible = false
        recoveryAttemptsForCurrentMedia = 0
        activeMedia = ActiveMedia(mediaUri.toString(), mediaDisplayName(mediaUri))
        selectedSubtitleUri = sourceSubtitleUri
        selectedSubtitleSource = if (sourceSubtitleUri == null) null else subtitleSource
        subtitleOffsetMs = sourceSubtitleUri?.let { subtitleUri ->
            subtitleDelayPreferences.getInt(
                SubtitleDelayPreferenceKey.forPair(mediaUri.toString(), subtitleUri.toString()),
                0
            )
        } ?: 0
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
        val requestedQueue = (listOf(mediaUri.toString()) + queuedMediaUris.map { it.toString() })
            .filter { it.isNotBlank() }
            .distinct()
        queueLimitNoticeVisible = PlaylistQueuePolicy.requiresLimitNotice(requestedQueue.size)
        val boundedQueue = PlaylistQueuePolicy.buildQueue(
            mediaUri.toString(),
            queuedMediaUris.map { it.toString() }
        ).drop(1)
        val mediaItems = listOf(mediaItem) + boundedQueue.map { MediaItem.fromUri(it) }
        if (boundedQueue.isNotEmpty()) {
            sourceDescription = "$description • صف پخش ${boundedQueue.size + 1} ویدیو"
        }
        val startQueuedPlayback = {
            player.setMediaItems(mediaItems, 0, resumePosition)
            player.prepare()
            player.playWhenReady = true
            saveCurrentToHistory(resumePosition, player.duration.coerceAtLeast(0L))
        }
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
                startQueuedPlayback()
            }
        } else {
            preflightReport = null
            preflightLoading = false
            preflightError = "پیش‌تحلیل فقط برای فایل‌های محلی انجام می‌شود؛ اطلاعات استریم پس از اتصال نمایش داده خواهد شد."
            startQueuedPlayback()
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
                    val format = selectedSubtitleSource?.format ?: when (sourceUri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
                        "srt" -> SubtitleFormat.SRT
                        "vtt" -> SubtitleFormat.WEBVTT
                        else -> throw IllegalArgumentException("تنظیم زمان فقط برای زیرنویس‌های SRT و VTT فعال است.")
                    }
                    val input = context.contentResolver.openInputStream(sourceUri)
                        ?: throw IllegalStateException("فایل زیرنویس قابل خواندن نیست.")
                    val sourceText = input.use(SubtitleSourceReader::read)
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
                subtitleDelayPreferences.edit().putInt(
                    SubtitleDelayPreferenceKey.forPair(mediaUri.toString(), sourceUri.toString()),
                    subtitleOffsetMs
                ).apply()
                startPlayback(
                    mediaUri,
                    processedUri,
                    sourceDescription,
                    resumePosition,
                    sourceUri,
                    subtitleSource = selectedSubtitleSource
                )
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
                            MediaStoreSyncPolicy.commit(
                                capturedTokens = fullSyncTokens,
                                tokenCaptureSupported = MediaStoreSyncPolicy.supportsVolumeTokens(),
                                currentAccessScope = currentScope,
                                effectiveAccessScope = safeScope
                            )?.let { commit ->
                                deviceLibraryIndex.persistFullSyncTokens(
                                    commit.tokens,
                                    fullSnapshotAuthoritative = commit.fullSnapshotAuthoritative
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

    fun importSubtitle(uri: Uri) {
        val mediaAtSelection = currentMediaUri
        val requestId = subtitleImportGate.begin()
        isValidatingSubtitle = true
        playbackError = null
        coroutineScope.launch {
            try {
                val descriptor = withContext(Dispatchers.IO) {
                    val displayName = runCatching {
                        context.contentResolver.query(
                            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        }
                    }.getOrNull() ?: uri.lastPathSegment
                    val resolved = SubtitleSourceResolver.resolve(
                        displayName,
                        context.contentResolver.getType(uri)
                    ) ?: throw IllegalArgumentException(
                        "فرمت زیرنویس پشتیبانی نمی‌شود. SRT، VTT، ASS، SSA یا TTML انتخاب کن."
                    )
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("فایل زیرنویس قابل خواندن نیست.")
                    SubtitleImportValidator.validate(input, resolved)
                    resolved
                }
                if (!subtitleImportGate.isCurrent(requestId)) return@launch
                if (currentMediaUri != mediaAtSelection) {
                    playbackError = "ویدیو هنگام بررسی زیرنویس تغییر کرد؛ فایل زیرنویس را دوباره انتخاب کن."
                    return@launch
                }
                selectedSubtitleUri = uri
                selectedSubtitleSource = descriptor
                subtitleOffsetMs = mediaAtSelection?.let { mediaUri ->
                    subtitleDelayPreferences.getInt(
                        SubtitleDelayPreferenceKey.forPair(mediaUri.toString(), uri.toString()),
                        0
                    )
                } ?: 0
                if (mediaAtSelection != null) {
                    startPlayback(
                        mediaAtSelection,
                        uri,
                        sourceDescription,
                        subtitleSource = descriptor
                    )
                } else {
                    sourceDescription = "زیرنویس ${descriptor.extension.uppercase()} آماده است؛ حالا ویدیو را انتخاب کن."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (subtitleImportGate.isCurrent(requestId)) {
                    playbackError = error.message ?: "فایل زیرنویس معتبر نیست."
                }
            } finally {
                if (subtitleImportGate.isCurrent(requestId)) isValidatingSubtitle = false
            }
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            keepReadPermission(uri)
            importSubtitle(uri)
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

    LaunchedEffect(isDeviceIndexLoading, deviceScanCompleted, deviceVideos.size) {
        if (!isDeviceIndexLoading && !hasAutoScanned && deviceVideos.isEmpty() &&
            hasDeviceVideoPermission() && !isDeviceScanning
        ) {
            hasAutoScanned = true
            scanDeviceMedia()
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
                    selectedSubtitleSource = SubtitleSourceResolver.resolve(
                        uri.lastPathSegment,
                        context.contentResolver.getType(uri)
                    )
                    subtitleOffsetMs = 0
                    playbackError = null
                    val mediaUri = currentMediaUri
                    if (mediaUri != null) {
                        startPlayback(
                            mediaUri,
                            uri,
                            sourceDescription,
                            subtitleSource = selectedSubtitleSource
                        )
                    } else {
                        sourceDescription = "زیرنویس دانلود و ذخیره شد؛ حالا ویدیو را انتخاب کن."
                    }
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
                selectedSubtitleSource = SubtitleSourceResolver.resolve(
                    uri.lastPathSegment,
                    context.contentResolver.getType(uri)
                )
                subtitleOffsetMs = 0
                playbackError = null
                val mediaUri = currentMediaUri
                if (mediaUri != null) {
                    startPlayback(
                        mediaUri,
                        uri,
                        sourceDescription,
                        subtitleSource = selectedSubtitleSource
                    )
                } else {
                    sourceDescription = "زیرنویس ترجمه‌شده ذخیره شد؛ حالا ویدیو را انتخاب کن."
                }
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

    fun selectAudioTrack(option: TrackOption) {
        currentMediaUri?.toString()?.let { mediaKey ->
            trackPreferences.edit()
                .putString(trackPreferenceKey(mediaKey, C.TRACK_TYPE_AUDIO), option.fingerprint)
                .apply()
        }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun selectSubtitleTrack(option: TrackOption) {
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
    }

    fun disableSubtitles() {
        currentMediaUri?.toString()?.let { mediaKey ->
            trackPreferences.edit().putBoolean(trackPreferenceDisabledKey(mediaKey), true).apply()
        }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun resetTrackSelection() {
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

    OsTheme(appearance = appearance, systemAnimatorScale = systemAnimatorScale) {
        val libraryUiState = LibraryUiState(
            videos = allLibraryVideos,
            history = historyCoordinator.entries,
            favorites = favoriteUris,
            playlists = playlists,
            selectedPlaylistId = selectedPlaylistId,
            playlistError = playlistError,
            deviceAccessGranted = hasDeviceVideoPermission(),
            deviceScanCompleted = deviceScanCompleted,
            isDeviceScanning = isDeviceScanning,
            isDeviceIndexLoading = isDeviceIndexLoading,
            deviceErrorMessage = deviceScanError,
            folderSelected = selectedFolderUri != null,
            folderUri = selectedFolderUri,
            folderVideos = folderVideos,
            isFolderScanning = isFolderScanning,
            folderErrorMessage = folderScanError,
            storageStatus = storageLifecycleStatus
        )
        val playerUiState = PlayerUiState(
            mediaUri = currentMediaUri,
            displayName = currentMediaDisplayName,
            playback = playbackUiState,
            speed = playbackSpeed,
            error = playbackError,
            errorCode = playbackErrorCode,
            recoveryAttempts = recoveryAttemptsForCurrentMedia,
            recoveryEvents = recoveryEvents,
            subtitleUri = selectedSubtitleUri,
            subtitleSource = selectedSubtitleSource,
            subtitleAppearance = subtitleAppearance,
            subtitleOffsetMs = subtitleOffsetMs,
            isApplyingSubtitleOffset = isApplyingSubtitleOffset,
            isValidatingSubtitle = isValidatingSubtitle,
            isFullscreen = isFullscreen,
            controlsLocked = isControlsLocked,
            resizeMode = resizeMode,
            orientationMode = orientationMode,
            audioTracks = audioTrackOptions,
            subtitleTracks = textTrackOptions,
            videoFormat = currentVideoFormat,
            audioFormat = currentAudioFormat,
            preflightReport = preflightReport,
            preflightLoading = preflightLoading,
            preflightError = preflightError,
            audioStudioSettings = audioStudioSettings,
            audioStudioBands = audioStudioController.bands,
            equalizerAvailable = audioStudioController.equalizerAvailable,
            bassBoostAvailable = audioStudioController.bassBoostAvailable,
            loudnessAvailable = audioStudioController.loudnessAvailable,
            sourceDescription = sourceDescription,
            seekFeedback = seekFeedback,
            queueSize = player.mediaItemCount,
            queueIndex = player.currentMediaItemIndex.coerceAtLeast(0),
            queueLimitNotice = queueLimitNoticeVisible
        )
        OsAppShell(
            state = libraryUiState,
            playerUi = playerUiState,
            player = player,
            isPlayerOpen = isPlayerOpen,
            showHistory = showHistory,
            selectedDestination = selectedDestination,
            appearance = appearance,
            onAppearanceChange = ::updateAppearance,
            onSelectDestination = {
                selectedDestination = it
                showHistory = false
            },
            isInPictureInPicture = inPipMode,
            libraryActions = LibraryActions(
                onChooseVideo = { videoPicker.launch(arrayOf("video/*")) },
                onPlay = { video ->
                    isPlayerOpen = true
                    startPlayback(Uri.parse(video.uri), null, "کتابخانهٔ OS")
                },
                onPlayQueue = { videos ->
                    val first = videos.firstOrNull()
                    if (first != null) {
                        isPlayerOpen = true
                        startPlayback(
                            Uri.parse(first.uri),
                            null,
                            "پخش از فهرست",
                            queuedMediaUris = videos.drop(1).map { Uri.parse(it.uri) }
                        )
                    }
                },
                onResume = { entry ->
                    isPlayerOpen = true
                    startPlayback(
                        Uri.parse(entry.uri),
                        null,
                        "ادامه از تاریخچه",
                        entry.lastPositionMs
                    )
                },
                onToggleFavorite = ::toggleFavorite,
                onSetFavorite = { uris, favorite ->
                    favoriteUris = if (favorite) favoriteUris + uris else favoriteUris - uris
                    favoritesPreferences.edit().putStringSet("uris", favoriteUris).apply()
                },
                onAddToPlaylist = { pendingPlaylistVideo = it },
                onAddVideosToPlaylist = { playlistId, uris ->
                    updatePlaylists { playlistStore.addVideos(playlistId, uris) }
                },
                onRemoveHistory = { uri ->
                    runCatching { historyCoordinator.remove(uri) }
                        .onFailure { playbackError = "حذف از تاریخچه ناموفق بود." }
                },
                onClearHistory = {
                    runCatching { historyCoordinator.clear() }
                        .onFailure { playbackError = "پاک‌کردن تاریخچه ناموفق بود." }
                },
                onScanDevice = ::requestOrScanDeviceMedia,
                onChooseFolder = { mediaFolderPicker.launch(null) },
                onRescanFolder = {
                    folderScanGate.invalidate()
                    selectedFolderUri?.let { scanSelectedMediaFolder(it) }
                },
                onClearFolder = {
                    folderPreferences.edit().remove("tree_uri").apply()
                    selectedFolderUri = null
                    folderVideos = emptyList()
                    folderScanError = null
                },
                onOpenHistory = { showHistory = true },
                onCreatePlaylist = { name ->
                    runCatching { playlistStore.create(name) }
                        .onSuccess { created ->
                            playlists = playlistStore.all()
                            selectedPlaylistId = created.id
                            playlistError = null
                        }
                        .onFailure { playlistError = it.message ?: "ساخت فهرست پخش ناموفق بود." }
                },
                onSelectPlaylist = { selectedPlaylistId = it },
                onRenamePlaylist = { id, name ->
                    updatePlaylists { playlistStore.rename(id, name) }
                },
                onDeletePlaylist = { id ->
                    updatePlaylists { playlistStore.delete(id) }
                    if (selectedPlaylistId == id) selectedPlaylistId = null
                },
                onRemoveFromPlaylist = { id, uri ->
                    updatePlaylists { playlistStore.removeVideo(id, uri) }
                },
                onMovePlaylist = { id, from, to ->
                    updatePlaylists { playlistStore.moveVideo(id, from, to) }
                },
                onOpenPlayer = { isPlayerOpen = true },
                onClosePlayer = { isPlayerOpen = false },
                onCloseHistory = { showHistory = false },
                onDownloadSubtitle = { fileName, bytes ->
                    pendingDownloadedSubtitle = bytes
                    subtitleSaveLauncher.launch(fileName)
                },
                onSaveTranslatedSubtitle = { fileName, bytes ->
                    pendingTranslatedSubtitle = bytes
                    if (fileName.endsWith(".vtt", ignoreCase = true)) {
                        translatedVttSaveLauncher.launch(fileName)
                    } else {
                        translatedSrtSaveLauncher.launch(fileName)
                    }
                },
                onSaveTranscript = { fileName, bytes ->
                    pendingTranslatedSubtitle = bytes
                    translatedSrtSaveLauncher.launch(fileName)
                }
            ),
            playerActions = PlayerActions(
                onBack = {
                    if (isFullscreen) isFullscreen = false else isPlayerOpen = false
                },
                onTogglePlay = {
                    dispatchPlaybackCommand(
                        if (player.isPlaying) PlaybackCommand.Pause else PlaybackCommand.Play
                    )
                },
                onSeek = { dispatchPlaybackCommand(PlaybackCommand.SeekTo(it)) },
                onSeekBy = { delta ->
                    val target = (player.currentPosition + delta).coerceAtLeast(0L)
                    dispatchPlaybackCommand(PlaybackCommand.SeekTo(target))
                    seekFeedback = if (delta < 0) "− ۱۰ ثانیه" else "+ ۱۰ ثانیه"
                    seekFeedbackVersion++
                },
                onSpeed = { speed ->
                    playbackSpeed = speed
                    playerPreferences.edit().putFloat("speed", speed).apply()
                    dispatchPlaybackCommand(PlaybackCommand.SetPlaybackSpeed(speed))
                },
                onSelectAudio = ::selectAudioTrack,
                onSelectSubtitle = ::selectSubtitleTrack,
                onDisableSubtitles = ::disableSubtitles,
                onResetTracks = ::resetTrackSelection,
                onPickSubtitle = {
                    subtitlePicker.launch(
                        arrayOf(
                            "application/x-subrip",
                            "text/vtt",
                            "text/x-ssa",
                            "application/ttml+xml",
                            "text/plain",
                            "application/xml",
                            "text/xml"
                        )
                    )
                },
                onApplySubtitleOffset = ::applySubtitleOffset,
                onSubtitleOffsetChange = { subtitleOffsetMs = it },
                onSubtitleAppearance = ::updateSubtitleAppearance,
                onAudioStudio = { audioStudioSettings = it },
                onToggleFullscreen = { isFullscreen = !isFullscreen },
                onToggleLock = { isControlsLocked = !isControlsLocked },
                onResize = {
                    resizeMode = it
                    playerPreferences.edit().putInt("resize_mode", it).apply()
                },
                onOrientation = { mode ->
                    orientationMode = mode
                    orientationPreferences.edit().putString("mode", mode.storageValue).apply()
                },
                onRetry = ::retryPlaybackFromCurrentPosition,
                onNext = {
                    if (player.hasNextMediaItem()) player.seekToNextMediaItem()
                },
                onPrevious = {
                    if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
                },
                onToggleFavorite = {
                    currentMediaUri?.toString()?.let(::toggleFavorite)
                },
                onAddToPlaylist = {
                    val uri = currentMediaUri?.toString()
                    val video = allLibraryVideos.firstOrNull { it.uri == uri }
                    if (video != null) {
                        pendingPlaylistVideo = video
                    } else {
                        playbackError = "برای افزودن به فهرست، این ویدیو باید در کتابخانه باشد."
                    }
                },
                onSeekGesture = { message ->
                    seekFeedback = message
                    seekFeedbackVersion++
                },
                onPictureInPicture = { (context as? Activity)?.let(PipController::enter) }
            ),
            studioActions = StudioActions(
                onPlay = { video ->
                    isPlayerOpen = true
                    startPlayback(Uri.parse(video.uri), null, "استودیو OS 2.0")
                },
                onJumpTo = { video, position ->
                    val target = Uri.parse(video.uri)
                    if (currentMediaUri == target) {
                        dispatchPlaybackCommand(PlaybackCommand.SeekTo(position))
                    } else {
                        isPlayerOpen = true
                        startPlayback(target, null, "استودیو OS 2.0", position)
                    }
                },
                onLibraryRestored = {
                    historyCoordinator.load()
                    playlists = runCatching { playlistStore.all() }.getOrDefault(playlists)
                    favoriteUris = favoritesPreferences
                        .getStringSet("uris", emptySet())
                        ?.toSet()
                        .orEmpty()
                },
                onAttachSubtitle = { fileName, bytes ->
                    val media = currentMediaUri
                    if (media == null) {
                        playbackError = "برای اتصال زیرنویس، ابتدا یک ویدیو پخش کن."
                    } else {
                        coroutineScope.launch {
                            try {
                                val file = withContext(Dispatchers.IO) {
                                    File.createTempFile("os-studio-subtitle-", ".srt", context.cacheDir).also {
                                        it.writeBytes(bytes)
                                    }
                                }
                                val subtitleUri = Uri.fromFile(file)
                                val descriptor = SubtitleSourceResolver.resolve(
                                    file.name,
                                    "application/x-subrip"
                                )
                                selectedSubtitleUri = subtitleUri
                                selectedSubtitleSource = descriptor
                                subtitleOffsetMs = 0
                                startPlayback(
                                    media,
                                    subtitleUri,
                                    sourceDescription,
                                    subtitleSource = descriptor
                                )
                                playbackError = null
                            } catch (error: Exception) {
                                playbackError = error.message ?: "اتصال زیرنویس ناموفق بود."
                            }
                        }
                    }
                }
            )
        )
        pendingPlaylistVideo?.let { video ->
            AddToPlaylistDialog(
                video = video,
                playlists = playlists,
                onDismiss = { pendingPlaylistVideo = null },
                onSelect = { playlistId ->
                    updatePlaylists { playlistStore.addVideo(playlistId, video.uri) }
                    pendingPlaylistVideo = null
                }
            )
        }
    }
}

