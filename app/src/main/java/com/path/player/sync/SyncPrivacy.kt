package com.path.player.sync

/**
 * Privacy decision for the local-sync card.
 *
 * Both sides of pairing carry a real secret: the host shows the generated pairing key, and a device
 * joining shows the key the user is typing. A screenshot / screen recording / cast must be blocked
 * for either, not only for the host key, so the join field cannot leak the secret while it is being
 * entered. Pure so the rule is unit-tested; the composable feeds the result to [OsSecureWindow].
 */
object SyncPrivacy {
    fun secretVisible(hostSecretPresent: Boolean, joinSecretInput: String): Boolean =
        hostSecretPresent || joinSecretInput.isNotBlank()
}
