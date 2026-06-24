package eu.belaza.phs.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.belaza.phs.data.local.dao.DailySummaryDao
import eu.belaza.phs.data.local.dao.HealthSessionDao
import eu.belaza.phs.data.local.entity.DailySummaryEntity
import eu.belaza.phs.data.local.entity.HealthSessionEntity
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

data class TodayUiState(
    val date: String = "",
    val daily: DailySummaryEntity? = null,
    val sessions: List<HealthSessionEntity> = emptyList(),
    val loading: Boolean = true,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val dailySummaryDao: DailySummaryDao,
    private val healthSessionDao: HealthSessionDao,
) : ViewModel() {

    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()

    init { loadToday() }

    fun loadToday() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        viewModelScope.launch {
            val daily    = dailySummaryDao.getForDate(today)
            val sessions = healthSessionDao.getForDate(today)
            _state.value = TodayUiState(date = today, daily = daily, sessions = sessions, loading = false)
        }
    }
}
