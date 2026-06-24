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
        when (data.size) {
            MinuteRecord.SIZE -> onMinute(MinuteRecord.fromBytes(data))
            EventRecord.SIZE  -> onEvent(EventRecord.fromBytes(data))
        }
    }
}
