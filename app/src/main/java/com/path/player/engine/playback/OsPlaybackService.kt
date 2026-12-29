package com.path.player.engine.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.path.player.MainActivity
import com.path.player.feature.player.PlaybackServiceLifecyclePolicy
import com.path.player.feature.player.SleepTimerCommands
import com.path.player.feature.player.SleepTimerScheduler
import com.path.player.security.lock.AppLockStore

/**
 * Process-level owner for OS Ultimate playback.
 *
 * The Activity connects to this service through a MediaController. This service
 * owns the single ExoPlayer instance for foreground and background playback.
 *
 * It also enforces the OS app lock and private-vault gates for every controller, including
 * system media controls that keep working while the Activity is stopped or destroyed.
 */
@UnstableApi
class OsPlaybackService : MediaSessionService() {

    private var playbackEngine: OsPlayerEngine? = null
    private var mediaSession: MediaSession? = null
    private var noisyReceiverRegistered = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private var sleepDeadlineEpochMs = 0L
    private val sleepHandler = Handler(Looper.getMainLooper())
    private val sleepRunnable = Runnable { fireSleepTimer() }

    /**
     * Sleep-timer commands reach the service through [SleepTimerCommands], never through
     * `onStartCommand`: this service is exported for MediaSession clients, so an intent action
     * would be forgeable by any installed app.
     */
    private val sleepTimerTarget = object : SleepTimerCommands.Target {
        override fun arm(deadlineEpochMs: Long) = armSleepTimer(deadlineEpochMs)
        override fun cancel() = cancelSleepTimer()
        override fun expire() = fireSleepTimer()
        override fun pause() {
            playbackEngine?.player?.pause()
        }
    }

    /** Pauses as soon as a gate arms, even when no Activity is alive to send a command. */
    private val gateListener: (PlaybackAccessState) -> Unit = { state ->
        val player = playbackEngine?.player
        if (player != null && player.playWhenReady &&
            PlaybackAccessPolicy.isMediaBlocked(currentMediaUri(), state)
        ) {
            mainHandler.post { playbackEngine?.player?.pause() }
        }
    }

    /**
     * A trusted controller (notification, Bluetooth, System UI) must not resume gated media
     * by flipping playWhenReady behind the session command callback.
     */
    private val playbackGateListener: Player.Listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady) return
            if (PlaybackAccessGate.isMediaBlocked(currentMediaUri())) pauseForGate()
        }

        // An automatic queue transition into gated media sends no controller command, so
        // the command gate cannot see it. Check the media that actually started playing.
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val uri = mediaItem?.localConfiguration?.uri?.toString() ?: mediaItem?.mediaId
            if (PlaybackAccessGate.isMediaBlocked(uri)) pauseForGate()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying && PlaybackAccessGate.isMediaBlocked(currentMediaUri())) pauseForGate()
        }
    }

    private fun pauseForGate() {
        mainHandler.post { playbackEngine?.player?.pause() }
    }

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            val player = playbackEngine?.player ?: return
            when (AudioInterruptionPolicy.forBecomingNoisy(player.playWhenReady)) {
                AudioInterruptionAction.PAUSE -> player.pause()
                AudioInterruptionAction.KEEP_PLAYING, AudioInterruptionAction.NONE -> Unit
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        // Start from the persisted gates so a process restart cannot leave the service
        // permissive before the Activity pushes its live state.
        val settings = AppLockStore.create(applicationContext).load().normalized()
        PlaybackAccessGate.update(
            PlaybackAccessState.fromPersistedGates(
                vaultGateEnabled = settings.gatesVault,
                wholeAppGateEnabled = settings.gatesEntireApp
            )
        )

        val engine = OsPlayerEngine(applicationContext)
        playbackEngine = engine
        engine.player.addListener(playbackGateListener)
        PlaybackAccessGate.addListener(gateListener)
        SleepTimerCommands.register(sleepTimerTarget)
        mediaSession = MediaSession.Builder(this, engine.player)
            .setCallback(OsPlaybackSessionCallback(::currentMediaUri))
            // Without a session activity the media notification/system UI has nothing to open, so
            // tapping the notification could not return to the player. `singleTop` reuses the
            // existing task, and the data-less intent is a no-op for incoming-media handling.
            .setSessionActivity(sessionActivityIntent())
            .build()
        registerNoisyReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Deliberately no action dispatch here. This service is exported for MediaSession
        // clients, so any installed app can reach this method; sleep-timer control goes through
        // SleepTimerCommands (in-process) and the non-exported SleepTimerReceiver instead.
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = playbackEngine?.player
        // `isPlaying` is false while buffering, so a task swipe during buffering must not
        // tear down playback the user asked for.
        val keepAlive = player != null && PlaybackServiceLifecyclePolicy.shouldKeepServiceAlive(
            playWhenReady = player.playWhenReady,
            mediaItemCount = player.mediaItemCount,
            playbackState = player.playbackState
        )
        if (!keepAlive) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    /**
     * A sleep deadline is wall-clock based. The handler covers an awake device exactly; the
     * alarm backup in [SleepTimerScheduler] covers deep sleep, and a late alarm still pauses
     * because [fireSleepTimer] compares against the deadline instead of trusting the trigger.
     */
    private fun armSleepTimer(deadlineEpochMs: Long) {
        sleepDeadlineEpochMs = deadlineEpochMs
        sleepHandler.removeCallbacks(sleepRunnable)
        if (deadlineEpochMs <= 0L) return
        val delay = SleepTimerScheduler.delayUntil(deadlineEpochMs, System.currentTimeMillis())
        sleepHandler.postDelayed(sleepRunnable, delay)
    }

    private fun cancelSleepTimer() {
        sleepDeadlineEpochMs = 0L
        sleepHandler.removeCallbacks(sleepRunnable)
    }

    private fun fireSleepTimer() {
        val deadline = sleepDeadlineEpochMs
        if (deadline <= 0L) return
        val now = System.currentTimeMillis()
        if (now < deadline) {
            // An early wake-up (or a stale alarm) must not pause playback.
            sleepHandler.postDelayed(sleepRunnable, deadline - now)
            return
        }
        sleepDeadlineEpochMs = 0L
        sleepHandler.removeCallbacks(sleepRunnable)
        playbackEngine?.player?.pause()
    }

    override fun onDestroy() {
        sleepHandler.removeCallbacks(sleepRunnable)
        SleepTimerCommands.unregister(sleepTimerTarget)
        PlaybackAccessGate.removeListener(gateListener)
        playbackEngine?.player?.removeListener(playbackGateListener)
        unregisterNoisyReceiver()
        mediaSession?.release()
        mediaSession = null

        playbackEngine?.release()
        playbackEngine = null

        super.onDestroy()
    }

    private fun sessionActivityIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun currentMediaUri(): String? {
        val item: MediaItem? = playbackEngine?.player?.currentMediaItem
        return item?.localConfiguration?.uri?.toString() ?: item?.mediaId
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                becomingNoisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { unregisterReceiver(becomingNoisyReceiver) }
        noisyReceiverRegistered = false
    }
}
