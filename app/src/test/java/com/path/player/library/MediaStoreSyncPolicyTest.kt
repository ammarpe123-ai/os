package com.path.player.library

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaStoreSyncPolicyTest {
    private fun token(volume: String = "external_primary", version: String = "v1", generation: Long? = 10L) =
        MediaStoreVolumeToken(volume, version, generation)

    @Test fun unchangedFullSnapshotCanSkipQuery() {
        assertTrue(MediaStoreSyncPolicy.plan(listOf(token()), listOf(token()), true, MediaAccessScope.FULL).canSkipQuery)
    }

    @Test fun changedGenerationRequiresScan() {
        assertFalse(MediaStoreSyncPolicy.plan(listOf(token(generation = 11L)), listOf(token()), true, MediaAccessScope.FULL).canSkipQuery)
    }

    @Test fun versionChangeInvalidatesGeneration() {
        assertFalse(MediaStoreSyncPolicy.plan(listOf(token(version = "v2", generation = 1L)), listOf(token()), true, MediaAccessScope.FULL).canSkipQuery)
    }

    @Test fun partialAccessNeverSkipsQuery() {
        assertFalse(MediaStoreSyncPolicy.plan(listOf(token()), listOf(token()), true, MediaAccessScope.PARTIAL).canSkipQuery)
    }

    @Test fun volumeTopologyChangeRequiresScan() {
        val plan = MediaStoreSyncPolicy.plan(
            listOf(token(), token("ABCD-1234")), listOf(token()), true, MediaAccessScope.FULL
        )
        assertFalse(plan.canSkipQuery)
        assertTrue(plan.volumeTopologyChanged)
    }

    @Test fun missingGenerationDisablesSkipOnOlderAndroid() {
        assertFalse(MediaStoreSyncPolicy.plan(
            listOf(token(generation = null)), listOf(token(generation = null)), true, MediaAccessScope.FULL
        ).canSkipQuery)
    }

    @Test fun unsupportedPlatformDoesNotPretendVolumeTopologyChanged() {
        val plan = MediaStoreSyncPolicy.plan(null, emptyList(), false, MediaAccessScope.FULL)
        assertFalse(plan.canSkipQuery)
        assertFalse(plan.volumeTopologyChanged)
    }

    @Test fun firstScanCannotBeSkipped() {
        assertFalse(MediaStoreSyncPolicy.plan(listOf(token()), emptyList(), false, MediaAccessScope.FULL).canSkipQuery)
    }
}
