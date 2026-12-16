package com.path.player.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginSandboxTest {

    private fun plugin(
        rules: List<PluginRule>,
        state: PluginState = PluginState.ENABLED,
        permissions: Set<PluginPermission> = setOf(PluginPermission.READ_TRANSCRIPT)
    ): InstalledPlugin {
        val manifest = PluginManifest(
            id = "com.path.demo.plugin",
            name = "نمونه",
            version = "1.0.0",
            apiVersion = 1,
            entryPoint = "demo",
            permissions = permissions,
            capabilities = setOf(PluginCapability.SUBTITLE_TRANSFORM),
            rules = rules
        )
        return InstalledPlugin(manifest, "{}", "sig", "key", state, 0L, "fingerprint")
    }

    private val digits = listOf(
        PluginRule("0", "۰"), PluginRule("1", "۱"), PluginRule("2", "۲"), PluginRule("3", "۳")
    )

    @Test
    fun `applies declared rules`() {
        val output = PluginSandbox.applySubtitleTransform(
            plugin(digits), "0123", setOf(PluginPermission.READ_TRANSCRIPT)
        )
        assertEquals("۰۱۲۳", output)
    }

    @Test
    fun `disabled plugin cannot run`() {
        assertSecurity {
            PluginSandbox.applySubtitleTransform(
                plugin(digits, state = PluginState.DISABLED), "0123", setOf(PluginPermission.READ_TRANSCRIPT)
            )
        }
    }

    @Test
    fun `plugin without granted permission cannot run`() {
        assertSecurity {
            PluginSandbox.applySubtitleTransform(plugin(digits), "0123", grantedPermissions = emptySet())
        }
    }

    @Test
    fun `oversized input is rejected`() {
        assertSecurity {
            PluginSandbox.applySubtitleTransform(
                plugin(digits), "1".repeat(PluginSandbox.MAX_INPUT_CHARS + 1), setOf(PluginPermission.READ_TRANSCRIPT)
            )
        }
    }

    @Test
    fun `oversized output is rejected`() {
        assertSecurity {
            PluginSandbox.applySubtitleTransform(
                plugin(listOf(PluginRule("a", "x".repeat(500)))),
                "a".repeat(1_000),
                setOf(PluginPermission.READ_TRANSCRIPT)
            )
        }
    }

    @Test
    fun `pipeline applies every transform plugin`() {
        val first = plugin(digits)
        val second = plugin(listOf(PluginRule("۴", "4")))
        val output = PluginSandbox.applyPipeline(
            listOf(first, second), "0123", setOf(PluginPermission.READ_TRANSCRIPT)
        )
        assertEquals("۰۱۲۳", output)
    }

    @Test
    fun `pipeline skips disabled plugins instead of aborting`() {
        val disabled = plugin(digits, state = PluginState.DISABLED)
        val enabled = plugin(listOf(PluginRule("4", "۴")))
        val result = PluginSandbox.applyPipelineDetailed(
            listOf(disabled, enabled), "01234", setOf(PluginPermission.READ_TRANSCRIPT)
        )
        assertEquals("0123۴", result.output)
        assertEquals(1, result.applied.size)
        assertEquals(1, result.skipped.size)
        assertEquals(disabled.manifest.id, result.skipped.single().pluginId)
    }

    @Test
    fun `pipeline isolates a plugin that fails its permission check`() {
        val denied = plugin(
            digits,
            permissions = setOf(PluginPermission.READ_TRANSCRIPT, PluginPermission.READ_MEDIA_METADATA)
        )
        val allowed = plugin(listOf(PluginRule("4", "۴")))
        val result = PluginSandbox.applyPipelineDetailed(
            listOf(denied, allowed), "01234", setOf(PluginPermission.READ_TRANSCRIPT)
        )
        assertEquals("0123۴", result.output)
        assertEquals(listOf(allowed.manifest.id), result.applied)
        assertEquals(1, result.skipped.size)
    }

    private fun assertSecurity(block: () -> Unit) {
        var failed = false
        try {
            block()
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }
}
