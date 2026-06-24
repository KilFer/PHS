package eu.belaza.phs.pebble

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import eu.belaza.phs.data.local.dao.DailySummaryDao
import eu.belaza.phs.data.local.dao.HealthSessionDao
import eu.belaza.phs.data.local.dao.RawMinuteDao
import eu.belaza.phs.data.local.entity.RawMinuteEntity
import eu.belaza.phs.pebble.dto.PhsEventType
import eu.belaza.phs.processing.ProcessingEngine
import eu.belaza.phs.sync.SyncWorker
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class PebbleService : Service() {

    @Inject lateinit var rawMinuteDao:     RawMinuteDao
    @Inject lateinit var healthSessionDao: HealthSessionDao
    @Inject lateinit var dailySummaryDao:  DailySummaryDao

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var dataReceiver: PebbleDataReceiver

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)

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
                        RawMinuteEntity(
                            ts           = record.ts,
                            steps        = record.steps,
                            vmc          = record.vmc,
                            orientation  = record.orientation,
                            heartRateBpm = record.heartRateBpm,
                            isInvalid    = record.isInvalid,
                        )
                    ))
                }
            },
            onEvent = { event ->
                scope.launch {
                    when (event.eventType) {
                        PhsEventType.SESSION_END -> processWindow(event.sessionStartTs, event.ts + 60L)
                        PhsEventType.DAILY_MARKER -> {
                            val date = dateFormat.format(Date(event.ts * 1000L))
                            reprocessDate(date)
                        }
                        else -> Unit
                    }
                }
            }
        )
        registerReceiver(dataReceiver, IntentFilter(dataReceiver.intentAction), Context.RECEIVER_NOT_EXPORTED)
    }

    /** Fetch unprocessed raw minutes in [startTs, endTs], run ProcessingEngine, persist results. */
    private suspend fun processWindow(startTs: Long, endTs: Long) {
        val rawEntities = rawMinuteDao.getUnprocessedInWindow(startTs, endTs)
        if (rawEntities.isEmpty()) return

        val result = ProcessingEngine.process(rawEntities)
        persistResult(result.sessions, result.dailySummaries)

        val now = System.currentTimeMillis() / 1000L
        rawMinuteDao.markProcessed(rawEntities.map { it.ts }, now)
    }

    /** Re-run processing for all raw minutes whose calendar date equals [date]. */
    private suspend fun reprocessDate(date: String) {
        // Fetch a broad 24-hour window for that date (00:00–23:59 UTC)
        // Using a simple date-prefix approach by fetching a window covering the full day
        val dayStartMs = dateFormat.parse(date)?.time ?: return
        val dayStartSec = dayStartMs / 1000L
        val dayEndSec   = dayStartSec + 24 * 60 * 60L

        // Use getAllInWindow to get ALL raw minutes in the date range, not just unprocessed ones.
        // This ensures DAILY_MARKER (end-of-day aggregation) includes previously processed data.
        val rawEntities = rawMinuteDao.getAllInWindow(dayStartSec, dayEndSec)
        if (rawEntities.isEmpty()) return

        val result = ProcessingEngine.process(rawEntities)
        persistResult(result.sessions, result.dailySummaries)

        val now = System.currentTimeMillis() / 1000L
        rawMinuteDao.markProcessed(rawEntities.map { it.ts }, now)
    }

    private suspend fun persistResult(
        sessions: List<eu.belaza.phs.data.local.entity.HealthSessionEntity>,
        summaries: List<eu.belaza.phs.data.local.entity.DailySummaryEntity>,
    ) {
        for (s in sessions) healthSessionDao.upsert(s)
        for (d in summaries) dailySummaryDao.upsert(d)
        SyncWorker.enqueue(applicationContext)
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
