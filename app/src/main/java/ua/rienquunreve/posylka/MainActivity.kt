package ua.rienquunreve.posylka

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.rienquunreve.posylka.domain.model.ThemeMode
import ua.rienquunreve.posylka.notify.ParcelNotifier
import ua.rienquunreve.posylka.ui.PosylkaAppRoot
import ua.rienquunreve.posylka.ui.PosylkaViewModel
import ua.rienquunreve.posylka.ui.theme.PosylkaTheme

class MainActivity : AppCompatActivity() {

    private var pendingParcelId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pendingParcelId = extractParcelId(intent)

        setContent {
            val app = remember { posylkaApp }
            val factory = remember(app) {
                PosylkaViewModel.Factory(
                    container = app.container,
                    onSyncScheduleChanged = { enabled, intervalMinutes ->
                        app.updateSyncSchedule(enabled, intervalMinutes)
                    },
                )
            }
            val viewModel: PosylkaViewModel = viewModel(factory = factory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (uiState.settings.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.NIGHT -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.TRANSPARENT,
                        darkScrim = Color.TRANSPARENT,
                        detectDarkMode = { darkTheme },
                    ),
                    navigationBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.argb(0xE6, 0xFA, 0xF5, 0xEB),
                        darkScrim = Color.argb(0x80, 0x1E, 0x19, 0x16),
                        detectDarkMode = { darkTheme },
                    ),
                )
                onDispose {}
            }

            PosylkaTheme(
                themeMode = uiState.settings.themeMode,
                dynamicColors = uiState.settings.dynamicColors,
            ) {
                PosylkaAppRoot(
                    viewModel = viewModel,
                    initialParcelId = pendingParcelId,
                    onInitialParcelConsumed = { pendingParcelId = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractParcelId(intent)?.let { parcelId ->
            pendingParcelId = parcelId
        }
    }

    private fun extractParcelId(intent: Intent?): Long? {
        val id = intent?.getLongExtra(ParcelNotifier.EXTRA_PARCEL_ID, -1L) ?: -1L
        return id.takeIf { it > 0L }
    }
}
