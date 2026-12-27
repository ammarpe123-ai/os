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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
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
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.path.player.engine.playback.OsPlaybackService
import com.path.player.engine.playback.PlaybackAccessGate
import com.path.player.engine.playback.PlaybackAccessState
import com.path.player.engine.playback.Media3PlaybackController
import com.path.player.engine.playback.rememberAudioRouteSnapshot
import com.path.player.feature.player.PlayerOrientationMode
import com.path.player.feature.player.requestedOrientationFor
import com.path.player.feature.library.LocalPlaylist
import com.path.player.feature.library.LocalPlaylistPolicy
import com.path.player.feature.library.PlaylistQueuePolicy
import com.path.player.data.library.SharedPreferencesLocalPlaylistStore
import com.path.player.data.library.SharedPreferencesMediaLibraryRepository
import com.path.player.library.MediaLibraryStore
import com.path.player.subtitles.SubtitleImportGate
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleImportValidator
import com.path.player.subtitles.SubtitlePayloadFormat
import com.path.player.subtitles.SubtitleSourceResolver
import com.path.player.subtitles.SubtitleSourceDescriptor
import com.path.player.subtitles.SubtitleSourceReader
import com.path.player.subtitles.SubtitleDelayPreferenceKey
import com.path.player.subtitles.SubtitleDelayPolicy
import com.path.player.subtitles.SubtitleAttachmentStore
import com.path.player.subtitles.AttachedSubtitle
import com.path.player.subtitles.toUri
import com.path.player.subtitles.descriptor
import com.path.player.ui.LibraryActions
import com.path.player.ui.OsPersonalizationActions
import com.path.player.ui.OsPersonalizationState
import com.path.player.ui.LibraryUiState
import com.path.player.ui.OsAppShell
import com.path.player.ui.AppLockScreen
import com.path.player.ui.OsMainDestination
import com.path.player.ui.PlayerActions
import com.path.player.ui.PlayerUiState
import com.path.player.ui.AddToPlaylistDialog
import com.path.player.ui.studio.StudioActions
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.playback.PlaybackCommand
import ir.masir.os.core.library.MediaLibraryRepository as CoreMediaLibraryRepository
import com.path.player.feature.player.AttachedSubtitleMatcher
import com.path.player.feature.player.IncomingMediaPolicy
import com.path.player.feature.player.PipAspectRatioPolicy
import com.path.player.feature.player.PipEligibilityPolicy
import com.path.player.feature.player.PlaybackErrorClassifier
import com.path.player.feature.player.SubtitleSaveAction
import com.path.player.feature.player.SubtitleSaveTargetPolicy
import com.path.player.feature.player.SubtitleTrackIdentity
import com.path.player.feature.player.TrackOption
import com.path.player.feature.player.TrackSelectionPanel
import com.path.player.feature.player.PlaybackSpeedPanel
import com.path.player.os4.PlaybackEnginePolicy
import com.path.player.security.vault.VaultItem
import com.path.player.feature.player.PlaybackOverlayActions
import com.path.player.feature.player.PlaybackProgressPanel
import com.path.player.feature.player.PlaybackUiState
import com.path.player.feature.player.AudioSurfaceModel
import com.path.player.feature.player.PlaybackRecoveryPolicy
import com.path.player.feature.player.MediaRequestGate
import com.path.player.feature.player.PlaybackHistoryCoordinator
import com.path.player.feature.player.PlaybackTransitionHistoryPolicy
import com.path.player.feature.library.MediaFolderScanGate
import com.path.player.feature.player.trackOptions
import com.path.player.feature.player.selectedTrackFormat
import com.path.player.feature.player.trackPreferenceKey
import com.path.player.feature.player.trackPreferenceDisabledKey
import com.path.player.core.model.MediaLibraryEntry
import com.path.player.core.model.ActiveMedia
import com.path.player.core.model.MediaIdentity
import com.path.player.core.model.SubtitleVisibilityPolicy
import com.path.player.app.OsApplication
import com.path.player.app.OsAppContainer
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsAppearance
import com.path.player.designsystem.OsAppearanceStore
import com.path.player.designsystem.OsTheme
import com.path.player.designsystem.SharedPreferencesOsPreferenceStore
import com.path.player.graphics.AgsState
import com.path.player.graphics.AgsStore
import com.path.player.graphics.AgsTuning
import com.path.player.graphics.AgsVideoFit
import com.path.player.ui.ags.AgsActions
import com.path.player.ui.ags.AgsUiState
import com.path.player.domain.library.MediaLibraryRepository
import com.path.player.library.LibraryVideo
import com.path.player.library.MediaFolderScanner
import com.path.player.library.MediaStoreVideoScanner
import com.path.player.library.MediaAccessScope
import com.path.player.library.MediaLibraryReconciler
import com.path.player.library.MediaLibraryIndex
import com.path.player.library.MediaFileAvailability
import com.path.player.library.MediaFileAvailabilityProbe
import com.path.player.library.MediaScanCompletenessPolicy
import com.path.player.library.MediaScanDisposition
import com.path.player.library.MediaStoreSyncPolicy
import com.path.player.library.MediaStoreSyncPlan
import com.path.player.library.MediaStoreVolumeToken
import com.path.player.library.MediaStorageEvent
import com.path.player.library.MediaStorageLifecycleReceiver
import com.path.player.library.MediaPreviewExtractor
import com.path.player.library.MediaPreviewFormatter
import com.path.player.security.lock.AppLockPolicy
import com.path.player.security.lock.AppLockSessionState
import com.path.player.security.lock.AppLockSettings
import com.path.player.security.lock.AppLockStore
import com.path.player.security.lock.DeviceCredentialGate
import com.path.player.feature.player.PlaybackResumePolicy
import com.path.player.feature.player.SubtitleOffsetApplyPolicy
import com.path.player.feature.player.SubtitleAttachTargetPolicy
import com.path.player.feature.player.PlaybackProfile
import com.path.player.feature.player.PlaybackProfilePolicy
import com.path.player.feature.player.PlayerQueuePolicy
import com.path.player.feature.player.PlayerBehaviorPreferences
import com.path.player.feature.player.PlayerBehaviorStore
import com.path.player.feature.player.SmartTimeline
import com.path.player.feature.player.SmartTimelineBuilder
import com.path.player.feature.player.SleepTimerOption
import com.path.player.feature.player.SleepTimerPolicy
import com.path.player.feature.player.SleepTimerScheduler
import com.path.player.feature.player.SleepTimerState
import com.path.player.feature.onboarding.OnboardingStore
import com.path.player.services.OnlineSubtitleSearchPanel
import com.path.player.services.OsSubtitleTranslationPanel
import com.path.player.services.OsSpeechRecognitionPanel
import com.path.player.subtitles.SubtitleFormat
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.graphics.Rect
import android.os.SystemClock
import android.provider.Settings
import android.util.Rational
import androidx.compose.runtime.SideEffect
import com.path.player.studio.BackupRestoreJournal
import com.path.player.studio.StudioStore
import com.path.player.studio.WatchTimeAccumulator
import com.path.player.studio.VideoTranscript
import com.path.player.studio.asr.AsrEngineId
import com.path.player.studio.asr.TranscriptionService
import com.path.player.studio.asr.TranscriptionUiState
import com.path.player.studio.asr.transcriptionCompletionKey
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

private data class ScanObservation(
    val plan: MediaStoreSyncPlan,
    val videos: List<LibraryVideo>?,
    val tokens: List<MediaStoreVolumeToken>?,
    val tokensAfterScan: List<MediaStoreVolumeToken>?,
    val generation: Long
)

/**
 * Survives configuration changes but not process death: the saved value carries the process
 * id, so a restored process starts locked instead of trusting a stale "unlocked" flag.
 */
private val AppLockedStateSaver = listSaver<Boolean, Any>(
    save = { AppLockSessionState.save(it) },
    restore = { AppLockSessionState.restore(it) }
)

/**
 * A sleep timer is wall-clock state, so it must survive rotation and a restored process.
 * The service keeps its own deadline; this saver keeps the label and the option in sync.
 */
private val SleepTimerStateSaver = listSaver<SleepTimerState, Any>(
    save = { state ->
        listOf(state.option?.storageValue ?: "", state.deadlineEpochMs ?: -1L)
    },
    restore = { saved ->
        val option = SleepTimerOption.fromStorage(saved.getOrNull(0) as? String)
            ?: return@listSaver SleepTimerState.INACTIVE
        SleepTimerState(option = option, deadlineEpochMs = (saved.getOrNull(1) as? Long)?.takeIf { it > 0L })
    }
)

/**
 * Vault playback lock survives rotation but not process death: a restored process must
 * re-authenticate before a vault item can be reopened or resumed.
 */
private val VaultLockedStateSaver = listSaver<Boolean, Any>(
    save = { AppLockSessionState.save(it) },
    restore = { AppLockSessionState.restore(it) }
)

private object PipController {
    var eligible = false

    fun enter(activity: Activity, videoSize: VideoSize?) {
        runCatching {
            val aspect = PipAspectRatioPolicy.aspect(
                width = videoSize?.width ?: 0,
                height = videoSize?.height ?: 0,
                rotationDegrees = videoSize?.unappliedRotationDegrees ?: 0
            )
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(aspect.width, aspect.height))
            // Do not persist auto-enter: it would keep entering PiP after an app lock or
            // vault gate is enabled. `onUserLeaveHint` makes the eligibility decision each time.
            val decor = activity.window.decorView
            PipAspectRatioPolicy.sourceRect(decor.width, decor.height, aspect)?.let { rect ->
                builder.setSourceRectHint(Rect(rect.left, rect.top, rect.right, rect.bottom))
            }
            activity.enterPictureInPictureMode(builder.build())
        }
    }
}

