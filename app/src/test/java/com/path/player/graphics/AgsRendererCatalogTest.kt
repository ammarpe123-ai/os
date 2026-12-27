package com.path.player.graphics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgsRendererCatalogTest {

    private fun caps(vulkan: Boolean) = AgsDeviceCapabilities(
        glEsVersion = "3.2",
        gpuVendor = "Qualcomm",
        gpuRenderer = "Adreno (TM) 740",
        glVersion = "OpenGL ES 3.2",
        vulkanSupported = vulkan,
        supportedAbis = listOf("arm64-v8a"),
        hdrDecodeSupported = true,
        pictureInPictureSupported = true,
        probedOnApi = 34
    )

    @Test
    fun `native Skia is the only technology reported active`() {
        val entries = AgsRendererCatalog.classify(caps(vulkan = true))
        val active = entries.filter { it.status == AgsTechStatus.ACTIVE }
        assertEquals(1, active.size)
        assertEquals(AgsRenderingTech.NATIVE_SKIA, active.single().tech)
    }

    @Test
    fun `roles are never conflated`() {
        val entries = AgsRendererCatalog.classify(caps(vulkan = true)).associateBy { it.tech }
        assertEquals(AgsTechRole.FRAMEWORK, entries.getValue(AgsRenderingTech.NATIVE_SKIA).tech.role)
        assertEquals(AgsTechRole.GRAPHICS_API, entries.getValue(AgsRenderingTech.OPENGL_ES).tech.role)
        assertEquals(AgsTechRole.GRAPHICS_API, entries.getValue(AgsRenderingTech.VULKAN).tech.role)
        assertEquals(AgsTechRole.RENDER_ENGINE, entries.getValue(AgsRenderingTech.FILAMENT).tech.role)
        assertEquals(AgsTechRole.TRANSLATION, entries.getValue(AgsRenderingTech.ANGLE).tech.role)
    }

    @Test
    fun `Filament and ANGLE are always not integrated`() {
        listOf(caps(vulkan = true), caps(vulkan = false), AgsDeviceCapabilities.unknown(1)).forEach { c ->
            val entries = AgsRendererCatalog.classify(c).associateBy { it.tech }
            assertEquals(AgsTechStatus.NOT_INTEGRATED, entries.getValue(AgsRenderingTech.FILAMENT).status)
            assertEquals(AgsTechStatus.NOT_INTEGRATED, entries.getValue(AgsRenderingTech.ANGLE).status)
        }
    }

    @Test
    fun `Vulkan availability follows the real device flag`() {
        assertEquals(
            AgsTechStatus.DEVICE_DEPENDENT,
            AgsRendererCatalog.entryFor(caps(vulkan = true), AgsRenderingTech.VULKAN).status
        )
        assertEquals(
            AgsTechStatus.UNAVAILABLE,
            AgsRendererCatalog.entryFor(caps(vulkan = false), AgsRenderingTech.VULKAN).status
        )
    }

    @Test
    fun `OpenGL ES is always a platform API, never active`() {
        val entry = AgsRendererCatalog.entryFor(caps(vulkan = true), AgsRenderingTech.OPENGL_ES)
        assertEquals(AgsTechStatus.PLATFORM_AVAILABLE, entry.status)
        assertTrue(entry.detail.contains("3.2"))
    }

    @Test
    fun `unknown capabilities stay conservative`() {
        val unknown = AgsDeviceCapabilities.unknown(1)
        assertFalse(unknown.hasGpuIdentity)
        assertFalse(unknown.vulkanSupported)
        assertEquals(1, unknown.probedOnApi)
        // Still yields a full, honest classification rather than crashing.
        assertEquals(AgsRenderingTech.entries.size, AgsRendererCatalog.classify(unknown).size)
    }
}
