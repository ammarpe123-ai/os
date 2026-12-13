package com.path.player.studio.asr

/**
 * Probes whether the bundled Vosk JNI library can actually be loaded on this
 * device. Class initialisation registers the native methods through JNA, so a
 * missing ABI or a broken native library is detected before the UI claims the
 * runtime is ready.
 */
object VoskRuntime {
    private val available: Boolean by lazy {
        runCatching {
            Class.forName("org.vosk.LibVosk", true, VoskRuntime::class.java.classLoader)
        }.isSuccess
    }

    fun isAvailable(): Boolean = available
}
