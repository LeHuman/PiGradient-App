package com.example.domain

import com.example.data.model.HistoryPoint
import com.example.data.model.LivePayload
import com.example.data.model.WidgetPayload
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class ConnectionState {
    NOT_CONFIGURED,
    OFF_LAN,
    DISCONNECTED,
    NO_TELEMETRY,
    DEGRADED,
    ONLINE,
}

data class ThresholdStatus(
    val label: String,
    val colorHex: String,
)

enum class WidgetField(
    val shortLabel: String,
    val fullLabel: String,
) {
    WORST("Worst", "Worst air quality (AQI / VOC / CO₂)"),
    AQI("AQI", "PM2.5 AQI"),
    CO2("CO₂", "CO₂ ppm"),
    TEMP("Temp", "Temperature"),
    HUMIDITY("Humidity", "Humidity"),
    PM25("PM2.5", "PM2.5 µg/m³"),
    TVOC("TVOC", "TVOC Index"),
    NOX("NOx", "NOx Index"),
    PM01("PM1.0", "PM1.0 µg/m³"),
    PM10("PM10", "PM10 µg/m³"),
    DEW_POINT("Dew Pt", "Dew Point"),
    HEAT_INDEX("Heat Idx", "Heat Index"),
}

enum class WidgetBackgroundStyle(val label: String) {
    SOLID("Solid"),
    FROSTED("Frosted"),
    TRANSPARENT("Transparent"),
}

enum class WidgetContrastMode(val label: String) {
    AUTO("Auto"),
    LIGHT_TEXT("Light Text"),
    LIGHT_OUTLINED("Light + Border"),
    DARK_TEXT("Dark Text"),
}

data class WidgetCornerPadding(
    val cornerRadiusDp: Int,
    val microHorizontalDp: Int,
    val microVerticalDp: Int,
    val compactHorizontalDp: Int,
    val compactVerticalDp: Int,
    val standardStartDp: Int,
    val standardEndDp: Int,
    val standardVerticalDp: Int,
    val detailedHorizontalDp: Int,
    val detailedVerticalDp: Int,
)

data class WidgetConfig(
    val fields: List<WidgetField> = DEFAULT_FIELDS,
    val showHeader: Boolean = true,
    val showRefresh: Boolean = true,
    val showFooter: Boolean = true,
    val backgroundStyle: WidgetBackgroundStyle = WidgetBackgroundStyle.SOLID,
    val contrastMode: WidgetContrastMode = WidgetContrastMode.AUTO,
) {
    val activeFields: List<WidgetField>
        get() = fields.distinct().take(MAX_FIELDS).ifEmpty { DEFAULT_FIELDS }

    fun serializeFields(): String = activeFields.joinToString(",") { it.name }

    fun serializeCompact(): String =
        "${serializeFields()}|${if (showHeader) 1 else 0}|${if (showRefresh) 1 else 0}|${if (showFooter) 1 else 0}|${backgroundStyle.name}|${contrastMode.name}"

    companion object {
        const val MAX_FIELDS = 6
        val DEFAULT_FIELDS = listOf(
            WidgetField.WORST,
            WidgetField.CO2,
            WidgetField.TEMP,
            WidgetField.TVOC,
        )

        fun parseFields(serialized: String?): List<WidgetField> {
            if (serialized.isNullOrBlank()) return DEFAULT_FIELDS
            val parsed = serialized.split(",")
                .mapNotNull { token ->
                    runCatching { WidgetField.valueOf(token.trim()) }.getOrNull()
                }
                .distinct()
                .take(MAX_FIELDS)
            return parsed.ifEmpty { DEFAULT_FIELDS }
        }

        fun parseBackgroundStyle(raw: String?): WidgetBackgroundStyle =
            raw?.let { runCatching { WidgetBackgroundStyle.valueOf(it.trim()) }.getOrNull() }
                ?: WidgetBackgroundStyle.SOLID

        fun parseContrastMode(raw: String?): WidgetContrastMode =
            raw?.let { runCatching { WidgetContrastMode.valueOf(it.trim()) }.getOrNull() }
                ?: WidgetContrastMode.AUTO

        fun parseCompact(serialized: String?): WidgetConfig? {
            if (serialized.isNullOrBlank()) return null
            val parts = serialized.split("|")
            if (parts.isEmpty()) return null
            return WidgetConfig(
                fields = parseFields(parts[0]),
                showHeader = parts.getOrNull(1)?.let { it != "0" } ?: true,
                showRefresh = parts.getOrNull(2)?.let { it != "0" } ?: true,
                showFooter = parts.getOrNull(3)?.let { it != "0" } ?: true,
                backgroundStyle = parseBackgroundStyle(parts.getOrNull(4)),
                contrastMode = parseContrastMode(parts.getOrNull(5)),
            )
        }
    }
}

enum class WidgetSizeTier(val label: String) {
    MICRO_1X1("1×1"),
    COMPACT_2X1("2×1"),
    STANDARD_4X1("4×1"),
    DETAILED_4X2("4×2"),
    ;

