package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.prefs.SettingsRepository
import com.example.service.LiveWidgetStreamService
import com.example.service.NotificationHelper
import com.example.ui.monitor.MonitorScreen
import com.example.ui.monitor.MonitorTab
import com.example.ui.setup.GatewaySetupScreen
import com.example.ui.theme.PiBackground
import com.example.ui.theme.PiGradientTheme
import com.example.widget.WidgetSyncManager

private enum class AppScreen {
    GATEWAY_SETUP,
    MONITOR_HUB,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)

        val settingsRepo = SettingsRepository.getInstance(applicationContext)

        setContent {
            PiGradientTheme {
                PiGradientRoot(
                    settingsRepo = settingsRepo,
                    onEnsureSync = { enabledLive ->
                        WidgetSyncManager.enqueuePeriodicSync(applicationContext)
                        if (enabledLive) {
                            LiveWidgetStreamService.start(applicationContext)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PiGradientRoot(
    settingsRepo: SettingsRepository,
    onEnsureSync: (Boolean) -> Unit,
) {
    val settingsState by settingsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = null)
    var currentScreen by rememberSaveable { mutableStateOf<AppScreen?>(null) }
    var initialized by remember { mutableStateOf(false) }

    val settings = settingsState
    if (settings == null) {
        Box(modifier = Modifier.fillMaxSize().background(PiBackground))
        return
    }

    var requestedTab by remember { mutableStateOf<MonitorTab?>(null) }

    LaunchedEffect(settings.isConfigured) {
        if (!initialized) {
            initialized = true
            currentScreen = if (settings.isConfigured) {
                AppScreen.MONITOR_HUB
            } else {
                AppScreen.GATEWAY_SETUP
            }
            if (settings.isConfigured) {
                onEnsureSync(settings.liveWidgetModeEnabled)
            }
        }
    }

    when (currentScreen) {
        null -> Box(modifier = Modifier.fillMaxSize().background(PiBackground))
        AppScreen.GATEWAY_SETUP -> GatewaySetupScreen(
            canNavigateBack = settings.isConfigured,
            onNavigateBack = { currentScreen = AppScreen.MONITOR_HUB },
            onGatewaySaved = {
                requestedTab = MonitorTab.LIVE
                currentScreen = AppScreen.MONITOR_HUB
            },
        )
        AppScreen.MONITOR_HUB -> MonitorScreen(
            onOpenGatewaySetup = { currentScreen = AppScreen.GATEWAY_SETUP },
            requestedTab = requestedTab,
            onTabRequestConsumed = { requestedTab = null },
        )
    }
}
