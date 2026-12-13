package com.path.player.library

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

enum class MediaStorageEvent {
    MOUNTED, UNMOUNTED, EJECTED, REMOVED, BAD_REMOVAL, SCAN_FINISHED, UNKNOWN
}

object MediaStorageEventClassifier {
    fun classify(action: String?): MediaStorageEvent = when (action) {
        Intent.ACTION_MEDIA_MOUNTED -> MediaStorageEvent.MOUNTED
        Intent.ACTION_MEDIA_UNMOUNTED -> MediaStorageEvent.UNMOUNTED
        Intent.ACTION_MEDIA_EJECT -> MediaStorageEvent.EJECTED
        Intent.ACTION_MEDIA_REMOVED -> MediaStorageEvent.REMOVED
        Intent.ACTION_MEDIA_BAD_REMOVAL -> MediaStorageEvent.BAD_REMOVAL
        Intent.ACTION_MEDIA_SCANNER_FINISHED -> MediaStorageEvent.SCAN_FINISHED
        else -> MediaStorageEvent.UNKNOWN
    }
}

/** Receives only storage lifecycle broadcasts registered by the foreground UI. */
class MediaStorageLifecycleReceiver(
    private val onEvent: (MediaStorageEvent, String?) -> Unit
) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = MediaStorageEventClassifier.classify(intent.action)
        if (event == MediaStorageEvent.UNKNOWN) return
        onEvent(event, intent.data?.path)
    }
}
