package com.path.player.services

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URI
import java.net.URLEncoder
import com.path.player.designsystem.OsPalette
import com.path.player.designsystem.OsDepth
import com.path.player.designsystem.OsNumbers
import com.path.player.designsystem.OsSpatialSurface


data class OnlineSubtitle(
    val id: String,
    val fileId: Long,
    val fileName: String,
    val language: String,
    val release: String,
    val title: String,
    val year: Int?,
    val downloads: Int,
    val rating: Double?,
    val hearingImpaired: Boolean,
    val trustedUploader: Boolean,
    val aiTranslated: Boolean
)

object SubtitleGatewayClient {
    private const val MAX_BYTES = 10 * 1024 * 1024
    private const val MAX_SEARCH_RESPONSE_BYTES = 1024 * 1024

    fun normalizeBaseUrl(value: String): String {
        val trimmed = value.trim().trimEnd('/')
        require(trimmed.isNotBlank()) { "آدرس سرور زیرنویس را وارد کن." }
        val uri = URI(trimmed)
        val scheme = uri.scheme?.lowercase()
        val host = uri.host
        require((scheme == "https" || (scheme == "http" && host in setOf("10.0.2.2", "127.0.0.1", "localhost"))) &&
            !host.isNullOrBlank() && uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null) {
            "آدرس سرور باید HTTPS معتبر باشد؛ HTTP فقط برای localhost مجاز است."
        }
        return trimmed
    }

    fun parseSearchResponse(json: String): List<OnlineSubtitle> {
        val root = JSONObject(json)
        val rows = root.optJSONArray("results") ?: return emptyList()
        return buildList {
            for (index in 0 until rows.length()) {
                val item = rows.optJSONObject(index) ?: continue
                val fileId = item.optLong("fileId", -1L)
                if (fileId < 1L) continue
                val rating = if (item.isNull("rating")) null else item.optDouble("rating")
                val year = if (item.isNull("year")) null else item.optInt("year")
                add(
                    OnlineSubtitle(
                        id = item.optString("id", fileId.toString()),
                        fileId = fileId,
                        fileName = item.optString("fileName", "subtitle.srt"),
                        language = item.optString("language", ""),
                        release = item.optString("release", ""),
                        title = item.optString("title", ""),
                        year = year,
                        downloads = item.optInt("downloads", 0),
                        rating = rating,
                        hearingImpaired = item.optBoolean("hearingImpaired", false),
                        trustedUploader = item.optBoolean("trustedUploader", false),
                        aiTranslated = item.optBoolean("aiTranslated", false)
                    )
                )
            }
        }
    }

    suspend fun search(baseUrl: String, query: String, languages: String): List<OnlineSubtitle> =
        withContext(Dispatchers.IO) {
            val base = normalizeBaseUrl(baseUrl)
            require(query.trim().length in 2..180) { "نام فیلم یا سریال باید بین ۲ تا ۱۸۰ نویسه باشد." }
            val languageCodes = languages.trim().split(',').map { it.trim() }
            require(languageCodes.isNotEmpty() && languageCodes.all { it.matches(Regex("[a-zA-Z]{2}(-[a-zA-Z]{2})?")) }) {
                "کد زبان را مانند fa,en یا en,pt-BR وارد کن."
            }
            val url = "$base/v1/subtitles/search?query=${encode(query.trim())}&languages=${encode(languageCodes.joinToString(","))}"
            val response = request(url, "GET")
            parseSearchResponse(response.toString(Charsets.UTF_8))
        }

