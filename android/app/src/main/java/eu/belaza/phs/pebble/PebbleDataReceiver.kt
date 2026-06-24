package eu.belaza.phs.pebble

import android.content.Context
import com.getpebble.android.kit.PebbleKit
import eu.belaza.phs.pebble.dto.EventRecord
import eu.belaza.phs.pebble.dto.MinuteRecord
import java.util.UUID

class PebbleDataReceiver(
    private val onMinute: (MinuteRecord) -> Unit,
    private val onEvent: (EventRecord) -> Unit
) : PebbleKit.PebbleDataLogReceiver(PEBBLE_APP_UUID) {

    override fun receiveData(context: Context, logUuid: UUID, data: ByteArray) {
        when {
            data.size % MinuteRecord.SIZE == 0 && data.size % EventRecord.SIZE != 0 -> {
                var offset = 0
                while (offset + MinuteRecord.SIZE <= data.size) {
                    onMinute(MinuteRecord.fromBytes(data.copyOfRange(offset, offset + MinuteRecord.SIZE)))
                    offset += MinuteRecord.SIZE
                }
            }
            data.size % EventRecord.SIZE == 0 -> {
                var offset = 0
                while (offset + EventRecord.SIZE <= data.size) {
                    onEvent(EventRecord.fromBytes(data.copyOfRange(offset, offset + EventRecord.SIZE)))
                    offset += EventRecord.SIZE
                }
            }
        }
    }
}