class MainActivity : ComponentActivity() {
    /** OS ships a Persian-first UI; pin the app locale so RTL and Persian typography are deterministic. */
    override fun attachBaseContext(newBase: Context) {
        val persian = Locale.forLanguageTag("fa-IR")
        Locale.setDefault(persian)
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(persian)
        configuration.setLayoutDirection(persian)
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    private var incomingMedia by mutableStateOf<Pair<List<Uri>, Long>?>(null)
    private var inPipMode by mutableStateOf(false)
    // Compose owns the active media state; onUserLeaveHint runs outside composition, so it
    // needs a small mirror to keep vault playback out of picture-in-picture.
    @Volatile private var activeMediaUriForPip: Uri? = null
    @Volatile private var activeVideoSizeForPip: VideoSize? = null
    private val appContainer: OsAppContainer
        get() = (application as OsApplication).container

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (PipController.eligible && !MediaIdentity.isVault(activeMediaUriForPip?.toString().orEmpty())) {
            PipController.enter(this, activeVideoSizeForPip)
        }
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
        // The launch intent is redelivered on recreate. Re-reading it would restart the
        // incoming video, re-enter fullscreen and override the current pause state.
        if (IncomingMediaPolicy.shouldReadLaunchIntent(savedInstanceState != null)) {
            incomingMedia = extractMediaUris(intent)?.let { uris ->
                uris.forEach { persistReadPermission(intent, it) }
                uris to System.nanoTime()
            }
        }
        // A restore interrupted by process death leaves a durable pre-restore snapshot.
        // Recover it before any screen reads the stores so the user never sees a mix of
        // old and new data. This is rare and bounded by the backup size limit.
        if (BackupRestoreJournal.file(this).isFile) {
            runBlocking {
                withContext(Dispatchers.IO) { BackupRestoreJournal.recoverIfNeeded(this@MainActivity) }
            }
        }
        setContent {
            OsPlayerApp(
                incomingMedia,
                appContainer.mediaLibraryRepository,
                appContainer.coreMediaLibraryRepository,
                inPipMode,
                onIncomingMediaConsumed = { incomingMedia = null },
                onActiveMediaChanged = { uri ->
                    if (uri?.toString() != activeMediaUriForPip?.toString()) {
                        // Do not reuse the previous video's ratio while the new one is loading.
                        activeVideoSizeForPip = null
                    }
                    activeMediaUriForPip = uri
                },
                onVideoSizeChanged = { activeVideoSizeForPip = it }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingMedia = extractMediaUris(intent)?.let { uris ->
            uris.forEach { persistReadPermission(intent, it) }
            uris to System.nanoTime()
        }
    }

    private fun extractMediaUris(intent: Intent?): List<Uri>? {
        intent ?: return null
        // A third-party intent is untrusted input. A malformed extra must not crash startup;
        // valid entries around it are still resolved.
        val streams = runCatching { extractSharedUris(intent) }.getOrDefault(emptyList())
        val clipUris = runCatching {
            intent.clipData?.let { clip ->
                (0 until clip.itemCount).mapNotNull { index ->
                    clip.getItemAt(index).uri?.toString()
                }
            }.orEmpty()
        }.getOrDefault(emptyList())
        val resolved = MediaIntentResolver.resolveAll(
            MediaIntentPayload(
                action = intent.action,
                dataUri = intent.dataString,
                streamUri = streams.firstOrNull()?.toString(),
                clipDataUri = clipUris.firstOrNull(),
                text = intent.getStringExtra(Intent.EXTRA_TEXT),
                streamUris = streams.map(Uri::toString) + clipUris
            )
        )
        val playable = resolved.mapNotNull { value ->
            runCatching { Uri.parse(value) }.getOrNull()?.takeIf(::isIncomingMediaPlayable)
        }.distinct()
        return playable.takeIf { it.isNotEmpty() }
    }

    private fun extractSharedUris(intent: Intent): List<Uri> {
        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            }
        }
        val single = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        return listOfNotNull(single)
    }

    private fun isIncomingMediaPlayable(uri: Uri): Boolean {
        if (MediaIdentity.isVault(uri.toString())) return false
        if (uri.scheme == "http" || uri.scheme == "https") return true
        val mimeType = runCatching { contentResolver.getType(uri) }.getOrNull()
        if (mimeType?.startsWith("video/", ignoreCase = true) == true) return true
        return MediaFolderScanner.isSupportedVideo(uri.lastPathSegment.orEmpty(), mimeType)
    }

