package eu.belaza.phs.pebble.dto

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class MinuteRecord(
    val ts: Long,
    val steps: Int,
    val vmc: Int,
    val orientation: Int,
    val heartRateBpm: Int,  // 0 = not available
    val isInvalid: Boolean,
    val hrValid: Boolean,
) {
    companion object {
        const val SIZE = 12

        fun fromBytes(bytes: ByteArray): MinuteRecord {
            require(bytes.size == SIZE) { "MinuteRecord requires $SIZE bytes, got ${bytes.size}" }
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val ts          = buf.int.toLong() and 0xFFFFFFFFL
            val steps       = buf.short.toInt() and 0xFFFF
            val vmc         = buf.short.toInt() and 0xFFFF
            val orientation = buf.get().toInt() and 0xFF
            val hrBpm       = buf.get().toInt() and 0xFF
            val flags       = buf.get().toInt()
            // buf.get() — padding byte, ignored
            return MinuteRecord(
                ts            = ts,
                steps         = steps,
                vmc           = vmc,
                orientation   = orientation,
                heartRateBpm  = hrBpm,
                isInvalid     = (flags and 0x01) != 0,
                hrValid       = (flags and 0x02) != 0,
            )
        }
    }
}
