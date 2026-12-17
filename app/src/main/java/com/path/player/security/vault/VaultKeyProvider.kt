package com.path.player.security.vault

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Supplies the AES-256 content key used by the vault container. */
interface VaultKeyProvider {
    fun contentKey(): SecretKey
}

/** Thrown when the platform keystore cannot provide a usable key. */
class VaultUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Android Keystore backed key management.
 *
 * The Keystore holds a non-exportable AES-256 wrapping key. The vault content key (a random
 * 256-bit data key) is wrapped by that key and stored as ciphertext in app-private prefs.
 * Only the data key is used for chunk encryption, which lets the container choose its own
 * per-chunk nonces while keeping the Keystore key randomized as required.
 */
class AndroidKeystoreVaultKeyProvider(context: Context) : VaultKeyProvider {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cached: SecretKey? = null

    @Synchronized
    override fun contentKey(): SecretKey {
        cached?.let { return it }
        val wrappingKey = try {
            getOrCreateWrappingKey()
        } catch (error: Throwable) {
            throw VaultUnavailableException("Android Keystore is not available for the vault.", error)
        }
        val stored = preferences.getString(KEY_WRAPPED_DATA_KEY, null)
        val dataKeyBytes = when {
            stored == null -> createAndStoreDataKey(wrappingKey)
            stored.isBlank() -> throw VaultUnavailableException("Stored vault key is malformed.")
            else -> unwrapDataKey(stored, wrappingKey)
        }
        return SecretKeySpec(dataKeyBytes, "AES").also { cached = it }
    }

    /** Removes the wrapped data key. Ciphertexts become unrecoverable, which is intended. */
    @Synchronized
    fun clearWrappedKey(): Boolean {
        cached = null
        return preferences.edit().remove(KEY_WRAPPED_DATA_KEY).commit()
    }

    private fun getOrCreateWrappingKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(WRAPPING_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                WRAPPING_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun createAndStoreDataKey(wrappingKey: SecretKey): ByteArray {
        val dataKey = ByteArray(32).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance(WRAP_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey)
        val cipherText = cipher.doFinal(dataKey)
        val encoded = VaultKeyEnvelope.encode(cipher.iv, cipherText)
        if (!preferences.edit().putString(KEY_WRAPPED_DATA_KEY, encoded).commit()) {
            dataKey.fill(0)
            throw VaultUnavailableException("Could not persist the vault data key.")
        }
        return dataKey
    }

    private fun unwrapDataKey(stored: String, wrappingKey: SecretKey): ByteArray {
        val envelope = VaultKeyEnvelope.parse(stored)
        return try {
            val cipher = Cipher.getInstance(WRAP_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, wrappingKey, GCMParameterSpec(128, envelope.iv))
            cipher.doFinal(envelope.cipherText)
        } catch (error: Throwable) {
            throw VaultUnavailableException("Stored vault key cannot be unwrapped on this device.", error)
        }
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val WRAPPING_ALIAS = "os.vault.wrap"
        const val PREFERENCES_NAME = "os_vault_keys"
        const val KEY_WRAPPED_DATA_KEY = "wrapped_data_key"
        private const val WRAP_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

/** Versioned text envelope for the Keystore-wrapped data key. */
internal object VaultKeyEnvelope {
    data class Parsed(val iv: ByteArray, val cipherText: ByteArray)

    fun encode(iv: ByteArray, cipherText: ByteArray): String =
        "v1:" + Base64.getEncoder().encodeToString(iv) + ":" +
            Base64.getEncoder().encodeToString(cipherText)

    fun parse(stored: String): Parsed {
        val parts = stored.split(':')
        if (parts.size != 3 || parts[0] != "v1") {
            throw VaultUnavailableException("Stored vault key is malformed.")
        }
        return try {
            val iv = Base64.getDecoder().decode(parts[1])
            val cipherText = Base64.getDecoder().decode(parts[2])
            if (iv.isEmpty() || cipherText.isEmpty()) {
                throw VaultUnavailableException("Stored vault key is malformed.")
            }
            Parsed(iv, cipherText)
        } catch (error: VaultUnavailableException) {
            throw error
        } catch (error: Throwable) {
            throw VaultUnavailableException("Stored vault key is malformed.", error)
        }
    }
}

/** Deterministic test provider. Never used by the shipping app. */
class SoftwareVaultKeyProvider(
    private val keyBytes: ByteArray = ByteArray(32).also(SecureRandom()::nextBytes)
) : VaultKeyProvider {
    init {
        require(keyBytes.size == 32) { "Software vault key must be 256-bit." }
    }

    override fun contentKey(): SecretKey = SecretKeySpec(keyBytes, "AES")
}
