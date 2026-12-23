package com.example.data.model

import com.squareup.moshi.Json

data class WidgetPayload(
    @param:Json(name = "status") val status: String? = null,
    @param:Json(name = "last_seen_seconds_ago") val lastSeenSecondsAgo: Int? = null,
    @param:Json(name = "timestamp") val timestamp: Long? = null,
    val aqi: Int = 0,
    @param:Json(name = "aqi_desc") val aqiDesc: String = "No Data",
    @param:Json(name = "aqi_color") val aqiColor: String = "#64748B",
    val co2: Int = 0,
    @param:Json(name = "co2_category") val co2Category: String? = null,
    @param:Json(name = "tvoc_index") val tvocIndex: Int? = null,
    @param:Json(name = "nox_index") val noxIndex: Int? = null,
    val pm25: Double? = null,
    val temp: String = "--",
    @param:Json(name = "temp_c") val tempC: String = "--",
    val humidity: String = "--",
    val updated: String = "--",
)

data class DeviceInfo(
    val serialno: String = "",
    val firmware: String = "",
    val model: String = "",
    @param:Json(name = "wifi_rssi") val wifiRssi: Int = 0,
    @param:Json(name = "boot_count") val bootCount: Int = 0,
)

data class RawTelemetry(
    val pm01: Double = 0.0,
    val pm02: Double = 0.0,
    val pm10: Double = 0.0,
    @param:Json(name = "pm02_comp") val pm02Comp: Double = 0.0,
    val rco2: Int = 0,
    val atmp: Double = 0.0,
    @param:Json(name = "atmp_comp") val atmpComp: Double = 0.0,
    val rhum: Double = 0.0,
    @param:Json(name = "rhum_comp") val rhumComp: Double = 0.0,
    @param:Json(name = "tvoc_index") val tvocIndex: Int = 0,
    @param:Json(name = "tvoc_raw") val tvocRaw: Double = 0.0,
    @param:Json(name = "nox_index") val noxIndex: Int = 0,
    @param:Json(name = "nox_raw") val noxRaw: Double = 0.0,
    @param:Json(name = "pm003_count") val pm003Count: Double = 0.0,
    @param:Json(name = "boot_count") val bootCount: Int = 0,
)

data class ProcessedTelemetry(
    @param:Json(name = "aqi_pm25") val aqiPm25: Int = 0,
    @param:Json(name = "aqi_category") val aqiCategory: String = "No Data",
    @param:Json(name = "aqi_color") val aqiColor: String = "#64748B",
    @param:Json(name = "nowcast_aqi") val nowcastAqi: Int = 0,
    @param:Json(name = "co2_level") val co2Level: String = "",
    @param:Json(name = "co2_category") val co2Category: String = "",
    @param:Json(name = "temp_f") val tempF: Double = 0.0,
    @param:Json(name = "temp_c") val tempC: Double = 0.0,
    val humidity: Double = 0.0,
    @param:Json(name = "dew_point_c") val dewPointC: Double = 0.0,
    @param:Json(name = "dew_point_f") val dewPointF: Double = 0.0,
    @param:Json(name = "heat_index_c") val heatIndexC: Double = 0.0,
    @param:Json(name = "heat_index_f") val heatIndexF: Double = 0.0,
)

data class LivePayload(
    val status: String = "offline",
    @param:Json(name = "is_simulated") val isSimulated: Boolean = false,
    @param:Json(name = "error_message") val errorMessage: String? = null,
    @param:Json(name = "last_seen_seconds_ago") val lastSeenSecondsAgo: Int = -1,
    val timestamp: Long = 0L,
    @param:Json(name = "latency_ms") val latencyMs: Int = 0,
    val device: DeviceInfo? = null,
    val raw: RawTelemetry? = null,
    val processed: ProcessedTelemetry? = null,
)

data class HistoryPoint(
    val timestamp: Long = 0L,
    val pm01: Double = 0.0,
    @param:Json(name = "pm02_comp") val pm02Comp: Double = 0.0,
    val pm10: Double = 0.0,
    val rco2: Int = 0,
    @param:Json(name = "atmp_comp") val atmpComp: Double = 0.0,
    @param:Json(name = "rhum_comp") val rhumComp: Double = 0.0,
    @param:Json(name = "tvoc_index") val tvocIndex: Int = 0,
    @param:Json(name = "nox_index") val noxIndex: Int = 0,
)

data class SystemStatus(
    val targetDeviceUrl: String = "",
    val pollIntervalSec: Int = 1,
    val collectorStatus: String = "unknown",
    val consecutiveFailures: Int = 0,
    val latencyMs: Int = 0,
    val activePartition: String = "",
    val dbSizeBytes: Long = 0L,
    val totalRecordsRecorded: Long = 0L,
    val uptimeSeconds: Long = 0L,
    val memoryMb: Double = 0.0,
    val goroutines: Int = 0,
    val simulatedMode: Boolean = false,
    val device: DeviceInfo? = null,
)

enum class HistoryRange(
    val label: String,
    val durationSeconds: Long,
    val intervalSeconds: Long,
) {
    FIVE_MIN("5m", 5L * 60L, 1L),
    FIFTEEN_MIN("15m", 15L * 60L, 3L),
    ONE_HOUR("1h", 3600L, 10L),
    SIX_HOURS("6h", 6L * 3600L, 60L),
    TWENTY_FOUR_HOURS("24h", 24L * 3600L, 300L),
    SEVEN_DAYS("7d", 7L * 86400L, 1800L),
    THIRTY_DAYS("30d", 30L * 86400L, 7200L),
}

enum class HistoryMetric(val label: String, val unit: String) {
    AQI_PM25("PM2.5", "µg/m³"),
    CO2("CO₂", "ppm"),
    TEMP("Temp", "°"),
    HUMIDITY("Humidity", "%"),
    TVOC("TVOC", "idx"),
    NOX("NOx", "idx"),
}
