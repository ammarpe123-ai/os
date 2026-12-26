package com.path.player.core.model

/**
 * Single, shared redaction grammar for vault media references in unencrypted payloads.
 *
 * Several stores keep a raw copy of a payload they could not parse ("quarantine") so nothing is
 * lost. That copy is plaintext, so every vault reference inside it must be redacted first —
 * otherwise the quarantine step that protects the user's data leaks the very identifiers it is
 * meant to protect.
 *
 * The pattern must stay in lock-step with [MediaIdentity.isVault], which is the authority on what
 * counts as a vault URI: the scheme is matched case-insensitively and covers the opaque
 * `osvault:<id>`, the `osvault://<id>` and the `osvault:///<id>` forms. Keeping the rule in one
 * place is the point: an earlier split had drifted, with one store matching `osvault:` only in
 * lower case, so a `OSVAULT://…` reference survived its quarantine copy.
 */
object VaultReferenceRedaction {
    /** Replacement marker. It intentionally contains no letters that could re-form a URI. */
    const val MARKER = "[redacted]"

    /**
     * Matches a vault URI up to the first character that cannot appear unescaped inside a JSON
     * string value or that separates JSON structure (whitespace, quote, apostrophe, comma, closing
     * brace/bracket). Org.json escapes `"` as `\"`, so a raw payload never has a literal quote
     * inside a value.
     */
    private val PATTERN = Regex("(?i)osvault:[^\\s\"',}\\]]*")

    fun redact(raw: String): String = if (raw.isEmpty()) raw else raw.replace(PATTERN, MARKER)

    /** True when [raw] still contains something [MediaIdentity.isVault] would accept. */
    fun containsVaultReference(raw: String): Boolean = PATTERN.containsMatchIn(raw)
}
