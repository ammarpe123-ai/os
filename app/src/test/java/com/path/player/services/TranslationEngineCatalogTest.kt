package com.path.player.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationEngineCatalogTest {

    @Test
    fun `only the integrated ML Kit engine is selectable`() {
        assertEquals(listOf(TranslationEngineCatalog.MLKIT_ID), TranslationEngineCatalog.selectable().map { it.id })
    }

    @Test
    fun `NLLB is recorded with its non-commercial licence and real checkpoint size`() {
        val nllb = TranslationEngineCatalog.find(TranslationEngineCatalog.NLLB_ID)!!
        assertEquals(TranslationEngineAvailability.LICENSE_BLOCKED, nllb.availability)
        assertEquals("cc-by-nc-4.0", nllb.license)
        assertEquals(2_460_457_927L, nllb.artifactBytes)
        assertEquals(true, nllb.supportsPersianEnglish)
    }

    @Test
    fun `M2M100 is a candidate with a permissive licence but no install path`() {
        val m2m = TranslationEngineCatalog.find(TranslationEngineCatalog.M2M100_ID)!!
        assertEquals(TranslationEngineAvailability.OPTIONAL_DOWNLOAD_NOT_INTEGRATED, m2m.availability)
        assertEquals("mit", m2m.license)
        assertEquals(1_935_796_948L, m2m.artifactBytes)
        assertEquals(true, m2m.supportsPersianEnglish)
    }

    @Test
    fun `OPUS-MT is unverified rather than silently assumed`() {
        val opus = TranslationEngineCatalog.find(TranslationEngineCatalog.OPUS_MT_ID)!!
        assertEquals(TranslationEngineAvailability.UNVERIFIED, opus.availability)
        assertNull(opus.license)
        assertNull(opus.artifactBytes)
        assertNull(opus.supportsPersianEnglish)
        assertFalse(TranslationEngineCatalog.selectable().any { it.id == opus.id })
    }

    @Test
    fun `every candidate has an HTTPS source and an honest note`() {
        TranslationEngineCatalog.all.forEach { spec ->
            assertTrue(spec.sourceUrl.startsWith("https://"))
            assertTrue(spec.notes.isNotBlank())
            if (spec.availability != TranslationEngineAvailability.READY) {
                assertTrue(spec.id != TranslationEngineCatalog.MLKIT_ID)
            }
        }
    }
}
