package com.path.player.security.vault

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import com.path.player.core.model.MediaIdentity
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Routes `osvault://<id>` reads through the vault container and everything else through the
 * normal Media3 data source. Decryption happens in the MediaSessionService, so plaintext
 * never reaches disk and background playback keeps working.
 */
@UnstableApi
class VaultAwareDataSource(
    private val repository: VaultRepository,
    private val delegate: DataSource
) : BaseDataSource(true) {

    private var reader: VaultRandomAccessReader? = null
    private var currentUri: Uri? = null
    private var position: Long = 0L
    private var bytesRemaining: Long = 0L
    private var vaultMode: Boolean = false
    private var opened: Boolean = false

    override fun open(dataSpec: DataSpec): Long {
        close()
        currentUri = dataSpec.uri
        transferInitializing(dataSpec)
        val uriString = dataSpec.uri.toString()
        if (!MediaIdentity.isVault(uriString)) {
            vaultMode = false
            val length = delegate.open(dataSpec)
            transferStarted(dataSpec)
            opened = true
            return length
        }

        vaultMode = true
        // One canonical parser decides both "is this vault media" and "which item is it".
        // A malformed vault URI is rejected here instead of falling through to the plain
        // data source, so the two answers can never disagree.
        val id = MediaIdentity.vaultItemId(uriString)
            ?: throw IOException("Vault URI does not contain a valid item id.")
        val vaultReader = repository.openReader(id)
            ?: throw FileNotFoundException("Vault item is unavailable: $id")
        try {
            if (dataSpec.position < 0L || dataSpec.position > vaultReader.plaintextLength) {
                throw IOException("Seek position is outside the vault item.")
            }
            val available = vaultReader.plaintextLength - dataSpec.position
            val requested = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
                available
            } else {
                minOf(dataSpec.length, available)
            }
            reader = vaultReader
            position = dataSpec.position
            bytesRemaining = requested
            transferStarted(dataSpec)
            opened = true
            return requested
        } catch (failure: Throwable) {
            // openReader() already holds a file handle; a rejected seek must not leak it.
            runCatching { vaultReader.close() }
            throw failure
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!vaultMode) return delegate.read(buffer, offset, length)
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        val wanted = minOf(length.toLong(), bytesRemaining).toInt()
        val read = reader?.read(position, buffer, offset, wanted) ?: return C.RESULT_END_OF_INPUT
        if (read == -1) return C.RESULT_END_OF_INPUT
        position += read
        bytesRemaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri = currentUri ?: Uri.EMPTY

    override fun close() {
        val wasOpened = opened
        try {
            reader?.close()
            reader = null
            if (!vaultMode) delegate.close()
        } finally {
            position = 0L
            bytesRemaining = 0L
            currentUri = null
            vaultMode = false
            opened = false
            if (wasOpened) transferEnded()
        }
    }
}

@UnstableApi
class VaultDataSourceFactory(
    context: Context,
    private val repository: VaultRepository
) : DataSource.Factory {
    private val applicationContext = context.applicationContext

    override fun createDataSource(): DataSource = VaultAwareDataSource(
        repository = repository,
        delegate = DefaultDataSource.Factory(applicationContext).createDataSource()
    )
}
