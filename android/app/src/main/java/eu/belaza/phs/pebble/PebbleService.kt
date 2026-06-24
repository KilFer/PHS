package eu.belaza.phs.pebble

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import eu.belaza.phs.data.local.dao.RawMinuteDao
import eu.belaza.phs.data.local.entity.RawMinuteEntity
import eu.belaza.phs.pebble.dto.PhsEventType
import eu.belaza.phs.processing.ProcessingEngine
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class PebbleService : Service() {

    @Inject lateinit var rawMinuteDao: RawMinuteDao
    @Inject lateinit var processingEngine: ProcessingEngine

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var dataReceiver: PebbleDataReceiver

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        registerReceivers()
    }

    private fun registerReceivers() {
        dataReceiver = PebbleDataReceiver(
            onMinute = { record ->
                scope.launch {
                    rawMinuteDao.insert(listOf(
                        RawMinuteEntity(record.ts, record.steps, record.vmc, record.orientation, record.heartRateBpm, record.isInvalid)
                    ))
                }
            },
            onEvent = { event ->
                scope.launch {
                    when (event.eventType) {
                        PhsEventType.SESSION_END  -> processingEngine.processSession(event)
                        PhsEventType.DAILY_MARKER -> {
                            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                                .format(Date(event.ts * 1000L))
                            processingEngine.recalculateDay(date)
                        }
                        else -> Unit
                    }
                }
            }
        )
        registerReceiver(dataReceiver, IntentFilter(dataReceiver.intentAction), Context.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(dataReceiver)
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, NOTIF_CHANNEL_ID)
            .setContentTitle("PHS")
            .setContentText("Sincronizando con Pebble")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()

    private fun createNotificationChannel() {
        val channel = NotificationChannel(NOTIF_CHANNEL_ID, "PHS Service", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        fun start(context: Context) =
            context.startForegroundService(Intent(context, PebbleService::class.java))
    }
}
