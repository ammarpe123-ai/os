package com.path.player.library

import java.io.FileNotFoundException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaFileAvailabilityClassifierTest {
    @Test fun fileNotFoundIsMissing() {
        assertEquals(MediaFileAvailability.MISSING, MediaFileAvailabilityClassifier.classify(FileNotFoundException()))
    }

    @Test fun revokedPermissionIsAccessDenied() {
        assertEquals(MediaFileAvailability.ACCESS_DENIED, MediaFileAvailabilityClassifier.classify(SecurityException()))
    }

    @Test fun ioFailureIsNotTreatedAsDeletion() {
        assertEquals(MediaFileAvailability.IO_ERROR, MediaFileAvailabilityClassifier.classify(IOException()))
    }

    @Test fun unexpectedFailureRemainsUnknown() {
        assertEquals(MediaFileAvailability.UNKNOWN, MediaFileAvailabilityClassifier.classify(IllegalStateException()))
    }
}
