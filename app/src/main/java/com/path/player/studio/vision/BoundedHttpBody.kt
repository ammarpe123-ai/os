package com.path.player.studio.vision

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/**
 * Reads an HTTP response body with a hard byte ceiling.
 *
 * A remote endpoint is not trusted to send a small body. Reading it with an unbounded
 * `readBytes()` lets a misbehaving or malicious server exhaust the app's heap. This reader
 * fails loudly as soon as the ceiling is crossed instead of returning truncated JSON that
 * would then fail to parse in a confusing way.
 */
object BoundedHttpBody {
    const val DEFAULT_MAX_BYTES = 1 * 1024 * 1024

    fun read(input: InputStream, maxBytes: Int = DEFAULT_MAX_BYTES): ByteArray {
        require(maxBytes > 0) { "Response limit must be positive." }
        val output = ByteArrayOutputStream(minOf(maxBytes, 8 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            total += count
            if (total > maxBytes) {
                throw IOException("پاسخ سرویس از حد مجاز بزرگ‌تر است و رد شد.")
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
