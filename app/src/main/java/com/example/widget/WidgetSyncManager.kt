package com.example.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.network.NetworkMonitor
import com.example.data.network.PiGradientApi
import com.example.data.prefs.SettingsRepository
import com.example.domain.EnvironmentAnalytics
import com.example.domain.WidgetConfig
import com.example.domain.WidgetDisplayState
import com.example.service.NotificationHelper
import java.util.concurrent.TimeUnit

object WidgetSyncManager {

    private const val PERIODIC_WORK_NAME = "pigradient_periodic_widget_sync"
    private const val IMMEDIATE_WORK_NAME = "pigradient_immediate_widget_sync"

    fun enqueuePeriodicSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<WidgetSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun enqueueImmediateRefresh(context: Context) {
        val request = OneTimeWorkRequestBuilder<WidgetSyncWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    suspend fun syncNow(context: Context): WidgetDisplayState {
        val appContext = context.applicationContext
        val repo = SettingsRepository.getInstance(appContext)
        val settings = repo.getSettings()
        val nowSec = System.currentTimeMillis() / 1000L

        if (!settings.isConfigured) {
            val unconfigured = WidgetDisplayState.unconfigured()
            pushWidgetState(appContext, unconfigured)
            return unconfigured
        }

        val networkMonitor = NetworkMonitor(appContext)
        if (!networkMonitor.isLanOrVpnConnected()) {
            val offLan = WidgetDisplayState.offLan(
                lastValidEpochSec = settings.lastValidEpochSec,
                nowEpochSec = nowSec,
            )
            pushWidgetState(appContext, offLan)
            return offLan
        }

        val api = PiGradientApi()
        val liveResult = api.fetchLive(settings.gatewayBaseUrl)
        val baseDisplayState: WidgetDisplayState = liveResult.fold(
            onSuccess = { payload ->
                if (payload.timestamp > 0L) {
                    repo.saveLastValidLive(payload)
                }
                EnvironmentAnalytics.fromLivePayload(
                    payload = payload,
                    useFahrenheit = settings.useFahrenheit,
                    nowEpochSec = nowSec,
                )
            },
            onFailure = {
                val widgetResult = api.fetchWidget(settings.gatewayBaseUrl)
                widgetResult.fold(
                    onSuccess = { widgetPayload ->
                        EnvironmentAnalytics.fromWidgetPayload(
                            payload = widgetPayload,
                            useFahrenheit = settings.useFahrenheit,
                            nowEpochSec = nowSec,
                        )
                    },
                    onFailure = {
                        WidgetDisplayState.disconnected(
                            lastValidEpochSec = settings.lastValidEpochSec,
                            nowEpochSec = nowSec,
                        )
                    },
                )
            },
        )

        val displayState = if (baseDisplayState.hasValidReading) {
            val oneHourHistory = api.fetchHistory(
                baseUrl = settings.gatewayBaseUrl,
                startSec = nowSec - 3600L,
                endSec = nowSec,
                intervalSec = 60L,
            ).getOrNull().orEmpty()
            val (aqiTrend, co2Trend) = EnvironmentAnalytics.computeOneHourTrends(
                history = oneHourHistory,
                currentAqi = baseDisplayState.aqiValue,
                currentCo2 = baseDisplayState.co2Value,
            )
            baseDisplayState.copy(
                aqiTrendText = aqiTrend,
                co2TrendText = co2Trend,
            )
        } else {
            baseDisplayState
        }

        pushWidgetState(appContext, displayState)
        if (displayState.hasValidReading) {
            NotificationHelper.maybeNotifyThreshold(
                context = appContext,
                aqi = displayState.aqiValue,
                co2 = displayState.co2Value,
            )
        }
        return displayState
    }

    suspend fun pushWidgetState(
        context: Context,
        state: WidgetDisplayState,
    ) {
        val appContext = context.applicationContext
        val repo = SettingsRepository.getInstance(appContext)
        val settings = repo.getSettings()
        val glanceManager = GlanceAppWidgetManager(appContext)
        val widget = PiGradientWidget()
        val glanceIds = runCatching {
            glanceManager.getGlanceIds(PiGradientWidget::class.java)
        }.getOrDefault(emptyList())

        for (glanceId in glanceIds) {
            val appWidgetId = runCatching { glanceManager.getAppWidgetId(glanceId) }.getOrDefault(-1)
            val perWidgetFallback = settings.configForWidget(appWidgetId.takeIf { it > 0 })
            updateAppWidgetState(appContext, glanceId) { prefs ->
                prefs[PiGradientWidget.KEY_CONN_STATE] = state.connectionState.name
                prefs[PiGradientWidget.KEY_AQI_TEXT] = state.aqiText
                prefs[PiGradientWidget.KEY_AQI_DESC] = state.aqiDesc
                prefs[PiGradientWidget.KEY_AQI_COLOR] = state.aqiColorHex
                prefs[PiGradientWidget.KEY_PM25_TEXT] = state.pm25Text
                prefs[PiGradientWidget.KEY_CO2_TEXT] = state.co2Text
                prefs[PiGradientWidget.KEY_CO2_DESC] = state.co2Desc
                prefs[PiGradientWidget.KEY_CO2_COLOR] = state.co2ColorHex
                prefs[PiGradientWidget.KEY_TEMP_TEXT] = state.tempText
                prefs[PiGradientWidget.KEY_HUMIDITY_TEXT] = state.humidityText
                prefs[PiGradientWidget.KEY_TVOC_TEXT] = state.tvocText
                prefs[PiGradientWidget.KEY_NOX_TEXT] = state.noxText
                prefs[PiGradientWidget.KEY_VOC_DESC] = state.vocDesc
                prefs[PiGradientWidget.KEY_VOC_COLOR] = state.vocColorHex
                prefs[PiGradientWidget.KEY_PM01_TEXT] = state.pm01Text
                prefs[PiGradientWidget.KEY_PM10_TEXT] = state.pm10Text
                prefs[PiGradientWidget.KEY_DEW_TEXT] = state.dewPointText
                prefs[PiGradientWidget.KEY_HEAT_TEXT] = state.heatIndexText
                prefs[PiGradientWidget.KEY_UPDATED_TEXT] = state.updatedText
                prefs[PiGradientWidget.KEY_FOOTER_TEXT] = state.footerStatusText
                prefs[PiGradientWidget.KEY_CO2_TREND] = state.co2TrendText
                prefs[PiGradientWidget.KEY_AQI_TREND] = state.aqiTrendText
                prefs[PiGradientWidget.KEY_GUIDANCE] = state.guidanceText
                prefs[PiGradientWidget.KEY_IS_REFRESHING] = state.isRefreshing
                prefs[PiGradientWidget.KEY_TIMESTAMP_SEC] = state.timestampSec
                if (prefs[PiGradientWidget.KEY_WIDGET_FIELDS] == null) {
                    PiGradientWidget.writeConfigToPrefs(prefs, perWidgetFallback)
                }
                prefs[PiGradientWidget.KEY_REVISION] = (prefs[PiGradientWidget.KEY_REVISION] ?: 0) + 1
            }
            widget.update(appContext, glanceId)
        }
    }

    suspend fun pushConfigForWidget(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
    ) {
        if (appWidgetId <= 0) return
        val appContext = context.applicationContext
        val glanceManager = GlanceAppWidgetManager(appContext)
        val glanceId = runCatching { glanceManager.getGlanceIdBy(appWidgetId) }.getOrNull() ?: return
        val widget = PiGradientWidget()
        updateAppWidgetState(appContext, glanceId) { prefs ->
            PiGradientWidget.writeConfigToPrefs(prefs, config)
            prefs[PiGradientWidget.KEY_REVISION] = (prefs[PiGradientWidget.KEY_REVISION] ?: 0) + 1
        }
        widget.update(appContext, glanceId)
    }

    suspend fun pushConfigToAllWidgets(
        context: Context,
        config: WidgetConfig,
    ) {
        val appContext = context.applicationContext
        val glanceManager = GlanceAppWidgetManager(appContext)
        val widget = PiGradientWidget()
        val glanceIds = runCatching {
            glanceManager.getGlanceIds(PiGradientWidget::class.java)
        }.getOrDefault(emptyList())
        for (glanceId in glanceIds) {
            updateAppWidgetState(appContext, glanceId) { prefs ->
                PiGradientWidget.writeConfigToPrefs(prefs, config)
                prefs[PiGradientWidget.KEY_REVISION] = (prefs[PiGradientWidget.KEY_REVISION] ?: 0) + 1
            }
            widget.update(appContext, glanceId)
        }
    }
}