    companion object {
        const val WIDTH_COMPACT_DP = 105
        const val WIDTH_STANDARD_DP = 210
        const val HEIGHT_DETAILED_DP = 105

        fun fromDimensions(minWidthDp: Int, minHeightDp: Int): WidgetSizeTier = when {
            minHeightDp >= HEIGHT_DETAILED_DP && minWidthDp >= WIDTH_STANDARD_DP -> DETAILED_4X2
            minWidthDp >= WIDTH_STANDARD_DP -> STANDARD_4X1
            minWidthDp >= WIDTH_COMPACT_DP -> COMPACT_2X1
            else -> MICRO_1X1
        }
    }
}

data class ResolvedWidgetMetric(
    val label: String,
    val value: String,
    val valueColorHex: String,
    val subLabel: String,
    val compactUnit: String,
    val inlineUnit: String = "",
)

data class WorstAirMetric(
    val field: WidgetField,
    val label: String,
    val valueText: String,
    val colorHex: String,
    val statusLabel: String,
    val unit: String = "",
)

data class WidgetDisplayState(
    val connectionState: ConnectionState,
    val aqiValue: Int?,
    val aqiText: String,
    val aqiDesc: String,
    val aqiColorHex: String,
    val pm25Text: String,
    val co2Value: Int?,
    val co2Text: String,
    val co2Desc: String,
    val co2ColorHex: String,
    val tempText: String,
    val humidityText: String,
    val tvocText: String,
    val noxText: String,
    val vocDesc: String,
    val vocColorHex: String,
    val pm01Text: String,
    val pm10Text: String,
    val dewPointText: String,
    val heatIndexText: String,
    val updatedText: String,
    val footerStatusText: String,
    val co2TrendText: String = "",
    val aqiTrendText: String = "",
    val guidanceText: String = "",
    val isSamplePreview: Boolean = false,
    val isRefreshing: Boolean = false,
    val timestampSec: Long = 0L,
) {
    val hasValidReading: Boolean
        get() = connectionState in setOf(ConnectionState.ONLINE, ConnectionState.DEGRADED) && timestampSec > 0L

    val summaryTrendText: String
        get() = listOf(aqiTrendText, co2TrendText).filter { it.isNotBlank() }.joinToString(" · ")

    companion object {
        const val SLATE_OFFLINE = "#475569"
        const val SLATE_NO_DATA = "#64748B"

        fun unconfigured(isRefreshing: Boolean = false): WidgetDisplayState = WidgetDisplayState(
            connectionState = ConnectionState.NOT_CONFIGURED,
            aqiValue = null,
            aqiText = "--",
            aqiDesc = "Not Configured",
            aqiColorHex = SLATE_OFFLINE,
            pm25Text = "-- µg/m³",
            co2Value = null,
            co2Text = "--",
            co2Desc = "Setup Required",
            co2ColorHex = SLATE_OFFLINE,
            tempText = "--",
            humidityText = "--%",
            tvocText = "--",
            noxText = "--",
            vocDesc = "--",
            vocColorHex = SLATE_OFFLINE,
            pm01Text = "--",
            pm10Text = "--",
            dewPointText = "--",
            heatIndexText = "--",
            updatedText = "--",
            footerStatusText = "Not Configured · Tap to set gateway",
            isRefreshing = isRefreshing,
        )

        fun offLan(lastValidEpochSec: Long, nowEpochSec: Long, isRefreshing: Boolean = false): WidgetDisplayState {
            val lastSeen = EnvironmentAnalytics.formatLastSeen(lastValidEpochSec, nowEpochSec)
            return WidgetDisplayState(
                connectionState = ConnectionState.OFF_LAN,
                aqiValue = null,
                aqiText = "--",
                aqiDesc = "Off LAN",
                aqiColorHex = SLATE_OFFLINE,
                pm25Text = "-- µg/m³",
                co2Value = null,
                co2Text = "--",
                co2Desc = "Off LAN",
                co2ColorHex = SLATE_OFFLINE,
                tempText = "--",
                humidityText = "--%",
                tvocText = "--",
                noxText = "--",
                vocDesc = "--",
                vocColorHex = SLATE_OFFLINE,
                pm01Text = "--",
                pm10Text = "--",
                dewPointText = "--",
                heatIndexText = "--",
                updatedText = "--",
                footerStatusText = if (lastValidEpochSec > 0L) "Off LAN · $lastSeen" else "Off LAN · Connect to Wi-Fi",
                isRefreshing = isRefreshing,
            )
        }

        fun disconnected(lastValidEpochSec: Long, nowEpochSec: Long, isRefreshing: Boolean = false): WidgetDisplayState {
            val lastSeen = EnvironmentAnalytics.formatLastSeen(lastValidEpochSec, nowEpochSec)
            return WidgetDisplayState(
                connectionState = ConnectionState.DISCONNECTED,
                aqiValue = null,
                aqiText = "--",
                aqiDesc = "Disconnected",
                aqiColorHex = SLATE_OFFLINE,
                pm25Text = "-- µg/m³",
                co2Value = null,
                co2Text = "--",
                co2Desc = "Disconnected",
                co2ColorHex = SLATE_OFFLINE,
                tempText = "--",
                humidityText = "--%",
                tvocText = "--",
                noxText = "--",
                vocDesc = "--",
                vocColorHex = SLATE_OFFLINE,
                pm01Text = "--",
                pm10Text = "--",
                dewPointText = "--",
                heatIndexText = "--",
                updatedText = "--",
                footerStatusText = if (lastValidEpochSec > 0L) "Disconnected · $lastSeen" else "Disconnected · Gateway unreachable",
                isRefreshing = isRefreshing,
            )
        }

        fun noTelemetry(statusLabel: String = "Waiting for sensor"): WidgetDisplayState = WidgetDisplayState(
            connectionState = ConnectionState.NO_TELEMETRY,
            aqiValue = null,
            aqiText = "--",
            aqiDesc = "No Data",
            aqiColorHex = SLATE_OFFLINE,
            pm25Text = "-- µg/m³",
            co2Value = null,
            co2Text = "--",
            co2Desc = "No Data",
            co2ColorHex = SLATE_OFFLINE,
            tempText = "--",
            humidityText = "--%",
            tvocText = "--",
            noxText = "--",
            vocDesc = "--",
            vocColorHex = SLATE_OFFLINE,
            pm01Text = "--",
            pm10Text = "--",
            dewPointText = "--",
            heatIndexText = "--",
            updatedText = "--",
            footerStatusText = statusLabel,
        )

        /**
         * Strictly for the in-app visual Widget Preview Harness so users can inspect
         * widget density and color states without a physical Raspberry Pi on LAN.
         * Never written into Glance widget DataStore or live KPI cards.
         */
        fun samplePreviewGood(useFahrenheit: Boolean): WidgetDisplayState = WidgetDisplayState(
            connectionState = ConnectionState.ONLINE,
            aqiValue = 21,
            aqiText = "21",
            aqiDesc = "Good",
            aqiColorHex = "#10B981",
            pm25Text = "5.1 µg/m³",
            co2Value = 612,
            co2Text = "612",
            co2Desc = "Good",
            co2ColorHex = "#10B981",
            tempText = if (useFahrenheit) "72°F" else "22°C",
            humidityText = "45%",
            tvocText = "98",
            noxText = "1",
            vocDesc = "Normal",
            vocColorHex = "#10B981",
            pm01Text = "3.2",
            pm10Text = "7.1",
            dewPointText = if (useFahrenheit) "49°F" else "10°C",
            heatIndexText = if (useFahrenheit) "72°F" else "22°C",
            updatedText = "02:14 PM",
            footerStatusText = "Online · 12ms",
            co2TrendText = "CO₂ ↓ -42",
            aqiTrendText = "AQI → Steady",
            guidanceText = "Optimal · No action needed",
            isSamplePreview = true,
            timestampSec = 1763251200L,
        )

        fun samplePreviewElevated(useFahrenheit: Boolean): WidgetDisplayState = WidgetDisplayState(
            connectionState = ConnectionState.ONLINE,
            aqiValue = 114,
            aqiText = "114",
            aqiDesc = "Sensitive",
            aqiColorHex = "#F97316",
            pm25Text = "40.8 µg/m³",
            co2Value = 1480,
            co2Text = "1480",
            co2Desc = "High",
            co2ColorHex = "#F43F5E",
            tempText = if (useFahrenheit) "81°F" else "27°C",
            humidityText = "64%",
            tvocText = "285",
            noxText = "24",
            vocDesc = "Elevated",
            vocColorHex = "#F59E0B",
            pm01Text = "26.4",
            pm10Text = "52.0",
            dewPointText = if (useFahrenheit) "68°F" else "20°C",
            heatIndexText = if (useFahrenheit) "83°F" else "28°C",
            updatedText = "02:15 PM",
            footerStatusText = "Online · 18ms",
            co2TrendText = "CO₂ ↑ +210",
            aqiTrendText = "AQI ↑ +18",
            guidanceText = "Ventilate · High CO₂ & PM2.5",
            isSamplePreview = true,
            timestampSec = 1763251260L,
        )
    }
}

