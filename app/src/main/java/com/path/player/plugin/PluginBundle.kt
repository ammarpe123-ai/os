package com.path.player.plugin

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Bounded reader for the small JSON envelope selected through OpenDocument. */
object PluginBundleReader {
    const val MAX_BUNDLE_BYTES = 128 * 1024

    fun read(input: InputStream, maxBytes: Int = MAX_BUNDLE_BYTES): String {
        require(maxBytes > 0) { "Bundle limit must be positive." }
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw IOException("بستهٔ افزونه بیش از حد بزرگ است.")
            output.write(buffer, 0, read)
        }
        return output.toString("UTF-8")
    }
}
