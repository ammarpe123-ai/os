package com.path.player.services

import com.path.player.subtitles.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets

/** Calls only the OS-owned backend; translation provider credentials never enter the APK. */
class OsTranslationProvider(
    baseUrl: String,
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) : SubtitleTranslationProvider {
    private val endpoint = normalizeBaseUrl(baseUrl) + "/v1/translate"

    override val id: String = PROVIDER_ID

    override val displayName: String = "سرور شخصی OS"

    override val capabilities: TranslationCapabilities = CAPABILITIES

    override suspend fun translate(request: TranslationRequest): List<TranslatedCue> =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("source_language", request.sourceLanguageTag)
                .put("target_language", request.targetLanguageTag)
                .put("cues", JSONArray().apply {
                    request.cues.forEach { cue ->
                        put(JSONObject()
                            .put("start_ms", cue.startMs)
                            .put("end_ms", cue.endMs)
                            .put("text", cue.text))
                    }
                })
                .toString()
                .toByteArray(StandardCharsets.UTF_8)
            require(payload.size <= MAX_REQUEST_BYTES) { "بستهٔ ترجمه بیش از اندازه بزرگ است." }

            val connection = connectionFactory(URL(endpoint))
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("Accept", "application/json")
                connection.setFixedLengthStreamingMode(payload.size)
                connection.outputStream.use { it.write(payload) }

                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val responseBytes = stream?.use { readBounded(it, MAX_RESPONSE_BYTES) } ?: ByteArray(0)
                if (status !in 200..299) {
                    val message = runCatching { JSONObject(responseBytes.toString(StandardCharsets.UTF_8)).optString("error") }.getOrNull()
                    throw IOException(message?.takeIf { it.isNotBlank() } ?: "سرویس ترجمه پاسخ HTTP $status برگرداند.")
                }
                parseResponse(responseBytes.toString(StandardCharsets.UTF_8), request.cues)
            } finally {
                connection.disconnect()
            }
        }

    companion object {
        const val PROVIDER_ID = "os-server"

        val CAPABILITIES: TranslationCapabilities = TranslationCapabilities(
            providerId = PROVIDER_ID,
            displayName = "سرور شخصی OS",
            offlineAfterDownload = false,
            requiresNetworkForFirstUse = true,
            requiresNetworkAlways = true,
            contextWindowCues = 1,
            supportsGlossaryVerification = true,
            modelDownloadBytes = null,
            notes = "متن زیرنویس به سرور HTTPS شخصی خودت فرستاده می‌شود؛ کلید سرویس داخل برنامه نیست و " +
                "آدرس باید HTTPS معتبر باشد (HTTP فقط برای localhost). این API یک دیالوگ در هر درخواست " +
                "می‌گیرد، بنابراین زمینهٔ چنددیالوگی ندارد."
        )

        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MAX_REQUEST_BYTES = 256 * 1024
        private const val MAX_RESPONSE_BYTES = 512 * 1024

        fun normalizeBaseUrl(value: String): String {
            val trimmed = value.trim().trimEnd('/')
            require(trimmed.isNotBlank()) { "آدرس سرور OS را وارد کن." }
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            require((scheme == "https" || (scheme == "http" && host in setOf("localhost", "127.0.0.1", "10.0.2.2"))) &&
                !host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null &&
                uri.path.orEmpty().isNotBlank().not()) {
                "آدرس سرور ترجمه باید HTTPS معتبر باشد."
            }
            return trimmed
        }

        internal fun parseResponse(json: String, source: List<SubtitleCue>): List<TranslatedCue> {
            val root = JSONObject(json)
            val rows = root.optJSONArray("cues") ?: throw IOException("پاسخ سرویس ترجمه ساختار معتبری ندارد.")
            if (rows.length() != source.size) throw IOException("سرویس ترجمه تعداد دیالوگ‌ها را تغییر داده است.")
            return source.mapIndexed { index, cue ->
                val row = rows.optJSONObject(index) ?: throw IOException("یکی از دیالوگ‌های ترجمه‌شده نامعتبر است.")
                val start = row.optLong("start_ms", Long.MIN_VALUE)
                val end = row.optLong("end_ms", Long.MIN_VALUE)
                val translated = row.optString("text")
                if (start != cue.startMs || end != cue.endMs || translated.isBlank()) {
                    throw IOException("پاسخ ترجمه زمان‌بندی یا متن معتبری ندارد.")
                }
                TranslatedCue(start, end, translated)
            }
        }

        private fun readBounded(input: java.io.InputStream, maxBytes: Int): ByteArray {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > maxBytes) throw IOException("پاسخ سرویس ترجمه بیش از اندازه بزرگ است.")
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }
    }
}
