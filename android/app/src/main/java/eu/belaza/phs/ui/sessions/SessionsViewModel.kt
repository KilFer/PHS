package eu.belaza.phs.ui.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import eu.belaza.phs.data.local.dao.HealthSessionDao
import eu.belaza.phs.data.local.entity.HealthSessionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionsViewModel @Inject constructor(
    private val healthSessionDao: HealthSessionDao,
) : ViewModel() {
    private val _sessions = MutableStateFlow<List<HealthSessionEntity>>(emptyList())
    val sessions = _sessions.asStateFlow()

    init {
        viewModelScope.launch {
            _sessions.value = healthSessionDao.getRecent()
        }
    }
}
