package com.path.player.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingSecretTest {

    private val secret = PairingSecret.generate()

    @Test
    fun `the displayed code is accepted`() {
        assertTrue(secret.verifyCode(secret.displayCode()))
    }

    @Test
    fun `a code with surrounding or embedded characters is rejected`() {
        val code = secret.displayCode()
        // Filtering used to coerce these into a match; each must be rejected outright.
        assertFalse(secret.verifyCode(" $code"))
        assertFalse(secret.verifyCode("$code "))
        assertFalse(secret.verifyCode("${code.take(2)} ${code.drop(2)}"))
        assertFalse(secret.verifyCode("abc$code"))
        assertFalse(secret.verifyCode("${code}def"))
    }

    @Test
    fun `a short or long code is rejected`() {
        val code = secret.displayCode()
        assertFalse(secret.verifyCode(code.dropLast(1)))
        assertFalse(secret.verifyCode(code + "0"))
        assertFalse(secret.verifyCode(""))
    }

    @Test
    fun `non-ascii unicode digits are rejected`() {
        // Arabic-Indic / Persian digits render like digits but are not the ASCII code shown.
        val unicodeDigits = secret.displayCode()
            .map { (it - '0' + '\u0660'.code).toChar() }
            .joinToString("")
        assertFalse(secret.verifyCode(unicodeDigits))
    }
}