object EnvironmentAnalytics {

    fun epaPm25Aqi(pm25: Double): Int {
        val c = ((pm25.coerceAtLeast(0.0) * 10.0).toInt()) / 10.0
        return when {
            c <= 12.0 -> linearScale(c, 0.0, 12.0, 0, 50)
            c <= 35.4 -> linearScale(c, 12.1, 35.4, 51, 100)
            c <= 55.4 -> linearScale(c, 35.5, 55.4, 101, 150)
            c <= 150.4 -> linearScale(c, 55.5, 150.4, 151, 200)
            c <= 250.4 -> linearScale(c, 150.5, 250.4, 201, 300)
            else -> linearScale(c.coerceAtMost(500.4), 250.5, 500.4, 301, 500)
        }
    }

    private fun linearScale(value: Double, cLow: Double, cHigh: Double, iLow: Int, iHigh: Int): Int {
        if (cHigh <= cLow) return iLow
        val ratio = (value - cLow) / (cHigh - cLow)
        return (ratio * (iHigh - iLow) + iLow).roundToInt()
    }

    fun aqiStatus(aqi: Int): ThresholdStatus = when {
        aqi <= 50 -> ThresholdStatus("Good", "#10B981")
        aqi <= 100 -> ThresholdStatus("Moderate", "#F59E0B")
        aqi <= 150 -> ThresholdStatus("Sensitive", "#F97316")
        aqi <= 200 -> ThresholdStatus("Unhealthy", "#EF4444")
        aqi <= 300 -> ThresholdStatus("Very Unhealthy", "#8B5CF6")
        else -> ThresholdStatus("Hazardous", "#7F1D1D")
    }

