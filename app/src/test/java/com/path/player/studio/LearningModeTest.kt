package com.path.player.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningModeTest {

    private fun transcript(vararg texts: String): VideoTranscript {
        val cues = texts.mapIndexed { index, text ->
            TranscriptCue(index * 3_000L, index * 3_000L + 2_800L, text)
        }
        return VideoTranscript(
            mediaUri = "content://test/video",
            languageTag = "fa",
            cues = cues,
            source = TranscriptSource.IMPORTED,
            updatedAtMs = 1_700_000_000_000L
        )
    }

    @Test
    fun `builds deterministic flashcards with cloze prompts`() {
        val deck = LearningMode.build(
            transcript(
                "فتوسنتز فرایندی است که گیاهان نور خورشید را جذب می‌کنند",
                "کلروفیل رنگدانهٔ سبز گیاه است",
                "اکسیژن محصول فتوسنتز است"
            )
        )
        assertTrue(deck.flashcards.isNotEmpty())
        deck.flashcards.forEach { card ->
            assertTrue(card.prompt.contains("____"))
            assertTrue(card.answer.isNotBlank())
            assertTrue(card.prompt != card.answer)
        }
        assertEquals(deck, LearningMode.build(
            transcript(
                "فتوسنتز فرایندی است که گیاهان نور خورشید را جذب می‌کنند",
                "کلروفیل رنگدانهٔ سبز گیاه است",
                "اکسیژن محصول فتوسنتز است"
            )
        ))
    }

    @Test
    fun `quiz questions contain the correct option`() {
        val deck = LearningMode.build(
            transcript(
                "فتوسنتز فرایندی است که گیاهان نور خورشید را جذب می‌کنند",
                "کلروفیل رنگدانهٔ سبز گیاه است",
                "اکسیژن محصول فتوسنتز است",
                "ریشه آب را از خاک می‌گیرد"
            )
        )
        assertTrue(deck.quiz.isNotEmpty())
        deck.quiz.forEach { question ->
            assertTrue(question.options.size >= 2)
            assertTrue(question.correctIndex in question.options.indices)
            assertTrue(question.options[question.correctIndex].isNotBlank())
        }
    }

    @Test
    fun `empty transcript produces an empty deck`() {
        val deck = LearningMode.build(transcript())
        assertTrue(deck.isEmpty)
        assertTrue(deck.summary.isNotBlank())
    }

    @Test
    fun `respects the flashcard limit`() {
        val deck = LearningMode.build(
            transcript(
                "کهکشان راه شیری ستاره‌های بسیاری دارد",
                "سیاهچاله جرم بسیار سنگینی دارد",
                "تلسکوپ تصویر کهکشان را ثبت می‌کند",
                "فضانورد در ایستگاه فضایی کار می‌کند"
            ),
            maxItems = 2
        )
        assertTrue(deck.flashcards.size <= 2)
        assertTrue(deck.quiz.size <= LearningMode.MAX_QUIZ)
    }

    @Test
    fun `summary states that content is extracted from subtitles`() {
        val deck = LearningMode.build(transcript("زمین سیارهٔ سوم منظومهٔ شمسی است"))
        assertTrue(deck.summary.contains("زیرنویس") || deck.summary.contains("دیالوگ"))
    }
}
