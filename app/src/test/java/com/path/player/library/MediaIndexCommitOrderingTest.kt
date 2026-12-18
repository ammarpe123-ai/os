package com.path.player.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MediaIndexCommitOrderingTest {

    private class FakeBoundary {
        var stored = 0L
            private set
        var rows = "initial"

        @Synchronized
        fun commit(generation: Long, value: String): Boolean {
            if (!MediaIndexCommitOrdering.shouldApply(generation, stored)) return false
            stored = generation
            rows = value
            return true
        }
    }

    @Test
    fun `an older generation cannot overwrite a newer one`() {
        val boundary = FakeBoundary()
        assertTrue(boundary.commit(2L, "new"))
        assertFalse(boundary.commit(1L, "old"))
        assertEquals("new", boundary.rows)
        assertEquals(2L, boundary.stored)
    }

    @Test
    fun `the same generation cannot be applied twice`() {
        val boundary = FakeBoundary()
        assertTrue(boundary.commit(5L, "first"))
        assertFalse(boundary.commit(5L, "second"))
        assertEquals("first", boundary.rows)
    }

    @Test
    fun `concurrent commits leave the highest generation and never regress`() {
        val boundary = FakeBoundary()
        val start = CountDownLatch(1)
        val done = CountDownLatch(2)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val newer = executor.submit {
                start.await()
                boundary.commit(20L, "newer")
                done.countDown()
            }
            val older = executor.submit {
                start.await()
                boundary.commit(10L, "older")
                done.countDown()
            }
            start.countDown()
            assertTrue(done.await(5, TimeUnit.SECONDS))
            newer.get()
            older.get()
        } finally {
            executor.shutdownNow()
        }
        assertEquals(20L, boundary.stored)
        assertEquals("newer", boundary.rows)
    }
    @Test
    fun `an allocated generation can still be committed by its own scan`() {
        var allocated = 0L
        var committed = 0L
        fun begin(): Long = MediaIndexCommitOrdering.nextGeneration(allocated, committed)
            .also { allocated = it }
        fun commit(generation: Long): Boolean {
            if (!MediaIndexCommitOrdering.shouldApply(generation, committed)) return false
            committed = generation
            return true
        }

        val first = begin()
        assertTrue(commit(first))
        val second = begin()
        assertFalse(commit(first))
        assertTrue(commit(second))
        assertEquals(second, committed)
    }

}
