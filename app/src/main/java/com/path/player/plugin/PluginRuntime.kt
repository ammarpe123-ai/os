package com.path.player.plugin

/**
 * Bounded execution of declarative subtitle transforms.
 *
 * The host never loads DEX or runs arbitrary plugin code in its process. A plugin may only carry
 * literal find/replace rules, and the sandbox enforces: the plugin is enabled, every declared
 * permission is granted by the host, the declared capability is supported, and both input and
 * output stay within fixed size limits. Rules cannot perform IO, network, reflection, or timing.
 */
object PluginSandbox {

    const val MAX_INPUT_CHARS = 8 * 1024
    const val MAX_OUTPUT_CHARS = 16 * 1024

    fun applySubtitleTransform(
        plugin: InstalledPlugin,
        input: String,
        grantedPermissions: Set<PluginPermission>
    ): String {
        if (!plugin.isEnabled) throw SecurityException("افزونه غیرفعال است.")
        if (!grantedPermissions.containsAll(plugin.manifest.permissions)) {
            throw SecurityException("افزونه مجوز لازم را ندارد.")
        }
        if (PluginCapability.SUBTITLE_TRANSFORM !in plugin.manifest.capabilities) {
            throw IllegalArgumentException("این افزونه قابلیت تبدیل زیرنویس ندارد.")
        }
        if (input.length > MAX_INPUT_CHARS) throw SecurityException("متن ورودی برای افزونه بیش از حد بلند است.")

        var output = input
        for (rule in plugin.manifest.rules) {
            output = output.replace(rule.find, rule.replace)
            if (output.length > MAX_OUTPUT_CHARS) {
                throw SecurityException("خروجی افزونه از حد مجاز بلندتر شد.")
            }
        }
        return output
    }

    data class SkippedPlugin(val pluginId: String, val reason: String)

    data class PipelineResult(
        val output: String,
        val applied: List<String>,
        val skipped: List<SkippedPlugin>
    )

    /**
     * Applies every enabled transform plugin in install order. Disabled plugins, plugins without the
     * transform capability, and plugins that fail their sandbox checks are skipped and reported; one
     * bad plugin must not abort the whole pipeline.
     */
    fun applyPipelineDetailed(
        plugins: List<InstalledPlugin>,
        input: String,
        grantedPermissions: Set<PluginPermission>
    ): PipelineResult {
        var output = input
        val applied = mutableListOf<String>()
        val skipped = mutableListOf<SkippedPlugin>()
        plugins.forEach { plugin ->
            val id = plugin.manifest.id
            when {
                !plugin.isEnabled -> skipped += SkippedPlugin(id, "افزونه غیرفعال است.")
                PluginCapability.SUBTITLE_TRANSFORM !in plugin.manifest.capabilities ->
                    skipped += SkippedPlugin(id, "قابلیت تبدیل زیرنویس ندارد.")
                else -> runCatching {
                    output = applySubtitleTransform(plugin, output, grantedPermissions)
                    applied += id
                }.onFailure { failure ->
                    skipped += SkippedPlugin(id, failure.message ?: "اجرای افزونه ناموفق بود.")
                }
            }
        }
        return PipelineResult(output, applied, skipped)
    }

    /** Applies every enabled transform plugin in install order, ignoring skipped plugins. */
    fun applyPipeline(
        plugins: List<InstalledPlugin>,
        input: String,
        grantedPermissions: Set<PluginPermission>
    ): String = applyPipelineDetailed(plugins, input, grantedPermissions).output
}
