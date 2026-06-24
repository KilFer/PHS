package eu.belaza.phs

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import eu.belaza.phs.pebble.PebbleService
import eu.belaza.phs.ui.sessions.SessionsScreen
import eu.belaza.phs.ui.today.TodayScreen

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        PebbleService.start(this)
        setContent { PHSNavGraph() }
    }
}

@Composable
fun PHSNavGraph() {
    val navController = rememberNavController()
    MaterialTheme {
        NavHost(navController, startDestination = "today") {
            composable("today")    { TodayScreen(onViewSessions = { navController.navigate("sessions") }) }
            composable("sessions") { SessionsScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
