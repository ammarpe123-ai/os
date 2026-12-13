package com.path.player.library

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaStorageEventClassifierTest {
    @Test fun mountedEventIsRecognized() {
        assertEquals(MediaStorageEvent.MOUNTED, MediaStorageEventClassifier.classify(Intent.ACTION_MEDIA_MOUNTED))
    }

    @Test fun unmountedAndEjectedEventsRemainDistinct() {
        assertEquals(MediaStorageEvent.UNMOUNTED, MediaStorageEventClassifier.classify(Intent.ACTION_MEDIA_UNMOUNTED))
        assertEquals(MediaStorageEvent.EJECTED, MediaStorageEventClassifier.classify(Intent.ACTION_MEDIA_EJECT))
    }

    @Test fun removalEventsAreRecognized() {
        assertEquals(MediaStorageEvent.REMOVED, MediaStorageEventClassifier.classify(Intent.ACTION_MEDIA_REMOVED))
        assertEquals(MediaStorageEvent.BAD_REMOVAL, MediaStorageEventClassifier.classify(Intent.ACTION_MEDIA_BAD_REMOVAL))
    }

    @Test fun scannerCompletionIsRecognized() {
        assertEquals(MediaStorageEvent.SCAN_FINISHED, MediaStorageEventClassifier.classify(Intent.ACTION_MEDIA_SCANNER_FINISHED))
    }

    @Test fun unknownActionIsIgnored() {
        assertEquals(MediaStorageEvent.UNKNOWN, MediaStorageEventClassifier.classify("com.example.UNKNOWN"))
        assertEquals(MediaStorageEvent.UNKNOWN, MediaStorageEventClassifier.classify(null))
    }
}
