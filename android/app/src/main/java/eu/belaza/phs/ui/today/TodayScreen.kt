package eu.belaza.phs.ui.today

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import eu.belaza.phs.data.local.entity.HealthSessionEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(onViewSessions: () -> Unit, vm: TodayViewModel = hiltViewModel()) {
    val state by vm.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hoy — ${state.date}") },
                actions = { IconButton(onClick = onViewSessions) { Icon(Icons.Default.List, "Sesiones") } }
            )
        }
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
            // Sleep score card
            item {
                Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Score del día", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = state.daily?.sleepScore?.let { "$it / 100" } ?: "—",
                            style = MaterialTheme.typography.headlineLarge,
                        )
                        state.daily?.let { d ->
                            Spacer(Modifier.height(8.dp))
                            Text("${d.steps} pasos · ${d.sleepMin / 60}h ${d.sleepMin % 60}m sueño · ${d.activeMin} min activo")
                        }
                    }
                }
            }
            // Sessions
            item { Text("Sesiones", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp)) }
            if (state.sessions.isEmpty()) {
                item { Text("Sin sesiones hoy", style = MaterialTheme.typography.bodyMedium) }
            } else {
                items(state.sessions) { SessionCard(it) }
            }
        }
    }
}

@Composable
fun SessionCard(s: HealthSessionEntity) {
    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                s.type.replace("_", " ").replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "${s.durationMin} min · ${s.steps} pasos · FC: ${s.hrAvg ?: "—"} bpm",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
