package com.path.player.security.vault

import android.content.Context
import com.path.player.core.io.AtomicFileWriter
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
 * Result of an integrity-checked vault export. It carries no plaintext, file name or path,
 * so it is safe to show to the user and to keep in UI state.
 */
enum class VaultExportOutcome {
    EXPORTED,
    /** No such item, or its ciphertext is gone. */
    NOT_FOUND,
    /** The Keystore-wrapped data key cannot be read on this device. */
    UNAVAILABLE,
    /** A chunk failed authentication. No plaintext byte reached the output stream. */
    INTEGRITY_FAILED,
    /** The container authenticated but bytes could not be produced or consumed. */
    IO_FAILED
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

    @Synchronized
    fun list(): List<VaultItem> {
        reconcileOrphans()
        // Never present an item whose ciphertext is gone: it cannot be played or exported,
        // and reporting it would also inflate the storage summary. Reconcile prunes the
        // index entry too, but this filter keeps the list truthful if that write fails.
        return readItems()
            .filter { fileFor(it.id).isFile }
            .sortedByDescending { it.createdAtEpochMillis }
    }

    @Synchronized
    fun import(input: InputStream, displayName: String, mimeType: String?): VaultItem {
        val key = keyProvider.contentKey()
        ensureRoot()
        reconcileOrphans()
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
        try {
            writeItems(readItems() + item)
        } catch (failure: Throwable) {
            target.delete()
            throw failure
        }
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
        return reader.use { copyPlaintext(it, output) }
    }

    /**
     * Exports only after every chunk has authenticated.
     *
     * [export] streams chunk by chunk, so a container whose *later* chunk is corrupt emits the
     * earlier plaintext before it fails. That is safe only when the caller stages the output
     * (as the vault screen does). This variant verifies the whole container first, so a corrupt
     * or tampered item can never produce a partial plaintext copy for any caller. The cost is
     * one extra read pass; integrity is checked before the first byte is written.
     */
    fun exportChecked(id: String, output: OutputStream): VaultExportOutcome {
        if (!VaultItem.ID_PATTERN.matches(id)) return VaultExportOutcome.NOT_FOUND
        if (!isAvailable()) return VaultExportOutcome.UNAVAILABLE
        val file = fileFor(id)
        if (!file.isFile) return VaultExportOutcome.NOT_FOUND
        // A container whose header or length fails validation is corrupt, not missing; report
        // it as such instead of letting the caller think the item was deleted.
        val reader = runCatching { VaultRandomAccessReader(file, keyProvider.contentKey()) }
            .getOrNull() ?: return VaultExportOutcome.INTEGRITY_FAILED
        return reader.use { source ->
            if (!source.verifyIntegrity()) {
                VaultExportOutcome.INTEGRITY_FAILED
            } else {
                try {
                    if (copyPlaintext(source, output)) {
                        VaultExportOutcome.EXPORTED
                    } else {
                        VaultExportOutcome.IO_FAILED
                    }
                } catch (error: IOException) {
                    VaultExportOutcome.IO_FAILED
                }
            }
        }
    }

    private fun copyPlaintext(reader: VaultRandomAccessReader, output: OutputStream): Boolean {
        val buffer = ByteArray(64 * 1024)
        var position = 0L
        while (position < reader.plaintextLength) {
            val wanted = minOf(buffer.size.toLong(), reader.plaintextLength - position).toInt()
            val read = reader.read(position, buffer, 0, wanted)
            if (read <= 0) throw IOException("Vault item is truncated.")
            output.write(buffer, 0, read)
            position += read
        }
        return true
    }

    fun verify(id: String): Boolean {
        val reader = openReader(id) ?: return false
        return reader.use { it.verifyIntegrity() }
    }

    /**
     * Removes the item from the index first, then deletes the ciphertext. The ciphertext is
     * renamed to a `.osv.deleting` marker before the index commit so a crash can be recovered.
     * Returns true only when the ciphertext is actually gone; if the final delete fails the
     * marker is kept and [pendingCleanupCount] reports it, and the next [list] retries cleanup.
     */
    @Synchronized
    fun delete(id: String): Boolean {
        if (!VaultItem.ID_PATTERN.matches(id)) return false
        val file = fileFor(id)
        val trash = File(rootDirectory, "$id.osv.deleting")
        if (file.exists() && !file.renameTo(trash)) return false
        try {
            writeItems(readItems().filterNot { it.id == id })
        } catch (failure: Throwable) {
            if (trash.exists()) trash.renameTo(file)
            throw failure
        }
        return trash.delete() || !trash.exists()
    }

    /** Number of ciphertext markers left behind by a failed durable delete. */
    fun pendingCleanupCount(): Int =
        rootDirectory.listFiles()?.count { it.isFile && it.name.endsWith(".osv.deleting") } ?: 0

    /** Retries orphan cleanup (safe to call repeatedly). */
    fun cleanupOrphans() = reconcileOrphans()

