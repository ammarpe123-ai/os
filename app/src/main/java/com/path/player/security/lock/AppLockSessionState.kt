package com.path.player.security.lock

/**
 * Saved-state codec for the lock gates. It carries no secret: only a boolean and an
 * opaque per-process id.
 *
 * A configuration change keeps the process, so the saved id still matches and an unlocked
 * session survives rotation. A restored process has a new id, so [restore] returns null and
 * the caller must fall back to the persisted (locked) state instead of trusting a stale
 * "unlocked" flag.
 */
object AppLockSessionState {
    /** A new id per process, so a saved state can never outlive the process that wrote it. */
    val processId: String = java.util.UUID.randomUUID().toString()

    fun save(unlocked: Boolean, processId: String = this.processId): List<Any> =
        listOf(unlocked, processId)

    /** Null means "no value from this process"; callers restore the persisted lock state. */
    fun restore(saved: List<Any>, processId: String = this.processId): Boolean? =
        if (saved.getOrNull(1) == processId) saved[0] as? Boolean else null
}
