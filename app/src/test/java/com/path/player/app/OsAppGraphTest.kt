package com.path.player.app

import com.path.player.core.model.MediaLibraryEntry
import com.path.player.domain.library.MediaLibraryRepository
import ir.masir.os.core.common.DiagnosticEvent
import ir.masir.os.core.common.DiagnosticLogger
import ir.masir.os.core.common.NoOpDiagnosticLogger
import ir.masir.os.core.common.OsError
import ir.masir.os.core.common.OsResult
import ir.masir.os.core.common.OsTaskDispatcher
import ir.masir.os.core.common.ResourceLimitKind
import org.junit.Assert.assertSame
import org.junit.Test

class OsAppGraphTest {

    @Test
    fun graphExposesTheExplicitlyProvidedRepositoryInstance() {
        val repository = FakeMediaLibraryRepository()
        val dispatcher = fakeDispatcher()
        val graph = OsAppGraph(
            mediaLibraryRepository = repository,
            taskDispatcher = dispatcher
        )
        assertSame(repository, graph.mediaLibraryRepository)
        assertSame(dispatcher, graph.taskDispatcher)
    }

    @Test
    fun graphExposesTheExplicitlyProvidedDiagnosticLogger() {
        val repository = FakeMediaLibraryRepository()
        val logger = DiagnosticLogger { _: DiagnosticEvent -> }
        val graph = OsAppGraph(
            mediaLibraryRepository = repository,
            taskDispatcher = fakeDispatcher(),
            diagnosticLogger = logger
        )
        assertSame(logger, graph.diagnosticLogger)
    }

    @Test
    fun graphDefaultsToNoOpDiagnosticLogger() {
        val graph = OsAppGraph(
            mediaLibraryRepository = FakeMediaLibraryRepository(),
            taskDispatcher = fakeDispatcher()
        )
        assertSame(NoOpDiagnosticLogger, graph.diagnosticLogger)
    }

    private fun fakeDispatcher() = OsTaskDispatcher { _, _ ->
        OsResult.Failure(OsError.ResourceLimit(ResourceLimitKind.PROCESSING_CAPACITY))
    }

    private class FakeMediaLibraryRepository : MediaLibraryRepository {
        override fun all(): List<MediaLibraryEntry> = emptyList()
        override fun upsert(entry: MediaLibraryEntry) = Unit
        override fun remove(uri: String) = Unit
        override fun clear() = Unit
    }
}
