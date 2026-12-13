package com.path.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaIntentUriPolicyTest {
    @Test
    fun acceptsLocalAndDirectHttpMediaSchemesCaseInsensitively() {
        listOf("content", "file", "http", "https", "HTTP", "Https").forEach { scheme ->
            assertTrue("$scheme should be accepted", MediaIntentUriPolicy.acceptsScheme(scheme))
        }
    }

    @Test
    fun rejectsNonMediaAndMissingSchemes() {
        listOf(null, "", "ftp", "javascript", "data", "intent", "mailto").forEach { scheme ->
            assertFalse("$scheme should be rejected", MediaIntentUriPolicy.acceptsScheme(scheme))
        }
    }
}
