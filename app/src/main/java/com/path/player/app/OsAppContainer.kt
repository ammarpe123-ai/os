package com.path.player.app

import android.content.Context
import com.path.player.library.MediaLibraryIndex
import com.path.player.data.library.MediaStoreLibraryRepositoryAdapter
import com.path.player.data.library.SharedPreferencesMediaLibraryRepository
import com.path.player.domain.library.MediaLibraryRepository
import ir.masir.os.core.library.MediaLibraryRepository as CoreMediaLibraryRepository
import ir.masir.os.platform.execution.BoundedOsTaskDispatcher
import ir.masir.os.core.common.DiagnosticLogger
import ir.masir.os.core.common.NoOpDiagnosticLogger
import ir.masir.os.core.common.OsTaskDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android-facing adapter for the application composition root.
 * The process-level OsApplication owns the default dispatcher for the app lifetime.
 */
class OsAppContainer(
    context: Context,
    diagnosticLogger: DiagnosticLogger = NoOpDiagnosticLogger,
    taskDispatcher: OsTaskDispatcher? = null
) : AutoCloseable {
    private val dispatcher: OsTaskDispatcher = taskDispatcher ?: BoundedOsTaskDispatcher()
    private val ownedDispatcher: AutoCloseable? =
        if (taskDispatcher == null) dispatcher as? AutoCloseable else null

    private val mediaLibraryIndex = MediaLibraryIndex(context.applicationContext)

    /** New catalog contract; playback history remains on its legacy repository until migrated separately. */
    val coreMediaLibraryRepository: CoreMediaLibraryRepository = MediaStoreLibraryRepositoryAdapter {
        withContext(Dispatchers.IO) { mediaLibraryIndex.loadSnapshot() }
    }

    private val graph = OsAppGraph(
        mediaLibraryRepository = SharedPreferencesMediaLibraryRepository(
            context.applicationContext
        ),
        diagnosticLogger = diagnosticLogger,
        taskDispatcher = dispatcher
    )

    val mediaLibraryRepository: MediaLibraryRepository
        get() = graph.mediaLibraryRepository

    val diagnosticLogger: DiagnosticLogger
        get() = graph.diagnosticLogger

    val taskDispatcher: OsTaskDispatcher
        get() = graph.taskDispatcher

    /** Closes only the dispatcher created by this container; injected instances remain caller-owned. */
    override fun close() {
        ownedDispatcher?.close()
    }
}
