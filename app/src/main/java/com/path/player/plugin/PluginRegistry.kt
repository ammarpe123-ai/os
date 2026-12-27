package com.path.player.plugin

import com.path.player.core.io.AtomicFileWriter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

enum class PluginState { DISABLED, ENABLED }

data class InstalledPlugin(
    val manifest: PluginManifest,
    /** Exact UTF-8 manifest bytes that were signed; re-verified on every load. */
    val manifestJson: String,
    val signatureBase64: String,
    val publicKeyBase64: String,
    val state: PluginState,
    val installedAtMs: Long,
    val fingerprint: String
) {
    val isEnabled: Boolean get() = state == PluginState.ENABLED
}

/**
 * Persistent plugin registry with signature trust and crash-safe atomic writes.
 *
 * Install requires a signature that verifies against a trusted ECDSA key. Re-installing an existing
 * id with a different key is rejected so one publisher cannot take over another's plugin. Writes go
 * to a temporary file and are renamed into place, and a corrupt registry loads as empty instead of
 * crashing. The registry stores only manifests and trust metadata, never executable code.
 */
class PluginRegistry(
    private val file: File,
    private val trustedPublicKeys: Set<String>,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    @Volatile
    private var lastLoadError: String? = null

    /** Non-null when the last [installed] read found a corrupt registry. */
    fun loadError(): String? = lastLoadError

    fun installed(): List<InstalledPlugin> = load()

    fun enabled(): List<InstalledPlugin> = load().filter { it.isEnabled }

    /** True only when the registry file itself cannot be parsed; individual bad rows differ. */
    fun isRegistryUnreadable(): Boolean {
        if (!file.isFile) return false
        // An oversized file is unreadable even if its JSON is well formed: load() refuses it, so
        // without this the user has no recovery path (recoverCorruptRegistry() would do nothing).
        if (file.length() > MAX_REGISTRY_BYTES) return true
        return runCatching { JSONArray(file.readText()) }.isFailure
    }

    /**
     * Explicit recovery for a wholly unreadable registry: move the file aside as a timestamped
     * backup, never delete it. Returns the backup file, or null when there was nothing to recover.
     */
    fun recoverCorruptRegistry(): File? {
        if (!isRegistryUnreadable()) return null
        val backup = File(file.parentFile, "${file.name}.corrupt-${clock()}")
        if (!file.renameTo(backup)) return null
        lastLoadError = null
        return backup
    }

    fun install(manifestBytes: ByteArray, signatureBase64: String, publicKeyBase64: String): InstalledPlugin {
        if (publicKeyBase64 !in trustedPublicKeys) {
            throw SecurityException("کلید عمومی افزونه در فهرست کلیدهای مورد اعتماد نیست.")
        }
        if (!PluginSignature.verify(manifestBytes, signatureBase64, publicKeyBase64)) {
            throw SecurityException("امضای افزونه معتبر نیست.")
        }
        val manifest = PluginManifest.parse(manifestBytes)
        val loaded = loadRegistry()
        val existing = loaded.plugins.firstOrNull { it.manifest.id == manifest.id }
        val existingRawIndex = loaded.entries.indexOfFirst { rawId(it) == manifest.id }
        if (existingRawIndex >= 0 && existing == null) {
            // A stored record with this id failed validation. Replacing it would silently
            // discard evidence of tampering; the user must remove it explicitly first.
            throw SecurityException("رکورد قبلی این افزونه نامعتبر است؛ ابتدا آن را حذف کن.")
        }
        if (existing != null && existing.publicKeyBase64 != publicKeyBase64) {
            throw SecurityException("افزونه‌ای با این شناسه و کلید دیگر قبلاً نصب شده است.")
        }
        val plugin = InstalledPlugin(
            manifest = manifest,
            manifestJson = String(manifestBytes, Charsets.UTF_8),
            signatureBase64 = signatureBase64,
            publicKeyBase64 = publicKeyBase64,
            state = existing?.state ?: PluginState.DISABLED,
            installedAtMs = existing?.installedAtMs ?: clock(),
            fingerprint = PluginSignature.fingerprint(publicKeyBase64)
        )
        val entries = loaded.entries.toMutableList()
        if (existingRawIndex >= 0) {
            entries[existingRawIndex] = plugin.toJson()
        } else {
            entries += plugin.toJson()
        }
        persistEntries(entries)
        return plugin
    }

    fun remove(id: String): Boolean {
        val entries = loadRegistry().entries
        val remaining = entries.filterNot { rawId(it) == id }
        if (remaining.size == entries.size) return false
        persistEntries(remaining)
        return true
    }

    fun setEnabled(id: String, enabled: Boolean): Boolean {
        val loaded = loadRegistry()
        val plugin = loaded.plugins.firstOrNull { it.manifest.id == id } ?: return false
        val index = loaded.entries.indexOfFirst { rawId(it) == id }
        if (index < 0) return false
        val entries = loaded.entries.toMutableList()
        entries[index] = plugin.copy(
            state = if (enabled) PluginState.ENABLED else PluginState.DISABLED
        ).toJson()
        persistEntries(entries)
        return true
    }

    private data class LoadedRegistry(
        val plugins: List<InstalledPlugin>,
        val entries: List<JSONObject>,
        val invalidCount: Int
    )

    private fun load(): List<InstalledPlugin> {
        val loaded = runCatching { loadRegistry() }
            .onFailure { lastLoadError = it.message ?: "فایل افزونه‌ها خوانده نشد." }
            .getOrElse { return emptyList() }
        lastLoadError = if (loaded.invalidCount > 0) {
            "یک یا چند رکورد افزونه معتبر نیست و اجرا نمی‌شود؛ رکوردها برای حذف دستی حفظ شده‌اند."
        } else {
            null
        }
        return loaded.plugins
    }

    /**
     * Parses the registry entry by entry. A record with an untrusted key or broken signature is
     * quarantined: it is not returned for execution, but it stays in the file so the user can
     * remove it and the remaining plugins keep working.
     */
    private fun loadRegistry(): LoadedRegistry {
        if (!file.isFile) return LoadedRegistry(emptyList(), emptyList(), 0)
        if (file.length() > MAX_REGISTRY_BYTES) {
            throw IOException("فایل افزونه‌ها بیش از حد بزرگ است.")
        }
        val raw = try {
            file.readText()
        } catch (failure: Throwable) {
            throw IOException("فایل افزونه‌ها خوانده نشد.", failure)
        }
        if (raw.isBlank()) return LoadedRegistry(emptyList(), emptyList(), 0)
        val array = try {
            JSONArray(raw)
        } catch (failure: Throwable) {
            throw IOException("فایل افزونه‌ها خراب است و بازنویسی نمی‌شود.", failure)
        }
        val entries = ArrayList<JSONObject>(array.length())
        val plugins = ArrayList<InstalledPlugin>(array.length())
        for (index in 0 until array.length()) {
            val entry = array.optJSONObject(index) ?: continue
            entries += entry
            decodeEntry(entry)?.let { plugins += it }
        }
        return LoadedRegistry(plugins, entries, entries.size - plugins.size)
    }

    private fun decodeEntry(entry: JSONObject): InstalledPlugin? {
        val manifestJson = entry.optString("manifest")
        val signature = entry.optString("signature")
        val publicKey = entry.optString("publicKey")
        if (manifestJson.isBlank() || signature.isBlank() || publicKey.isBlank()) return null
        if (publicKey !in trustedPublicKeys) return null
        if (!PluginSignature.verify(manifestJson.toByteArray(), signature, publicKey)) return null
        val manifest = runCatching { PluginManifest.parse(manifestJson.toByteArray()) }.getOrNull()
            ?: return null
        return InstalledPlugin(
            manifest = manifest,
            manifestJson = manifestJson,
            signatureBase64 = signature,
            publicKeyBase64 = publicKey,
            state = runCatching { PluginState.valueOf(entry.optString("state")) }
                .getOrDefault(PluginState.DISABLED),
            installedAtMs = entry.optLong("installedAtMs", 0L),
            fingerprint = PluginSignature.fingerprint(publicKey)
        )
    }

    private fun rawId(entry: JSONObject): String? {
        val manifestJson = entry.optString("manifest")
        if (manifestJson.isBlank()) return null
        return runCatching { PluginManifest.parse(manifestJson.toByteArray()).id }.getOrNull()
    }

    private fun InstalledPlugin.toJson(): JSONObject = JSONObject()
        .put("manifest", manifestJson)
        .put("signature", signatureBase64)
        .put("publicKey", publicKeyBase64)
        .put("state", state.name)
        .put("installedAtMs", installedAtMs)

    private fun persistEntries(entries: List<JSONObject>) {
        require(entries.size <= MAX_PLUGINS) { "تعداد افزونه‌های نصب‌شده بیش از حد مجاز است." }
        val array = JSONArray()
        entries.forEach { array.put(it) }
        AtomicFileWriter.writeText(file, array.toString())
    }

    private companion object {
        const val MAX_REGISTRY_BYTES = 4L * 1024L * 1024L
        const val MAX_PLUGINS = 500
    }
}
