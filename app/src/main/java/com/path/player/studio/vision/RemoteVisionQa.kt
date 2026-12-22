package com.path.player.studio.vision

import android.graphics.Bitmap
import android.util.Base64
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

/**
 * Explicit, recorded user consent for sending frames to a remote vision model. Remote vision is
 * never enabled implicitly: the coordinator refuses to build a remote provider without this object,
 * and the UI must show exactly which frames will leave the device.
 */
data class RemoteVisionConsent(
    val grantedAtMs: Long,
    val endpoint: String,
    val acknowledgedDataLeavesDevice: Boolean
) {
    init {
        require(grantedAtMs > 0L) { "Consent timestamp is required." }
        require(acknowledgedDataLeavesDevice) { "Remote vision requires explicit data-leaving-device consent." }
        val uri = URI(endpoint)
        require(uri.scheme == "https" && !uri.host.isNullOrBlank()) {
            "آدرس مدل بینایی از راه دور باید HTTPS معتبر باشد."
        }
    }
}

interface RemoteVisionProvider {
    /** Sends the sampled frames plus the question and returns the model's answer text. */
    suspend fun answer(frames: List<FrameSampler.SampledFrame>, question: String): String
}

/**
 * A real opt-in HTTP client for a user-supplied vision-language endpoint.
 *
 * No OS-owned backend ships with the app, so this path is only usable when the user configures a
 * compatible HTTPS endpoint and grants [RemoteVisionConsent]. Frames are JPEG-encoded and posted as
 * JSON; the response must be `{"answer": "..."}`. Because no authorized backend is bundled, the
 * feature is reported PARTIAL/BLOCKED in the capability matrix rather than COMPLETE.
 */
class HttpRemoteVisionProvider(
    private val consent: RemoteVisionConsent,
    private val apiKey: String? = null,
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 60_000
) : RemoteVisionProvider {

    override suspend fun answer(frames: List<FrameSampler.SampledFrame>, question: String): String =
        withContext(Dispatchers.IO) {
            if (frames.isEmpty()) throw IOException("فریمی برای ارسال وجود ندارد.")
            val payload = JSONObject()
                .put("question", question)
                .put("frames", JSONArray().apply {
                    frames.forEach { frame ->
                        put(
                            JSONObject()
                                .put("timestamp_ms", frame.timestampMs)
                                .put("image_jpeg_base64", encode(frame.bitmap))
                        )
                    }
                })
                .toString()
                .toByteArray(StandardCharsets.UTF_8)
            val connection = (URL(consent.endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                useCaches = false
                // A redirect would send the consented frames to an endpoint the user did not
                // approve. Treat it as an error and keep the request on the configured host.
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                apiKey?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Authorization", "Bearer $it") }
            }
            try {
                connection.outputStream.use { it.write(payload) }
                val status = connection.responseCode
                if (status in 300..399) {
                    throw IOException("سرویس بینایی تلاش کرد درخواست را به نشانی دیگری هدایت کند و رد شد.")
                }
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.use { BoundedHttpBody.read(it) } ?: ByteArray(0)
                if (status !in 200..299) {
                    throw IOException("سرویس بینایی پاسخ HTTP $status داد.")
                }
                val answer = JSONObject(body.toString(StandardCharsets.UTF_8)).optString("answer").trim()
                if (answer.isBlank()) throw IOException("پاسخ سرویس بینایی خالی بود.")
                if (answer.length > MAX_ANSWER_CHARACTERS) {
                    throw IOException("پاسخ سرویس بینایی بیش از حد بلند است و رد شد.")
                }
                answer
            } finally {
                connection.disconnect()
            }
        }

    private fun encode(bitmap: Bitmap): String {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    private companion object {
        const val MAX_ANSWER_CHARACTERS = 8_000
    }
}
