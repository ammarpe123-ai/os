package com.path.player.plugin

import org.json.JSONObject

/** Capability identifiers a plugin may declare. Unknown capabilities are rejected. */
object PluginCapability {
    const val SUBTITLE_TRANSFORM = "subtitle.transform"
    val supported: Set<String> = setOf(SUBTITLE_TRANSFORM)
}

/**
 * The fixed permission allowlist. There is deliberately no network, filesystem, or arbitrary
 * intent permission: a plugin can only be granted capabilities the host already understands.
 */
enum class PluginPermission(val description: String) {
    READ_TRANSCRIPT("خواندن متن زیرنویس"),
    READ_MEDIA_METADATA("خواندن فرادادهٔ رسانه"),
    SEEK_PLAYBACK("جابه‌جایی زمان پخش"),
    SHOW_SUBTITLE_OVERLAY("نمایش لایهٔ زیرنویس"),
    READ_SETTINGS("خواندن تنظیمات");

    companion object {
        fun fromId(id: String): PluginPermission? = entries.firstOrNull { it.name == id }
    }
}

data class PluginRule(val find: String, val replace: String)

/**
 * A validated, versioned plugin manifest.
 *
 * Parsing is strict: unknown permissions/capabilities, a bad id or version, an unsupported API
 * version, path-like entry points, oversized fields, and a transform capability without rules are
 * all rejected. This is the trust boundary that runs before anything is stored or executed.
 */
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val apiVersion: Int,
    val entryPoint: String,
    val permissions: Set<PluginPermission>,
    val capabilities: Set<String>,
    val rules: List<PluginRule>,
    val author: String? = null,
    val description: String? = null
) {
    companion object {
        const val SUPPORTED_API_VERSION = 1
        const val MAX_MANIFEST_BYTES = 32 * 1024
        const val MAX_RULES = 100
        const val MAX_RULE_FIND = 200
        const val MAX_RULE_REPLACE = 500

        private val ID_PATTERN = Regex("^[a-z][a-z0-9_]*(\\.[a-z0-9_]+)+$")
        private val VERSION_PATTERN = Regex("^\\d+\\.\\d+\\.\\d+$")
        private val ENTRY_PATTERN = Regex("^[a-z][a-z0-9_]{0,63}$")
        private val CAPABILITY_PATTERN = Regex("^[a-z][a-z0-9_.]{0,63}$")

        fun parse(raw: ByteArray): PluginManifest {
            require(raw.size in 1..MAX_MANIFEST_BYTES) { "حجم مانیفست افزونه خارج از محدوده است." }
            val json = runCatching { JSONObject(String(raw, Charsets.UTF_8)) }
                .getOrElse { throw IllegalArgumentException("مانیفست افزونه JSON معتبر نیست.") }

            val id = json.optString("id").trim()
            require(ID_PATTERN.matches(id)) { "شناسهٔ افزونه معتبر نیست." }

            val name = json.optString("name").trim()
            require(name.isNotBlank() && name.length <= 80) { "نام افزونه معتبر نیست." }

            val version = json.optString("version").trim()
            require(VERSION_PATTERN.matches(version)) { "نسخهٔ افزونه باید به شکل x.y.z باشد." }

            val apiVersion = json.optInt("apiVersion", -1)
            require(apiVersion in 1..SUPPORTED_API_VERSION) { "نسخهٔ API افزونه پشتیبانی نمی‌شود." }

            val entryPoint = json.optString("entryPoint").trim()
            require(ENTRY_PATTERN.matches(entryPoint)) { "نقطهٔ ورود افزونه معتبر نیست." }

            val permissionsJson = json.optJSONArray("permissions")
            val permissions = LinkedHashSet<PluginPermission>()
            if (permissionsJson != null) {
                require(permissionsJson.length() <= 8) { "تعداد مجوزهای افزونه بیش از حد مجاز است." }
                for (index in 0 until permissionsJson.length()) {
                    val id0 = permissionsJson.optString(index)
                    val permission = PluginPermission.fromId(id0)
                        ?: throw IllegalArgumentException("مجوز ناشناخته در افزونه: $id0")
                    permissions += permission
                }
            }

            val capabilitiesJson = json.optJSONArray("capabilities")
            val capabilities = LinkedHashSet<String>()
            if (capabilitiesJson != null) {
                require(capabilitiesJson.length() in 1..8) { "قابلیت‌های افزونه معتبر نیست." }
                for (index in 0 until capabilitiesJson.length()) {
                    val capability = capabilitiesJson.optString(index).trim()
                    require(CAPABILITY_PATTERN.matches(capability)) { "قابلیت افزونه معتبر نیست." }
                    require(capability in PluginCapability.supported) { "قابلیت پشتیبانی‌نشده: $capability" }
                    capabilities += capability
                }
            }
            require(capabilities.isNotEmpty()) { "افزونه باید دست‌کم یک قابلیت داشته باشد." }

            val rules = ArrayList<PluginRule>()
            val rulesJson = json.optJSONArray("rules")
            if (rulesJson != null) {
                require(rulesJson.length() <= MAX_RULES) { "تعداد قواعد افزونه بیش از حد مجاز است." }
                for (index in 0 until rulesJson.length()) {
                    val rule = rulesJson.optJSONObject(index)
                        ?: throw IllegalArgumentException("قاعدهٔ افزونه در جایگاه ${index + 1} یک شیء معتبر نیست.")
                    val find = rule.optString("find")
                    val replace = rule.optString("replace")
                    require(find.isNotBlank() && find.length <= MAX_RULE_FIND) { "الگوی قاعدهٔ افزونه معتبر نیست." }
                    require(replace.length <= MAX_RULE_REPLACE) { "مقدار جایگزینی قاعدهٔ افزونه بیش از حد بلند است." }
                    rules += PluginRule(find, replace)
                }
            }
            if (PluginCapability.SUBTITLE_TRANSFORM in capabilities) {
                require(rules.isNotEmpty()) { "افزونهٔ تبدیل زیرنویس باید دست‌کم یک قاعده داشته باشد." }
            }

            return PluginManifest(
                id = id,
                name = name,
                version = version,
                apiVersion = apiVersion,
                entryPoint = entryPoint,
                permissions = permissions,
                capabilities = capabilities,
                rules = rules,
                author = json.optString("author").takeIf { it.isNotBlank() },
                description = json.optString("description").takeIf { it.isNotBlank() }
            )
        }
    }
}
