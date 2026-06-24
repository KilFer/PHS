package eu.belaza.phs.sync

import com.google.gson.annotations.SerializedName
import eu.belaza.phs.sync.dto.DailySummaryDto
import eu.belaza.phs.sync.dto.SessionDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

data class SessionsBody(
    @SerializedName("sessions") val sessions: List<SessionDto>,
)

data class SummariesBody(
    @SerializedName("summaries") val summaries: List<DailySummaryDto>,
)

interface DashboardApi {
    @POST("api/phs/sessions")
    suspend fun postSessions(@Body body: SessionsBody): Response<Unit>

    @POST("api/phs/daily")
    suspend fun postDaily(@Body body: SummariesBody): Response<Unit>
}