    fun co2Status(ppm: Int): ThresholdStatus = when {
        ppm < 800 -> ThresholdStatus("Good", "#10B981")
        ppm < 1000 -> ThresholdStatus("Moderate", "#F59E0B")
        ppm < 1400 -> ThresholdStatus("Elevated", "#F97316")
        else -> ThresholdStatus("High", "#F43F5E")
    }

    fun co2GaugeFraction(ppm: Int): Float = ((ppm - 400f) / 1400f).coerceIn(0f, 1f)

    fun vocStatus(tvocIndex: Int, noxIndex: Int): ThresholdStatus = when {
        tvocIndex >= 400 || noxIndex >= 100 -> ThresholdStatus("High", "#F43F5E")
        tvocIndex >= 250 || noxIndex >= 20 -> ThresholdStatus("Elevated", "#F59E0B")
        tvocIndex >= 150 || noxIndex >= 5 -> ThresholdStatus("Moderate", "#38BDF8")
        else -> ThresholdStatus("Normal", "#10B981")
    }

    fun comfortLabel(tempF: Double, humidity: Double): ThresholdStatus {
        return when {
            tempF >= 80.0 -> ThresholdStatus("Heat Alert", "#F59E0B")
            humidity < 30.0 -> ThresholdStatus("Dry Air", "#F59E0B")
            humidity > 60.0 -> ThresholdStatus("Humid", "#F59E0B")
            tempF > 76.0 -> ThresholdStatus("Warm", "#F59E0B")
            else -> ThresholdStatus("Optimal", "#06B6D4")
        }
    }

    fun formatUpdatedClock(timestampSec: Long): String {
        if (timestampSec <= 0L) return "--"
        val formatter = SimpleDateFormat("hh:mm a", Locale.US)
        return formatter.format(Date(timestampSec * 1000L))
    }

    fun formatLastSeen(lastValidEpochSec: Long, nowEpochSec: Long): String {
        if (lastValidEpochSec <= 0L) return "No data yet"
        val delta = (nowEpochSec - lastValidEpochSec).coerceAtLeast(0L)
        return when {
            delta < 60L -> "Last seen ${delta}s ago"
            delta < 3600L -> "Last seen ${delta / 60L}m ago"
            delta < 86400L -> "Last seen ${delta / 3600L}h ago"
            else -> "Last seen ${delta / 86400L}d ago"
        }
    }

    fun fromLivePayload(
        payload: LivePayload,
        useFahrenheit: Boolean,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): WidgetDisplayState {
        // Crucial Guard: timestamp <= 0 means No Telemetry Yet (never show 0 AQI / Good)
        if (payload.timestamp <= 0L || payload.raw == null || payload.processed == null) {
            return WidgetDisplayState.noTelemetry(
                statusLabel = if (payload.status == "offline") "Gateway Offline · Waiting for telemetry" else "Waiting for sensor telemetry",
            )
        }

        val raw = payload.raw
        val proc = payload.processed
        val connState = when (payload.status.lowercase(Locale.US)) {
            "online" -> ConnectionState.ONLINE
            "degraded" -> ConnectionState.DEGRADED
            else -> ConnectionState.DISCONNECTED
        }

        if (connState == ConnectionState.DISCONNECTED) {
            return WidgetDisplayState.disconnected(
                lastValidEpochSec = payload.timestamp.takeIf { it > 0L } ?: 0L,
                nowEpochSec = nowEpochSec,
            )
        }

        val aqi = proc.aqiPm25
        val aqiResolved = aqiStatus(aqi)
        val aqiColor = proc.aqiColor.takeIf { it.startsWith("#") } ?: aqiResolved.colorHex
        val aqiLabel = proc.aqiCategory.takeIf { it.isNotBlank() && it != "No Data" } ?: aqiResolved.label
        val co2Stat = co2Status(raw.rco2)
        val vocStat = vocStatus(raw.tvocIndex, raw.noxIndex)

        val tempStr = if (useFahrenheit) {
            "${proc.tempF.roundToInt()}°F"
        } else {
            "${proc.tempC.roundToInt()}°C"
        }
        val dewStr = if (useFahrenheit) {
            "${proc.dewPointF.roundToInt()}°F"
        } else {
            "${proc.dewPointC.roundToInt()}°C"
        }
        val heatStr = if (useFahrenheit) {
            "${proc.heatIndexF.roundToInt()}°F"
        } else {
            "${proc.heatIndexC.roundToInt()}°C"
        }

        val statusPrefix = if (connState == ConnectionState.DEGRADED) "Degraded" else "Online"
        val footer = "$statusPrefix · ${payload.latencyMs}ms"
        val guidance = ventilationGuidance(
            aqi = aqi,
            co2 = raw.rco2,
            tempF = proc.tempF,
            humidity = proc.humidity,
            tvocIndex = raw.tvocIndex,
            noxIndex = raw.noxIndex,
        )

        return WidgetDisplayState(
            connectionState = connState,
            aqiValue = aqi,
            aqiText = aqi.toString(),
            aqiDesc = aqiLabel,
            aqiColorHex = aqiColor,
            pm25Text = String.format(Locale.US, "%.1f µg/m³", raw.pm02Comp),
            co2Value = raw.rco2,
            co2Text = raw.rco2.toString(),
            co2Desc = co2Stat.label,
            co2ColorHex = co2Stat.colorHex,
            tempText = tempStr,
            humidityText = "${proc.humidity.roundToInt()}%",
            tvocText = raw.tvocIndex.toString(),
            noxText = raw.noxIndex.toString(),
            vocDesc = vocStat.label,
            vocColorHex = vocStat.colorHex,
            pm01Text = String.format(Locale.US, "%.1f", raw.pm01),
            pm10Text = String.format(Locale.US, "%.1f", raw.pm10),
            dewPointText = dewStr,
            heatIndexText = heatStr,
            updatedText = formatUpdatedClock(payload.timestamp),
            footerStatusText = footer,
            guidanceText = guidance,
            timestampSec = payload.timestamp,
        )
    }

