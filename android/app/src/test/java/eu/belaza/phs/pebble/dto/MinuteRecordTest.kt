package eu.belaza.phs.pebble.dto

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MinuteRecordTest {

    private fun buildMinuteBytes(
        ts: Int = 1750000000.toInt(),
        steps: Short = 120,
        vmc: Short = 500,
        orientation: Byte = 0x44,
        heartRateBpm: Byte = 72,
        flags: Byte = 0b00000010,  // bit1 = hr_valid
        pad: Byte = 0
    ): ByteArray {
        val buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(ts)
        buf.putShort(steps)
        buf.putShort(vmc)
        buf.put(orientation)
        buf.put(heartRateBpm)
        buf.put(flags)
        buf.put(pad)
        return buf.array()
    }

    @Test
    fun `parses all fields correctly`() {
        val bytes = buildMinuteBytes(
            ts = 1750000000.toInt(), steps = 120, vmc = 500,
            orientation = 0x44, heartRateBpm = 72, flags = 0b00000010
        )
        val record = MinuteRecord.fromBytes(bytes)
        assertEquals(1750000000L, record.ts)
        assertEquals(120, record.steps)
        assertEquals(500, record.vmc)
        assertEquals(0x44, record.orientation)
        assertEquals(72, record.heartRateBpm)
        assertFalse(record.isInvalid)
        assertTrue(record.hrValid)
    }

    @Test
    fun `is_invalid flag parsed from bit0`() {
        val bytes = buildMinuteBytes(flags = 0b00000001)
        val record = MinuteRecord.fromBytes(bytes)
        assertTrue(record.isInvalid)
        assertFalse(record.hrValid)
    }

    @Test
    fun `heartRateBpm 0 when platform has no HRM`() {
        val bytes = buildMinuteBytes(heartRateBpm = 0, flags = 0)
        val record = MinuteRecord.fromBytes(bytes)
        assertEquals(0, record.heartRateBpm)
        assertFalse(record.hrValid)
    }

    @Test
    fun `fromBytes requires exactly 12 bytes`() {
        assertThrows(IllegalArgumentException::class.java) {
            MinuteRecord.fromBytes(ByteArray(11))
        }
    }
}
