package com.path.player.plugin

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * ECDSA P-256 signature trust for plugins.
 *
 * A plugin is only installable when its manifest bytes verify against an ECDSA public key that the
 * user's trust store already contains. ECDSA over SHA-256 is used because it is available on every
 * supported Android API level (unlike Ed25519, which needs API 33+). The fingerprint is a stable
 * identifier the UI can show so the user can compare keys out of band.
 */
object PluginSignature {

    private const val ALGORITHM = "SHA256withECDSA"

    fun verify(manifestBytes: ByteArray, signatureBase64: String, publicKeyBase64: String): Boolean =
        runCatching {
            val signature = Signature.getInstance(ALGORITHM)
            signature.initVerify(publicKey(publicKeyBase64))
            signature.update(manifestBytes)
            signature.verify(Base64.getDecoder().decode(signatureBase64))
        }.getOrDefault(false)

    fun sign(manifestBytes: ByteArray, privateKey: PrivateKey): String {
        val signature = Signature.getInstance(ALGORITHM)
        signature.initSign(privateKey)
        signature.update(manifestBytes)
        return Base64.getEncoder().encodeToString(signature.sign())
    }

    fun publicKey(publicKeyBase64: String): PublicKey =
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyBase64)))

    fun encode(publicKey: PublicKey): String = Base64.getEncoder().encodeToString(publicKey.encoded)

    /** SHA-256 fingerprint of the encoded public key, shown to the user as a trust anchor. */
    fun fingerprint(publicKeyBase64: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(Base64.getDecoder().decode(publicKeyBase64))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
