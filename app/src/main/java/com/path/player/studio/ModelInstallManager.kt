package com.path.player.studio

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Pure guard so two callers cannot start the same model download. */
internal class ModelInstallJobRegistry {
    private val active = mutableSetOf<String>()

    @Synchronized
    fun tryBegin(modelId: String): Boolean = active.add(modelId)

    @Synchronized
    fun finish(modelId: String) {
        active.remove(modelId)
    }

    @Synchronized
    fun isRunning(modelId: String): Boolean = modelId in active

    @Synchronized
    fun runningIds(): Set<String> = active.toSet()
}

/**
 * Process-scoped owner of model installs.
 *
 * A download is tied to the application, not to a composable, so navigating away
 * from Subtitle Studio no longer cancels it. Returning to the screen observes the
 * same [states] flow. Repeated taps reuse the running job, and an explicit cancel
 * keeps the `.part` file for a safe resume.
 */
class ModelInstallManager private constructor(
    private val modelStore: LocalModelPackageStore,
    private val installer: ModelInstaller,
    private val scope: CoroutineScope
) {
    private data class Running(
        val job: Job,
        val result: CompletableDeferred<Result<InstalledLocalModel>>
    )

    private val lock = Any()
    private val running = mutableMapOf<String, Running>()
    private val cancelled = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val registry = ModelInstallJobRegistry()
    private val _states = MutableStateFlow<Map<String, ModelInstallState>>(emptyMap())

    val states: StateFlow<Map<String, ModelInstallState>> = _states.asStateFlow()

    fun state(modelId: String): ModelInstallState? = _states.value[modelId]

    fun isRunning(modelId: String): Boolean = registry.isRunning(modelId)

    /**
     * Starts an install unless one is already running for [definition]. Returns true
     * when this call created the job, false when the caller reused an existing one.
     */
    fun install(definition: ModelDefinition): Boolean = synchronized(lock) {
        if (running.containsKey(definition.id) || registry.isRunning(definition.id)) return false
        cancelled.remove(definition.id)
        registry.tryBegin(definition.id)
        val result = CompletableDeferred<Result<InstalledLocalModel>>()
        publish(ModelInstallState(definition.id, ModelInstallPhase.PREPARING))
        // LAZY lets the map entry exist before the job can reach its finally block;
        // otherwise an instantly-failing install could leave a stale running entry.
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val installed = installer.install(
                    definition = definition,
                    onState = { publish(it) },
                    shouldCancel = { cancelled.contains(definition.id) || !isActive }
                )
                result.complete(Result.success(installed))
            } catch (cancelledException: CancellationException) {
                publish(
                    state(definition.id)?.withPhase(ModelInstallPhase.CANCELLED)
                        ?: ModelInstallState(definition.id, ModelInstallPhase.CANCELLED)
                )
                result.complete(Result.failure(cancelledException))
                throw cancelledException
            } catch (failure: Throwable) {
                publish(
                    state(definition.id)?.withPhase(
                        ModelInstallPhase.FAILED,
                        error = failure.message
                    ) ?: ModelInstallState(
                        definition.id,
                        ModelInstallPhase.FAILED,
                        error = failure.message
                    )
                )
                result.complete(Result.failure(failure))
            } finally {
                synchronized(lock) {
                    running.remove(definition.id)
                    registry.finish(definition.id)
                }
            }
        }
        running[definition.id] = Running(job, result)
        job.start()
        true
    }

    /**
     * Waits for an install to finish. Cancelling the caller does not cancel the
     * process-scoped install job, so a screen that leaves mid-download keeps it.
     */
    suspend fun installAndAwait(definition: ModelDefinition): InstalledLocalModel {
        val existing = installed(definition.id)
        if (existing != null && !registry.isRunning(definition.id)) return existing
        install(definition)
        val result = synchronized(lock) { running[definition.id]?.result }
            ?: installed(definition.id)?.let { return it }
            ?: throw IllegalStateException("نصب مدل شروع نشد.")
        return result.await().getOrThrow()
    }

    fun cancel(modelId: String) {
        synchronized(lock) {
            cancelled += modelId
            running[modelId]?.job?.cancel()
        }
    }

    fun installed(modelId: String): InstalledLocalModel? =
        modelStore.installed().firstOrNull { it.id == modelId }

    private fun publish(state: ModelInstallState) {
        _states.update { current -> current + (state.modelId to state) }
    }

    companion object {
        @Volatile
        private var instance: ModelInstallManager? = null

        fun get(context: Context): ModelInstallManager {
            instance?.let { return it }
            return synchronized(this) {
                instance ?: run {
                    val appContext = context.applicationContext
                    val store = LocalModelPackageStore(appContext)
                    val manager = ModelInstallManager(
                        modelStore = store,
                        installer = ModelInstaller(store),
                        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                    )
                    instance = manager
                    manager
                }
            }
        }
    }
}
