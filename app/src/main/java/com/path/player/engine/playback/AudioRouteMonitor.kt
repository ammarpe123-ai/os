package com.path.player.engine.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.path.player.feature.player.AudioRouteSnapshot
import com.path.player.feature.player.AudioSurfaceModel

/**
 * Reports the connected audio output devices while the player is composed.
 *
 * This is deliberately read-only: Android has no supported API for an app to choose the
 * media output route, so the surface shows what the platform reports instead of pretending
 * to switch it. Device callbacks keep the snapshot current on plug/unplug.
 */
@Composable
fun rememberAudioRouteSnapshot(): AudioRouteSnapshot {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    fun readSnapshot(): AudioRouteSnapshot {
        val manager = audioManager ?: return AudioRouteSnapshot.UNKNOWN
        val devices = runCatching { manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
            ?: return AudioRouteSnapshot.UNKNOWN
        return AudioSurfaceModel.routeSnapshot(devices.map { it.type })
    }
    var snapshot by remember(audioManager) { mutableStateOf(readSnapshot()) }
    DisposableEffect(audioManager) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                snapshot = readSnapshot()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                snapshot = readSnapshot()
            }
        }
        audioManager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        snapshot = readSnapshot()
        onDispose { audioManager?.unregisterAudioDeviceCallback(callback) }
    }
    return snapshot
}
