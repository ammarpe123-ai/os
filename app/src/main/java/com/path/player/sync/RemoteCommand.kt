package com.path.player.sync

enum class RemoteCommandType(val wire: String) {
    PLAY("play"),
    PAUSE("pause"),
    SEEK_TO("seek_to"),
    SET_VOLUME("set_volume"),
    SET_SPEED("set_speed"),
    NEXT("next"),
    PREVIOUS("previous"),
    STOP("stop");

    companion object {
        fun fromWire(value: String): RemoteCommandType? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * A bounded remote-control command. Only this fixed allowlist can cross the channel; there is no
 * generic "run action" escape hatch. Every parameter is range-checked before it is accepted.
 */
data class RemoteCommand(val type: RemoteCommandType, val value: Double? = null) {
    init {
        when (type) {
            RemoteCommandType.SEEK_TO -> require(value != null && value in 0.0..MAX_SEEK_MS) {
                "زمان جست‌وجو خارج از محدودهٔ مجاز است."
            }
            RemoteCommandType.SET_VOLUME -> require(value != null && value in 0.0..1.0) {
                "میزان صدا باید بین ۰ و ۱ باشد."
            }
            RemoteCommandType.SET_SPEED -> require(value != null && value in MIN_SPEED..MAX_SPEED) {
                "سرعت پخش خارج از محدودهٔ مجاز است."
            }
            else -> require(value == null) { "این فرمان پارامتر نمی‌پذیرد." }
        }
    }

    fun wireValue(): String = value?.toString().orEmpty()

    companion object {
        const val MAX_SEEK_MS = 24.0 * 60.0 * 60.0 * 1_000.0
        const val MIN_SPEED = 0.25
        const val MAX_SPEED = 4.0

        fun from(type: RemoteCommandType, rawValue: String?): RemoteCommand {
            val value = rawValue?.takeIf { it.isNotBlank() }?.toDoubleOrNull()
            return RemoteCommand(type, value)
        }
    }
}
