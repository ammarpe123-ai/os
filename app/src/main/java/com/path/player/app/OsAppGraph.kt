package com.path.player.app

import com.path.player.domain.library.MediaLibraryRepository
import ir.masir.os.core.common.DiagnosticLogger
import ir.masir.os.core.common.NoOpDiagnosticLogger
import ir.masir.os.core.common.OsTaskDispatcher

/**
 * Immutable manual dependency graph for application-level dependencies.
 * Keep Android framework types out so this graph remains JVM-testable.
 */
class OsAppGraph(
    val mediaLibraryRepository: MediaLibraryRepository,
    val taskDispatcher: OsTaskDispatcher,
    val diagnosticLogger: DiagnosticLogger = NoOpDiagnosticLogger
)
