package kz.polytech.schedule

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kz.polytech.schedule.ui.MainScreen
import kz.polytech.schedule.ui.ScheduleViewModel
import kz.polytech.schedule.ui.theme.PolyScheduleTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ScheduleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsState()
            PolyScheduleTheme(
                accentTheme = uiState.accentTheme,
                appFont = uiState.appFont
            ) {
                MainScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // При каждом возвращении в приложение — обновить время и тихо проверить ТГК
        viewModel.onAppResumed()
    }
}
