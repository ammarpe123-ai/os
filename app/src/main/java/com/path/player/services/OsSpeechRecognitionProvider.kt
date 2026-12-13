package com.path.player.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.UUID

/** Secure client for the OS timestamped transcription endpoint. */
class OsSpeechRecognitionProvider(
    baseUrl: String,
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) : SpeechRecognitionProvider {
    private val endpoint = normalizeBaseUrl(baseUrl) + "/v1/transcribe"

    override suspend fun transcribe(request: SpeechRecognitionRequest): List<TranslatedCue> = withContext(Dispatchers.IO) {
        val audioBytes = request.audioBytes
        require(audioBytes.isNotEmpty() && audioBytes.size <= MAX_AUDIO_BYTES) {
            "حجم فایل صوتی باید کمتر از ۲۰ مگابایت باشد."
        }
        val mime = request.mimeType.substringBefore(';').trim().lowercase()
        require(mime in ALLOWED_MIME_TYPES) { "فرمت صوتی پشتیبانی نمی‌شود." }
        val language = request.languageTag?.trim().orEmpty()
        require(language.isEmpty() || LANGUAGE_PATTERN.matches(language)) { "کد زبان معتبر نیست." }

        val boundary = "OSBoundary" + UUID.randomUUID().toString().replace("-", "")
        val safeName = request.fileName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_").take(100).ifBlank { "audio.bin" }
        val prefix = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Disposition: form-data; name=\"file\"; filename=\"").append(safeName).append("\"\r\n")
            append("Content-Type: ").append(mime).append("\r\n\r\n")
        }.toByteArray(StandardCharsets.UTF_8)
        val suffix = "\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8)
        val totalLength = prefix.size.toLong() + audioBytes.size + suffix.size
        val connection = connectionFactory(URL(endpoint))
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            connection.setRequestProperty("Accept", "application/json")
            if (language.isNotEmpty()) connection.setRequestProperty("X-OS-Language", language)
            connection.setFixedLengthStreamingMode(totalLength)
            DataOutputStream(connection.outputStream).use { output ->
                output.write(prefix)
                output.write(audioBytes)
                output.write(suffix)
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.use { readBounded(it, MAX_RESPONSE_BYTES) } ?: ByteArray(0)
            if (status !in 200..299) {
                val message = runCatching { JSONObject(response.toString(StandardCharsets.UTF_8)).optString("error") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "سرویس تشخیص گفتار پاسخ HTTP $status برگرداند.")
            }
            parseResponse(response.toString(StandardCharsets.UTF_8))
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val MAX_AUDIO_BYTES = 20 * 1024 * 1024
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 190_000
        private val ALLOWED_MIME_TYPES = setOf(
            "audio/mpeg", "audio/mp3", "audio/mp4", "audio/m4a", "audio/aac",
            "audio/wav", "audio/x-wav", "audio/ogg", "audio/webm", "audio/flac",
            "video/mp4", "application/octet-stream"
        )
        private val LANGUAGE_PATTERN = Regex("[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*")

        fun normalizeBaseUrl(value: String): String {
            val trimmed = value.trim().trimEnd('/')
            require(trimmed.isNotBlank()) { "آدرس سرور OS را وارد کن." }
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            require((scheme == "https" || (scheme == "http" && host in setOf("localhost", "127.0.0.1", "10.0.2.2"))) &&
                !host.isNullOrBlank() && uri.userInfo == null && uri.query == null && uri.fragment == null &&
                uri.path.orEmpty().isBlank()) {
                "آدرس سرور تشخیص گفتار باید HTTPS معتبر باشد."
            }
            return trimmed
        }

        internal fun parseResponse(json: String): List<TranslatedCue> {
            val root = JSONObject(json)
            val rows = root.optJSONArray("cues") ?: throw IOException("پاسخ تشخیص گفتار ساختار معتبری ندارد.")
            if (rows.length() !in 1..12000) throw IOException("هیچ دیالوگ زمان‌بندی‌شده‌ای دریافت نشد.")
            val cues = (0 until rows.length()).map { index ->
                val row = rows.optJSONObject(index) ?: throw IOException("قطعهٔ گفتار نامعتبر است.")
                val start = row.optLong("start_ms", Long.MIN_VALUE)
                val end = row.optLong("end_ms", Long.MIN_VALUE)
                val text = row.optString("text").trim()
                if (start < 0 || end <= start || text.isBlank() || text.length > 8000) {
                    throw IOException("زمان‌بندی یا متن یکی از قطعه‌های گفتار نامعتبر است.")
                }
                TranslatedCue(start, end, text)
            }
            if (cues.zipWithNext().any { (left, right) -> right.startMs < left.startMs }) {
                throw IOException("ترتیب زمانی قطعه‌های گفتار معتبر نیست.")
            }
            return cues
        }

        private fun readBounded(input: java.io.InputStream, maxBytes: Int): ByteArray {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > maxBytes) throw IOException("پاسخ تشخیص گفتار بیش از اندازه بزرگ است.")
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }
    }
}
