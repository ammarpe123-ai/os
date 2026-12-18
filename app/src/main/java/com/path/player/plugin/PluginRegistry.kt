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

    fun install(manifestBytes: ByteArray, signatureBase64: String, publicKeyBase64: String): InstalledPlugin {
        if (publicKeyBase64 !in trustedPublicKeys) {
            throw SecurityException("کلید عمومی افزونه در فهرست کلیدهای مورد اعتماد نیست.")
        }
        if (!PluginSignature.verify(manifestBytes, signatureBase64, publicKeyBase64)) {
            throw SecurityException("امضای افزونه معتبر نیست.")
        }
        val manifest = PluginManifest.parse(manifestBytes)
        val current = loadStrict().toMutableList()
        val existing = current.firstOrNull { it.manifest.id == manifest.id }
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
        if (existing != null) {
            current[current.indexOf(existing)] = plugin
        } else {
            current += plugin
        }
        persist(current)
        return plugin
    }

    fun remove(id: String): Boolean {
        val current = loadStrict().toMutableList()
        val removed = current.removeAll { it.manifest.id == id }
        if (removed) persist(current)
        return removed
    }

    fun setEnabled(id: String, enabled: Boolean): Boolean {
        val current = loadStrict().toMutableList()
        val index = current.indexOfFirst { it.manifest.id == id }
        if (index < 0) return false
        current[index] = current[index].copy(
            state = if (enabled) PluginState.ENABLED else PluginState.DISABLED
        )
        persist(current)
        return true
    }

    private fun load(): List<InstalledPlugin> {
        lastLoadError = null
        return runCatching { loadStrict() }
            .onFailure { lastLoadError = it.message ?: "فایل افزونه‌ها خوانده نشد." }
            .getOrDefault(emptyList())
    }

    private fun loadStrict(): List<InstalledPlugin> {
        if (!file.isFile) return emptyList()
        if (file.length() > MAX_REGISTRY_BYTES) {
            throw IOException("فایل افزونه‌ها بیش از حد بزرگ است.")
        }
        val raw = try {
            file.readText()
        } catch (failure: Throwable) {
            throw IOException("فایل افزونه‌ها خوانده نشد.", failure)
        }
        if (raw.isBlank()) return emptyList()
        val array = try {
            JSONArray(raw)
        } catch (failure: Throwable) {
            throw IOException("فایل افزونه‌ها خراب است و بازنویسی نمی‌شود.", failure)
        }
        val result = ArrayList<InstalledPlugin>(array.length())
        for (index in 0 until array.length()) {
            val entry = array.optJSONObject(index)
                ?: throw IOException("فایل افزونه‌ها یک ورودی نامعتبر دارد.")
            val manifestJson = entry.optString("manifest")
            val signature = entry.optString("signature")
            val publicKey = entry.optString("publicKey")
            if (manifestJson.isBlank() || signature.isBlank() || publicKey.isBlank()) {
                throw IOException("فایل افزونه‌ها یک ورودی ناقص دارد.")
            }
            if (publicKey !in trustedPublicKeys) {
                // Never silently drop a revoked/untrusted record on the next mutation.
                throw IOException("فایل افزونه‌ها یک کلید مورد اعتماد ندارد؛ رکورد حفظ می‌شود.")
            }
            if (!PluginSignature.verify(manifestJson.toByteArray(), signature, publicKey)) {
                throw IOException("امضای یکی از افزونه‌های ذخیره‌شده معتبر نیست؛ رکورد حفظ می‌شود.")
            }
            val manifest = runCatching { PluginManifest.parse(manifestJson.toByteArray()) }.getOrNull()
                ?: throw IOException("فایل افزونه‌ها یک مانیفست نامعتبر دارد.")
            result += InstalledPlugin(
                manifest = manifest,
                manifestJson = manifestJson,
                signatureBase64 = signature,
                publicKeyBase64 = publicKey,
                state = runCatching { PluginState.valueOf(entry.optString("state")) }.getOrDefault(PluginState.DISABLED),
                installedAtMs = entry.optLong("installedAtMs", 0L),
                fingerprint = PluginSignature.fingerprint(publicKey)
            )
        }
        return result
    }

    private fun persist(plugins: List<InstalledPlugin>) {
        require(plugins.size <= MAX_PLUGINS) { "تعداد افزونه‌های نصب‌شده بیش از حد مجاز است." }
        val array = JSONArray()
        plugins.forEach { plugin ->
            array.put(
                JSONObject()
                    .put("manifest", plugin.manifestJson)
                    .put("signature", plugin.signatureBase64)
                    .put("publicKey", plugin.publicKeyBase64)
                    .put("state", plugin.state.name)
                    .put("installedAtMs", plugin.installedAtMs)
            )
        }
        AtomicFileWriter.writeText(file, array.toString())
    }

    private companion object {
        const val MAX_REGISTRY_BYTES = 4L * 1024L * 1024L
        const val MAX_PLUGINS = 500
    }
}