    suspend fun download(baseUrl: String, fileId: Long): ByteArray = withContext(Dispatchers.IO) {
        require(fileId > 0L) { "شناسهٔ زیرنویس نامعتبر است." }
        val base = normalizeBaseUrl(baseUrl)
        val connection = (URL("$base/v1/subtitles/download").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 20_000
            instanceFollowRedirects = false
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/x-subrip")
        }
        try {
            connection.outputStream.use { it.write("""{"file_id":$fileId}""".toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                val message = connection.errorStream?.use { readBounded(it, 64 * 1024) }
                    ?.toString(Charsets.UTF_8)
                    ?.let { runCatching { JSONObject(it).optString("error") }.getOrNull() }
                throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "دریافت زیرنویس ناموفق بود (HTTP $status).")
            }
            val mediaType = connection.contentType?.substringBefore(';')?.trim()?.lowercase()
            require(mediaType in setOf("application/x-subrip", "text/plain", "application/octet-stream")) {
                "پاسخ سرور فایل زیرنویس معتبر نیست."
            }
            val declared = connection.contentLengthLong
            require(declared < 0 || declared <= MAX_BYTES) { "حجم زیرنویس از ۱۰ مگابایت بیشتر است." }
            val bytes = connection.inputStream.use { readBounded(it, MAX_BYTES) }
            require(bytes.isNotEmpty()) { "فایل زیرنویس خالی است." }
            validateSrtPayload(bytes)
            bytes
        } finally {
            connection.disconnect()
        }
    }