    fun fromWidgetPayload(
        payload: WidgetPayload,
        useFahrenheit: Boolean,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): WidgetDisplayState {
        // Guard against No Data placeholder returned by /api/v1/widget when timestamp <= 0
        if (payload.aqiDesc.equals("No Data", ignoreCase = true) ||
            payload.temp == "--" ||
            payload.updated == "--"
        ) {
            return WidgetDisplayState.noTelemetry()
        }

        val status = payload.status?.lowercase(Locale.US)
        val connState = when (status) {
            "degraded" -> ConnectionState.DEGRADED
            "offline" -> ConnectionState.DISCONNECTED
            else -> ConnectionState.ONLINE
        }
        if (connState == ConnectionState.DISCONNECTED) {
            val lastValid = payload.timestamp?.takeIf { it > 0L }
                ?: payload.lastSeenSecondsAgo?.takeIf { it >= 0 }?.let {
                    (nowEpochSec - it).coerceAtLeast(0L)
                }
                ?: 0L
            return WidgetDisplayState.disconnected(
                lastValidEpochSec = lastValid,
                nowEpochSec = nowEpochSec,
            )
        }

        val co2Stat = co2Status(payload.co2)
        val co2Label = when (payload.co2Category?.lowercase(Locale.US)) {
            "optimal" -> "Good"
            "fair" -> "Moderate"
            "poor" -> "Elevated"
            "critical" -> "High"
            else -> co2Stat.label
        }
        val tvoc = payload.tvocIndex?.takeIf { it > 0 }
        val nox = payload.noxIndex ?: 0
        val vocStat = tvoc?.let { vocStatus(it, nox) }
        val tempStr = if (useFahrenheit) payload.temp else payload.tempC
        val tempFNum = payload.temp.removeSuffix("°F").toDoubleOrNull() ?: 72.0
        val humidityNum = payload.humidity.removeSuffix("%").toDoubleOrNull() ?: 45.0
        val timestampSec = payload.timestamp?.takeIf { it > 0L } ?: nowEpochSec
        return WidgetDisplayState(
            connectionState = connState,
            aqiValue = payload.aqi,
            aqiText = payload.aqi.toString(),
            aqiDesc = payload.aqiDesc,
            aqiColorHex = payload.aqiColor.takeIf { it.startsWith("#") } ?: aqiStatus(payload.aqi).colorHex,
            pm25Text = payload.pm25?.let { String.format(Locale.US, "%.1f µg/m³", it) } ?: "-- µg/m³",
            co2Value = payload.co2,
            co2Text = payload.co2.toString(),
            co2Desc = co2Label,
            co2ColorHex = co2Stat.colorHex,
            tempText = tempStr,
            humidityText = payload.humidity,
            tvocText = payload.tvocIndex?.toString() ?: "--",
            noxText = payload.noxIndex?.toString() ?: "--",
            vocDesc = vocStat?.label ?: "--",
            vocColorHex = vocStat?.colorHex ?: WidgetDisplayState.SLATE_NO_DATA,
            pm01Text = "--",
            pm10Text = "--",
            dewPointText = "--",
            heatIndexText = "--",
            updatedText = payload.updated,
            footerStatusText = "${if (connState == ConnectionState.DEGRADED) "Degraded" else "Online"} · Synced ${payload.updated}",
            guidanceText = ventilationGuidance(
                aqi = payload.aqi,
                co2 = payload.co2,
                tempF = tempFNum,
                humidity = humidityNum,
                tvocIndex = tvoc ?: 0,
                noxIndex = nox,
            ),
            timestampSec = timestampSec,
        )
    }

    private enum class AirSeverity {
        GOOD,
        MODERATE,
        ELEVATED,
        HIGH,
    }

    private data class AirCandidate(
        val field: WidgetField,
        val rank: Int,
        val severity: AirSeverity,
        val label: String,
        val valueText: String,
        val colorHex: String,
        val statusLabel: String,
        val unit: String,
    )

    private fun aqiSeverity(aqi: Int): AirSeverity = when {
        aqi <= 50 -> AirSeverity.GOOD
        aqi <= 100 -> AirSeverity.MODERATE
        aqi <= 150 -> AirSeverity.ELEVATED
        else -> AirSeverity.HIGH
    }

