package com.path.player.data.library

import com.path.player.library.LibraryVideo
import ir.masir.os.core.common.OsError
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.media.VideoId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaStoreLibraryRepositoryAdapterTest {
    private val videos = listOf(
        LibraryVideo("content://media/1", "Arrival.mkv", 1200L, 3000L),
        LibraryVideo("content://media/2", "The Matrix.mp4", 2400L, 2000L),
        LibraryVideo("content://media/3", "arrival-extra.mp4", 900L, 1000L),
    )

    @Test
    fun searchIsCaseInsensitiveAndPreservesSourceOrdering() = runBlocking {
        val result = MediaStoreLibraryRepositoryAdapter { videos }.search("ARRIVAL", 10)
        assertEquals(
            listOf("content://media/1", "content://media/3"),
            (result as OsResult.Success).value.map { it.id.value }
        )
    }

    @Test
    fun blankQueryReturnsAllItemsAndHonorsLimit() = runBlocking {
        val result = MediaStoreLibraryRepositoryAdapter { videos }.search("  ", 2)
        assertEquals(2, (result as OsResult.Success).value.size)
    }

    @Test
    fun searchPreservesModificationTimestampForLibrarySorting() = runBlocking {
        val result = MediaStoreLibraryRepositoryAdapter { videos }.search("Arrival", 10)
        val first = (result as OsResult.Success).value.first()
        assertEquals(3000L, first.modifiedAtEpochMillis)
    }

    @Test
    fun findByIdUsesOpaqueVideoIdentifier() = runBlocking {
        val result = MediaStoreLibraryRepositoryAdapter { videos }.findById(VideoId("content://media/2"))
        assertEquals("The Matrix.mp4", (result as OsResult.Success).value?.displayName)
    }

    @Test
    fun missingIdReturnsSuccessfulNull() = runBlocking {
        val result = MediaStoreLibraryRepositoryAdapter { videos }.findById(VideoId("content://media/missing"))
        assertTrue(result is OsResult.Success && result.value == null)
    }

    @Test
    fun invalidLimitReturnsValidationFailureWithoutLoadingSource() = runBlocking {
        var loaded = false
        val repository = MediaStoreLibraryRepositoryAdapter { loaded = true; videos }
        val result = repository.search("", 0)
        assertEquals(OsError.Validation("library_limit_out_of_range"), (result as OsResult.Failure).error)
        assertTrue(!loaded)
    }

    @Test
    fun permissionFailureMapsToStableDomainError() = runBlocking {
        val repository = MediaStoreLibraryRepositoryAdapter { throw SecurityException("provider denied access") }
        val result = repository.search("", 10)
        assertEquals(OsError.PermissionDenied, (result as OsResult.Failure).error)
    }

    @Test
    fun unexpectedFailureDoesNotLeakPlatformExceptionText() = runBlocking {
        val repository = MediaStoreLibraryRepositoryAdapter { throw IllegalStateException("private provider details") }
        val result = repository.search("", 10)
        assertEquals(OsError.IoFailure, (result as OsResult.Failure).error)
    }
}