    /**
     * Keeps a content grant across process death only when the sender actually
     * offered a persistable permission. A non-persistable grant is still usable
     * for this session; failing silently here is intentional.
     */
    private fun persistReadPermission(intent: Intent?, uri: Uri) {
        if (uri.scheme != "content") return
        val flags = intent?.flags ?: 0
        // Only a persistable grant can outlive the sender's process. A one-shot
        // read grant still works for this session without this call.
        if (flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION == 0) return
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun OsPlayerApp(
    incomingMedia: Pair<List<Uri>, Long>?,
    libraryRepository: MediaLibraryRepository,
    coreLibraryRepository: CoreMediaLibraryRepository,
    inPipMode: Boolean,
    onIncomingMediaConsumed: () -> Unit,
    onActiveMediaChanged: (Uri?) -> Unit = {},
    onVideoSizeChanged: (VideoSize) -> Unit = {}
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
    // AGS graphics control center. Its own preference file, independent of appearance; profiles
    // never share storage. Defaults reproduce the shipped look (identity tuning) exactly.
    val agsPreferences = remember {
        context.getSharedPreferences(AgsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    val agsStore = remember(agsPreferences) {
        AgsStore(SharedPreferencesOsPreferenceStore(agsPreferences))
    }
    var agsState by remember { mutableStateOf(agsStore.load()) }
    fun updateAgsState(next: AgsState) {
        agsState = next
        agsStore.save(next)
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
    val isVaultMedia = MediaIdentity.isVault(currentMediaUri?.toString().orEmpty())
    val currentMediaDisplayName = activeMedia?.displayName ?: "Video"
    var selectedSubtitleUri by remember { mutableStateOf<Uri?>(null) }
    // Set only when the user imports a subtitle before choosing a video. It is
    // consumed once by the next startPlayback call instead of leaking to another item.
    var pendingSubtitleForNextMedia by remember { mutableStateOf<Uri?>(null) }
    var pendingSubtitleSourceForNextMedia by remember { mutableStateOf<SubtitleSourceDescriptor?>(null) }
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
        mutableStateOf(PlaybackEnginePolicy.clampSpeed(playerPreferences.getFloat("speed", 1f)))
    }
    var repeatMode by remember {
        mutableIntStateOf(
            PlayerQueuePolicy.repeatMode(
                playerPreferences.getInt("repeat_mode", Player.REPEAT_MODE_OFF)
            )
        )
    }
    var shuffleEnabled by remember {
        mutableStateOf(playerPreferences.getBoolean("shuffle_enabled", false))
    }
    var playbackUiState by remember { mutableStateOf(PlaybackUiState()) }
    val studioStore = remember { StudioStore(context) }
    val appLockStore = remember { AppLockStore.create(context) }
    val credentialGate = remember(context) { DeviceCredentialGate(context) }
    var appLock by remember {
        // The stored scope fails closed on corruption, so apply exactly the same device check a
        // settings write applies: a lock this device cannot verify must never trap the user
        // behind a credential prompt that the platform refuses to show.
        mutableStateOf(
            AppLockPolicy.enforceDeviceSecure(
                appLockStore.load(),
                credentialGate.isDeviceSecure()
            )
        )
    }
    var appLocked by rememberSaveable(stateSaver = AppLockedStateSaver) {
        mutableStateOf(AppLockPolicy.requiresAppGate(appLock))
    }
    // Vault-origin playback leaves the VaultScreen, so its gate cannot protect it. This flag
    // re-arms the root gate for the active vault item after backgrounding. The saver keeps the
    // session unlocked across rotation but starts a restored process locked.
    var vaultPlaybackLocked by rememberSaveable(stateSaver = VaultLockedStateSaver) {
        mutableStateOf(appLock.gatesVault)
    }
    // While the activity is stopped, a media notification must not resume decrypted audio
    // before the return-timeout decision runs.
    // Derived from the restored lock state so a rotation of an unlocked vault session does
    // not arm the gate again; a restored process starts from the persisted (locked) state.
    var vaultPlaybackSuspended by remember {
        mutableStateOf(appLock.gatesVault && vaultPlaybackLocked)
    }
    var appBackgroundedAtMs by remember { mutableLongStateOf(0L) }
    var lockScreenShownAtStop by remember { mutableStateOf(false) }
    // Publish the live gate state to the playback service. The service applies it to every
    // controller, so a notification or Bluetooth command cannot resume gated media after
    // this Activity is stopped or destroyed. Called synchronously on every transition that
    // changes authorization, so a backgrounded session never waits for a recomposition.
    fun publishPlaybackGate() {
        PlaybackAccessGate.update(
            PlaybackAccessState(
                vaultGateEnabled = appLock.gatesVault,
                wholeAppGateEnabled = appLock.gatesEntireApp,
                vaultAuthorized = !appLock.gatesVault ||
                    (!vaultPlaybackLocked && !vaultPlaybackSuspended),
                wholeAppAuthorized = !appLock.gatesEntireApp || !appLocked
            )
        )
    }
    fun updateAppLock(next: AppLockSettings) {
        // Never persist an enabled lock the platform cannot verify: a device without a secure
        // lock screen would otherwise hold an unenforceable promise across restarts.
        val safe = AppLockPolicy.enforceDeviceSecure(next, credentialGate.isDeviceSecure())
        val previous = appLock
        appLock = safe
        appLockStore.save(safe)
        when {
            !safe.isEnabled -> {
                appLocked = false
                vaultPlaybackLocked = false
            }
            // Enabling or changing scope must take effect now; changing only the timeout
            // must not throw the user back to the lock screen mid-settings.
            !previous.isEnabled || previous.scope != safe.scope -> {
                appLocked = safe.gatesEntireApp
                vaultPlaybackLocked = safe.gatesVault
            }
        }
        publishPlaybackGate()
    }
    var smartTimeline by remember { mutableStateOf(SmartTimelineBuilder.empty()) }
    var dialogueCues by remember { mutableStateOf(emptyList<SubtitleCue>()) }
    var timelineRefresh by remember { mutableIntStateOf(0) }
    val subtitleAttachments = remember(context) { SubtitleAttachmentStore.create(context) }
    LaunchedEffect(subtitleAttachments, studioStore) {
        withContext(Dispatchers.IO) {
            runCatching {
                subtitleAttachments.purgeLegacyVaultAttachments()
                subtitleAttachments.prune()
                studioStore.purgeLegacyVaultData()
                studioStore.purgeLegacyVaultTranscripts()
            }
        }
    }
    var pendingSubtitleAutoSelect by remember { mutableStateOf(false) }
    var handledTranscriptionCompletion by remember { mutableStateOf<String?>(null) }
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
    val activityForLock = (context as? ComponentActivity)?.lifecycle
    // isVaultMedia is a key: the observer closes over it, and a media switch must not leave
    // a stale vault/non-vault decision in place.
    DisposableEffect(activityForLock, appLock, isVaultMedia) {
        if (activityForLock == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        appBackgroundedAtMs = SystemClock.elapsedRealtime()
                        lockScreenShownAtStop = appLocked
                        // A rotation or theme change is not the user leaving the app; arming
                        // here would pause an authorized vault item on every rotation.
                        val changingConfigurations =
                            (context as? android.app.Activity)?.isChangingConfigurations == true
                        if (!changingConfigurations && appLock.gatesVault && isVaultMedia) {
                            // A vault item must not resume after any background interval;
                            // unlike the whole-app timeout, this gate re-arms immediately.
                            vaultPlaybackSuspended = true
                            vaultPlaybackLocked = true
                            // Publish before returning from ON_STOP: a media notification can
                            // arrive before the next recomposition would run the effect.
                            publishPlaybackGate()
                        }
                    }
                    Lifecycle.Event.ON_START -> {
                        vaultPlaybackSuspended = false
                        val backgroundedAt = appBackgroundedAtMs
                        val wasLocked = lockScreenShownAtStop
                        lockScreenShownAtStop = false
                        // The keyguard prompt itself stops and starts the activity. Do not
                        // treat that round trip as a user backgrounding, or an immediate
                        // timeout would relock right after a successful unlock.
                        if (!wasLocked && backgroundedAt > 0L) {
                            val elapsed = SystemClock.elapsedRealtime() - backgroundedAt
                            if (AppLockPolicy.shouldLockOnReturn(appLock, elapsed)) {
                                if (appLock.gatesEntireApp) appLocked = true
                                if (appLock.gatesVault && isVaultMedia) vaultPlaybackLocked = true
                            }
                        }
                        appBackgroundedAtMs = 0L
                        publishPlaybackGate()
                    }
                    else -> Unit
                }
            }
            activityForLock.addObserver(observer)
            onDispose { activityForLock.removeObserver(observer) }
        }
    }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var selectedDestination by rememberSaveable { mutableStateOf(OsMainDestination.HOME) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var seekFeedbackVersion by remember { mutableStateOf(0) }
    var isControlsLocked by remember { mutableStateOf(false) }
    LaunchedEffect(isFullscreen) { if (!isFullscreen) isControlsLocked = false }
    var resizeMode by remember {
        mutableStateOf(
            playerPreferences.getInt(
                "resize_mode",
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            )
        )
    }
    // Applies an AGS video fit to the live player and persists it, exactly like the overlay's
    // resize control. It is the single runtime source the AGS quick control reads back.
    fun applyAgsVideoFit(fit: AgsVideoFit) {
        resizeMode = fit.resizeMode
        playerPreferences.edit().putInt("resize_mode", fit.resizeMode).apply()
    }
    var subtitleOffsetMs by remember { mutableStateOf(0) }
    var isApplyingSubtitleOffset by remember { mutableStateOf(false) }
    var subtitleOffsetRequestId by remember { mutableStateOf(0L) }
    var subtitleOffsetJob by remember { mutableStateOf<Job?>(null) }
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
    val behaviorPreferences = remember {
        context.getSharedPreferences(PlayerBehaviorStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    val behaviorStore = remember(behaviorPreferences) {
        PlayerBehaviorStore(SharedPreferencesOsPreferenceStore(behaviorPreferences))
    }
    var playerBehavior by remember { mutableStateOf(behaviorStore.load()) }
    fun updatePlayerBehavior(next: PlayerBehaviorPreferences) {
        playerBehavior = next
        behaviorStore.save(next)
    }
    val onboardingPreferences = remember {
        context.getSharedPreferences(OnboardingStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    val onboardingStore = remember(onboardingPreferences) {
        OnboardingStore(SharedPreferencesOsPreferenceStore(onboardingPreferences))
    }
    var onboardingCompleted by remember { mutableStateOf(onboardingStore.isCompleted()) }
    var playbackProfile by remember {
        mutableStateOf(PlaybackProfile.fromStorage(playerPreferences.getString("playback_profile", null)))
    }
    var sleepTimer by rememberSaveable(stateSaver = SleepTimerStateSaver) {
        mutableStateOf(SleepTimerState.INACTIVE)
    }
    var sleepTimerClockMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var isPlayerOpen by rememberSaveable { mutableStateOf(false) }
    // Devices without PiP (notably Android TV) must not be offered a "floating window"
    // action that silently fails; `enterPictureInPictureMode` returns false there.
    val hasPipFeature = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    SideEffect {
        // Vault media and an app-locked session are never eligible for PiP: a PiP window
        // would keep protected video visible outside the lock gate.
        PipController.eligible = PipEligibilityPolicy.eligible(
            available = PipEligibilityPolicy.available(
                hasPipFeature = hasPipFeature,
                isVaultMedia = isVaultMedia,
                gatesEntireApp = appLock.gatesEntireApp,
                appLocked = appLocked
            ),
            isPlayerOpen = isPlayerOpen,
            isPlaying = playbackUiState.isPlaying,
            hasMedia = currentMediaUri != null
        )
    }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showIntelligence by rememberSaveable { mutableStateOf(false) }
    var showAgs by rememberSaveable { mutableStateOf(false) }
    // Transcripts are loaded only when the intelligence screen opens; keystrokes never touch disk.
    var intelligenceTranscripts by remember { mutableStateOf<Map<String, VideoTranscript>>(emptyMap()) }
    // Transcript data is deliberately not saved into the instance state (it can be large). It is
    // re-read from disk whenever the search surface is shown, so a rotation while search is open
    // reloads the same data instead of leaving an empty, misleading result set.
    var intelligenceLoading by remember { mutableStateOf(false) }
    LaunchedEffect(showIntelligence) {
        if (showIntelligence) {
            intelligenceLoading = true
            intelligenceTranscripts = withContext(Dispatchers.IO) {
                runCatching { studioStore.transcripts() }.getOrDefault(emptyMap())
            }
            intelligenceLoading = false
        }
    }
    val favoritesPreferences = remember {
        context.getSharedPreferences("os_library_favorites", Context.MODE_PRIVATE)
    }
    val initialFavoriteUris = remember {
        favoritesPreferences.getStringSet("uris", emptySet())
            ?.filterNot(MediaIdentity::isVault)
            ?.toSet()
            .orEmpty()
    }
    var favoriteUris by remember { mutableStateOf(initialFavoriteUris) }
    LaunchedEffect(Unit) {
        // Drop vault references persisted by older builds; favorites live unencrypted.
        favoritesPreferences.edit().putStringSet("uris", favoriteUris).apply()
    }
    fun toggleFavorite(uri: String) {
        if (MediaIdentity.isVault(uri)) {
            playbackError = "رسانهٔ گنجینه را نمی‌توان در فهرست علاقه‌مندی‌های رمزنگاری‌نشده ذخیره کرد."
            return
        }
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
    LaunchedEffect(playlistStore) {
        // Remove vault references persisted by older builds; playlist files are unencrypted.
        val stale = playlists.flatMap { playlist ->
            playlist.videoUris.filter(MediaIdentity::isVault).map { playlist.id to it }
        }
        if (stale.isNotEmpty()) {
            runCatching { stale.forEach { (id, uri) -> playlistStore.removeVideo(id, uri) } }
            playlists = runCatching { playlistStore.all() }.getOrDefault(playlists)
        }
    }
    var playbackController by remember { mutableStateOf<Media3PlaybackController?>(null) }
    var pendingPlaylistVideo by remember { mutableStateOf<LibraryVideo?>(null) }
    var hasAutoScanned by remember { mutableStateOf(false) }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
        // Locked controls are a fullscreen affordance; leaving fullscreen must not strand
        // the portrait player with every control still locked.
        isControlsLocked = false
    }
    BackHandler(enabled = !isFullscreen && isPlayerOpen) { isPlayerOpen = false }
    BackHandler(enabled = !isFullscreen && !isPlayerOpen && showHistory) { showHistory = false }
    BackHandler(enabled = !isFullscreen && !isPlayerOpen && !showHistory && showIntelligence) {
        showIntelligence = false
    }
    // AGS owns its sub-page back stack; this only fires on its root page.
    BackHandler(enabled = !isFullscreen && !isPlayerOpen && !showHistory && !showIntelligence && showAgs) {
        showAgs = false
    }
    BackHandler(enabled = !isFullscreen && !isPlayerOpen && !showHistory && !showIntelligence && !showAgs && selectedDestination != OsMainDestination.HOME) {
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
    LaunchedEffect(historyCoordinator) {
        // Older builds could record vault playback in the unencrypted history store.
        historyCoordinator.entries
            .filter { MediaIdentity.isVault(it.uri) }
            .forEach { historyCoordinator.remove(it.uri) }
    }
    LaunchedEffect(currentMediaUri, playbackUiState.durationMs, isPlayerOpen, timelineRefresh) {
        val uri = currentMediaUri?.toString()
        val duration = playbackUiState.durationMs
        if (uri == null || duration <= 0L) {
            smartTimeline = SmartTimelineBuilder.empty(duration)
            dialogueCues = emptyList()
            return@LaunchedEffect
        }
        val transcript = withContext(Dispatchers.IO) {
            runCatching { studioStore.transcript(uri) }.getOrNull()
        }
        dialogueCues = transcript?.toSubtitleCues()?.sortedBy { it.startMs } ?: emptyList()
        val resumeMs = historyCoordinator.entries
            .firstOrNull { MediaIdentity.same(it.uri, uri) }
            ?.lastPositionMs
            ?.takeIf { it > 0L }
        smartTimeline = withContext(Dispatchers.Default) {
            SmartTimelineBuilder.fromTranscript(transcript, duration, resumeMs)
        }
    }
    val folderPreferences = remember { context.getSharedPreferences("os_media_folder", Context.MODE_PRIVATE) }
    val folderScanGate = remember { MediaFolderScanGate() }
    var folderScanJob by remember { mutableStateOf<Job?>(null) }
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
    var emptyFullScanConfirmations by remember { mutableStateOf(0) }
    var storageLifecycleStatus by remember { mutableStateOf<String?>(null) }
    val deviceScanGate = remember { MediaFolderScanGate() }
    var deviceScanJob by remember { mutableStateOf<Job?>(null) }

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
                .thenBy { it.displayName.lowercase(java.util.Locale.ROOT) }
                .thenBy { it.uri })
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

    fun clearSubtitlesDisabledPreference(mediaUri: String) {
        trackPreferences.edit()
            .remove(trackPreferenceDisabledKey(mediaUri))
            .apply()
    }

    fun storedSubtitleFor(mediaUri: String): AttachedSubtitle? =
        subtitleAttachments.load(mediaUri)

    fun subtitleConfigurationFor(attached: AttachedSubtitle): MediaItem.SubtitleConfiguration {
        val mimeType = attached.descriptor()?.media3MimeType
            ?: SubtitleSourceResolver.resolve(attached.file.name, attached.mimeType)?.media3MimeType
            ?: attached.mimeType
        return MediaItem.SubtitleConfiguration.Builder(attached.toUri())
            .setMimeType(mimeType)
            .setLanguage(attached.languageTag.ifBlank { "und" })
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
    }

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
            com.path.player.designsystem.OsAmbientBackground(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        controllerConnectionError ?: "در حال اتصال به موتور پخش OS…",
                        color = com.path.player.designsystem.OsPalette.textSecondary
                    )
                }
            }
        }
        return
    }

    LaunchedEffect(appLocked) {
        if (appLocked) runCatching { player.pause() }
    }
    LaunchedEffect(vaultPlaybackLocked) {
        if (vaultPlaybackLocked) runCatching { player.pause() }
    }
    // Backgrounding a vault item must stop its audio immediately, not only after the return
    // timeout. The root gate is re-armed separately on ON_START.
    DisposableEffect(player, activityForLock, isVaultMedia, appLock.gatesVault) {
        if (activityForLock == null || !isVaultMedia || !appLock.gatesVault) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    runCatching { player.pause() }
                }
            }
            // Keep this guard for the lifetime of vault playback, not only while the
            // composition is foregrounded, so a media notification cannot resume it.
            val guard = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying && (vaultPlaybackSuspended || vaultPlaybackLocked || appLocked)) {
                        runCatching { player.pause() }
                    }
                }
            }
            activityForLock.addObserver(observer)
            player.addListener(guard)
            onDispose {
                activityForLock.removeObserver(observer)
                player.removeListener(guard)
            }
        }
    }
    LaunchedEffect(appLock, appLocked, vaultPlaybackLocked, vaultPlaybackSuspended) {
        publishPlaybackGate()
    }
    // A lock gate must also win over a media notification or Bluetooth resume.
    val playbackMustStayPaused = (appLocked && appLock.gatesEntireApp) ||
        (vaultPlaybackSuspended && appLock.gatesVault && isVaultMedia) ||
        (vaultPlaybackLocked && appLock.gatesVault && isVaultMedia)
    DisposableEffect(player, playbackMustStayPaused) {
        if (!playbackMustStayPaused) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) runCatching { player.pause() }
                }
            }
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        }
    }
    fun remainingQueueUris(): List<Uri> =
        (player.currentMediaItemIndex + 1 until player.mediaItemCount)
            .mapNotNull { index ->
                player.getMediaItemAt(index).localConfiguration?.uri
            }

    // A MediaController can reconnect to a session that is already playing (for
    // example after an Activity recreation). Rebuild the UI/subtitle state from
    // the player instead of assuming onMediaItemTransition will fire again.
    LaunchedEffect(player) {
        val item = player.currentMediaItem ?: return@LaunchedEffect
        val uri = item.localConfiguration?.uri ?: return@LaunchedEffect
        val uriString = uri.toString()
        if (activeMedia?.uri?.let { MediaIdentity.same(it, uriString) } == true) {
            return@LaunchedEffect
        }
        activeMedia = ActiveMedia(uriString, mediaDisplayName(uri))
        onActiveMediaChanged(uri)
        val attached = storedSubtitleFor(uriString)
        val configured = item.localConfiguration?.subtitleConfigurations?.firstOrNull()
        selectedSubtitleUri = attached?.toUri() ?: configured?.uri
        selectedSubtitleSource = attached?.descriptor() ?: configured?.let { subtitle ->
            SubtitleSourceResolver.resolve(subtitle.uri.lastPathSegment, subtitle.mimeType)
        }
        // The attachment store is authoritative for an offset it baked into its own file;
        // the per-pair preference only covers externally configured subtitle tracks.
        subtitleOffsetMs = SubtitleDelayPolicy.normalize(
            when {
                attached != null -> attached.appliedOffsetMs
                selectedSubtitleUri != null -> subtitleDelayPreferences.getInt(
                    SubtitleDelayPreferenceKey.forPair(uriString, selectedSubtitleUri.toString()),
                    0
                )
                else -> 0
            }
        )
        pendingSubtitleAutoSelect = SubtitleVisibilityPolicy.shouldAutoSelect(
            hasSubtitle = selectedSubtitleUri != null,
            userDisabledSubtitles = trackPreferences.getBoolean(
                trackPreferenceDisabledKey(uriString),
                false
            ),
            forceVisible = false
        )
        restoredAudioPreferencesFor = null
        restoredSubtitlePreferencesFor = null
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

    LaunchedEffect(player, repeatMode) {
        if (player.repeatMode != repeatMode) player.repeatMode = repeatMode
    }
    LaunchedEffect(player, shuffleEnabled) {
        if (player.shuffleModeEnabled != shuffleEnabled) {
            player.shuffleModeEnabled = shuffleEnabled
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

    fun selectPlaybackProfile(profile: PlaybackProfile) {
        playbackProfile = profile
        playerPreferences.edit().putString("playback_profile", profile.storageValue).apply()
        val speed = PlaybackProfilePolicy.speedOnSelect(profile, playbackSpeed)
        if (speed != playbackSpeed) {
            playbackSpeed = speed
            playerPreferences.edit().putFloat("speed", speed).apply()
            dispatchPlaybackCommand(PlaybackCommand.SetPlaybackSpeed(speed))
        }
    }

    fun selectSleepTimer(option: SleepTimerOption?) {
        sleepTimer = option?.let {
            SleepTimerPolicy.start(it, System.currentTimeMillis())
        } ?: SleepTimerState.INACTIVE
        sleepTimerClockMs = System.currentTimeMillis()
    }

    // The service owns the actual pause so the timer survives this Activity being stopped or
    // destroyed. Re-arming on every state change also covers a restored rotation/process.
    // Nothing is sent before the first timer exists, so app start never wakes the service.
    var sleepTimerArmed by remember { mutableStateOf(false) }
    LaunchedEffect(sleepTimer) {
        val deadline = sleepTimer.deadlineEpochMs
        when {
            deadline != null -> {
                sleepTimerArmed = true
                SleepTimerScheduler.arm(context, deadline)
            }
            sleepTimerArmed -> {
                sleepTimerArmed = false
                SleepTimerScheduler.cancel(context)
            }
        }
    }

    // Drives the countdown label and pauses playback when a fixed timer expires.
    LaunchedEffect(sleepTimer, isPlayerOpen) {
        while (sleepTimer.isActive) {
            val now = System.currentTimeMillis()
            sleepTimerClockMs = now
            if (SleepTimerPolicy.shouldPause(sleepTimer, now)) {
                // The service pauses at the deadline; this is a belt-and-braces fallback
                // for a session that never received the arm command. It goes through the
                // service so an armed playback gate cannot reject the pause.
                SleepTimerScheduler.pauseNow(context)
                SleepTimerScheduler.cancel(context)
                sleepTimer = SleepTimerState.INACTIVE
                seekFeedback = "تایمر خواب: پخش متوقف شد"
                seekFeedbackVersion++
                break
            }
            delay(1_000L)
        }
    }

    // An end-of-video timer clears itself once the final media item actually ends. Queue
    // auto-advance is handled in the player listener, which also pauses the next item.
    LaunchedEffect(playbackUiState.hasEnded) {
        if (SleepTimerPolicy.shouldStopAtEndOfVideo(
                state = sleepTimer,
                autoAdvanced = false,
                playbackEnded = playbackUiState.hasEnded
            )
        ) {
            sleepTimer = SleepTimerState.INACTIVE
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

            override fun onVolumeChanged(volume: Float) {
                playbackUiState = playbackUiState.copy(volume = AudioSurfaceModel.clampVolume(volume))
            }

            override fun onPlaybackSuppressionReasonChanged(suppressionReason: Int) {
                playbackUiState = playbackUiState.copy(suppressionReason = suppressionReason)
            }

            override fun onTracksChanged(tracks: Tracks) {
                val audioOptions = trackOptions(tracks, C.TRACK_TYPE_AUDIO)
                val subtitleOptions = trackOptions(tracks, C.TRACK_TYPE_TEXT)
                audioTrackOptions = audioOptions
                textTrackOptions = subtitleOptions
                currentVideoFormat = selectedTrackFormat(tracks, C.TRACK_TYPE_VIDEO)
                currentAudioFormat = selectedTrackFormat(tracks, C.TRACK_TYPE_AUDIO)

                // Read the item from the player, not a composition snapshot: this listener is
                // remembered per player and a captured `currentMediaUri` would go stale.
                val mediaKey = player.currentMediaItem?.localConfiguration?.uri?.toString() ?: return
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
                if (subtitleOptions.isNotEmpty() &&
                    (restoredSubtitlePreferencesFor != mediaKey || pendingSubtitleAutoSelect)
                ) {
                    if (restoredSubtitlePreferencesFor != mediaKey) {
                        restoredSubtitlePreferencesFor = mediaKey
                        val fingerprint = trackPreferences.getString(
                            trackPreferenceKey(mediaKey, C.TRACK_TYPE_TEXT),
                            null
                        )
                        val subtitlesDisabled = SubtitleVisibilityPolicy.shouldDisableTrack(
                            userDisabledSubtitles = trackPreferences.getBoolean(
                                trackPreferenceDisabledKey(mediaKey),
                                false
                            ),
                            forceVisible = pendingSubtitleAutoSelect
                        )
                        val preferred = subtitleOptions.firstOrNull { it.fingerprint == fingerprint }
                        if (subtitlesDisabled) {
                            parameters.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            changed = true
                        } else if (preferred != null) {
                            parameters.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(
                                    TrackSelectionOverride(
                                        preferred.group.mediaTrackGroup,
                                        preferred.trackIndex
                                    )
                                )
                            changed = true
                        }
                    }
                    // A freshly generated/attached subtitle must be visible without
                    // requiring a second manual selection.
                    if (pendingSubtitleAutoSelect) {
                        pendingSubtitleAutoSelect = false
                        val attachedUri = selectedSubtitleUri?.toString()
                        val identities = subtitleOptions.map { option ->
                            val format = option.group.getTrackFormat(option.trackIndex)
                            SubtitleTrackIdentity(
                                mimeType = format.sampleMimeType,
                                id = format.id,
                                label = format.label,
                                language = format.language
                            )
                        }
                        val match = AttachedSubtitleMatcher.best(
                            candidates = identities,
                            mimeType = selectedSubtitleSource?.media3MimeType,
                            uri = attachedUri,
                            fileName = attachedUri?.substringAfterLast('/')?.substringAfterLast(':'),
                            languageTag = null
                        )
                        if (match != null) {
                            val target = subtitleOptions[match]
                            parameters.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(
                                    TrackSelectionOverride(target.group.mediaTrackGroup, target.trackIndex)
                                )
                            changed = true
                        }
                    }
                }
                if (changed) player.trackSelectionParameters = parameters.build()
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                activeAudioSessionId = audioSessionId
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // "Stop at the end of this video" must also fire when a queue auto-advances:
                // ExoPlayer moves to the next item and never reports STATE_ENDED for the one
                // that just finished, so a STATE_ENDED-only check would play the whole queue.
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                    SleepTimerPolicy.shouldStopAtEndOfVideo(
                        state = sleepTimer,
                        autoAdvanced = true,
                        playbackEnded = false
                    )
                ) {
                    sleepTimer = SleepTimerState.INACTIVE
                    sleepTimerClockMs = System.currentTimeMillis()
                    runCatching { player.pause() }
                    seekFeedback = "تایمر خواب: پایان ویدیو؛ پخش متوقف شد"
                    seekFeedbackVersion++
                }
                val uri = mediaItem?.localConfiguration?.uri ?: return
                if (activeMedia?.uri?.let { MediaIdentity.same(it, uri.toString()) } == true) return
                activeMedia = ActiveMedia(uri.toString(), mediaDisplayName(uri))
                onActiveMediaChanged(uri)
                val attached = storedSubtitleFor(uri.toString())
                selectedSubtitleUri = attached?.toUri()
                selectedSubtitleSource = attached?.descriptor()
                subtitleOffsetMs = SubtitleDelayPolicy.normalize(
                    when {
                        attached != null -> attached.appliedOffsetMs
                        selectedSubtitleUri != null -> subtitleDelayPreferences.getInt(
                            SubtitleDelayPreferenceKey.forPair(uri.toString(), selectedSubtitleUri.toString()),
                            0
                        )
                        else -> 0
                    }
                )
                val subtitleOffPreference =
                    trackPreferences.getBoolean(trackPreferenceDisabledKey(uri.toString()), false)
                pendingSubtitleAutoSelect = SubtitleVisibilityPolicy.shouldAutoSelect(
                    hasSubtitle = attached != null,
                    userDisabledSubtitles = subtitleOffPreference,
                    forceVisible = false
                )
                playbackError = null
                playbackErrorCode = null
                recoveryAttemptsForCurrentMedia = 0
                restoredAudioPreferencesFor = null
                restoredSubtitlePreferencesFor = null
                preflightReport = null
                preflightError = null
                preflightLoading = false
                sourceDescription = "پخش از صف"
                val subtitlesDisabled = SubtitleVisibilityPolicy.shouldDisableTrack(
                    userDisabledSubtitles = subtitleOffPreference,
                    forceVisible = pendingSubtitleAutoSelect
                )
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .clearOverrides()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitlesDisabled)
                    .build()
                val existingHistory = historyCoordinator.entries.firstOrNull {
                    MediaIdentity.same(it.uri, uri.toString())
                }
                if (PlaybackTransitionHistoryPolicy.shouldRecordBaseline(existingHistory)) {
                    saveCurrentToHistory(0L, player.duration.coerceAtLeast(0L))
                }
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
        subtitleSource: SubtitleSourceDescriptor? = selectedSubtitleSource,
        queuedMediaUris: List<Uri> = emptyList(),
        attachStoredSubtitle: Boolean = true,
        startPlaying: Boolean = true,
        /** Set only when the user just created/imported this subtitle. */
        forceSubtitleVisible: Boolean = false,
        /** Vault items have no provider name, so the caller supplies one. */
        displayNameOverride: String? = null,
        /** True only when the user just passed the VaultScreen gate for this item. */
        vaultAuthenticated: Boolean = false
    ) {
        if (appLocked && appLock.gatesEntireApp) {
            playbackError = "OS قفل است؛ برای پخش، ابتدا قفل را باز کن."
            return
        }
        if (MediaIdentity.isVault(mediaUri.toString()) && !vaultAuthenticated) {
            playbackError = "برای پخش از گنجینهٔ خصوصی، ابتدا قفل را باز کن."
            return
        }
        val safeQueuedMediaUris = queuedMediaUris.filterNot { MediaIdentity.isVault(it.toString()) }
        // Save the outgoing item before replacing it; a user may switch videos
        // before the five-second autosave checkpoint runs.
        if (currentMediaUri != null &&
            !MediaIdentity.same(currentMediaUri.toString(), mediaUri.toString()) &&
            player.mediaItemCount > 0
        ) {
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
            isSameMedia = currentMediaUri?.let { MediaIdentity.same(it.toString(), mediaUri.toString()) } == true
        )
        // The unlock callbacks and this call can run before the gate effect recomposes;
        // publishing here keeps a just-authenticated vault start from being denied.
        publishPlaybackGate()
        val vaultTarget = MediaIdentity.isVault(mediaUri.toString())
        // Vault playback never reads an unencrypted subtitle from a pending import or an
        // attachment store. A pending subtitle stays queued for the next ordinary video.
        val pendingSubtitleUri = if (subtitleUri == null && !vaultTarget) pendingSubtitleForNextMedia else null
        val storedAttachment = if (subtitleUri == null && pendingSubtitleUri == null &&
            attachStoredSubtitle && !vaultTarget
        ) {
            storedSubtitleFor(mediaUri.toString())
        } else {
            null
        }
        val effectiveSubtitleUri = if (vaultTarget) null else subtitleUri ?: pendingSubtitleUri ?: storedAttachment?.toUri()
        val effectiveSubtitleSource = when {
            subtitleUri != null -> subtitleSource ?: SubtitleSourceResolver.resolve(
                subtitleUri.lastPathSegment,
                context.contentResolver.getType(subtitleUri)
            )
            pendingSubtitleUri != null -> pendingSubtitleSourceForNextMedia ?: SubtitleSourceResolver.resolve(
                pendingSubtitleUri.lastPathSegment,
                context.contentResolver.getType(pendingSubtitleUri)
            )
            storedAttachment != null -> storedAttachment.descriptor()
            else -> null
        }
        val builder = MediaItem.Builder().setUri(mediaUri)

        if (effectiveSubtitleUri != null) {
            val mimeType = effectiveSubtitleSource?.media3MimeType ?: subtitleMimeType(effectiveSubtitleUri)
            if (mimeType == null) {
                playbackError = "فرمت زیرنویس پشتیبانی نمی‌شود. SRT، VTT، ASS یا TTML انتخاب کن."
                return
            }
            val subtitleLanguage = storedAttachment?.languageTag?.ifBlank { "und" } ?: "und"
            val subtitle = MediaItem.SubtitleConfiguration.Builder(effectiveSubtitleUri)
                .setMimeType(mimeType)
                .setLanguage(subtitleLanguage)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subtitle))
        }

        // Do not publish the new media/subtitle identity yet. A missing or access-denied
        // target must leave the previous player item and UI untouched; commit happens only
        // when playback is actually accepted.
        val nextActiveMedia = ActiveMedia(mediaUri.toString(), displayNameOverride ?: mediaDisplayName(mediaUri))
        val nextSubtitleOffsetMs = when {
            storedAttachment != null -> storedAttachment.appliedOffsetMs
            effectiveSubtitleUri != null -> subtitleDelayPreferences.getInt(
                SubtitleDelayPreferenceKey.forPair(mediaUri.toString(), effectiveSubtitleUri.toString()),
                0
            )
            else -> 0
        }
        val subtitlesPreferenceDisabled =
            trackPreferences.getBoolean(trackPreferenceDisabledKey(mediaUri.toString()), false)
        val subtitlesWereDisabled = SubtitleVisibilityPolicy.shouldDisableTrack(
            userDisabledSubtitles = subtitlesPreferenceDisabled,
            forceVisible = forceSubtitleVisible
        )
        val nextSubtitleAutoSelect = SubtitleVisibilityPolicy.shouldAutoSelect(
            hasSubtitle = effectiveSubtitleUri != null,
            userDisabledSubtitles = subtitlesPreferenceDisabled,
            forceVisible = forceSubtitleVisible
        )
        val mediaItem = builder.build()
        val requestedQueue = (listOf(mediaUri.toString()) + safeQueuedMediaUris.map { it.toString() })
            .filter { it.isNotBlank() }
            .distinct()
        val shouldShowQueueLimitNotice = PlaylistQueuePolicy.requiresLimitNotice(requestedQueue.size)
        val boundedQueue = PlaylistQueuePolicy.buildQueue(
            mediaUri.toString(),
            safeQueuedMediaUris.map { it.toString() }
        ).drop(1)
        val mediaItems = listOf(mediaItem) + boundedQueue.map { queueUri ->
            val queueBuilder = MediaItem.Builder().setUri(queueUri)
            storedSubtitleFor(queueUri)?.let { attached ->
                queueBuilder.setSubtitleConfigurations(listOf(subtitleConfigurationFor(attached)))
            }
            queueBuilder.build()
        }
        val nextSourceDescription = if (boundedQueue.isNotEmpty()) {
            "$description • صف پخش ${boundedQueue.size + 1} ویدیو"
        } else {
            description
        }
        val nextIsVault = MediaIdentity.isVault(mediaUri.toString())
        val startQueuedPlayback = {
            run start@{
            // A lock can be armed while the preflight is running. Never commit a new item
            // behind the gate, even if the start request was accepted before backgrounding.
            if (appLocked && appLock.gatesEntireApp) {
                playbackError = "OS قفل است؛ برای پخش، ابتدا قفل را باز کن."
                return@start
            }
            if (nextIsVault && !vaultAuthenticated) {
                playbackError = "برای پخش از گنجینهٔ خصوصی، ابتدا قفل را باز کن."
                return@start
            }
            // Commit the new identity and consume a pending subtitle only once the start is
            // accepted, so a missing/denied target preserves the previous state.
            playbackError = null
            playbackErrorCode = null
            queueLimitNoticeVisible = shouldShowQueueLimitNotice
            recoveryAttemptsForCurrentMedia = 0
            if (currentMediaUri != null &&
                !MediaIdentity.same(currentMediaUri.toString(), mediaUri.toString())
            ) {
                // A subtitle-offset write for the outgoing media must not resume it later.
                subtitleOffsetRequestId += 1
                subtitleOffsetJob?.cancel()
                subtitleOffsetJob = null
                isApplyingSubtitleOffset = false
            }
            activeMedia = nextActiveMedia
            onActiveMediaChanged(mediaUri)
            // A vault item that finishes preflight after backgrounding must stay paused and
            // require the gate on return. A normal foreground start clears both flags.
            val startedWhileBackgrounded = nextIsVault && appLock.gatesVault && appBackgroundedAtMs > 0L
            vaultPlaybackLocked = startedWhileBackgrounded
            vaultPlaybackSuspended = startedWhileBackgrounded
            selectedSubtitleUri = effectiveSubtitleUri
            selectedSubtitleSource = if (effectiveSubtitleUri == null) null else effectiveSubtitleSource
            subtitleOffsetMs = nextSubtitleOffsetMs
            pendingSubtitleAutoSelect = nextSubtitleAutoSelect
            sourceDescription = nextSourceDescription
            restoredAudioPreferencesFor = null
            restoredSubtitlePreferencesFor = null
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .clearOverrides()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitlesWereDisabled)
                .build()
            // Only consume the pending subtitle this start used; a newer import may have
            // replaced it while the preflight was running.
            if (pendingSubtitleUri != null && pendingSubtitleForNextMedia == pendingSubtitleUri) {
                pendingSubtitleForNextMedia = null
                pendingSubtitleSourceForNextMedia = null
            }
            val speedForOpen = PlaybackProfilePolicy.speedOnOpen(playbackProfile, playbackSpeed)
            if (speedForOpen != playbackSpeed) {
                playbackSpeed = speedForOpen
                playerPreferences.edit().putFloat("speed", speedForOpen).apply()
            }
            player.setPlaybackSpeed(speedForOpen)
            player.setMediaItems(mediaItems, 0, resumePosition)
            player.prepare()
            player.playWhenReady = startPlaying && !startedWhileBackgrounded
            saveCurrentToHistory(resumePosition, player.duration.coerceAtLeast(0L))
            }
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
        val sourceDescriptor = selectedSubtitleSource
        val offsetMs = subtitleOffsetMs.toLong()
        val requestId = subtitleOffsetRequestId + 1
        subtitleOffsetRequestId = requestId
        subtitleOffsetJob?.cancel()
        isApplyingSubtitleOffset = true
        playbackError = null
        subtitleOffsetJob = coroutineScope.launch {
            try {
                val attached = withContext(Dispatchers.IO) {
                    val format = sourceDescriptor?.format ?: when (sourceUri.lastPathSegment?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)) {
                        "srt" -> SubtitleFormat.SRT
                        "vtt" -> SubtitleFormat.WEBVTT
                        else -> throw IllegalArgumentException("تنظیم زمان فقط برای زیرنویس‌های SRT و VTT فعال است.")
                    }
                    // The store keeps the immutable pre-offset text, so the slider value is
                    // always absolute. Only an external source that was never attached needs
                    // to be read here as the first origin.
                    val stored = subtitleAttachments.load(mediaUri.toString())
                    val isStoredCurrent = stored != null &&
                        MediaIdentity.same(stored.toUri().toString(), sourceUri.toString())
                    val fallbackBytes = if (isStoredCurrent) {
                        null
                    } else {
                        context.contentResolver.openInputStream(sourceUri)
                            ?.use(SubtitleSourceReader::readBytes)
                            ?: throw IllegalStateException("فایل زیرنویس قابل خواندن نیست.")
                    }
                    subtitleAttachments.applyTimingOffset(
                        mediaUri = mediaUri.toString(),
                        offsetMs = offsetMs,
                        fallbackBytes = fallbackBytes,
                        fallbackExtension = sourceDescriptor?.extension
                            ?: sourceUri.lastPathSegment?.substringAfterLast('.', "").orEmpty(),
                        fallbackMimeType = sourceDescriptor?.media3MimeType ?: "application/x-subrip",
                        fallbackFormat = format,
                        displayName = "زیرنویس با هماهنگی زمان"
                    )
                }
                currentCoroutineContext().ensureActive()
                // The write is only usable for the exact media/subtitle pair the user saw.
                // Switching either one while the IO ran must not restart the old video or
                // overwrite the new queue.
                val stillCurrent = SubtitleOffsetApplyPolicy.isStillCurrent(
                    requestId = requestId,
                    currentRequestId = subtitleOffsetRequestId,
                    requestedMediaUri = mediaUri.toString(),
                    currentMediaUri = currentMediaUri?.toString(),
                    requestedSubtitleUri = sourceUri.toString(),
                    currentSubtitleUri = selectedSubtitleUri?.toString()
                )
                if (!stillCurrent) return@launch
                clearSubtitlesDisabledPreference(mediaUri.toString())
                subtitleDelayPreferences.edit()
                    .putInt(
                        SubtitleDelayPreferenceKey.forPair(mediaUri.toString(), attached.toUri().toString()),
                        offsetMs.toInt()
                    )
                    .putInt(
                        SubtitleDelayPreferenceKey.forPair(mediaUri.toString(), sourceUri.toString()),
                        offsetMs.toInt()
                    )
                    .apply()
                startPlayback(
                    mediaUri = mediaUri,
                    subtitleUri = attached.toUri(),
                    description = sourceDescription,
                    resumeAtMs = player.currentPosition,
                    subtitleSource = attached.descriptor(),
                    queuedMediaUris = remainingQueueUris(),
                    attachStoredSubtitle = false,
                    startPlaying = player.playWhenReady,
                    forceSubtitleVisible = true
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (requestId == subtitleOffsetRequestId) {
                    playbackError = error.message ?: "اعمال زمان‌بندی زیرنویس ناموفق بود."
                }
            } finally {
                if (requestId == subtitleOffsetRequestId) {
                    isApplyingSubtitleOffset = false
                    subtitleOffsetJob = null
                }
            }
        }
    }

    fun keepReadPermission(uri: Uri) {
        if (uri.scheme != "content") return
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some document providers do not grant persistable access.
        }
    }

    fun releaseReadPermission(uri: Uri) {
        if (uri.scheme != "content") return
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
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
            deviceScanGate.invalidate()
            deviceScanJob?.cancel()
            isDeviceScanning = false
            deviceScanCompleted = false
            deviceScanError = "برای اسکن ویدیوهای دستگاه، دسترسی رسانه لازم است. فهرست قبلی پاک نمی‌شود."
            return
        }
        val requestId = deviceScanGate.begin()
        deviceScanJob?.cancel()
        deviceScanJob = coroutineScope.launch {
            isDeviceScanning = true
            deviceScanError = null
            try {
                val sync = withContext(Dispatchers.IO) {
                    val generation = deviceLibraryIndex.beginScanGeneration()
                    val tokens = MediaStoreSyncPolicy.capture(context.applicationContext)
                    val previousTokens = deviceLibraryIndex.loadVolumeTokens()
                    val plan = MediaStoreSyncPolicy.plan(
                        tokens, previousTokens, deviceLibraryIndex.hasSuccessfulFullSnapshot(), initialScope
                    )
                    val scanJob = currentCoroutineContext()[Job]
                    val videos = if (plan.canSkipQuery) null else {
                        MediaStoreVideoScanner.scan(context.applicationContext) {
                            scanJob?.isActive != false
                        }
                    }
                    // Re-capture after the query. Committing a baseline captured before a long
                    // scan could mark a token as synced even though MediaStore changed meanwhile.
                    val tokensAfterScan = MediaStoreSyncPolicy.capture(context.applicationContext)
                    ScanObservation(plan, videos, tokens, tokensAfterScan, generation)
                }
                val currentScope = currentDeviceMediaAccessScope()
                // Both the scope at query start and at completion matter. A PARTIAL -> FULL
                // upgrade mid-query can still have returned partial results, so the result must
                // stay non-authoritative unless both observations were FULL.
                val effectiveScope = MediaLibraryReconciler.resolveAccessScope(
                    initialScope = initialScope,
                    currentScope = currentScope,
                    volumeTopologyChanged = sync.plan.volumeTopologyChanged
                )
                if (deviceScanGate.isCurrent(requestId)) {
                    if (currentScope == MediaAccessScope.UNAVAILABLE) {
                        deviceScanCompleted = false
                        deviceScanError = "دسترسی هنگام اسکن تغییر کرد؛ نتایج قبلی حفظ شدند."
                    } else if (sync.videos == null && effectiveScope == MediaAccessScope.FULL) {
                        deviceScanCompleted = true
                        deviceScanError = "کتابخانه به‌روز است؛ تغییری در فهرست رسانه‌ها ثبت نشده."
                    } else {
                        val safeScope = effectiveScope
                        val discovered = sync.videos.orEmpty()
                        val nextEmptyConfirmations = if (
                            safeScope == MediaAccessScope.FULL && discovered.isEmpty()
                        ) {
                            emptyFullScanConfirmations + 1
                        } else {
                            0
                        }
                        val disposition = MediaScanCompletenessPolicy.evaluate(
                            discoveredCount = discovered.size,
                            previousCount = deviceVideos.size,
                            accessScope = safeScope,
                            consecutiveEmptyFullScans = nextEmptyConfirmations
                        )
                        if (disposition == MediaScanDisposition.PRESERVE_UNCONFIRMED_EMPTY) {
                            emptyFullScanConfirmations = nextEmptyConfirmations
                            deviceScanCompleted = false
                            deviceScanError = "نتیجهٔ اسکن خالی بود؛ برای جلوگیری از حذف اشتباه، فهرست قبلی حفظ شد. یک اسکن دیگر انجام بده."
                            return@launch
                        }
                        emptyFullScanConfirmations = nextEmptyConfirmations
                        val reconciled = MediaLibraryReconciler.reconcile(
                            previous = deviceVideos,
                            discovered = discovered,
                            accessScope = safeScope
                        )
                        val tokensCurrent = !MediaStoreSyncPolicy.supportsVolumeTokens() ||
                            MediaStoreSyncPolicy.sameBaseline(sync.tokens, sync.tokensAfterScan)
                        val commit = MediaStoreSyncPolicy.commit(
                            capturedTokens = if (tokensCurrent) sync.tokens else null,
                            tokenCaptureSupported = MediaStoreSyncPolicy.supportsVolumeTokens(),
                            currentAccessScope = currentScope,
                            effectiveAccessScope = safeScope
                        )
                        val applied = withContext(Dispatchers.IO) {
                            deviceLibraryIndex.persistScanResult(
                                videos = reconciled,
                                accessScope = safeScope,
                                generation = sync.generation,
                                tokens = commit?.tokens,
                                fullSnapshotAuthoritative = commit?.fullSnapshotAuthoritative ?: false
                            )
                        }
                        if (applied) {
                            deviceVideos = reconciled
                            deviceScanCompleted = true
                            deviceScanError = when {
                                safeScope == MediaAccessScope.PARTIAL -> "دسترسی محدود است؛ موارد خارج از انتخاب فعلی حذف نشده‌اند."
                                sync.plan.volumeTopologyChanged -> "وضعیت حافظه‌ها تغییر کرده؛ فایل‌های حافظهٔ جداشده برای جلوگیری از حذف اشتباه حفظ شدند."
                                else -> null
                            }
                        } else {
                            deviceScanCompleted = false
                            deviceScanError = "یک اسکن جدیدتر زودتر ذخیره شد؛ نتیجهٔ این اسکن کنار گذاشته شد."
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
                    // A failed or over-limit scan is never presented as a completed refresh.
                    deviceScanCompleted = false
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
        folderScanJob?.cancel()
        folderScanJob = coroutineScope.launch {
            isFolderScanning = true
            folderScanError = null
            try {
                val scannedVideos = withContext(Dispatchers.IO) {
                    MediaFolderScanner.scan(
                        context = context,
                        treeUri = uri,
                        maxDepth = 8,
                        maxItems = 10_000,
                        shouldContinue = { folderScanGate.isCurrent(requestId) }
                    )
                }
                if (folderScanGate.isCurrent(requestId)) {
                    folderVideos = scannedVideos
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (folderScanGate.isCurrent(requestId)) {
                    // Keep the last successful listing; a transient provider error must not
                    // look like the user deleted every file in the folder.
                    folderScanError = error.message ?: "خواندن پوشهٔ رسانه ناموفق بود؛ دسترسی پوشه را دوباره بررسی کن."
                }
            } finally {
                if (folderScanGate.isCurrent(requestId)) {
                    isFolderScanning = false
                }
            }
        }
    }

    var consumedIncomingAt by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(incomingMedia, appLocked, appLock.gatesEntireApp) {
        val incoming = incomingMedia ?: return@LaunchedEffect
        if (!IncomingMediaPolicy.shouldConsume(
                token = incoming.second,
                consumedToken = consumedIncomingAt,
                appLocked = appLocked,
                gatesEntireApp = appLock.gatesEntireApp
            )
        ) {
            return@LaunchedEffect
        }
        val uris = incoming.first
        val first = uris.firstOrNull() ?: return@LaunchedEffect
        consumedIncomingAt = incoming.second
        uris.forEach(::keepReadPermission)
        isPlayerOpen = true
        isFullscreen = true
        startPlayback(
            first,
            null,
            "ویدیوی دریافتی",
            queuedMediaUris = uris.drop(1)
        )
        // Clearing the Activity-owned slot is what survives this composition: the marker
        // above is forgotten whenever the player is torn down.
        onIncomingMediaConsumed()
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            keepReadPermission(uri)
            isPlayerOpen = true
            isFullscreen = true
            startPlayback(uri, null, "ویدیوی محلی")
        }
    }

    fun importSubtitle(uri: Uri) {
        val mediaAtSelection = currentMediaUri
        if (MediaIdentity.isVault(mediaAtSelection?.toString().orEmpty())) {
            playbackError = "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود."
            return
        }
        val requestId = subtitleImportGate.begin()
        isValidatingSubtitle = true
        playbackError = null
        coroutineScope.launch {
            try {
                val inspected = withContext(Dispatchers.IO) {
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
                    resolved to displayName
                }
                val descriptor = inspected.first
                if (!subtitleImportGate.isCurrent(requestId)) return@launch
                if (currentMediaUri != mediaAtSelection) {
                    playbackError = "ویدیو هنگام بررسی زیرنویس تغییر کرد؛ فایل زیرنویس را دوباره انتخاب کن."
                    return@launch
                }
                val attached = if (mediaAtSelection != null) {
                    withContext(Dispatchers.IO) {
                        val bytes = context.contentResolver.openInputStream(uri)
                            ?.use(SubtitleSourceReader::readBytes)
                            ?: throw IllegalStateException("فایل زیرنویس قابل خواندن نیست.")
                        subtitleAttachments.saveBytes(
                            mediaUri = mediaAtSelection.toString(),
                            bytes = bytes,
                            extension = descriptor.extension,
                            mimeType = descriptor.media3MimeType,
                            format = descriptor.format,
                            displayName = inspected.second ?: "زیرنویس واردشده"
                        )
                    }
                } else {
                    null
                }
                // The save ran off the main thread. Re-check the live media so a switch
                // during the write does not restart the previous video or show a subtitle
                // on the wrong item. The attachment stays stored for the media it belongs to.
                val livePlayerUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
                if (attached != null && mediaAtSelection != null &&
                    SubtitleAttachTargetPolicy.isActiveTarget(mediaAtSelection.toString(), livePlayerUri)
                ) {
                    clearSubtitlesDisabledPreference(mediaAtSelection.toString())
                    startPlayback(
                        mediaUri = mediaAtSelection,
                        subtitleUri = attached.toUri(),
                        description = sourceDescription,
                        subtitleSource = attached.descriptor(),
                        queuedMediaUris = remainingQueueUris(),
                        attachStoredSubtitle = false,
                        startPlaying = player.playWhenReady,
                        forceSubtitleVisible = true
                    )
                } else if (attached != null && mediaAtSelection != null) {
                    // Media changed while saving: keep the subtitle attached to its own
                    // video and tell the user it will apply the next time that video opens.
                    playbackError = "ویدیو هنگام ذخیرهٔ زیرنویس تغییر کرد؛ زیرنویس برای همان ویدیو ذخیره شد."
                } else {
                    selectedSubtitleUri = uri
                    selectedSubtitleSource = descriptor
                    pendingSubtitleForNextMedia = uri
                    pendingSubtitleSourceForNextMedia = descriptor
                    subtitleOffsetMs = 0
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
            val previous = selectedFolderUri
            keepReadPermission(uri)
            folderScanGate.invalidate()
            folderScanJob?.cancel()
            if (previous != null && previous != uri) releaseReadPermission(previous)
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
            deviceScanGate.invalidate()
            deviceScanJob?.cancel()
            isDeviceScanning = false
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

    val deviceIndexNeedsBackfill = deviceVideos.any {
        it.relativePath == null || it.volumeName == null
    }
    LaunchedEffect(isDeviceIndexLoading, deviceScanCompleted, deviceVideos.size, deviceIndexNeedsBackfill) {
        if (!isDeviceIndexLoading && !hasAutoScanned &&
            (deviceVideos.isEmpty() || deviceIndexNeedsBackfill) &&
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
                    playbackError = null
                    val mediaUri = currentMediaUri
                    // The payload is authoritative: a downloaded track can be WebVTT even when
                    // the caller assumed SRT, and storing it as SRT would render and re-parse it
                    // with the wrong parser.
                    val attachmentFormat = SubtitlePayloadFormat.detect(uri.lastPathSegment, bytes)
                    val attached = if (mediaUri != null) {
                        withContext(Dispatchers.IO) {
                            subtitleAttachments.saveBytes(
                                mediaUri = mediaUri.toString(),
                                bytes = bytes,
                                extension = attachmentFormat.extension,
                                mimeType = attachmentFormat.media3MimeType,
                                format = attachmentFormat.format,
                                displayName = "زیرنویس دانلودشده"
                            )
                        }
                    } else {
                        null
                    }
                    val saveAction = SubtitleSaveTargetPolicy.afterSave(
                        mediaUri?.toString(),
                        player.currentMediaItem?.localConfiguration?.uri?.toString()
                    )
                    if (attached != null && mediaUri != null &&
                        saveAction == SubtitleSaveAction.RELOAD_TARGET
                    ) {
                        clearSubtitlesDisabledPreference(mediaUri.toString())
                        startPlayback(
                            mediaUri = mediaUri,
                            subtitleUri = attached.toUri(),
                            description = sourceDescription,
                            subtitleSource = attached.descriptor(),
                            queuedMediaUris = remainingQueueUris(),
                            attachStoredSubtitle = false,
                            startPlaying = player.playWhenReady,
                            forceSubtitleVisible = true
                        )
                    } else if (attached != null && mediaUri != null) {
                        // The user switched videos while the file was being saved. The track
                        // stays attached to its own video; restarting that video now would
                        // collapse the new playback and lose the current position.
                        playbackError = "زیرنویس برای ویدیوی قبلی ذخیره شد؛ پخش ویدیوی جدید ادامه دارد."
                    } else {
                        selectedSubtitleUri = uri
                        selectedSubtitleSource = SubtitleSourceResolver.resolve(
                            uri.lastPathSegment,
                            context.contentResolver.getType(uri)
                        )
                        subtitleOffsetMs = 0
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
    fun saveTranslatedSubtitle(uri: Uri?, bytes: ByteArray?, requestedFormat: SubtitleFormat) {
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
                playbackError = null
                val format = requestedFormat
                val extension = if (format == SubtitleFormat.WEBVTT) "vtt" else "srt"
                val mimeType = if (format == SubtitleFormat.WEBVTT) "text/vtt" else "application/x-subrip"
                val mediaUri = currentMediaUri
                val attached = if (mediaUri != null) {
                    withContext(Dispatchers.IO) {
                        subtitleAttachments.saveBytes(
                            mediaUri = mediaUri.toString(),
                            bytes = bytes,
                            extension = extension,
                            mimeType = mimeType,
                            format = format,
                            displayName = "زیرنویس ترجمه‌شده"
                        )
                    }
                } else {
                    null
                }
                val saveAction = SubtitleSaveTargetPolicy.afterSave(
                    mediaUri?.toString(),
                    player.currentMediaItem?.localConfiguration?.uri?.toString()
                )
                if (attached != null && mediaUri != null &&
                    saveAction == SubtitleSaveAction.RELOAD_TARGET
                ) {
                    clearSubtitlesDisabledPreference(mediaUri.toString())
                    startPlayback(
                        mediaUri = mediaUri,
                        subtitleUri = attached.toUri(),
                        description = sourceDescription,
                        subtitleSource = attached.descriptor(),
                        queuedMediaUris = remainingQueueUris(),
                        attachStoredSubtitle = false,
                        startPlaying = player.playWhenReady,
                        forceSubtitleVisible = true
                    )
                } else if (attached != null && mediaUri != null) {
                    playbackError = "زیرنویس ترجمه‌شده برای ویدیوی قبلی ذخیره شد؛ پخش ویدیوی جدید ادامه دارد."
                } else {
                    selectedSubtitleUri = uri
                    selectedSubtitleSource = SubtitleSourceDescriptor(
                        extension = extension,
                        media3MimeType = mimeType,
                        format = format
                    )
                    subtitleOffsetMs = 0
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
    ) { uri -> saveTranslatedSubtitle(uri, pendingTranslatedSubtitle, SubtitleFormat.SRT) }
    val translatedVttSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri -> saveTranslatedSubtitle(uri, pendingTranslatedSubtitle, SubtitleFormat.WEBVTT) }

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

    fun attachGeneratedSubtitle(mediaUri: String) {
        if (MediaIdentity.isVault(mediaUri)) {
            playbackError = "زیرنویس رسانهٔ گنجینه نباید بیرون از گنجینه ذخیره شود."
            return
        }
        coroutineScope.launch {
            try {
                // Prefer the SRT the transcription service already wrote: re-saving would
                // create a duplicate revision and lose the translated display name.
                val attached = withContext(Dispatchers.IO) {
                    subtitleAttachments.load(mediaUri) ?: run {
                        val transcript = studioStore.transcript(mediaUri)
                        if (transcript != null && transcript.isUsable) {
                            val engineName = transcript.providerId
                                ?.let { id -> AsrEngineId.entries.firstOrNull { it.providerId == id }?.displayName }
                                ?: "Vosk"
                            val displayName = if (transcript.translatedFrom != null) {
                                "زیرنویس ترجمه‌شده (${transcript.translatedFrom}→${transcript.languageTag})"
                            } else {
                                "زیرنویس خودکار ($engineName)"
                            }
                            subtitleAttachments.saveCues(
                                mediaUri = mediaUri,
                                cues = transcript.toSubtitleCues(),
                                format = SubtitleFormat.SRT,
                                displayName = displayName,
                                languageTag = transcript.languageTag
                            )
                        } else {
                            null
                        }
                    }
                } ?: run {
                    playbackError = "زیرنویس ساخته شد اما فایل قابل اتصال پیدا نشد. دوباره رونویسی کن."
                    return@launch
                }
                clearSubtitlesDisabledPreference(mediaUri)
                // Re-read the live player identity now, after the IO. The user may have
                // switched videos while the file was being resolved; attaching to the old
                // item would yank playback back and show the wrong subtitle.
                val livePlayerUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
                if (SubtitleAttachTargetPolicy.isActiveTarget(mediaUri, livePlayerUri)) {
                    pendingSubtitleAutoSelect = true
                    timelineRefresh++
                    startPlayback(
                        mediaUri = Uri.parse(mediaUri),
                        subtitleUri = attached.toUri(),
                        description = sourceDescription,
                        resumeAtMs = player.currentPosition,
                        subtitleSource = attached.descriptor(),
                        queuedMediaUris = remainingQueueUris(),
                        attachStoredSubtitle = false,
                        startPlaying = player.playWhenReady,
                        forceSubtitleVisible = true
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                playbackError = error.message ?: "اتصال زیرنویس ساخته‌شده ناموفق بود."
            }
        }
    }

    LaunchedEffect(player, isPlayerOpen, currentMediaUri) {
        TranscriptionService.state.collect { state ->
            if (state is TranscriptionUiState.Completed && isPlayerOpen) {
                val key = transcriptionCompletionKey(state)
                if (SubtitleAttachTargetPolicy.isDuplicateCompletion(key, handledTranscriptionCompletion)) {
                    return@collect
                }
                val playerUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
                if (SubtitleAttachTargetPolicy.isActiveTarget(state.mediaUri, playerUri)) {
                    handledTranscriptionCompletion = key
                    attachGeneratedSubtitle(state.mediaUri)
                }
            }
            if (state is TranscriptionUiState.Failed && isPlayerOpen) {
                val playerUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
                if (SubtitleAttachTargetPolicy.isActiveTarget(state.mediaUri, playerUri)) {
                    playbackError = state.message
                }
            }
        }
    }

    OsTheme(
        appearance = appearance,
        systemAnimatorScale = systemAnimatorScale,
        graphics = AgsTuning.toGraphicsTuning(agsState.active)
    ) {
        val historyRecoveryAvailable = when (val repository = libraryRepository) {
            is SharedPreferencesMediaLibraryRepository -> repository.quarantinedHistory() != null
            is MediaLibraryStore -> repository.historyRecoveryAvailable
            else -> false
        }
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
            storageStatus = storageLifecycleStatus,
            historyRecoveryAvailable = historyRecoveryAvailable
        )
        val audioRouteSnapshot = rememberAudioRouteSnapshot()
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
            repeatMode = repeatMode,
            shuffleEnabled = shuffleEnabled,
            queueLimitNotice = queueLimitNoticeVisible,
            playbackProfile = playbackProfile,
            seekStepMs = PlaybackProfilePolicy.seekStepMs(playbackProfile),
            sleepTimerLabel = SleepTimerPolicy.statusLabel(sleepTimer, sleepTimerClockMs),
            sleepTimerOption = sleepTimer.option,
            controlScale = playerBehavior.controlScale,
            gestureMode = playerBehavior.gestureMode,
            oneHandMode = playerBehavior.oneHandMode,
            autoHideControls = playerBehavior.autoHideControls,
            autoHideDelayMs = playerBehavior.autoHideDelaySeconds * 1_000L,
            keepScreenOn = playerBehavior.keepScreenOn,
            pipAvailable = PipEligibilityPolicy.available(
                hasPipFeature = hasPipFeature,
                isVaultMedia = isVaultMedia,
                gatesEntireApp = appLock.gatesEntireApp,
                appLocked = appLocked
            ) && !(currentAudioFormat != null && currentVideoFormat == null),
            smartTimeline = smartTimeline,
            dialogueCues = dialogueCues,
            audioRoute = audioRouteSnapshot
        )
        val vaultGateVisible = vaultPlaybackLocked && appLock.gatesVault && isVaultMedia
        if (!inPipMode && ((appLocked && appLock.gatesEntireApp) || vaultGateVisible)) {
            AppLockScreen(
                title = if (vaultGateVisible) "گنجینهٔ خصوصی قفل است" else "OS قفل است",
                subtitle = "برای ادامه، قفل صفحهٔ دستگاه را تأیید کن.",
                onUnlocked = {
                    appLocked = false
                    vaultPlaybackLocked = false
                    // The keyguard prompt is a separate Activity; returning from it must
                    // not count as backgrounding and immediately re-lock.
                    appBackgroundedAtMs = 0L
                    publishPlaybackGate()
                },
                onDisableLock = {
                    // Device security was removed, so OS lock cannot be enforced. Disable it
                    // explicitly instead of unlocking while it is still marked enabled.
                    updateAppLock(AppLockSettings.DEFAULT)
                    appLocked = false
                    vaultPlaybackLocked = false
                    appBackgroundedAtMs = 0L
                    publishPlaybackGate()
                }
            )
        } else {
        OsAppShell(
            state = libraryUiState,
            playerUi = playerUiState,
            player = player,
            isPlayerOpen = isPlayerOpen,
            showHistory = showHistory,
            showIntelligence = showIntelligence,
            intelligenceTranscripts = intelligenceTranscripts,
            intelligenceLoading = intelligenceLoading,
            showAgs = showAgs,
            agsUi = AgsUiState(
                ags = agsState,
                liveResizeMode = resizeMode,
                experienceMode = appearance.experienceMode
            ),
            agsActions = AgsActions(
                onActivateProfile = { profile ->
                    // Switching profiles applies only that profile's config to the live
                    // interface; every other profile's stored configuration is untouched.
                    updateAgsState(agsState.withActive(profile))
                    applyAgsVideoFit(agsState.configFor(profile).videoFit)
                },
                onUpdateConfig = { profile, config ->
                    updateAgsState(agsState.withConfig(profile, config))
                    if (profile == agsState.activeProfile) {
                        applyAgsVideoFit(config.videoFit)
                    }
                },
                onApplyVideoFit = { fit ->
                    applyAgsVideoFit(fit)
                    updateAgsState(
                        agsState.withConfig(
                            agsState.activeProfile,
                            agsState.active.copy(videoFit = fit)
                        )
                    )
                }
            ),
            selectedDestination = selectedDestination,
            appearance = appearance,
            onAppearanceChange = ::updateAppearance,
            onSelectDestination = {
                selectedDestination = it
                showHistory = false
                showIntelligence = false
            },
            isInPictureInPicture = inPipMode,
            experienceMode = appearance.experienceMode,
            appLock = appLock,
            onVideoSizeChanged = onVideoSizeChanged,
            onAppLockChange = ::updateAppLock,
            personalization = OsPersonalizationState(
                playerBehavior = playerBehavior,
                playbackProfile = playbackProfile,
                onboardingCompleted = onboardingCompleted
            ),
            personalizationActions = OsPersonalizationActions(
                onPlayerBehaviorChange = ::updatePlayerBehavior,
                onProfileChange = ::selectPlaybackProfile,
                onDismissOnboarding = {
                    onboardingStore.markCompleted()
                    onboardingCompleted = true
                },
                onResetOnboarding = {
                    onboardingStore.reset()
                    onboardingCompleted = false
                }
            ),
            libraryActions = LibraryActions(
                onChooseVideo = { videoPicker.launch(arrayOf("video/*")) },
                onPlay = { video ->
                    val saved = historyCoordinator.entries.firstOrNull {
                        MediaIdentity.same(it.uri, video.uri)
                    }
                    isPlayerOpen = true
                    isFullscreen = true
                    startPlayback(
                        Uri.parse(video.uri),
                        null,
                        "کتابخانهٔ OS",
                        saved?.let {
                            PlaybackResumePolicy.smartResumePosition(it.lastPositionMs, it.durationMs)
                        }
                    )
                },
                onPlayQueue = { videos ->
                    val first = videos.firstOrNull()
                    if (first != null) {
                        val saved = historyCoordinator.entries.firstOrNull {
                            MediaIdentity.same(it.uri, first.uri)
                        }
                        isPlayerOpen = true
                        isFullscreen = true
                        startPlayback(
                            Uri.parse(first.uri),
                            null,
                            "پخش از فهرست",
                            resumeAtMs = saved?.let {
                                PlaybackResumePolicy.smartResumePosition(it.lastPositionMs, it.durationMs)
                            },
                            queuedMediaUris = videos.drop(1).map { Uri.parse(it.uri) }
                        )
                    }
                },
                onResume = { entry ->
                    isPlayerOpen = true
                    isFullscreen = true
                    startPlayback(
                        Uri.parse(entry.uri),
                        null,
                        "ادامه از تاریخچه",
                        PlaybackResumePolicy.smartResumePosition(
                            entry.lastPositionMs,
                            entry.durationMs
                        )
                    )
                },
                onToggleFavorite = ::toggleFavorite,
                onSetFavorite = { uris, favorite ->
                    val safeUris = uris.filterNot(MediaIdentity::isVault)
                    if (safeUris.isNotEmpty()) {
                        favoriteUris = if (favorite) favoriteUris + safeUris else favoriteUris - safeUris
                        favoritesPreferences.edit().putStringSet("uris", favoriteUris).apply()
                    }
                },
                onAddToPlaylist = { pendingPlaylistVideo = it },
                onAddVideosToPlaylist = { playlistId, uris ->
                    val safeUris = uris.filterNot(MediaIdentity::isVault)
                    if (safeUris.isNotEmpty()) {
                        updatePlaylists { playlistStore.addVideos(playlistId, safeUris) }
                    }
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
                    folderScanJob?.cancel()
                    selectedFolderUri?.let { scanSelectedMediaFolder(it) }
                },
                onClearFolder = {
                    // Invalidate before clearing so an in-flight walk cannot republish results
                    // into the folder the user just removed, and release the persisted grant.
                    folderScanGate.invalidate()
                    folderScanJob?.cancel()
                    selectedFolderUri?.let { releaseReadPermission(it) }
                    folderPreferences.edit().remove("tree_uri").apply()
                    selectedFolderUri = null
                    folderVideos = emptyList()
                    folderScanError = null
                    isFolderScanning = false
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
                onOpenPlayer = {
                    isPlayerOpen = true
                    isFullscreen = true
                },
                onClosePlayer = {
                    isPlayerOpen = false
                    isFullscreen = false
                },
                onCloseHistory = { showHistory = false },
                onOpenIntelligence = { showIntelligence = true },
                onCloseIntelligence = { showIntelligence = false },
                onOpenAgs = {
                    showAgs = true
                    showIntelligence = false
                    showHistory = false
                },
                onCloseAgs = { showAgs = false },
                onPlayAt = { uri, positionMs ->
                    isPlayerOpen = true
                    isFullscreen = true
                    startPlayback(
                        Uri.parse(uri),
                        null,
                        "پرش به دیالوگ",
                        resumeAtMs = positionMs
                    )
                },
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
                    val seconds = (kotlin.math.abs(delta) / 1000L).toString()
                    seekFeedback = if (delta < 0) "− $seconds ثانیه" else "+ $seconds ثانیه"
                    seekFeedbackVersion++
                },
                onSpeed = { speed ->
                    playbackSpeed = speed
                    // A manual speed is a custom profile; otherwise the next video
                    // would silently snap back to a preset speed.
                    playbackProfile = PlaybackProfile.CUSTOM
                    playerPreferences.edit()
                        .putFloat("speed", speed)
                        .putString("playback_profile", PlaybackProfile.CUSTOM.storageValue)
                        .apply()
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
                // The ±250 buttons can step past the slider range; the policy owns the limit.
                onSubtitleOffsetChange = { subtitleOffsetMs = SubtitleDelayPolicy.normalize(it) },
                onSubtitleAppearance = ::updateSubtitleAppearance,
                onAudioStudio = { audioStudioSettings = it },
                onVolume = { volume -> player.volume = AudioSurfaceModel.clampVolume(volume) },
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
                    val video = allLibraryVideos.firstOrNull {
                        uri != null && MediaIdentity.same(it.uri, uri)
                    }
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
                onPictureInPicture = {
                    val blocked = appLocked || appLock.gatesEntireApp ||
                        (appLock.gatesVault && isVaultMedia)
                    if (!blocked && !isVaultMedia) {
                        (context as? Activity)?.let { activity -> PipController.enter(activity, player.videoSize) }
                    }
                },
                onSleepTimer = ::selectSleepTimer,
                onProfile = ::selectPlaybackProfile,
                onRepeatMode = { mode ->
                    repeatMode = mode
                    playerPreferences.edit().putInt("repeat_mode", mode).apply()
                },
                onShuffle = { enabled ->
                    shuffleEnabled = enabled
                    playerPreferences.edit().putBoolean("shuffle_enabled", enabled).apply()
                }
            ),
            studioActions = StudioActions(
                onPlay = { video ->
                    isPlayerOpen = true
                    isFullscreen = true
                    startPlayback(Uri.parse(video.uri), null, "استودیو OS 2.0")
                },
                onPlayVault = { item: VaultItem ->
                    isPlayerOpen = true
                    isFullscreen = true
                    startPlayback(
                        mediaUri = Uri.parse(MediaIdentity.vaultUri(item.id)),
                        subtitleUri = null,
                        description = "گنجینهٔ خصوصی • رمزگشایی در حافظه",
                        displayNameOverride = item.displayName,
                        vaultAuthenticated = true
                    )
                },
                onJumpTo = { video, position ->
                    val target = Uri.parse(video.uri)
                    if (currentMediaUri?.let { MediaIdentity.same(it.toString(), target.toString()) } == true) {
                        dispatchPlaybackCommand(PlaybackCommand.SeekTo(position))
                    } else {
                        isPlayerOpen = true
                        isFullscreen = true
                        startPlayback(target, null, "استودیو OS 2.0", position)
                    }
                },
                onLibraryRestored = {
                    historyCoordinator.load()
                    historyCoordinator.entries
                        .filter { MediaIdentity.isVault(it.uri) }
                        .forEach { historyCoordinator.remove(it.uri) }
                    playlists = runCatching { playlistStore.all() }.getOrDefault(playlists)
                    favoriteUris = favoritesPreferences
                        .getStringSet("uris", emptySet())
                        ?.filterNot(MediaIdentity::isVault)
                        ?.toSet()
                        .orEmpty()
                    favoritesPreferences.edit().putStringSet("uris", favoriteUris).apply()
                },
                onAttachSubtitle = { mediaUri, fileName, bytes ->
                    try {
                        val descriptor = SubtitleSourceResolver.resolve(fileName, null)
                            ?: throw IllegalArgumentException(
                                "فرمت زیرنویس پشتیبانی نمی‌شود. SRT، VTT، ASS یا TTML انتخاب کن."
                            )
                        val attached = withContext(Dispatchers.IO) {
                            subtitleAttachments.saveBytes(
                                mediaUri = mediaUri,
                                bytes = bytes,
                                extension = descriptor.extension,
                                mimeType = descriptor.media3MimeType,
                                format = descriptor.format,
                                displayName = fileName
                            )
                        }
                        clearSubtitlesDisabledPreference(mediaUri)
                        val active = player.currentMediaItem?.localConfiguration?.uri?.toString()
                        if (active != null && MediaIdentity.same(active, mediaUri)) {
                            selectedSubtitleUri = attached.toUri()
                            selectedSubtitleSource = attached.descriptor()
                            subtitleOffsetMs = 0
                            startPlayback(
                                mediaUri = Uri.parse(mediaUri),
                                subtitleUri = attached.toUri(),
                                description = sourceDescription,
                                subtitleSource = attached.descriptor(),
                                queuedMediaUris = remainingQueueUris(),
                                attachStoredSubtitle = false,
                                startPlaying = player.playWhenReady,
                                forceSubtitleVisible = true
                            )
                        }
                        playbackError = null
                        Result.success(Unit)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        playbackError = error.message ?: "اتصال زیرنویس ناموفق بود."
                        Result.failure(error)
                    }
                }
            )
        )
        }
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