    private fun co2Severity(ppm: Int): AirSeverity = when {
        ppm < 800 -> AirSeverity.GOOD
        ppm < 1000 -> AirSeverity.MODERATE
        ppm < 1400 -> AirSeverity.ELEVATED
        else -> AirSeverity.HIGH
    }

    private fun vocSeverity(tvocIndex: Int, noxIndex: Int): AirSeverity = when {
        tvocIndex >= 400 || noxIndex >= 100 -> AirSeverity.HIGH
        tvocIndex >= 250 || noxIndex >= 20 -> AirSeverity.ELEVATED
        tvocIndex >= 150 || noxIndex >= 5 -> AirSeverity.MODERATE
        else -> AirSeverity.GOOD
    }

    /**
     * Worst air-quality lane across AQI, VOC/NOx and CO₂. Mirrors the tray badge:
     * highest severity wins; ties break AQI -> VOC -> CO₂. Comfort lanes are
     * never included. Returns null when no valid reading is available.
     */
    fun worstAirMetric(state: WidgetDisplayState): WorstAirMetric? {
        if (!state.hasValidReading) return null
        val candidates = mutableListOf<AirCandidate>()

        val aqi = state.aqiValue ?: state.aqiText.toIntOrNull()
        if (aqi != null && state.aqiText != "--") {
            val status = aqiStatus(aqi)
            candidates += AirCandidate(
                field = WidgetField.AQI,
                rank = 0,
                severity = aqiSeverity(aqi),
                label = "AQI",
                valueText = aqi.toString(),
                colorHex = state.aqiColorHex.takeIf { it.startsWith("#") } ?: status.colorHex,
                statusLabel = state.aqiDesc.takeIf { it.isNotBlank() && it != "No Data" } ?: status.label,
                unit = "",
            )
        }

        val tvoc = state.tvocText.toIntOrNull()
        if (tvoc != null && tvoc > 0 && state.tvocText != "--") {
            val nox = state.noxText.toIntOrNull() ?: 0
            val status = vocStatus(tvoc, nox)
            candidates += AirCandidate(
                field = WidgetField.TVOC,
                rank = 1,
                severity = vocSeverity(tvoc, nox),
                label = "VOC",
                valueText = tvoc.toString(),
                colorHex = state.vocColorHex.takeIf { it.startsWith("#") } ?: status.colorHex,
                statusLabel = state.vocDesc.takeIf { it.isNotBlank() && it != "--" } ?: status.label,
                unit = "index",
            )
        }

        val co2 = state.co2Value
        if (co2 != null && co2 > 0 && state.co2Text != "--") {
            val status = co2Status(co2)
            candidates += AirCandidate(
                field = WidgetField.CO2,
                rank = 2,
                severity = co2Severity(co2),
                label = "CO₂",
                valueText = co2.toString(),
                colorHex = state.co2ColorHex.takeIf { it.startsWith("#") } ?: status.colorHex,
                statusLabel = state.co2Desc.takeIf { it.isNotBlank() && it != "--" && it != "No Data" } ?: status.label,
                unit = "ppm",
            )
        }

        var best: AirCandidate? = null
        for (candidate in candidates) {
            val current = best
            if (current == null ||
                candidate.severity > current.severity ||
                (candidate.severity == current.severity && candidate.rank < current.rank)
            ) {
                best = candidate
            }
        }
        return best?.let {
            WorstAirMetric(
                field = it.field,
                label = it.label,
                valueText = it.valueText,
                colorHex = it.colorHex,
                statusLabel = it.statusLabel,
                unit = it.unit,
            )
        }
    }

    fun worstColorHex(state: WidgetDisplayState): String =
        worstAirMetric(state)?.colorHex ?: state.aqiColorHex

    fun worstStatusHeadline(state: WidgetDisplayState): String {
        val worst = worstAirMetric(state) ?: return state.aqiDesc
        return if (worst.field == WidgetField.AQI) {
            worst.statusLabel
        } else {
            "${worst.label} ${worst.statusLabel}"
        }
    }

