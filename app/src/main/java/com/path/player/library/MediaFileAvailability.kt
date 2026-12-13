package com.path.player.library

import android.content.ContentResolver
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.FileNotFoundException
import java.io.IOException

/** Result of a lightweight open-only check. It never reads or decodes video bytes. */
enum class MediaFileAvailability {
    AVAILABLE,
    MISSING,
    ACCESS_DENIED,
    IO_ERROR,
    UNKNOWN
}

object MediaFileAvailabilityClassifier {
    fun classify(error: Throwable): MediaFileAvailability = when (error) {
        is FileNotFoundException -> MediaFileAvailability.MISSING
        is SecurityException -> MediaFileAvailability.ACCESS_DENIED
        is IOException -> MediaFileAvailability.IO_ERROR
        else -> MediaFileAvailability.UNKNOWN
    }
}

object MediaFileAvailabilityProbe {
    /**
     * Must be called on an IO dispatcher. Opening a descriptor verifies current
     * access without reading the media payload; a successful probe is not a
     * guarantee that the decoder can play the file.
     */
    fun probe(resolver: ContentResolver, uri: Uri): MediaFileAvailability {
        return try {
            val descriptor: ParcelFileDescriptor? = resolver.openFileDescriptor(uri, "r")
            if (descriptor == null) MediaFileAvailability.UNKNOWN
            else {
                descriptor.close()
                MediaFileAvailability.AVAILABLE
            }
        } catch (error: SecurityException) {
            MediaFileAvailabilityClassifier.classify(error)
        } catch (error: FileNotFoundException) {
            MediaFileAvailabilityClassifier.classify(error)
        } catch (error: IOException) {
            MediaFileAvailabilityClassifier.classify(error)
        } catch (_: Exception) {
            MediaFileAvailability.UNKNOWN
        }
    }
}