    @Synchronized
    fun removeAll(): Boolean {
        ensureRoot()
        var success = true
        rootDirectory.listFiles()?.forEach { file ->
            if (!file.delete()) success = false
        }
        return success
    }

    fun fileFor(id: String): File {
        require(VaultItem.ID_PATTERN.matches(id)) { "Vault id is not a safe identifier." }
        return File(rootDirectory, "$id.osv")
    }

    fun totalPlaintextBytes(): Long =
        readItems().filter { fileFor(it.id).isFile }.sumOf { it.plaintextSizeBytes }

    fun totalCiphertextBytes(): Long =
        rootDirectory.listFiles()?.filter { it.extension == "osv" }?.sumOf { it.length() } ?: 0L

    private fun ensureRoot() {
        if (!rootDirectory.exists() && !rootDirectory.mkdirs()) {
            throw IOException("Vault directory cannot be created.")
        }
    }

    private fun indexFile(): File = File(rootDirectory, INDEX_FILE)

    private fun readItems(): MutableList<VaultItem> {
        val root = readIndexObject() ?: return mutableListOf()
        if (root.optInt("version", 0) != INDEX_VERSION) {
            throw VaultUnavailableException("Vault index version is unsupported; refusing to overwrite it.")
        }
        val array = root.optJSONArray("items")
            ?: throw VaultUnavailableException("Vault index is malformed; refusing to overwrite it.")
        return (0 until array.length()).map { index ->
            parseItem(array.optJSONObject(index))
                ?: throw VaultUnavailableException("Vault index contains an invalid item.")
        }.toMutableList()
    }

    private fun readIndexObject(): JSONObject? {
        val file = indexFile()
        if (!file.isFile) return null
        return try {
            JSONObject(file.readText())
        } catch (failure: Throwable) {
            throw VaultUnavailableException("Vault index is corrupt; refusing to overwrite it.", failure)
        }
    }

    /**
     * Restores a deletion marker when the index still lists the item (crash before the
     * index commit) and removes it only when the index commit already happened.
     *
     * Reconciliation is destructive, so it only runs after the complete index has passed
     * the same strict validation as [readItems]. A partially corrupt index must never make
     * an otherwise valid ciphertext look like an orphan.
     *
     * It also drops index entries whose ciphertext and delete marker are both gone. Such an
     * entry is unrecoverable, so keeping it would only list and size an unplayable item.
     */
    @Synchronized
    private fun reconcileOrphans() {
        if (!rootDirectory.isDirectory) return
        if (!indexFile().isFile) return
        val items = try {
            readItems()
        } catch (failure: Throwable) {
            return
        }
        val indexedIds = items.map { it.id }.toSet()
        // Ciphertext actually present, and ids still recoverable through a delete marker.
        val presentIds = HashSet<String>()
        val markerIds = HashSet<String>()
        rootDirectory.listFiles()?.forEach { file ->
            when {
                file.name.endsWith(".osv.deleting") -> {
                    val id = file.name.removeSuffix(".osv.deleting")
                    if (id in indexedIds) {
                        if (file.renameTo(File(rootDirectory, "$id.osv"))) {
                            presentIds += id
                        } else {
                            // Restore failed; keep the entry so a later pass can retry.
                            markerIds += id
                        }
                    } else {
                        file.delete()
                    }
                }
                // A process death between ciphertext creation and index commit leaves a
                // file that no item references. The index was read successfully above, so
                // this is safe to reclaim.
                file.name.endsWith(".osv") -> {
                    val id = file.name.removeSuffix(".osv")
                    if (id !in indexedIds) {
                        file.delete()
                    } else {
                        presentIds += id
                    }
                }
                // AtomicFileWriter stages "<target>.<random>.tmp". The previous exact-name
                // match never cleaned those, so an interrupted index write leaked a
                // plaintext metadata copy that was never reclaimed.
                file.name.startsWith("$INDEX_FILE.") && file.name.endsWith(".tmp") -> file.delete()
            }
        }
        val lostIds = indexedIds - presentIds - markerIds
        if (lostIds.isNotEmpty()) {
            runCatching { writeItems(items.filterNot { it.id in lostIds }) }
        }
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
        val payload = JSONObject().put("version", INDEX_VERSION).put("items", array).toString()
        AtomicFileWriter.writeText(indexFile(), payload)
    }

    private fun sanitizeName(name: String): String =
        name.trim().ifBlank { "video" }.take(MAX_NAME_LENGTH)

    companion object {
        const val URI_SCHEME = com.path.player.core.model.MediaIdentity.VAULT_SCHEME
        const val INDEX_FILE = "index.json"
        const val INDEX_VERSION = 1
        const val MAX_NAME_LENGTH = 200

        fun create(context: Context): VaultRepository = VaultRepository(
            rootDirectory = File(context.applicationContext.filesDir, "vault"),
            keyProvider = AndroidKeystoreVaultKeyProvider(context.applicationContext)
        )
    }
}
