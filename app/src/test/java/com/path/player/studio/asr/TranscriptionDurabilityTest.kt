package com.path.player.studio.asr

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class TranscriptionDurabilityTest {

    @Test
    fun `the checkpoint is cleared only after the transcript is saved`() {
        val order = mutableListOf<String>()
        runBlocking {
            TranscriptionDurability.saveTranscriptThenClearCheckpoint(
                saveTranscript = { order += "save" },
                clearCheckpoint = { order += "clear" }
            )
        }
        assertEquals(listOf("save", "clear"), order)
    }

    @Test
    fun `a failed transcript save keeps the checkpoint for retry`() {
        var cleared = false
        var thrown = false
        try {
            runBlocking {
                TranscriptionDurability.saveTranscriptThenClearCheckpoint(
                    saveTranscript = { throw IOException("disk full") },
                    clearCheckpoint = { cleared = true }
                )
            }
        } catch (expected: IOException) {
            thrown = true
        }
        assertTrue("the save failure must propagate", thrown)
        assertFalse("the checkpoint must survive a failed transcript save", cleared)
    }
}
