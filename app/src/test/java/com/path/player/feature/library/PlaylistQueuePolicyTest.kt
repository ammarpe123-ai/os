package com.path.player.feature.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistQueuePolicyTest {
    @Test
    fun playableUrisPreservesOrderAndDropsUnavailableOrDuplicateEntries() {
        assertEquals(
            listOf("content://one", "content://two"),
            PlaylistQueuePolicy.playableUris(
                listOf(
                    "content://one" to true,
                    "content://missing" to false,
                    "content://two" to true,
                    "content://one" to true,
                    "" to true
                )
            )
        )
    }

    @Test
    fun queueIsBoundedToOneHundredItems() {
        val entries = (0..150).map { "content://video/$it" }
        assertEquals(100, PlaylistQueuePolicy.boundedQueue(entries).size)
        assertEquals(entries.take(100), PlaylistQueuePolicy.boundedQueue(entries))
    }

    @Test
    fun buildQueueKeepsPrimaryFirstAndDropsDuplicatesAndBlanks() {
        assertEquals(
            listOf("content://primary", "content://next", "content://last"),
            PlaylistQueuePolicy.buildQueue(
                "content://primary",
                listOf("", "content://next", "content://primary", "content://last", "content://next")
            )
        )
    }

    @Test
    fun buildQueueBoundsTheCombinedQueue() {
        val queued = (0..150).map { "content://video/$it" }
        val queue = PlaylistQueuePolicy.buildQueue("content://primary", queued)
        assertEquals(PlaylistQueuePolicy.MAX_QUEUE_ITEMS, queue.size)
        assertEquals("content://primary", queue.first())
    }

    @Test
    fun queueLimitNoticeAppearsOnlyWhenRequestedQueueExceedsCapacity() {
        assertEquals(false, PlaylistQueuePolicy.requiresLimitNotice(0))
        assertEquals(false, PlaylistQueuePolicy.requiresLimitNotice(99))
        assertEquals(false, PlaylistQueuePolicy.requiresLimitNotice(100))
        assertEquals(true, PlaylistQueuePolicy.requiresLimitNotice(101))
    }

    @Test
    fun initialIndexUsesRequestedItemOrFallsBackToFirst() {
        val queue = listOf("one", "two", "three")
        assertEquals(1, PlaylistQueuePolicy.initialIndex(queue, "two"))
        assertEquals(0, PlaylistQueuePolicy.initialIndex(queue, "missing"))
        assertEquals(0, PlaylistQueuePolicy.initialIndex(queue, null))
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyQueueCannotStart() {
        PlaylistQueuePolicy.initialIndex(emptyList(), null)
    }

    @Test
    fun navigationStopsAtQueueBoundaries() {
        assertEquals(1, PlaylistQueuePolicy.nextIndex(0, 3))
        assertEquals(2, PlaylistQueuePolicy.nextIndex(1, 3))
        assertNull(PlaylistQueuePolicy.nextIndex(2, 3))
        assertEquals(1, PlaylistQueuePolicy.previousIndex(2, 3))
        assertEquals(0, PlaylistQueuePolicy.previousIndex(1, 3))
        assertNull(PlaylistQueuePolicy.previousIndex(0, 3))
    }

    @Test
    fun invalidIndexesNeverProduceNavigationTargets() {
        assertNull(PlaylistQueuePolicy.nextIndex(-1, 2))
        assertNull(PlaylistQueuePolicy.nextIndex(2, 2))
        assertNull(PlaylistQueuePolicy.previousIndex(-1, 2))
        assertNull(PlaylistQueuePolicy.previousIndex(2, 2))
        assertNull(PlaylistQueuePolicy.nextIndex(0, 0))
    }
}
