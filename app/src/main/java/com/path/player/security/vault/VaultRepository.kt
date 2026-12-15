package com.path.player.security.vault

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class VaultItem(
    val id: String,
    val displayName: String,
    val mimeType: String?,
    val plaintextSizeBytes: Long,
    val createdAtEpochMillis: Long
) {
    init {
        require(ID_PATTERN.matches(id)) { "Vault id is not a safe identifier." }
        require(displayName.isNotBlank()) { "Vault display name must not be blank." }
        require(plaintextSizeBytes >= 0L) { "Vault item size cannot be negative." }
        require(createdAtEpochMillis >= 0L) { "Vault timestamp cannot be negative." }
    }

    companion object {
        val ID_PATTERN = Regex("[A-Za-z0-9-]{1,64}")
    }
}

/**
 * Encrypted media storage. Metadata is a small JSON index; the media itself is one
 * authenticated `.osv` container per item. Nothing here writes plaintext to disk.
 */
class VaultRepository(
    private val rootDirectory: File,
    private val keyProvider: VaultKeyProvider,
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun isAvailable(): Boolean = runCatching { keyProvider.contentKey() }.isSuccess

    fun list(): List<VaultItem> = readItems().sortedByDescending { it.createdAtEpochMillis }

    @Synchronized
    fun import(input: InputStream, displayName: String, mimeType: String?): VaultItem {
        val key = keyProvider.contentKey()
        ensureRoot()
        val id = UUID.randomUUID().toString()
        val target = fileFor(id)
        val header = try {
            VaultCrypto(key).encrypt(input, target)
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
        val item = VaultItem(
            id = id,
            displayName = sanitizeName(displayName),
            mimeType = mimeType?.takeIf { it.isNotBlank() },
            plaintextSizeBytes = header.plaintextLength,
            createdAtEpochMillis = clock()
        )
        writeItems(readItems() + item)
        return item
    }

    fun importFile(source: File, displayName: String, mimeType: String?): VaultItem =
        FileInputStream(source).use { import(it, displayName, mimeType) }

    fun openReader(id: String): VaultRandomAccessReader? {
        if (!VaultItem.ID_PATTERN.matches(id)) return null
        val file = fileFor(id)
        if (!file.isFile) return null
        return runCatching {
            VaultRandomAccessReader(file, keyProvider.contentKey())
        }.getOrNull()
    }

    fun export(id: String, output: OutputStream): Boolean {
        val reader = openReader(id) ?: return false
        return reader.use {
            val buffer = ByteArray(64 * 1024)
            var position = 0L
            while (position < it.plaintextLength) {
                val wanted = minOf(buffer.size.toLong(), it.plaintextLength - position).toInt()
                val read = it.read(position, buffer, 0, wanted)
                if (read <= 0) throw IOException("Vault item is truncated.")
                output.write(buffer, 0, read)
                position += read
            }
            true
        }
    }

    fun verify(id: String): Boolean {
        val reader = openReader(id) ?: return false
        return reader.use { it.verifyIntegrity() }
    }

    @Synchronized
    fun delete(id: String): Boolean {
        if (!VaultItem.ID_PATTERN.matches(id)) return false
        val removed = fileFor(id).delete()
        writeItems(readItems().filterNot { it.id == id })
        return removed
    }

    @Synchronized
    fun removeAll() {
        ensureRoot()
        rootDirectory.listFiles()?.forEach { it.delete() }
    }

    fun fileFor(id: String): File {
        require(VaultItem.ID_PATTERN.matches(id)) { "Vault id is not a safe identifier." }
        return File(rootDirectory, "$id.osv")
    }

    fun totalPlaintextBytes(): Long = readItems().sumOf { it.plaintextSizeBytes }

    fun totalCiphertextBytes(): Long =
        rootDirectory.listFiles()?.filter { it.extension == "osv" }?.sumOf { it.length() } ?: 0L

    private fun ensureRoot() {
        if (!rootDirectory.exists() && !rootDirectory.mkdirs()) {
            throw IOException("Vault directory cannot be created.")
        }
    }

    private fun indexFile(): File = File(rootDirectory, INDEX_FILE)

    private fun readItems(): MutableList<VaultItem> {
        val file = indexFile()
        if (!file.isFile) return mutableListOf()
        return runCatching {
            val root = JSONObject(file.readText())
            val array = root.optJSONArray("items") ?: JSONArray()
            (0 until array.length()).mapNotNull { index ->
                parseItem(array.optJSONObject(index))
            }.toMutableList()
        }.getOrElse { mutableListOf() }
    }

    private fun parseItem(json: JSONObject?): VaultItem? {
        if (json == null) return null
        return runCatching {
            VaultItem(
                id = json.getString("id"),
                displayName = json.getString("name"),
                mimeType = json.optString("mime").takeIf { it.isNotBlank() },
                plaintextSizeBytes = json.optLong("size", 0L),
                createdAtEpochMillis = json.optLong("created", 0L)
            )
        }.getOrNull()
    }

    private fun writeItems(items: List<VaultItem>) {
        ensureRoot()
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("name", item.displayName)
                    .put("mime", item.mimeType ?: "")
                    .put("size", item.plaintextSizeBytes)
                    .put("created", item.createdAtEpochMillis)
            )
        }
        val payload = JSONObject().put("version", 1).put("items", array).toString()
        val temporary = File(rootDirectory, "$INDEX_FILE.tmp")
        temporary.writeText(payload)
        val destination = indexFile()
        if (!temporary.renameTo(destination)) {
            destination.writeText(payload)
            temporary.delete()
        }
    }

    private fun sanitizeName(name: String): String =
        name.trim().ifBlank { "video" }.take(MAX_NAME_LENGTH)

    companion object {
        const val URI_SCHEME = "osvault"
        const val INDEX_FILE = "index.json"
        const val MAX_NAME_LENGTH = 200

        fun create(context: Context): VaultRepository = VaultRepository(
            rootDirectory = File(context.applicationContext.filesDir, "vault"),
            keyProvider = AndroidKeystoreVaultKeyProvider(context.applicationContext)
        )
    }
}
