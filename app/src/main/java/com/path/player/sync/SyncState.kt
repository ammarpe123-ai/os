package com.path.player.sync

/**
 * A versioned, opaque settings payload exchanged between paired devices.
 *
 * The payload is bounded by the sync protocol's per-field byte limit (not a looser character
 * count) so that every snapshot the model accepts can actually be encoded onto the wire instead of
 * throwing later when the connection is already open.
 */
data class SyncSettingsSnapshot(
    val version: Long,
    val updatedAtMs: Long,
    val payload: String
) {
    init {
        require(version >= 0L) { "Version must not be negative." }
        require(updatedAtMs >= 0L) { "Timestamp must not be negative." }
        require(payload.toByteArray(Charsets.UTF_8).size <= SyncProtocol.MAX_VALUE_BYTES) {
            "Settings payload is too large."
        }
    }

    companion object {
        /** Maximum payload size in UTF-8 bytes; equals the protocol's per-field ceiling. */
        const val MAX_PAYLOAD_BYTES = SyncProtocol.MAX_VALUE_BYTES
    }
}

enum class MergeOutcome {
    EQUAL,
    LOCAL_WINS,
    REMOTE_WINS,
    CONFLICT_LOCAL_WINS,
    CONFLICT_REMOTE_WINS
}

data class MergeResult(
    val snapshot: SyncSettingsSnapshot,
    val outcome: MergeOutcome
) {
    val conflict: Boolean
        get() = outcome == MergeOutcome.CONFLICT_LOCAL_WINS || outcome == MergeOutcome.CONFLICT_REMOTE_WINS
}

/**
 * Last-writer-wins merge with explicit conflict detection.
 *
 * A higher version always wins. When versions are equal but payloads differ, the merge is reported
 * as a conflict and resolved deterministically (newer timestamp, then lexicographic payload) so two
 * devices converge on the same value instead of flapping.
 */
object SyncStateMerger {

    fun merge(local: SyncSettingsSnapshot, remote: SyncSettingsSnapshot): MergeResult = when {
        local.version > remote.version -> MergeResult(local, MergeOutcome.LOCAL_WINS)
        remote.version > local.version -> MergeResult(remote, MergeOutcome.REMOTE_WINS)
        local.payload == remote.payload -> MergeResult(local, MergeOutcome.EQUAL)
        remote.updatedAtMs > local.updatedAtMs -> MergeResult(remote, MergeOutcome.CONFLICT_REMOTE_WINS)
        local.updatedAtMs > remote.updatedAtMs -> MergeResult(local, MergeOutcome.CONFLICT_LOCAL_WINS)
        remote.payload > local.payload -> MergeResult(remote, MergeOutcome.CONFLICT_REMOTE_WINS)
        else -> MergeResult(local, MergeOutcome.CONFLICT_LOCAL_WINS)
    }
}