    private fun request(address: String, method: String): ByteArray {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 20_000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val limit = if (status in 200..299) MAX_SEARCH_RESPONSE_BYTES else 64 * 1024
            val body = stream?.use { readBounded(it, limit) }?.toString(Charsets.UTF_8).orEmpty()
            if (status !in 200..299) {
                val message = runCatching { JSONObject(body).optString("error") }.getOrNull()
                throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "جست‌وجو ناموفق بود (HTTP $status).")
            }
            return body.toByteArray(Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) { "حجم پاسخ سرور بیش از حد مجاز است." }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    internal fun validateSrtPayload(bytes: ByteArray) {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trimStart()
        require(!text.startsWith("<html", ignoreCase = true) && !text.startsWith("{")) {
            "سرور به‌جای زیرنویس، محتوای نامعتبر فرستاد."
        }
        val hasTimestamp = Regex(
            """(?m)^\s*\d{1,2}:\d{2}:\d{2}[,.]\d{3}\s+-->\s+\d{1,2}:\d{2}:\d{2}[,.]\d{3}"""
        ).containsMatchIn(text)
        require(hasTimestamp) { "ساختار فایل دریافتی با فرمت SRT سازگار نیست." }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}

@Composable
fun OnlineSubtitleSearchPanel(
    currentVideoTitle: String,
    onDownload: (String, ByteArray) -> Unit
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("os_settings", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var gatewayUrl by remember { mutableStateOf(preferences.getString("subtitle_gateway_url", "") ?: "") }
    var query by remember(currentVideoTitle) { mutableStateOf(currentVideoTitle.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: "") }
    var languages by remember { mutableStateOf("fa,en") }
    var results by remember { mutableStateOf(emptyList<OnlineSubtitle>()) }
    var message by remember { mutableStateOf("برای جست‌وجو، آدرس سرور OS را وارد و ذخیره کن.") }
    var isSearching by remember { mutableStateOf(false) }
    var downloadingId by remember { mutableStateOf<Long?>(null) }

    OsSpatialSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(19.dp),
        depth = OsDepth.RAISED,
        color = OsPalette.card,
        borderColor = OsPalette.border
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("جست‌وجوی آنلاین زیرنویس", color = OsPalette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("اتصال امن به درگاه زیرنویس OS؛ کلید سرویس فقط روی سرور نگهداری می‌شود.", color = OsPalette.textMuted, fontSize = 10.sp)
            OutlinedTextField(
                value = gatewayUrl,
                onValueChange = { gatewayUrl = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("آدرس سرور OS") },
                placeholder = { Text("https://your-os-server.example") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OsPalette.accent,
                    unfocusedBorderColor = OsPalette.border,
                    focusedLabelColor = OsPalette.accent,
                    cursorColor = OsPalette.accent,
                    focusedTextColor = OsPalette.textPrimary,
                    unfocusedTextColor = OsPalette.textPrimary
                )
            )
            OutlinedButton(
                onClick = {
                    runCatching { SubtitleGatewayClient.normalizeBaseUrl(gatewayUrl) }
                        .onSuccess {
                            gatewayUrl = it
                            preferences.edit().putString("subtitle_gateway_url", it).apply()
                            message = "آدرس سرور ذخیره شد."
                        }
                        .onFailure { message = it.message ?: "آدرس سرور معتبر نیست." }
                },
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = OsPalette.accent)
            ) { Text("ذخیرهٔ آدرس سرور") }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("نام فیلم یا سریال") },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OsPalette.accent,
                    unfocusedBorderColor = OsPalette.border,
                    focusedLabelColor = OsPalette.accent,
                    cursorColor = OsPalette.accent,
                    focusedTextColor = OsPalette.textPrimary,
                    unfocusedTextColor = OsPalette.textPrimary
                )
            )
            OutlinedTextField(
                value = languages,
                onValueChange = { languages = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("زبان‌ها (کد زبان)") },
                placeholder = { Text("fa,en") },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OsPalette.accent,
                    unfocusedBorderColor = OsPalette.border,
                    focusedLabelColor = OsPalette.accent,
                    cursorColor = OsPalette.accent,
                    focusedTextColor = OsPalette.textPrimary,
                    unfocusedTextColor = OsPalette.textPrimary
                )
            )
            Button(
                onClick = {
                    isSearching = true
                    results = emptyList()
                    message = "در حال جست‌وجو…"
                    scope.launch {
                        try {
                            results = SubtitleGatewayClient.search(gatewayUrl, query, languages)
                            message = if (results.isEmpty()) "نتیجه‌ای پیدا نشد؛ عنوان یا زبان را تغییر بده." else "${OsNumbers.count(results.size)} نتیجه پیدا شد."
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            message = error.message ?: "اتصال به سرور برقرار نشد."
                        } finally {
                            isSearching = false
                        }
                    }
                },
                enabled = !isSearching && downloadingId == null,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = OsPalette.accent, contentColor = OsPalette.onAccent)
            ) { Text(if (isSearching) "در حال جست‌وجو…" else "جست‌وجوی زیرنویس", fontWeight = FontWeight.Bold) }

            Text(message, color = OsPalette.textMuted, fontSize = 10.sp)
            results.take(8).forEach { subtitle ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        listOf(subtitle.title.ifBlank { subtitle.fileName }, subtitle.year?.toString(), subtitle.language.uppercase())
                            .filter { !it.isNullOrBlank() }.joinToString(" • "),
                        color = OsPalette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOfNotNull(
                            subtitle.release.takeIf { it.isNotBlank() },
                            "${subtitle.downloads} دانلود",
                            if (subtitle.trustedUploader) "آپلودکنندهٔ معتبر" else null,
                            if (subtitle.hearingImpaired) "ویژهٔ کم‌شنوایان" else null,
                            if (subtitle.aiTranslated) "ترجمهٔ هوش مصنوعی" else null
                        ).joinToString(" • "),
                        color = OsPalette.textMuted,
                        fontSize = 9.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedButton(
                        onClick = {
                            downloadingId = subtitle.fileId
                            message = "در حال دریافت فایل زیرنویس…"
                            scope.launch {
                                try {
                                    val bytes = SubtitleGatewayClient.download(gatewayUrl, subtitle.fileId)
                                    onDownload(subtitle.fileName, bytes)
                                    message = "فایل آمادهٔ ذخیره‌سازی است."
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: Exception) {
                                    message = error.message ?: "دریافت زیرنویس ناموفق بود."
                                } finally {
                                    downloadingId = null
                                }
                            }
                        },
                        enabled = downloadingId == null && !isSearching,
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = OsPalette.accent),
                        border = BorderStroke(1.dp, OsPalette.border),
                    ) {
                        Text(if (downloadingId == subtitle.fileId) "در حال دریافت…" else "دریافت و افزودن به پلیر", fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
        }
    }
}
