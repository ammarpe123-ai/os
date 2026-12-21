package com.path.player.studio.asr

import com.path.player.studio.InstalledLocalModel
import com.path.player.studio.LocalAiStatus
import com.path.player.studio.LocalModelCatalog
import com.path.player.studio.LocalModelFormat
import com.path.player.studio.LocalModelKind
import com.path.player.studio.TranscriptionRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class AsrCoreTest {

    @Test
    fun `overlapping word is clamped instead of discarded`() {
        val words = mutableListOf(AsrWord("سلام", 0L, 500L))
        val added = AsrWordTimeline.append(words, AsrWord("دنیا", 400L, 900L), 0L, 100)

        assertTrue(added)
        assertEquals(2, words.size)
        assertEquals(500L, words[1].startMs)
        assertEquals(900L, words[1].endMs)
    }

    @Test
    fun `fully covered duplicate is skipped`() {
        val words = mutableListOf(AsrWord("سلام", 0L, 500L))
        assertFalse(AsrWordTimeline.append(words, AsrWord("سلام", 100L, 400L), 0L, 100))
        assertEquals(1, words.size)
    }

    @Test
    fun `fully covered distinct word receives a bounded duration`() {
        val words = mutableListOf(AsrWord("سلام", 0L, 500L))
        assertTrue(AsrWordTimeline.append(words, AsrWord("دنیا", 100L, 400L), 0L, 100))
        assertEquals(500L, words[1].startMs)
        assertEquals(500L + AsrWordTimeline.MIN_WORD_DURATION_MS, words[1].endMs)
    }

    @Test
    fun `resume offset is applied before overlap normalization`() {
        val words = mutableListOf(AsrWord("یک", 0L, 1_000L))
        assertTrue(AsrWordTimeline.append(words, AsrWord("دو", 100L, 300L), 950L, 100))
        assertEquals(1_050L, words[1].startMs)
        assertEquals(1_250L, words[1].endMs)
    }


    @Test
    fun `resume overlap dedupes every re-recognized word not just the last`() {
        val words = mutableListOf(
            AsrWord("hello", 0L, 500L),
            AsrWord("world", 500L, 1_000L)
        )

        assertFalse(AsrWordTimeline.append(words, AsrWord("hello", 0L, 500L), 0L, 100))
        assertFalse(AsrWordTimeline.append(words, AsrWord("world", 500L, 1_000L), 0L, 100))
        assertTrue(AsrWordTimeline.append(words, AsrWord("again", 1_000L, 1_400L), 0L, 100))

        assertEquals(listOf("hello", "world", "again"), words.map { it.text })
    }

    @Test
    fun `legitimate adjacent repeat is preserved`() {
        val words = mutableListOf(AsrWord("hello", 0L, 500L))

        assertTrue(AsrWordTimeline.append(words, AsrWord("hello", 500L, 900L), 0L, 100))

        assertEquals(listOf("hello", "hello"), words.map { it.text })
        assertEquals(500L, words[1].startMs)
    }

    @Test
    fun `fully covered duplicate of an earlier word is skipped`() {
        val words = mutableListOf(
            AsrWord("one", 0L, 300L),
            AsrWord("two", 300L, 700L)
        )

        assertFalse(AsrWordTimeline.append(words, AsrWord("one", 0L, 300L), 0L, 100))
        assertEquals(2, words.size)
    }

    @Test
    fun `vosk result parser keeps timed words and drops unknown tokens`() {
        val json = """
            {"result":[
              {"word":"hello","start":0.0,"end":0.5,"conf":0.9},
              {"word":"[unk]","start":0.5,"end":0.6,"conf":1.0},
              {"word":"world","start":0.6,"end":1.0,"conf":0.8}
            ],"text":"hello world"}
        """.trimIndent()

        val words = VoskResultParser.parse(json)

        assertEquals(2, words.size)
        assertEquals("hello", words[0].text)
        assertEquals(0L, words[0].startMs)
        assertEquals(500L, words[0].endMs)
        assertEquals("world", words[1].text)
        assertEquals(1_000L, words[1].endMs)
    }

    @Test
    fun `vosk result parser leaves missing confidence unknown`() {
        val words = VoskResultParser.parse(
            """{"result":[{"word":"hello","start":0.0,"end":0.5}]}"""
        )
        assertNull(words.single().confidence)
    }

    @Test
    fun `vosk result parser tolerates malformed payloads`() {
        assertTrue(VoskResultParser.parse("").isEmpty())
        assertTrue(VoskResultParser.parse("not json").isEmpty())
        assertTrue(VoskResultParser.parse("""{"text":"no words"}""").isEmpty())
    }

    @Test
    fun `cue builder splits on pause and sentence punctuation`() {
        val pause = AsrCueBuilder.build(
            listOf(
                AsrWord("hello", 0, 400),
                AsrWord("world", 500, 900),
                AsrWord("again", 3_000, 3_500)
            )
        )
        assertEquals(2, pause.size)
        assertEquals("hello world", pause[0].text)
        assertEquals(0L, pause[0].startMs)
        assertEquals(900L, pause[0].endMs)
        assertEquals("again", pause[1].text)

        val sentence = AsrCueBuilder.build(
            listOf(
                AsrWord("Hi.", 0, 300),
                AsrWord("there", 400, 700)
            )
        )
        assertEquals(2, sentence.size)
        assertEquals("Hi.", sentence[0].text)
        assertEquals("there", sentence[1].text)
    }

    @Test
    fun `cue builder enforces duration and character limits`() {
        val words = (0 until 20).map { index ->
            AsrWord("word$index", index * 500L, index * 500L + 400L)
        }
        val byDuration = AsrCueBuilder.build(words, maxCueDurationMs = 2_000L)
        assertTrue(byDuration.size >= 4)
        assertTrue(byDuration.all { it.endMs - it.startMs <= 2_400L })

        val byCharacters = AsrCueBuilder.build(words, maxCueCharacters = 20)
        assertTrue(byCharacters.size > 1)
        assertTrue(byCharacters.all { it.text.length <= 20 })
    }

    @Test
    fun `cue builder returns no cues for empty input and rejects bad bounds`() {
        assertTrue(AsrCueBuilder.build(emptyList()).isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            AsrCueBuilder.build(listOf(AsrWord("a", 0, 100)), maxGapMs = 5)
        }
    }

    @Test
    fun `pcm codec downmixes stereo 16 bit`() {
        val buffer = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(32_767)
        buffer.putShort(0)
        buffer.putShort(0)
        buffer.putShort(32_767)
        buffer.flip()
        val output = FloatArray(2)

        val frames = PcmCodec.readMono(buffer, PcmEncoding.PCM_16BIT, 2, output)

        assertEquals(2, frames)
        assertEquals(0.5f, output[0], 0.01f)
        assertEquals(0.5f, output[1], 0.01f)
    }

    @Test
    fun `5_1 downmix keeps the centre dialogue channel above an equal average`() {
        val buffer = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(0)
        buffer.putShort(0)
        buffer.putShort(32_767)
        buffer.putShort(0)
        buffer.putShort(0)
        buffer.putShort(0)
        buffer.flip()
        val output = FloatArray(1)

        assertEquals(1, PcmCodec.readMono(buffer, PcmEncoding.PCM_16BIT, 6, output))
        assertEquals(0.269f, output[0], 0.01f)
        assertTrue(output[0] > 0.5f / 6f)
    }

    @Test
    fun `channel mask marks the centre channel`() {
        val weights = PcmDownmix.weights(
            channels = 6,
            channelMask = 0x4 or 0x8 or 0x10 or 0x20 or 0x40 or 0x80
        )
        assertTrue(weights[2] > weights[0])
        assertTrue(weights[3] < weights[0])
    }

    @Test
    fun `audio track selector prefers explicit choice then language then default`() {
        val tracks = listOf(
            AudioTrackCandidate(1, "audio/aac", "eng", false, 2),
            AudioTrackCandidate(2, "audio/aac", "fas", true, 6),
            AudioTrackCandidate(3, "audio/opus", "deu", false, 2)
        )
        assertEquals(3, AudioTrackSelector.select(tracks, preferredTrackIndex = 3)?.index)
        assertEquals(2, AudioTrackSelector.select(tracks, preferredLanguageTag = "fa-IR")?.index)
        assertEquals(2, AudioTrackSelector.select(tracks)?.index)
        assertEquals(1, AudioTrackSelector.select(tracks.take(1))?.index)
    }

    @Test
    fun `audio track selector honors an autoselect false flag`() {
        val tracks = listOf(
            AudioTrackCandidate(1, "audio/aac", "eng", false, 2, isAutoselect = false),
            AudioTrackCandidate(2, "audio/aac", "eng", false, 2)
        )
        assertEquals(2, AudioTrackSelector.select(tracks)?.index)
    }

    @Test
    fun `pcm codec handles float and 8 bit encodings`() {
        val floatBuffer = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        floatBuffer.putFloat(0.25f)
        floatBuffer.putFloat(-0.25f)
        floatBuffer.flip()
        val floatOut = FloatArray(2)
        assertEquals(2, PcmCodec.readMono(floatBuffer, PcmEncoding.PCM_FLOAT, 1, floatOut))
        assertEquals(0.25f, floatOut[0], 0.001f)
        assertEquals(-0.25f, floatOut[1], 0.001f)

        val byteBuffer = ByteBuffer.wrap(byteArrayOf(0, 255.toByte()))
        val byteOut = FloatArray(2)
        assertEquals(2, PcmCodec.readMono(byteBuffer, PcmEncoding.PCM_8BIT, 1, byteOut))
        assertEquals(-1f, byteOut[0], 0.02f)
        assertEquals(0.99f, byteOut[1], 0.02f)
    }

    @Test
    fun `resampler converts 48k speech to about 16k samples`() {
        val sourceRate = 48_000
        val seconds = 0.5
        val total = (sourceRate * seconds).toInt()
        val input = FloatArray(total) { index ->
            (0.5 * sin(2.0 * PI * 440.0 * index / sourceRate)).toFloat()
        }
        val resampler = StreamingMonoResampler(sourceRate, 16_000)
        val output = ArrayList<Short>()
        var offset = 0
        while (offset < total) {
            val count = minOf(1_000, total - offset)
            output.addAll(resampler.process(input.copyOfRange(offset, offset + count), count).toList())
            offset += count
        }

        assertTrue("output size was ${output.size}", kotlin.math.abs(output.size - 8_000) <= 120)
        val peak = output.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("peak was $peak", peak > 10_000)
    }

    @Test
    fun `resampler preserves 16k sample count`() {
        val input = FloatArray(4_000) { index -> if (index % 2 == 0) 0.5f else -0.5f }
        val resampler = StreamingMonoResampler(16_000, 16_000)
        val output = ArrayList<Short>()
        var offset = 0
        while (offset < input.size) {
            val count = minOf(1_000, input.size - offset)
            output.addAll(resampler.process(input.copyOfRange(offset, offset + count), count).toList())
            offset += count
        }
        assertTrue("output size was ${output.size}", kotlin.math.abs(output.size - 4_000) <= 5)
    }

    @Test
    fun `checkpoint store round trips words and rejects a different model`() {
        val directory = createTempDir("os-checkpoint")
        try {
            val store = TranscriptionCheckpointStore(directory)
            val checkpoint = TranscriptionCheckpoint(
                mediaUri = "content://video/1",
                modelId = "vosk-small-fa-0.42",
                languageTag = "fa-IR",
                words = listOf(
                    AsrWord("سلام", 0, 500, 0.9f),
                    AsrWord("دنیا", 600, 1_100, 0.8f)
                ),
                updatedAtMs = 42L
            )

            assertTrue(store.save(checkpoint))
            assertTrue(store.exists("content://video/1", "vosk-small-fa-0.42"))
            val loaded = store.load("content://video/1", "vosk-small-fa-0.42")
            assertNotNull(loaded)
            assertEquals("fa-IR", loaded!!.languageTag)
            assertEquals(2, loaded.words.size)
            assertEquals("دنیا", loaded.words[1].text)
            assertEquals(0L, loaded.resumeFromMs)

            assertNull(store.load("content://video/1", "other-model"))
            assertTrue(store.delete("content://video/1", "vosk-small-fa-0.42"))
            assertFalse(store.exists("content://video/1", "vosk-small-fa-0.42"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `checkpoint keeps missing confidence unknown`() {
        val directory = createTempDir("os-checkpoint-null-conf")
        try {
            val store = TranscriptionCheckpointStore(directory)
            val checkpoint = TranscriptionCheckpoint(
                mediaUri = "content://video/2",
                modelId = "vosk-small-fa-0.42",
                languageTag = "fa-IR",
                words = listOf(AsrWord("سلام", 0, 500)),
                updatedAtMs = 43L
            )

            assertTrue(store.save(checkpoint))
            assertNull(store.load("content://video/2", "vosk-small-fa-0.42")!!.words.single().confidence)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `resume position leaves a small overlap before the last word`() {
        val checkpoint = TranscriptionCheckpoint(
            mediaUri = "u",
            modelId = "m",
            languageTag = null,
            words = listOf(AsrWord("a", 0, 10_000)),
            updatedAtMs = 0
        )
        assertEquals(8_500L, checkpoint.resumeFromMs)
    }

    @Test
    fun `catalog readiness reflects real vosk compatibility`() {
        val vosk = InstalledLocalModel(
            id = "vosk-small-fa-0.42",
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = "Vosk",
            fileName = "vosk-small-fa-0.42-1/vosk-model-small-fa-0.42",
            sizeBytes = 100L,
            sha256 = "b".repeat(64),
            importedAtMs = 1L,
            format = LocalModelFormat.VOSK_DIRECTORY,
            languageTag = "fa-IR"
        )
        val ggml = InstalledLocalModel(
            id = "whisper-cpp-tiny",
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = "Whisper",
            fileName = "ggml-tiny.bin",
            sizeBytes = 100L,
            sha256 = "c".repeat(64),
            importedAtMs = 1L
        )

        assertEquals(
            LocalAiStatus.READY,
            LocalModelCatalog.readiness(LocalModelKind.SPEECH_TO_TEXT, listOf(vosk), true).status
        )
        assertEquals(
            LocalAiStatus.RUNTIME_MISSING,
            LocalModelCatalog.readiness(LocalModelKind.SPEECH_TO_TEXT, listOf(vosk), false).status
        )
        assertEquals(
            LocalAiStatus.UNSUPPORTED,
            LocalModelCatalog.readiness(LocalModelKind.SPEECH_TO_TEXT, listOf(ggml), true).status
        )
        assertEquals(1, LocalModelCatalog.compatibleModels(LocalModelKind.SPEECH_TO_TEXT, listOf(vosk, ggml)).size)
    }

    @Test
    fun `transcription request validates resume state`() {
        assertThrows(IllegalArgumentException::class.java) {
            TranscriptionRequest(
                mediaUri = "u",
                resumeWords = listOf(AsrWord("b", 2_000, 2_500), AsrWord("a", 1_000, 1_500))
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            TranscriptionRequest(mediaUri = "u", resumeFromMs = -1L)
        }
    }

    private fun createTempDir(prefix: String): File {
        val directory = File.createTempFile(prefix, "")
        directory.delete()
        directory.mkdirs()
        return directory
    }
    @Test
    fun `shifted re-emission with the same word is deduplicated`() {
        val words = mutableListOf(AsrWord("hello", 500L, 1_000L))

        assertFalse(AsrWordTimeline.append(words, AsrWord("hello", 450L, 950L), 0L, 100))

        assertEquals(1, words.size)
    }

    @Test
    fun `overlap longer than the old scan window is still deduplicated`() {
        val words = mutableListOf<AsrWord>()
        repeat(300) { index ->
            words += AsrWord("word$index", index * 100L, index * 100L + 90L)
        }

        repeat(300) { index ->
            assertFalse(AsrWordTimeline.append(words, AsrWord("word$index", index * 100L, index * 100L + 90L), 0L, 1_000))
        }

        assertEquals(300, words.size)
    }

}