    fun resolveWidgetMetric(
        field: WidgetField,
        state: WidgetDisplayState,
        detailedSubtitle: Boolean = false,
    ): ResolvedWidgetMetric {
        val neutral = "#E6E8EE"
        return when (field) {
            WidgetField.WORST -> {
                val worst = worstAirMetric(state)
                if (worst == null) {
                    ResolvedWidgetMetric(
                        label = "WORST",
                        value = "--",
                        valueColorHex = neutral,
                        subLabel = state.aqiDesc,
                        compactUnit = "",
                    )
                } else {
                    val subLabel = when (worst.field) {
                        WidgetField.AQI -> if (detailedSubtitle && state.hasValidReading) {
                            state.pm25Text
                        } else {
                            worst.statusLabel
                        }
                        WidgetField.CO2 -> if (detailedSubtitle) {
                            "ppm · ${worst.statusLabel}"
                        } else {
                            worst.statusLabel
                        }
                        else -> if (detailedSubtitle) {
                            "index · ${worst.statusLabel}"
                        } else {
                            worst.statusLabel
                        }
                    }
                    ResolvedWidgetMetric(
                        label = worst.label.uppercase(Locale.US),
                        value = worst.valueText,
                        valueColorHex = worst.colorHex,
                        subLabel = subLabel,
                        compactUnit = if (worst.field == WidgetField.CO2) "ppm" else "",
                        inlineUnit = if (worst.field == WidgetField.CO2) "ppm" else "",
                    )
                }
            }
            WidgetField.AQI -> ResolvedWidgetMetric(
                label = "AQI",
                value = state.aqiText,
                valueColorHex = if (state.aqiText == "--") neutral else state.aqiColorHex,
                subLabel = if (detailedSubtitle && state.hasValidReading) state.pm25Text else state.aqiDesc,
                compactUnit = "AQI",
            )
            WidgetField.CO2 -> ResolvedWidgetMetric(
                label = "CO₂",
                value = state.co2Text,
                valueColorHex = if (state.co2Text == "--") neutral else state.co2ColorHex,
                subLabel = when {
                    state.co2Text == "--" -> state.co2Desc
                    detailedSubtitle -> "ppm · ${state.co2Desc}"
                    else -> "ppm"
                },
                compactUnit = "ppm",
                inlineUnit = "ppm",
            )
            WidgetField.TEMP -> ResolvedWidgetMetric(
                label = "TEMP",
                value = state.tempText,
                valueColorHex = neutral,
                subLabel = "${state.humidityText} RH",
                compactUnit = "",
            )
            WidgetField.HUMIDITY -> ResolvedWidgetMetric(
                label = "HUMIDITY",
                value = state.humidityText,
                valueColorHex = if (state.hasValidReading) "#38BDF8" else neutral,
                subLabel = "Rel. Humidity",
                compactUnit = "RH",
            )
            WidgetField.PM25 -> {
                val numeric = state.pm25Text.removeSuffix(" µg/m³")
                ResolvedWidgetMetric(
                    label = "PM2.5",
                    value = numeric,
                    valueColorHex = if (numeric == "--") neutral else state.aqiColorHex,
                    subLabel = "µg/m³",
                    compactUnit = "µg/m³",
                    inlineUnit = "µg/m³",
                )
            }
            WidgetField.TVOC -> ResolvedWidgetMetric(
                label = "TVOC",
                value = state.tvocText,
                valueColorHex = if (state.tvocText == "--") neutral else state.vocColorHex,
                subLabel = state.vocDesc,
                compactUnit = "TVOC",
            )
            WidgetField.NOX -> ResolvedWidgetMetric(
                label = "NOx",
                value = state.noxText,
                valueColorHex = if (state.noxText == "--") neutral else state.vocColorHex,
                subLabel = "Index",
                compactUnit = "NOx",
            )
            WidgetField.PM01 -> ResolvedWidgetMetric(
                label = "PM1.0",
                value = state.pm01Text,
                valueColorHex = neutral,
                subLabel = "µg/m³",
                compactUnit = "PM1",
                inlineUnit = "µg/m³",
            )
            WidgetField.PM10 -> ResolvedWidgetMetric(
                label = "PM10",
                value = state.pm10Text,
                valueColorHex = neutral,
                subLabel = "µg/m³",
                compactUnit = "PM10",
                inlineUnit = "µg/m³",
            )
            WidgetField.DEW_POINT -> ResolvedWidgetMetric(
                label = "DEW PT",
                value = state.dewPointText,
                valueColorHex = neutral,
                subLabel = "Dew Point",
                compactUnit = "Dew",
            )
                WidgetField.HEAT_INDEX -> ResolvedWidgetMetric(
                    label = "FEELS",
                    value = state.heatIndexText,
                    valueColorHex = neutral,
                    subLabel = "Heat Index",
                    compactUnit = "Feels",
                )
            }
        }

    fun ventilationGuidance(
        aqi: Int,
        co2: Int,
        tempF: Double,
        humidity: Double,
        tvocIndex: Int = 0,
        noxIndex: Int = 0,
    ): String {
        val voc = if (tvocIndex > 0) vocStatus(tvocIndex, noxIndex).label else "Normal"
        return when {
            co2 >= 1400 && aqi >= 101 -> "Ventilate · High CO₂ & PM2.5"
            co2 >= 1400 -> "Ventilate now · CO₂ high"
            voc == "High" -> "Ventilate · VOCs high"
            aqi >= 101 -> "Run air purifier · PM2.5 high"
            voc == "Elevated" -> "Ventilate · VOCs elevated"
            co2 >= 1000 -> "Open window · CO₂ elevated"
            co2 >= 800 -> "Fresh air soon · CO₂ rising"
            else -> "${comfortLabel(tempF, humidity).label} · No action needed"
        }
    }

