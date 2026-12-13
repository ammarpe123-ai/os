package com.path.player.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SubtitleGatewayClientTest {
    @Test
    fun acceptsHttpsAndRemovesTrailingSlash() {
        assertEquals(
            "https://subtitles.example.org",
            SubtitleGatewayClient.normalizeBaseUrl("  https://subtitles.example.org/// ".trimEnd('/').trim())
        )
    }

    @Test
    fun allowsOnlyLoopbackHttpForLocalDevelopment() {
        assertEquals("http://127.0.0.1:8787", SubtitleGatewayClient.normalizeBaseUrl("http://127.0.0.1:8787"))
        assertThrows(IllegalArgumentException::class.java) {
            SubtitleGatewayClient.normalizeBaseUrl("http://subtitles.example.org")
        }
    }

    @Test
    fun rejectsCredentialsQueryAndFragment() {
        listOf(
            "https://user:pass@subtitles.example.org",
            "https://subtitles.example.org?token=secret",
            "https://subtitles.example.org#fragment",
            "file:///tmp/subtitles"
        ).forEach { candidate ->
            assertThrows(IllegalArgumentException::class.java) {
                SubtitleGatewayClient.normalizeBaseUrl(candidate)
            }
        }
    }
    @Test
    fun parsesSearchResultsAndSkipsInvalidFileIds() {
        val json = """{"results":[
            {"id":"sub-1","fileId":42,"fileName":"movie.fa.srt","language":"fa","title":"Movie","year":2024,"downloads":120,"trustedUploader":true,"aiTranslated":false},
            {"id":"bad","fileId":0,"fileName":"bad.srt"}
        ]}"""
        val results = SubtitleGatewayClient.parseSearchResponse(json)
        assertEquals(1, results.size)
        assertEquals(42L, results.single().fileId)
        assertEquals("fa", results.single().language)
        assertEquals(true, results.single().trustedUploader)
    }

    @Test
    fun acceptsValidSrtAndRejectsHtmlOrMalformedPayloads() {
        val valid = "1\n00:00:01,000 --> 00:00:02,000\nHello\n".toByteArray(Charsets.UTF_8)
        SubtitleGatewayClient.validateSrtPayload(valid)

        listOf("<html>error</html>", """{"error":"not found"}""", "just plain text")
            .forEach { invalid ->
                assertThrows(IllegalArgumentException::class.java) {
                    SubtitleGatewayClient.validateSrtPayload(invalid.toByteArray(Charsets.UTF_8))
                }
            }
    }

}
