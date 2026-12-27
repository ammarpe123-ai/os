package com.path.player.graphics

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import com.path.player.os4.AndroidMediaCapabilityProbe

/**
 * Reads the real graphics capabilities of the device. The GPU vendor/renderer/version strings
 * come from a throwaway EGL context (never hard-coded, never from a device-name lookup), the
 * GLES version from `ActivityManager`, and Vulkan support from the platform feature flag.
 *
 * This touches EGL, so callers must invoke it off the main thread.
 */
object AgsCapabilityProbe {

    fun probe(context: Context): AgsDeviceCapabilities {
        val appContext = context.applicationContext

        val glEsVersion = runCatching {
            appContext.getSystemService(ActivityManager::class.java)
                ?.deviceConfigurationInfo?.glEsVersion
                .orEmpty()
        }.getOrDefault("")

        val (vendor, renderer, glVersion) = readGpuStrings()

        val vulkanSupported = runCatching {
            appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION)
        }.getOrDefault(false)

        val abis = runCatching { Build.SUPPORTED_ABIS?.toList().orEmpty() }.getOrDefault(emptyList())

        // Reuse the existing MediaCodec/PackageManager probe for HDR and PiP so there is one
        // decoder-truth source across the app.
        val report = runCatching { AndroidMediaCapabilityProbe.probe(appContext) }.getOrNull()
        val pip = report?.pictureInPictureSupported ?: runCatching {
            appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        }.getOrDefault(false)

        return AgsDeviceCapabilities(
            glEsVersion = glEsVersion,
            gpuVendor = vendor?.takeIf { it.isNotBlank() },
            gpuRenderer = renderer?.takeIf { it.isNotBlank() },
            glVersion = glVersion?.takeIf { it.isNotBlank() },
            vulkanSupported = vulkanSupported,
            supportedAbis = abis,
            hdrDecodeSupported = report?.hdrSupported ?: false,
            pictureInPictureSupported = pip,
            probedOnApi = Build.VERSION.SDK_INT
        )
    }

    /** Returns (vendor, renderer, version) from a real GLES context, or nulls on any failure. */
    private fun readGpuStrings(): Triple<String?, String?, String?> {
        var display = EGL14.EGL_NO_DISPLAY
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return Triple(null, null, null)

            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return Triple(null, null, null)

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfig, 0) ||
                numConfig[0] == 0
            ) {
                return Triple(null, null, null)
            }
            val config = configs[0] ?: return Triple(null, null, null)

            val contextAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE
            )
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            if (context == EGL14.EGL_NO_CONTEXT) return Triple(null, null, null)

            val surfaceAttribs = intArrayOf(
                EGL14.EGL_WIDTH, 1,
                EGL14.EGL_HEIGHT, 1,
                EGL14.EGL_NONE
            )
            surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttribs, 0)
            if (surface == EGL14.EGL_NO_SURFACE) return Triple(null, null, null)

            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                return Triple(null, null, null)
            }

            Triple(
                GLES20.glGetString(GLES20.GL_VENDOR),
                GLES20.glGetString(GLES20.GL_RENDERER),
                GLES20.glGetString(GLES20.GL_VERSION)
            )
        } catch (t: Throwable) {
            Triple(null, null, null)
        } finally {
            runCatching {
                EGL14.eglMakeCurrent(
                    display,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                if (display != EGL14.EGL_NO_DISPLAY) EGL14.eglTerminate(display)
            }
        }
    }
}
