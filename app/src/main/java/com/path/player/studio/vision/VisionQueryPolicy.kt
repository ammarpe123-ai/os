package com.path.player.studio.vision

/**
 * Pure consent policy for the optional Persian→English query translation used by on-device
 * vision label matching. The question is only translated when the caller explicitly opted in;
 * selecting a Persian question alone never triggers a model download.
 */
object VisionQueryPolicy {
    fun hasPersianScript(question: String): Boolean = question.any { it.code in 0x0600..0x06FF }

    fun shouldTranslate(question: String, allowModelDownload: Boolean): Boolean =
        allowModelDownload && hasPersianScript(question)

    fun downloadRequiresWifi(allowMeteredDownload: Boolean): Boolean = !allowMeteredDownload
}