    fun computeOneHourTrends(
        history: List<HistoryPoint>,
        currentAqi: Int?,
        currentCo2: Int?,
    ): Pair<String, String> {
        if (history.size < 2 || currentAqi == null || currentCo2 == null) {
            return "" to ""
        }
        val sorted = history.sortedBy { it.timestamp }
        val latestTs = sorted.last().timestamp
        val baseline = sorted.firstOrNull { (latestTs - it.timestamp) >= 600L } ?: sorted.first()
        if ((latestTs - baseline.timestamp) < 300L) {
            return "" to ""
        }
        val baseAqi = epaPm25Aqi(baseline.pm02Comp)
        val aqiDelta = currentAqi - baseAqi
        val co2Delta = currentCo2 - baseline.rco2

        val aqiTrend = when {
            aqiDelta >= 3 -> "AQI ↑ +$aqiDelta"
            aqiDelta <= -3 -> "AQI ↓ $aqiDelta"
            else -> "AQI → Steady"
        }
        val co2Trend = when {
            co2Delta >= 25 -> "CO₂ ↑ +$co2Delta"
            co2Delta <= -25 -> "CO₂ ↓ $co2Delta"
            else -> "CO₂ → Steady"
        }
        return aqiTrend to co2Trend
    }

    /**
     * Computes corner-safe widget padding from an OEM/launcher corner radius (dp).
     * At 45 degrees inside a rounded rectangle of radius R, the inset from edges is
     * R * (1 - 1 / sqrt(2)) ~= 0.2929 * R. Keeping corner-adjacent elements beyond that
     * inset prevents clipping on Samsung One UI / Android 12+ rounded corners while
     * leaving 1x1 centered telemetry tight.
     */
    fun computeCornerSafePadding(cornerRadiusDp: Float): WidgetCornerPadding {
        val clamped = cornerRadiusDp.coerceIn(12f, 36f)
        val cornerSafeInset = ceil(clamped * (1f - 1f / sqrt(2f))).toInt()
        return WidgetCornerPadding(
            cornerRadiusDp = clamped.roundToInt(),
            microHorizontalDp = (cornerSafeInset - 2).coerceIn(5, 8),
            microVerticalDp = (cornerSafeInset - 4).coerceIn(3, 5),
            compactHorizontalDp = (cornerSafeInset + 3).coerceIn(10, 14),
            compactVerticalDp = (cornerSafeInset - 2).coerceIn(5, 7),
            standardStartDp = (cornerSafeInset + 4).coerceIn(12, 16),
            standardEndDp = (cornerSafeInset + 1).coerceIn(9, 13),
            standardVerticalDp = (cornerSafeInset - 2).coerceIn(5, 7),
            detailedHorizontalDp = (cornerSafeInset + 4).coerceIn(12, 16),
            detailedVerticalDp = (cornerSafeInset - 1).coerceIn(7, 9),
        )
    }

    fun contrastAdjustedHex(hex: String, darkInkOnLightWallpaper: Boolean): String {
        val normalized = hex.uppercase(Locale.US)
        return if (darkInkOnLightWallpaper) {
            when (normalized) {
                "#10B981" -> "#047857"
                "#F59E0B" -> "#B45309"
                "#F97316" -> "#C2410C"
                "#EF4444" -> "#DC2626"
                "#F43F5E" -> "#BE123C"
                "#38BDF8" -> "#0369A1"
                "#8B5CF6" -> "#6D28D9"
                "#7F1D1D" -> "#7F1D1D"
                "#E6E8EE" -> "#0F172A"
                else -> "#1E293B"
            }
        } else {
            when (normalized) {
                "#10B981" -> "#34D399"
                "#F59E0B" -> "#FBBF24"
                "#F97316" -> "#FB923C"
                "#EF4444" -> "#F87171"
                "#F43F5E" -> "#FB7185"
                "#38BDF8" -> "#7DD3FC"
                "#8B5CF6" -> "#A78BFA"
                "#475569", "#64748B" -> "#CBD5E1"
                else -> "#FFFFFF"
            }
        }
    }
}

object AlertEvaluator {
    const val DEFAULT_COOLDOWN_MS = 30L * 60L * 1000L

    data class AlertDecision(
        val trigger: Boolean,
        val title: String = "",
        val message: String = "",
        val reasonKey: String = "",
    )

    fun evaluate(
        aqi: Int?,
        co2: Int?,
        aqiThreshold: Int,
        co2Threshold: Int,
        lastAlertTimeMs: Long,
        nowMs: Long,
        cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    ): AlertDecision {
        val co2Breached = co2 != null && co2 >= co2Threshold
        val aqiBreached = aqi != null && aqi >= aqiThreshold
        if (!co2Breached && !aqiBreached) return AlertDecision(trigger = false)
        if (lastAlertTimeMs > 0L && (nowMs - lastAlertTimeMs) < cooldownMs) {
            return AlertDecision(trigger = false)
        }

        return when {
            co2Breached && aqiBreached -> AlertDecision(
                trigger = true,
                title = "High CO₂ & Unhealthy PM2.5",
                message = "Indoor CO₂ is $co2 ppm and AQI reached $aqi. Consider ventilating.",
                reasonKey = "both",
            )
            co2Breached -> AlertDecision(
                trigger = true,
                title = "High Indoor CO₂ ($co2 ppm)",
                message = "CO₂ exceeded $co2Threshold ppm. Open a window or boost ventilation.",
                reasonKey = "co2",
            )
            else -> AlertDecision(
                trigger = true,
                title = "Unhealthy Air Quality (AQI $aqi)",
                message = "Indoor PM2.5 AQI exceeded $aqiThreshold.",
                reasonKey = "aqi",
            )
        }
    }
}
