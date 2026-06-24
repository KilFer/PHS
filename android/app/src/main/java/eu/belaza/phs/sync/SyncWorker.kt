package eu.belaza.phs.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import eu.belaza.phs.data.local.dao.DailySummaryDao
import eu.belaza.phs.data.local.dao.HealthSessionDao
import eu.belaza.phs.sync.dto.DailySummaryDto
import eu.belaza.phs.sync.dto.SessionDto
import retrofit2.HttpException
import java.util.concurrent.TimeUnit

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val healthSessionDao: HealthSessionDao,
    private val dailySummaryDao:  DailySummaryDao,
    private val dashboardApi:     DashboardApi,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            syncSessions()
            syncDaily()
            Result.success()
        } catch (e: java.io.IOException) {
            Result.retry()
        } catch (e: HttpException) {
            // Client errors (4xx) won't be fixed by retrying
            if (e.code() in 400..499) Result.failure() else Result.retry()
        } catch (e: Exception) {
            Result.failure()
        }
    }

    private suspend fun syncSessions() {
        val unsynced = healthSessionDao.getUnsynced()
        val now = System.currentTimeMillis() / 1000L
        if (unsynced.isEmpty()) return

        val dtos = unsynced.map { s ->
            SessionDto(
                id           = s.id,
                type         = s.type,
                start_ts     = s.startTs,
                end_ts       = s.endTs,
                duration_min = s.durationMin,
                steps        = s.steps,
                hr_avg       = s.hrAvg,
                hr_min       = s.hrMin,
                hr_max       = s.hrMax,
                zone1_min    = s.zone1Min,
                zone2_min    = s.zone2Min,
                zone3_min    = s.zone3Min,
                zone4_min    = s.zone4Min,
                zone5_min    = s.zone5Min,
                ongoing      = s.ongoing,
            )
        }

        val resp = dashboardApi.postSessions(SessionsBody(dtos))
        if (resp.isSuccessful) {
            unsynced.forEach { s -> healthSessionDao.markSynced(s.id, now) }
        }
    }

    private suspend fun syncDaily() {
        val unsynced = dailySummaryDao.getUnsynced()
        val now = System.currentTimeMillis() / 1000L
        if (unsynced.isEmpty()) return

        val dtos = unsynced.map { d ->
            DailySummaryDto(
                date              = d.date,
                steps             = d.steps,
                active_min        = d.activeMin,
                hr_avg            = d.hrAvg,
                sleep_min         = d.sleepMin,
                restful_sleep_min = d.restfulSleepMin,
                sleep_score       = d.sleepScore,
                vmc               = d.vmc,
            )
        }

        val resp = dashboardApi.postDaily(SummariesBody(dtos))
        if (resp.isSuccessful) {
            unsynced.forEach { d -> dailySummaryDao.markSynced(d.date, now) }
        }
    }

    companion object {
        const val WORK_NAME = "phs_sync"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS,
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
