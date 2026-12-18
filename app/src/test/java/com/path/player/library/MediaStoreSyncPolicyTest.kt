package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test fun topologyChangeAdvancesBaselineButRequiresAnAuthoritativeRescan() {
        val current = listOf(token(), token("ABCD-1234", generation = 4L))
        val commit = MediaStoreSyncPolicy.commit(
            capturedTokens = current,
            tokenCaptureSupported = true,
            currentAccessScope = MediaAccessScope.FULL,
            effectiveAccessScope = MediaAccessScope.PARTIAL
        )

        assertEquals(current, commit?.tokens)
        assertFalse(commit!!.fullSnapshotAuthoritative)
    }

    @Test fun fullScanRecordsAnAuthoritativeBaseline() {
        val current = listOf(token())
        val commit = MediaStoreSyncPolicy.commit(
            capturedTokens = current,
            tokenCaptureSupported = true,
            currentAccessScope = MediaAccessScope.FULL,
            effectiveAccessScope = MediaAccessScope.FULL
        )

        assertEquals(current, commit?.tokens)
        assertTrue(commit!!.fullSnapshotAuthoritative)
    }

    @Test fun partialAccessDoesNotOverwriteTheBaseline() {
        assertNull(
            MediaStoreSyncPolicy.commit(
                capturedTokens = listOf(token()),
                tokenCaptureSupported = true,
                currentAccessScope = MediaAccessScope.PARTIAL,
                effectiveAccessScope = MediaAccessScope.PARTIAL
            )
        )
    }

    @Test fun failedCaptureOnSupportedPlatformPreservesTheExistingBaseline() {
        assertNull(
            MediaStoreSyncPolicy.commit(
                capturedTokens = null,
                tokenCaptureSupported = true,
                currentAccessScope = MediaAccessScope.FULL,
                effectiveAccessScope = MediaAccessScope.FULL
            )
        )
    }

    @Test fun legacyPlatformRemembersASuccessfulFullScanWithAnEmptyBaseline() {
        val commit = MediaStoreSyncPolicy.commit(
            capturedTokens = null,
            tokenCaptureSupported = false,
            currentAccessScope = MediaAccessScope.FULL,
            effectiveAccessScope = MediaAccessScope.FULL
        )

        assertEquals(emptyList<MediaStoreVolumeToken>(), commit?.tokens)
        assertTrue(commit!!.fullSnapshotAuthoritative)
    }

    @Test fun topologyChangeReturnsToAuthoritativeReconciliationOnTheNextScan() {
        val previous = listOf(token())
        val captured = listOf(token(), token("ABCD-1234", generation = 4L))

        val firstPlan = MediaStoreSyncPolicy.plan(captured, previous, true, MediaAccessScope.FULL)
        assertTrue(firstPlan.volumeTopologyChanged)
        assertFalse(firstPlan.canSkipQuery)

        val baselineCommit = MediaStoreSyncPolicy.commit(
            capturedTokens = captured,
            tokenCaptureSupported = true,
            currentAccessScope = MediaAccessScope.FULL,
            effectiveAccessScope = MediaAccessScope.PARTIAL
        )!!
        assertFalse(baselineCommit.fullSnapshotAuthoritative)

        val nextPlan = MediaStoreSyncPolicy.plan(
            captured, baselineCommit.tokens, hasSuccessfulFullSnapshot = false, MediaAccessScope.FULL
        )
        assertFalse(nextPlan.volumeTopologyChanged)
        assertFalse(nextPlan.canSkipQuery)

        val authoritativeCommit = MediaStoreSyncPolicy.commit(
            capturedTokens = captured,
            tokenCaptureSupported = true,
            currentAccessScope = MediaAccessScope.FULL,
            effectiveAccessScope = MediaAccessScope.FULL
        )!!
        assertTrue(authoritativeCommit.fullSnapshotAuthoritative)
        assertTrue(
            MediaStoreSyncPolicy.plan(
                captured, authoritativeCommit.tokens, hasSuccessfulFullSnapshot = true, MediaAccessScope.FULL
            ).canSkipQuery
        )
    }
    @Test fun baselineEqualityIncludesVersionAndGeneration() {
        assertTrue(MediaStoreSyncPolicy.sameBaseline(listOf(token()), listOf(token())))
        assertFalse(MediaStoreSyncPolicy.sameBaseline(listOf(token()), listOf(token(generation = 11L))))
        assertFalse(MediaStoreSyncPolicy.sameBaseline(listOf(token()), listOf(token(version = "v2"))))
        assertFalse(MediaStoreSyncPolicy.sameBaseline(null, listOf(token())))
        assertFalse(MediaStoreSyncPolicy.sameBaseline(listOf(token()), null))
    }

}
