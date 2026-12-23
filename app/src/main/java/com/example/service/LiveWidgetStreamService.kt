package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.data.network.NetworkMonitor
import com.example.data.network.PiGradientApi
import com.example.data.network.SseStreamEvent
import com.example.data.prefs.SettingsRepository
import com.example.domain.EnvironmentAnalytics
import com.example.widget.WidgetSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class LiveWidgetStreamService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val api = PiGradientApi()
    private var streamJob: Job? = null
    private var lastPushMs: Long = 0L
    private var lastSignature: String = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                SettingsRepository.getInstance(applicationContext).setLiveWidgetModeEnabled(false)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val notification = NotificationHelper.buildLiveServiceNotification(
            this,
            "Connecting to local PiGradient stream…",
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationHelper.LIVE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NotificationHelper.LIVE_NOTIFICATION_ID, notification)
        }

        startStreamingLoop()
        return START_STICKY
    }

    @OptIn(FlowPreview::class)
    private fun startStreamingLoop() {
        if (streamJob?.isActive == true) return
        val context = applicationContext
        val repo = SettingsRepository.getInstance(context)
        val networkMonitor = NetworkMonitor(context)

        streamJob = serviceScope.launch {
            repo.settingsFlow.collectLatest { settings ->
                if (!settings.liveWidgetModeEnabled || !settings.isConfigured) {
                    stopSelf()
                    return@collectLatest
                }

                networkMonitor.lanAvailabilityFlow.collectLatest { onLan ->
                    if (!onLan) {
                        updateServiceNotification("Off LAN · Waiting for Wi-Fi")
                        WidgetSyncManager.syncNow(context)
                        return@collectLatest
                    }

                    while (currentCoroutineContext().isActive) {
                        try {
                            api.streamLiveEvents(settings.gatewayBaseUrl)
                                .timeout(PiGradientApi.SSE_IDLE_TIMEOUT_MS.milliseconds)
                                .collect { event ->
                                    when (event) {
                                        is SseStreamEvent.Connected -> {
                                            updateServiceNotification("Streaming 1 Hz · Widget refreshes every 5s")
                                        }
                                        is SseStreamEvent.Reading -> {
                                            val nowMs = System.currentTimeMillis()
                                            val displayState = EnvironmentAnalytics.fromLivePayload(
                                                payload = event.payload,
                                                useFahrenheit = settings.useFahrenheit,
                                            )
                                            if (event.payload.timestamp > 0L) {
                                                repo.saveLastValidLive(event.payload)
                                            }
                                            val sig = listOf(
                                                displayState.aqiText,
                                                displayState.aqiDesc,
                                                displayState.aqiColorHex,
                                                displayState.co2Text,
                                                displayState.co2Desc,
                                                displayState.tempText,
                                                displayState.humidityText,
                                                displayState.tvocText,
                                                displayState.noxText,
                                                displayState.vocDesc,
                                                displayState.vocColorHex,
                                                displayState.pm25Text,
                                                displayState.pm01Text,
                                                displayState.pm10Text,
                                                displayState.dewPointText,
                                                displayState.heatIndexText,
                                                displayState.updatedText,
                                                displayState.footerStatusText,
                                                displayState.guidanceText,
                                                displayState.connectionState,
                                            ).joinToString("|")
                                            if (nowMs - lastPushMs >= 5000L && sig != lastSignature) {
                                                lastPushMs = nowMs
                                                lastSignature = sig
                                                WidgetSyncManager.pushWidgetState(context, displayState)
                                            }
                                            NotificationHelper.maybeNotifyThreshold(
                                                context = context,
                                                aqi = displayState.aqiValue,
                                                co2 = displayState.co2Value,
                                            )
                                        }
                                        is SseStreamEvent.Error -> {
                                            updateServiceNotification("Reconnecting (${event.message})…")
                                            WidgetSyncManager.syncNow(context)
                                        }
                                    }
                                }
                        } catch (_: TimeoutCancellationException) {
                            updateServiceNotification("Stream idle · reconnecting…")
                            WidgetSyncManager.syncNow(context)
                        }
                        delay(5000L)
                    }
                }
            }
        }
    }

    private fun updateServiceNotification(statusText: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
        manager.notify(
            NotificationHelper.LIVE_NOTIFICATION_ID,
            NotificationHelper.buildLiveServiceNotification(this, statusText),
        )
    }

    override fun onDestroy() {
        streamJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.service.ACTION_STOP_LIVE_STREAM"

        fun start(context: Context) {
            val intent = Intent(context, LiveWidgetStreamService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LiveWidgetStreamService::class.java))
        }
    }
}
