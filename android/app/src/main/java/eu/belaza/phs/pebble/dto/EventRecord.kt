package eu.belaza.phs.pebble.dto

import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class PhsEventType(val code: Int) {
    SESSION_START(0), SESSION_END(1), DAILY_MARKER(2);
    companion object { fun fromCode(c: Int) = entries.firstOrNull { it.code == c } ?: SESSION_START }
}

enum class PhsSessionType(val code: Int) {
    UNKNOWN(0), SLEEP(1), WALK(2), RUN(3);
    companion object { fun fromCode(c: Int) = entries.firstOrNull { it.code == c } ?: UNKNOWN }
}

data class EventRecord(
    val ts: Long,
    val eventType: PhsEventType,
    val sessionType: PhsSessionType,
    val sessionStartTs: Long,
    val durationMin: Int,
) {
    companion object {
        const val SIZE = 14

        fun fromBytes(bytes: ByteArray): EventRecord {
            require(bytes.size == SIZE) { "EventRecord requires $SIZE bytes, got ${bytes.size}" }
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val ts             = buf.int.toLong() and 0xFFFFFFFFL
            val eventType      = PhsEventType.fromCode(buf.get().toInt() and 0xFF)
            val sessionType    = PhsSessionType.fromCode(buf.get().toInt() and 0xFF)
            val sessionStartTs = buf.int.toLong() and 0xFFFFFFFFL
            val durationMin    = buf.short.toInt() and 0xFFFF
            // 2 padding bytes ignored
            return EventRecord(ts, eventType, sessionType, sessionStartTs, durationMin)
        }
    }
}
