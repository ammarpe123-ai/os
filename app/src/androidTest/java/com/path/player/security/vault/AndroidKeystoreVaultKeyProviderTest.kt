package com.path.player.security.vault

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device-only verification of the real Keystore path. Compiles in CI; execution requires a
 * device or emulator and is marked unrun in the OS 4.0 foundation report.
 */
@RunWith(AndroidJUnit4::class)
class AndroidKeystoreVaultKeyProviderTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun keyIsStableAndUsesAes256() {
        val first = AndroidKeystoreVaultKeyProvider(context).contentKey()
        val second = AndroidKeystoreVaultKeyProvider(context).contentKey()
        assertEquals(32, first.encoded?.size)
        assertArrayEquals(first.encoded, second.encoded)
    }

    @Test
    fun repositoryRoundTripsWithRealKeystore() {
        val repository = VaultRepository.create(context)
        assertTrue(repository.isAvailable())
        val payload = ByteArray(9_000) { it.toByte() }
        val item = repository.import(payload.inputStream(), "keystore-test.mp4", "video/mp4")
        try {
            val output = ByteArrayOutputStream()
            assertTrue(repository.export(item.id, output))
            assertArrayEquals(payload, output.toByteArray())
            assertTrue(repository.verify(item.id))
        } finally {
            repository.delete(item.id)
        }
    }
}
