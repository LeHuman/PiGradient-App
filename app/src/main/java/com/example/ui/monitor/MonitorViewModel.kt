package com.example.ui.monitor

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.HistoryMetric
import com.example.data.model.HistoryPoint
import com.example.data.model.HistoryRange
import com.example.data.model.LivePayload
import com.example.data.network.NetworkMonitor
import com.example.data.network.PiGradientApi
import com.example.data.network.SseStreamEvent
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsRepository
import com.example.domain.EnvironmentAnalytics
import com.example.domain.WidgetConfig
import com.example.domain.WidgetDisplayState
import com.example.domain.WidgetSizeTier
import com.example.service.LiveWidgetStreamService
import com.example.service.NotificationHelper
import com.example.widget.PiGradientWidgetReceiver
import com.example.widget.WidgetSyncManager
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class PlacedWidgetInfo(
    val appWidgetId: Int,
    val sizeLabel: String,
)

data class MonitorUiState(
    val settings: AppSettings = AppSettings(),
    val displayState: WidgetDisplayState = WidgetDisplayState.unconfigured(),
    val latestLivePayload: LivePayload? = null,
    val isRefreshing: Boolean = false,
    val placedWidgets: List<PlacedWidgetInfo> = emptyList(),
    val historyRange: HistoryRange = HistoryRange.ONE_HOUR,
    val historyMetric: HistoryMetric = HistoryMetric.AQI_PM25,
    val historyPoints: List<HistoryPoint> = emptyList(),
    val isHistoryLoading: Boolean = false,
    val historyError: String? = null,
)

class MonitorViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository.getInstance(application)
    private val api = PiGradientApi()
    private val networkMonitor = NetworkMonitor(application)

    private val _uiState = MutableStateFlow(MonitorUiState())
    val uiState: StateFlow<MonitorUiState> = _uiState.asStateFlow()

    private var sseJob: Job? = null
    private var historyJob: Job? = null
    private var lastWidgetPushMs: Long = 0L
    private var recentOneHourPoints: List<HistoryPoint> = emptyList()

    init {
        viewModelScope.launch {
            val cached = repo.getLastValidLive()
            if (cached != null) {
                _uiState.update { state ->
                    if (state.latestLivePayload == null) {
                        state.copy(latestLivePayload = cached)
                    } else {
                        state
                    }
                }
            }
            repo.settingsFlow.collectLatest { settings ->
                _uiState.update { state ->
                    val updatedDisplay = recomputeDisplay(
                        settings = settings,
                        payload = state.latestLivePayload,
                        onLan = networkMonitor.isLanOrVpnConnected(),
                    )
                    state.copy(
                        settings = settings,
                        displayState = updatedDisplay,
                    )
                }
            }
        }
        refreshPlacedWidgets()
    }

    @OptIn(FlowPreview::class)
    fun startLiveSession() {
        refreshPlacedWidgets()
        if (sseJob?.isActive == true) return
        sseJob = viewModelScope.launch {
            repo.settingsFlow
                .map { it.gatewayBaseUrl }
                .distinctUntilChanged()
                .collectLatest { gatewayUrl ->
                    if (gatewayUrl.isBlank()) {
                        historyJob?.cancel()
                        _uiState.update {
                            it.copy(
                                latestLivePayload = null,
                                historyPoints = emptyList(),
                                isRefreshing = false,
                                isHistoryLoading = false,
                                historyError = null,
                                displayState = WidgetDisplayState.unconfigured(),
                            )
                        }
                        return@collectLatest
                    }

                    networkMonitor.lanAvailabilityFlow.collectLatest { onLan ->
                        if (!onLan) {
                            historyJob?.cancel()
                            val settings = repo.getSettings()
                            val nowSec = System.currentTimeMillis() / 1000L
                            val offLan = WidgetDisplayState.offLan(
                                lastValidEpochSec = settings.lastValidEpochSec,
                                nowEpochSec = nowSec,
                            )
                            _uiState.update {
                                it.copy(
                                    isRefreshing = false,
                                    isHistoryLoading = false,
                                    displayState = offLan,
                                )
                            }
                            WidgetSyncManager.pushWidgetState(getApplication(), offLan)
                            return@collectLatest
                        }

                        loadHistory(_uiState.value.historyRange, gatewayUrl)

                        while (currentCoroutineContext().isActive) {
                            _uiState.update { it.copy(isRefreshing = true) }
                            fetchOnce(gatewayUrl)

                            try {
                                api.streamLiveEvents(gatewayUrl)
                                    .timeout(PiGradientApi.SSE_IDLE_TIMEOUT_MS.milliseconds)
                                    .collect { event ->
                                        when (event) {
                                            is SseStreamEvent.Connected -> {
                                                _uiState.update { it.copy(isRefreshing = false) }
                                            }
                                            is SseStreamEvent.Reading -> {
                                                _uiState.update { it.copy(isRefreshing = false) }
                                                handleIncomingLive(event.payload)
                                            }
                                            is SseStreamEvent.Error -> {
                                                publishDisconnectedState()
                                            }
                                        }
                                    }
                            } catch (_: TimeoutCancellationException) {
                                publishDisconnectedState()
                            }
                            delay(3000L)
                        }
                    }
                }
        }
    }

    fun stopLiveSession() {
        sseJob?.cancel()
        sseJob = null
    }

    fun refreshNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val settings = repo.getSettings()
            if (settings.isConfigured && networkMonitor.isLanOrVpnConnected()) {
                loadHistory(_uiState.value.historyRange, settings.gatewayBaseUrl)
                api.fetchLive(settings.gatewayBaseUrl).onSuccess { payload ->
                    handleIncomingLive(payload)
                }
            }
            val synced = WidgetSyncManager.syncNow(getApplication())
            _uiState.update { state ->
                state.copy(
                    isRefreshing = false,
                    displayState = if (state.latestLivePayload != null && synced.hasValidReading) {
                        attachTrends(synced)
                    } else {
                        synced
                    },
                )
            }
        }
    }

    fun selectHistoryRange(range: HistoryRange) {
        _uiState.update { it.copy(historyRange = range) }
        val gatewayUrl = _uiState.value.settings.gatewayBaseUrl
        if (gatewayUrl.isNotBlank()) {
            loadHistory(range, gatewayUrl)
        }
    }

    fun selectHistoryMetric(metric: HistoryMetric) {
        _uiState.update { it.copy(historyMetric = metric) }
    }

    fun setTemperatureUnit(unit: String) {
        viewModelScope.launch {
            repo.setTemperatureUnit(unit)
            val settings = repo.getSettings()
            val updated = recomputeDisplay(
                settings = settings,
                payload = _uiState.value.latestLivePayload,
                onLan = networkMonitor.isLanOrVpnConnected(),
            )
            _uiState.update { it.copy(displayState = updated) }
            WidgetSyncManager.pushWidgetState(getApplication(), updated)
        }
    }

    fun setLiveWidgetMode(enabled: Boolean) {
        viewModelScope.launch {
            repo.setLiveWidgetModeEnabled(enabled)
            if (enabled) {
                LiveWidgetStreamService.start(getApplication())
            } else {
                LiveWidgetStreamService.stop(getApplication())
            }
        }
    }

    fun setAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.setAlertsEnabled(enabled)
        }
    }

    fun updateWidgetConfig(appWidgetId: Int?, config: WidgetConfig) {
        viewModelScope.launch {
            if (appWidgetId == null || appWidgetId <= 0) {
                repo.setWidgetConfig(config)
            } else {
                repo.setWidgetConfigForId(appWidgetId, config)
                WidgetSyncManager.pushConfigForWidget(getApplication(), appWidgetId, config)
            }
        }
    }

    fun applyConfigToAllPlaced(config: WidgetConfig) {
        viewModelScope.launch {
            repo.setWidgetConfig(config)
            _uiState.value.placedWidgets.forEach { placed ->
                repo.setWidgetConfigForId(placed.appWidgetId, config)
            }
            WidgetSyncManager.pushConfigToAllWidgets(getApplication(), config)
        }
    }

    fun refreshPlacedWidgets() {
        val list = runCatching {
            val app = getApplication<Application>()
            val manager = AppWidgetManager.getInstance(app) ?: return@runCatching emptyList()
            val ids = manager.getAppWidgetIds(ComponentName(app, PiGradientWidgetReceiver::class.java))
            ids.sorted().map { id ->
                val opts = manager.getAppWidgetOptions(id)
                val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                val tier = WidgetSizeTier.fromDimensions(minW, minH)
                PlacedWidgetInfo(appWidgetId = id, sizeLabel = tier.label)
            }
        }.getOrDefault(emptyList())
        _uiState.update { it.copy(placedWidgets = list) }
    }

    private suspend fun publishDisconnectedState() {
        val settings = repo.getSettings()
        val nowSec = System.currentTimeMillis() / 1000L
        val latest = _uiState.value.latestLivePayload
        val fallbackLastSeen = latest?.timestamp?.takeIf { it > 0L } ?: settings.lastValidEpochSec
        val disc = WidgetDisplayState.disconnected(
            lastValidEpochSec = fallbackLastSeen,
            nowEpochSec = nowSec,
        )
        _uiState.update {
            it.copy(
                isRefreshing = false,
                latestLivePayload = null,
                displayState = disc,
            )
        }
        WidgetSyncManager.pushWidgetState(getApplication(), disc)
    }

    private suspend fun fetchOnce(gatewayUrl: String) {
        val result = api.fetchLive(gatewayUrl)
        result.onSuccess { payload ->
            _uiState.update { it.copy(isRefreshing = false) }
            handleIncomingLive(payload)
        }.onFailure {
            val settings = repo.getSettings()
            val nowSec = System.currentTimeMillis() / 1000L
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    displayState = WidgetDisplayState.disconnected(
                        lastValidEpochSec = settings.lastValidEpochSec,
                        nowEpochSec = nowSec,
                    ),
                )
            }
        }
    }

    private suspend fun handleIncomingLive(payload: LivePayload) {
        val currentSettings = repo.getSettings()
        if (payload.timestamp > 0L) {
            repo.saveLastValidLive(payload)
        }
        val baseDisplay = EnvironmentAnalytics.fromLivePayload(
            payload = payload,
            useFahrenheit = currentSettings.useFahrenheit,
        )
        val display = attachTrends(baseDisplay)
        _uiState.update {
            it.copy(
                latestLivePayload = payload,
                displayState = display,
            )
        }

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastWidgetPushMs >= 5000L) {
            lastWidgetPushMs = nowMs
            WidgetSyncManager.pushWidgetState(getApplication(), display)
        }
        if (display.hasValidReading) {
            NotificationHelper.maybeNotifyThreshold(
                context = getApplication(),
                aqi = display.aqiValue,
                co2 = display.co2Value,
            )
        }
    }

    private fun loadHistory(range: HistoryRange, gatewayUrl: String) {
        if (gatewayUrl.isBlank() || !networkMonitor.isLanOrVpnConnected()) return

        historyJob?.cancel()
        historyJob = viewModelScope.launch {
            _uiState.update { it.copy(isHistoryLoading = true, historyError = null) }
            val endSec = System.currentTimeMillis() / 1000L
            val startSec = endSec - range.durationSeconds
            val result = api.fetchHistory(
                baseUrl = gatewayUrl,
                startSec = startSec,
                endSec = endSec,
                intervalSec = range.intervalSeconds,
            )
            result.onSuccess { pts ->
                if (range == HistoryRange.ONE_HOUR) {
                    recentOneHourPoints = pts
                } else if (recentOneHourPoints.isEmpty() && range.durationSeconds <= HistoryRange.ONE_HOUR.durationSeconds) {
                    recentOneHourPoints = pts
                }
                _uiState.update { state ->
                    state.copy(
                        historyPoints = pts,
                        isHistoryLoading = false,
                        historyError = null,
                        displayState = attachTrends(state.displayState),
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isHistoryLoading = false,
                        historyError = err.localizedMessage ?: "Failed to load history",
                    )
                }
            }
        }
    }

    private fun attachTrends(state: WidgetDisplayState): WidgetDisplayState {
        if (!state.hasValidReading || recentOneHourPoints.isEmpty()) return state
        val (aqiTrend, co2Trend) = EnvironmentAnalytics.computeOneHourTrends(
            history = recentOneHourPoints,
            currentAqi = state.aqiValue,
            currentCo2 = state.co2Value,
        )
        return state.copy(aqiTrendText = aqiTrend, co2TrendText = co2Trend)
    }

    private fun recomputeDisplay(
        settings: AppSettings,
        payload: LivePayload?,
        onLan: Boolean,
    ): WidgetDisplayState {
        val nowSec = System.currentTimeMillis() / 1000L
        val base = when {
            !settings.isConfigured -> WidgetDisplayState.unconfigured()
            !onLan -> WidgetDisplayState.offLan(settings.lastValidEpochSec, nowSec)
            payload != null -> EnvironmentAnalytics.fromLivePayload(
                payload = payload,
                useFahrenheit = settings.useFahrenheit,
                nowEpochSec = nowSec,
            )
            else -> WidgetDisplayState.disconnected(settings.lastValidEpochSec, nowSec)
        }
        return attachTrends(base)
    }
}
