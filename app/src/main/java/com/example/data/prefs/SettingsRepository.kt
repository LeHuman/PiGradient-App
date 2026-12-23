package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LivePayload
import com.example.domain.WidgetConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.piGradientDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pigradient_settings",
)

data class AppSettings(
    val gatewayBaseUrl: String = "",
    val temperatureUnit: String = "f",
    val liveWidgetModeEnabled: Boolean = false,
    val alertsEnabled: Boolean = false,
    val co2AlertThreshold: Int = 1400,
    val aqiAlertThreshold: Int = 101,
    val lastAlertTimestampMs: Long = 0L,
    val lastValidEpochSec: Long = 0L,
    val widgetConfig: WidgetConfig = WidgetConfig(),
    val widgetInstanceConfigs: Map<Int, WidgetConfig> = emptyMap(),
) {
    val useFahrenheit: Boolean get() = temperatureUnit != "c"
    val isConfigured: Boolean get() = gatewayBaseUrl.isNotBlank()

    fun configForWidget(appWidgetId: Int?): WidgetConfig {
        if (appWidgetId == null || appWidgetId <= 0) return widgetConfig
        return widgetInstanceConfigs[appWidgetId] ?: widgetConfig
    }
}

class SettingsRepository private constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        val storedUrl = prefs[KEY_GATEWAY_URL].orEmpty()
        val instanceConfigs = buildMap<Int, WidgetConfig> {
            prefs.asMap().forEach { (key, value) ->
                if (key.name.startsWith(WIDGET_INSTANCE_PREFIX) && value is String) {
                    val id = key.name.removePrefix(WIDGET_INSTANCE_PREFIX).toIntOrNull()
                    val cfg = WidgetConfig.parseCompact(value)
                    if (id != null && id > 0 && cfg != null) {
                        put(id, cfg)
                    }
                }
            }
        }
        AppSettings(
            gatewayBaseUrl = storedUrl,
            temperatureUnit = prefs[KEY_TEMP_UNIT] ?: "f",
            liveWidgetModeEnabled = prefs[KEY_LIVE_WIDGET_MODE] ?: false,
            alertsEnabled = prefs[KEY_ALERTS_ENABLED] ?: false,
            co2AlertThreshold = prefs[KEY_CO2_THRESHOLD] ?: 1400,
            aqiAlertThreshold = prefs[KEY_AQI_THRESHOLD] ?: 101,
            lastAlertTimestampMs = prefs[KEY_LAST_ALERT_MS] ?: 0L,
            lastValidEpochSec = prefs[KEY_LAST_VALID_EPOCH] ?: 0L,
            widgetConfig = WidgetConfig(
                fields = WidgetConfig.parseFields(prefs[KEY_WIDGET_FIELDS]),
                showHeader = prefs[KEY_WIDGET_SHOW_HEADER] ?: true,
                showRefresh = prefs[KEY_WIDGET_SHOW_REFRESH] ?: true,
                showFooter = prefs[KEY_WIDGET_SHOW_FOOTER] ?: true,
                backgroundStyle = WidgetConfig.parseBackgroundStyle(prefs[KEY_WIDGET_BG_STYLE]),
                contrastMode = WidgetConfig.parseContrastMode(prefs[KEY_WIDGET_CONTRAST]),
            ),
            widgetInstanceConfigs = instanceConfigs,
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun setGatewayBaseUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[KEY_GATEWAY_URL] = url.trim().trimEnd('/')
        }
    }

    suspend fun setTemperatureUnit(unit: String) {
        val normalized = if (unit.equals("c", ignoreCase = true)) "c" else "f"
        dataStore.edit { prefs ->
            prefs[KEY_TEMP_UNIT] = normalized
        }
    }

    suspend fun setLiveWidgetModeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIVE_WIDGET_MODE] = enabled
        }
    }

    suspend fun setAlertsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ALERTS_ENABLED] = enabled
        }
    }

    suspend fun setWidgetConfig(config: WidgetConfig) {
        dataStore.edit { prefs ->
            prefs[KEY_WIDGET_FIELDS] = config.serializeFields()
            prefs[KEY_WIDGET_SHOW_HEADER] = config.showHeader
            prefs[KEY_WIDGET_SHOW_REFRESH] = config.showRefresh
            prefs[KEY_WIDGET_SHOW_FOOTER] = config.showFooter
            prefs[KEY_WIDGET_BG_STYLE] = config.backgroundStyle.name
            prefs[KEY_WIDGET_CONTRAST] = config.contrastMode.name
        }
    }

    suspend fun getWidgetConfigForId(appWidgetId: Int): WidgetConfig = getSettings().configForWidget(appWidgetId)

    suspend fun setWidgetConfigForId(appWidgetId: Int, config: WidgetConfig) {
        if (appWidgetId <= 0) {
            setWidgetConfig(config)
            return
        }
        dataStore.edit { prefs ->
            prefs[widgetInstanceKey(appWidgetId)] = config.serializeCompact()
        }
    }

    suspend fun ensureWidgetInstancesInitialized(appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        dataStore.edit { prefs ->
            val defaultConfig = WidgetConfig(
                fields = WidgetConfig.parseFields(prefs[KEY_WIDGET_FIELDS]),
                showHeader = prefs[KEY_WIDGET_SHOW_HEADER] ?: true,
                showRefresh = prefs[KEY_WIDGET_SHOW_REFRESH] ?: true,
                showFooter = prefs[KEY_WIDGET_SHOW_FOOTER] ?: true,
                backgroundStyle = WidgetConfig.parseBackgroundStyle(prefs[KEY_WIDGET_BG_STYLE]),
                contrastMode = WidgetConfig.parseContrastMode(prefs[KEY_WIDGET_CONTRAST]),
            )
            appWidgetIds.forEach { id ->
                if (id > 0) {
                    val key = widgetInstanceKey(id)
                    if (prefs[key] == null) {
                        prefs[key] = defaultConfig.serializeCompact()
                    }
                }
            }
        }
    }

    suspend fun removeWidgetConfigs(appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        dataStore.edit { prefs ->
            appWidgetIds.forEach { id ->
                if (id > 0) {
                    prefs.remove(widgetInstanceKey(id))
                }
            }
        }
    }

    suspend fun recordAlertSent(timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_ALERT_MS] = timestampMs
        }
    }

    suspend fun saveLastValidLive(payload: LivePayload) {
        if (payload.timestamp <= 0L) return
        val json = runCatching { liveAdapter.toJson(payload) }.getOrNull() ?: return
        dataStore.edit { prefs ->
            prefs[KEY_CACHED_LIVE_JSON] = json
            prefs[KEY_LAST_VALID_EPOCH] = payload.timestamp
        }
    }

    suspend fun getLastValidLive(): LivePayload? {
        val json = dataStore.data.first()[KEY_CACHED_LIVE_JSON] ?: return null
        return runCatching { liveAdapter.fromJson(json) }.getOrNull()
    }

    companion object {
        private val moshi: Moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        private val liveAdapter = moshi.adapter(LivePayload::class.java)

        private val KEY_GATEWAY_URL = stringPreferencesKey("gateway_base_url")
        private val KEY_TEMP_UNIT = stringPreferencesKey("temperature_unit")
        private val KEY_LIVE_WIDGET_MODE = booleanPreferencesKey("live_widget_mode")
        private val KEY_ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
        private val KEY_CO2_THRESHOLD = intPreferencesKey("co2_alert_threshold")
        private val KEY_AQI_THRESHOLD = intPreferencesKey("aqi_alert_threshold")
        private val KEY_LAST_ALERT_MS = longPreferencesKey("last_alert_timestamp_ms")
        private val KEY_LAST_VALID_EPOCH = longPreferencesKey("last_valid_epoch_sec")
        private val KEY_CACHED_LIVE_JSON = stringPreferencesKey("cached_live_json")
        private val KEY_WIDGET_FIELDS = stringPreferencesKey("widget_fields")
        private val KEY_WIDGET_SHOW_HEADER = booleanPreferencesKey("widget_show_header")
        private val KEY_WIDGET_SHOW_REFRESH = booleanPreferencesKey("widget_show_refresh")
        private val KEY_WIDGET_SHOW_FOOTER = booleanPreferencesKey("widget_show_footer")
        private val KEY_WIDGET_BG_STYLE = stringPreferencesKey("widget_bg_style")
        private val KEY_WIDGET_CONTRAST = stringPreferencesKey("widget_contrast")
        private const val WIDGET_INSTANCE_PREFIX = "widget_instance_"

        private fun widgetInstanceKey(appWidgetId: Int) =
            stringPreferencesKey("$WIDGET_INSTANCE_PREFIX$appWidgetId")

        @Volatile
        private var instance: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: SettingsRepository(
                    dataStore = context.applicationContext.piGradientDataStore,
                ).also { instance = it }
            }
        }
    }
}
