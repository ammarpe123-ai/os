package com.path.player.security.vault

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(UnstableApi::class)
class VaultDataSourceTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun opensAndSeeksEncryptedMediaByVaultUri() {
        val repository = VaultRepository.create(context)
        val payload = ByteArray(12_000) { (it * 3 % 251).toByte() }
        val item = repository.import(payload.inputStream(), "datasource.mp4", "video/mp4")
        try {
            val uri = Uri.parse("${VaultRepository.URI_SCHEME}://${item.id}")
            val factory = VaultDataSourceFactory(context, repository)

            val first = factory.createDataSource()
            try {
                assertEquals(payload.size.toLong(), first.open(DataSpec(uri)))
                val buffer = ByteArray(5_000)
                assertEquals(5_000, first.read(buffer, 0, buffer.size))
                assertArrayEquals(payload.copyOfRange(0, 5_000), buffer)
            } finally {
                first.close()
            }

            val second = factory.createDataSource()
            try {
                second.open(DataSpec(uri, 7_000L, C.LENGTH_UNSET.toLong()))
                val buffer = ByteArray(1_000)
                assertEquals(1_000, second.read(buffer, 0, buffer.size))
                assertArrayEquals(payload.copyOfRange(7_000, 8_000), buffer)
            } finally {
                second.close()
            }
        } finally {
            repository.delete(item.id)
        }
    }

    @Test
    fun failedOutOfRangeOpenReleasesTheReaderAndAllowsReuse() {
        val repository = VaultRepository.create(context)
        val payload = ByteArray(4_096) { (it % 251).toByte() }
        val item = repository.import(payload.inputStream(), "seek-failure.mp4", "video/mp4")
        try {
            val uri = Uri.parse("${VaultRepository.URI_SCHEME}://${item.id}")
            val dataSource = VaultDataSourceFactory(context, repository).createDataSource()
            try {
                try {
                    dataSource.open(DataSpec(uri, payload.size + 1L, C.LENGTH_UNSET.toLong()))
                    fail("An out-of-range seek must fail.")
                } catch (_: java.io.IOException) {
                    // Expected; open() must close the reader it created.
                }
                assertEquals(payload.size.toLong(), dataSource.open(DataSpec(uri)))
                val buffer = ByteArray(payload.size)
                assertEquals(payload.size, dataSource.read(buffer, 0, buffer.size))
                assertArrayEquals(payload, buffer)
            } finally {
                dataSource.close()
            }
        } finally {
            repository.delete(item.id)
        }
    }
}
