package com.example

import com.example.data.model.LivePayload
import com.example.data.model.ProcessedTelemetry
import com.example.data.model.RawTelemetry
import com.example.data.model.WidgetPayload
import com.example.data.network.PiGradientApi
import com.example.domain.AlertEvaluator
import com.example.domain.ConnectionState
import com.example.domain.EnvironmentAnalytics
import com.example.domain.WidgetConfig
import com.example.domain.WidgetDisplayState
import com.example.domain.WidgetField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnvironmentAnalyticsTest {

    @Test
    fun `timestamp zero or negative returns no telemetry guard instead of 0 AQI Good`() {
        val payload = LivePayload(
            status = "online",
            timestamp = 0L,
            raw = RawTelemetry(pm02Comp = 0.0, rco2 = 0),
            processed = ProcessedTelemetry(aqiPm25 = 0, aqiCategory = "Good", aqiColor = "#10B981"),
        )

        val state = EnvironmentAnalytics.fromLivePayload(payload, useFahrenheit = true)
        assertEquals(ConnectionState.NO_TELEMETRY, state.connectionState)
        assertEquals("--", state.aqiText)
        assertEquals("No Data", state.aqiDesc)
        assertEquals(WidgetDisplayState.SLATE_OFFLINE, state.aqiColorHex)
        assertFalse(state.hasValidReading)
    }

    @Test
    fun `widget payload No Data returns no telemetry guard`() {
        val payload = WidgetPayload(
            aqi = 0,
            aqiDesc = "No Data",
            aqiColor = "#64748B",
            co2 = 0,
            temp = "--",
            tempC = "--",
            humidity = "--",
            updated = "--",
        )

        val state = EnvironmentAnalytics.fromWidgetPayload(payload, useFahrenheit = true)
        assertEquals(ConnectionState.NO_TELEMETRY, state.connectionState)
        assertEquals("--", state.aqiText)
        assertEquals("--", state.tempText)
    }

    @Test
    fun `live payload maps Fahrenheit by default and Celsius when requested`() {
        val payload = LivePayload(
            status = "online",
            timestamp = 1763251200L,
            latencyMs = 12,
            raw = RawTelemetry(pm01 = 3.2, pm02Comp = 5.1, pm10 = 7.1, rco2 = 612, tvocIndex = 98, noxIndex = 1),
            processed = ProcessedTelemetry(
                aqiPm25 = 21,
                aqiCategory = "Good",
                aqiColor = "#10B981",
                tempF = 71.8,
                tempC = 22.1,
                humidity = 45.0,
                dewPointF = 49.3,
                dewPointC = 9.6,
                heatIndexF = 71.8,
                heatIndexC = 22.1,
            ),
        )

        val fState = EnvironmentAnalytics.fromLivePayload(payload, useFahrenheit = true)
        assertEquals("72°F", fState.tempText)
        assertEquals("21", fState.aqiText)
        assertEquals("612", fState.co2Text)
        assertEquals("Good", fState.co2Desc)
        assertEquals("Normal", fState.vocDesc)
        assertEquals("Online · 12ms", fState.footerStatusText)
        assertTrue(fState.hasValidReading)

        val cState = EnvironmentAnalytics.fromLivePayload(payload, useFahrenheit = false)
        assertEquals("22°C", cState.tempText)
    }

    @Test
    fun `threshold tiers match PiGradient specification`() {
        assertEquals("#10B981", EnvironmentAnalytics.co2Status(799).colorHex)
        assertEquals("#F59E0B", EnvironmentAnalytics.co2Status(800).colorHex)
        assertEquals("#F97316", EnvironmentAnalytics.co2Status(1000).colorHex)
        assertEquals("#F43F5E", EnvironmentAnalytics.co2Status(1400).colorHex)

        assertEquals("Normal", EnvironmentAnalytics.vocStatus(149, 4).label)
        assertEquals("Moderate", EnvironmentAnalytics.vocStatus(150, 1).label)
        assertEquals("Moderate", EnvironmentAnalytics.vocStatus(100, 5).label)
        assertEquals("Elevated", EnvironmentAnalytics.vocStatus(250, 1).label)
        assertEquals("High", EnvironmentAnalytics.vocStatus(100, 100).label)

        assertEquals(50, EnvironmentAnalytics.epaPm25Aqi(12.0))
        assertEquals(101, EnvironmentAnalytics.epaPm25Aqi(35.5))
    }

    @Test
    fun `alert evaluator enforces thresholds and 30 minute cooldown`() {
        val t0 = 1_000_000_000L
        assertFalse(AlertEvaluator.evaluate(40, 800, 101, 1400, 0L, t0).trigger)

        val first = AlertEvaluator.evaluate(40, 1450, 101, 1400, 0L, t0)
        assertTrue(first.trigger)
        assertEquals("co2", first.reasonKey)

        // Within 30m cooldown -> suppressed
        val withinCooldown = AlertEvaluator.evaluate(120, 1600, 101, 1400, t0, t0 + 10 * 60_000L)
        assertFalse(withinCooldown.trigger)

        // After 30m cooldown -> fires again
        val afterCooldown = AlertEvaluator.evaluate(120, 1600, 101, 1400, t0, t0 + 31 * 60_000L)
        assertTrue(afterCooldown.trigger)
        assertEquals("both", afterCooldown.reasonKey)
    }

    @Test
    fun `gateway url normalizer cleans trailing slashes and defaults to http`() {
        assertEquals("http://raspberrypi.local:8080", PiGradientApi.normalizeGatewayUrl("raspberrypi.local:8080/"))
        assertEquals("https://pi.tailnet.ts.net", PiGradientApi.normalizeGatewayUrl("https://pi.tailnet.ts.net///"))
        assertNull(PiGradientApi.normalizeGatewayUrl("   "))
    }

    @Test
    fun `moshi parses decimal tvoc_raw nox_raw and pm003_count from live gateway`() {
        val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val liveAdapter = moshi.adapter(LivePayload::class.java)
        val liveJson = """
            {
              "status": "online",
              "is_simulated": false,
              "last_seen_seconds_ago": 0,
              "timestamp": 1796617034,
              "latency_ms": 116,
              "device": {"serialno": "f85b1b034824", "firmware": "3.7.1", "model": "I-9PSL", "wifi_rssi": -43, "boot_count": 31852},
              "raw": {"pm01": 0, "pm02": 0, "pm02_comp": 3.66, "pm10": 0, "pm003_count": 99.5, "rco2": 740, "atmp_comp": 25.32, "rhum_comp": 38.06, "tvoc_index": 138, "tvoc_raw": 30214.83, "nox_index": 1, "nox_raw": 21208.17},
              "processed": {"aqi_pm25": 15, "aqi_category": "Good", "aqi_color": "#10B981", "temp_f": 77.6, "temp_c": 25.3, "humidity": 38.1, "dew_point_f": 50.0, "heat_index_f": 77.5}
            }
        """.trimIndent()

        val parsed = liveAdapter.fromJson(liveJson)!!
        assertEquals(30214.83, parsed.raw?.tvocRaw ?: 0.0, 0.01)
        assertEquals(21208.17, parsed.raw?.noxRaw ?: 0.0, 0.01)
        assertEquals(99.5, parsed.raw?.pm003Count ?: 0.0, 0.01)

        val display = EnvironmentAnalytics.fromLivePayload(parsed, useFahrenheit = true)
        assertTrue(display.hasValidReading)
        assertEquals("3.7 µg/m³", display.pm25Text)
        assertEquals("138", display.tvocText)
    }

    @Test
    fun `widget config parses deduplicates caps and falls back safely`() {
        assertEquals(WidgetConfig.DEFAULT_FIELDS, WidgetConfig.parseFields(null))
        assertEquals(WidgetConfig.DEFAULT_FIELDS, WidgetConfig.parseFields("INVALID,UNKNOWN"))
        assertEquals(WidgetField.WORST, WidgetConfig.DEFAULT_FIELDS.first())
        assertEquals(listOf(WidgetField.WORST, WidgetField.CO2), WidgetConfig.parseFields("WORST,CO2"))

        val parsed = WidgetConfig.parseFields("CO2,TEMP,CO2,PM25,HUMIDITY,NOX,PM01,PM10")
        assertEquals(
            listOf(
                WidgetField.CO2,
                WidgetField.TEMP,
                WidgetField.PM25,
                WidgetField.HUMIDITY,
                WidgetField.NOX,
                WidgetField.PM01,
            ),
            parsed,
        )
        assertEquals("CO2,TEMP,PM25,HUMIDITY,NOX,PM01", WidgetConfig(fields = parsed).serializeFields())
    }

    @Test
    fun `resolveWidgetMetric formats custom fields accurately`() {
        val sample = WidgetDisplayState.samplePreviewGood(useFahrenheit = true)

        val pm25 = EnvironmentAnalytics.resolveWidgetMetric(WidgetField.PM25, sample)
        assertEquals("PM2.5", pm25.label)
        assertEquals("5.1", pm25.value)
        assertEquals("µg/m³", pm25.subLabel)

        val dew = EnvironmentAnalytics.resolveWidgetMetric(WidgetField.DEW_POINT, sample)
        assertEquals("DEW PT", dew.label)
        assertEquals("49°F", dew.value)

        val co2Detailed = EnvironmentAnalytics.resolveWidgetMetric(WidgetField.CO2, sample, detailedSubtitle = true)
        assertEquals("612", co2Detailed.value)
        assertEquals("ppm · Good", co2Detailed.subLabel)
    }

    @Test
    fun `widget config compact serialization preserves per-widget flags and AppSettings isolates widgets`() {
        val custom = WidgetConfig(
            fields = listOf(WidgetField.CO2, WidgetField.TEMP),
            showHeader = false,
            showRefresh = true,
            showFooter = false,
        )
        val encoded = custom.serializeCompact()
        val decoded = WidgetConfig.parseCompact(encoded)
        assertEquals(custom, decoded)
        assertNull(WidgetConfig.parseCompact(""))

        val defaultCfg = WidgetConfig()
        val settings = com.example.data.prefs.AppSettings(
            widgetConfig = defaultCfg,
            widgetInstanceConfigs = mapOf(101 to custom),
        )
        assertEquals(custom, settings.configForWidget(101))
        assertEquals(defaultCfg, settings.configForWidget(202))
        assertEquals(defaultCfg, settings.configForWidget(null))
    }

    @Test
    fun `widget size tier and inlineUnit classify boundaries and avoid duplicate labels`() {
        assertEquals(com.example.domain.WidgetSizeTier.MICRO_1X1, com.example.domain.WidgetSizeTier.fromDimensions(56, 54))
        assertEquals(com.example.domain.WidgetSizeTier.COMPACT_2X1, com.example.domain.WidgetSizeTier.fromDimensions(105, 40))
        // 360dp Samsung One UI 5x5 grid 4x1 widget (~225x60dp) must stay 4x1 rather than collapsing to 2x1
        assertEquals(com.example.domain.WidgetSizeTier.STANDARD_4X1, com.example.domain.WidgetSizeTier.fromDimensions(225, 60))
        assertEquals(com.example.domain.WidgetSizeTier.DETAILED_4X2, com.example.domain.WidgetSizeTier.fromDimensions(210, 105))

        val sample = WidgetDisplayState.samplePreviewGood(useFahrenheit = true)
        assertEquals("µg/m³", EnvironmentAnalytics.resolveWidgetMetric(WidgetField.PM01, sample).inlineUnit)
        assertEquals("ppm", EnvironmentAnalytics.resolveWidgetMetric(WidgetField.CO2, sample).inlineUnit)
        assertEquals("", EnvironmentAnalytics.resolveWidgetMetric(WidgetField.DEW_POINT, sample).inlineUnit)
        assertEquals("", EnvironmentAnalytics.resolveWidgetMetric(WidgetField.HUMIDITY, sample).inlineUnit)
    }

    @Test
    fun `moshi KotlinJsonAdapterFactory maps all snake_case telemetry fields without KSP codegen`() {
        val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val liveAdapter = moshi.adapter(LivePayload::class.java)
        val liveJson = """
            {
              "status": "online",
              "is_simulated": true,
              "last_seen_seconds_ago": 2,
              "timestamp": 1763251200,
              "latency_ms": 14,
              "device": {"serialno": "abc", "firmware": "3.1.4", "model": "I-9PSL", "wifi_rssi": -51, "boot_count": 4},
              "raw": {"pm01": 3.2, "pm02_comp": 5.1, "pm10": 7.1, "rco2": 612, "atmp_comp": 22.1, "rhum_comp": 45.0, "tvoc_index": 98, "nox_index": 1},
              "processed": {"aqi_pm25": 21, "aqi_category": "Good", "aqi_color": "#10B981", "temp_f": 71.8, "temp_c": 22.1, "humidity": 45.0, "dew_point_f": 49.3, "heat_index_f": 71.8}
            }
        """.trimIndent()
        val parsed = liveAdapter.fromJson(liveJson)!!
        assertTrue(parsed.isSimulated)
        assertEquals(2, parsed.lastSeenSecondsAgo)
        assertEquals(14, parsed.latencyMs)
        assertEquals(-51, parsed.device?.wifiRssi)
        assertEquals(5.1, parsed.raw?.pm02Comp ?: 0.0, 0.01)
        assertEquals(21, parsed.processed?.aqiPm25)
        assertEquals("#10B981", parsed.processed?.aqiColor)

        val reEncoded = liveAdapter.toJson(parsed)
        assertTrue(reEncoded.contains("\"pm02_comp\":5.1"))
        assertTrue(reEncoded.contains("\"aqi_pm25\":21"))
    }

    @Test
    fun `transparent style and contrast mode serialize cleanly with legacy fallback`() {
        val styled = WidgetConfig(
            fields = listOf(WidgetField.AQI, WidgetField.CO2),
            showHeader = true,
            showRefresh = true,
            showFooter = false,
            backgroundStyle = com.example.domain.WidgetBackgroundStyle.TRANSPARENT,
            contrastMode = com.example.domain.WidgetContrastMode.DARK_TEXT,
        )
        val encoded = styled.serializeCompact()
        val decoded = WidgetConfig.parseCompact(encoded)
        assertEquals(styled, decoded)

        // Verify Light + Border contrast mode round-trips cleanly
        val outlined = styled.copy(contrastMode = com.example.domain.WidgetContrastMode.LIGHT_OUTLINED)
        assertEquals(outlined, WidgetConfig.parseCompact(outlined.serializeCompact()))

        // Legacy 4-part string still parses safely with Solid + Auto defaults
        val legacy = WidgetConfig.parseCompact("CO2,TEMP|0|1|0")
        assertEquals(com.example.domain.WidgetBackgroundStyle.SOLID, legacy?.backgroundStyle)
        assertEquals(com.example.domain.WidgetContrastMode.AUTO, legacy?.contrastMode)
        assertFalse(legacy?.showHeader ?: true)
    }

    @Test
    fun `corner safe padding tightens 1x1 while adapting to large OEM corner radii`() {
        val stockAndroid = EnvironmentAnalytics.computeCornerSafePadding(18f)
        val samsungOneUi = EnvironmentAnalytics.computeCornerSafePadding(30f)

        assertTrue(stockAndroid.microHorizontalDp in 5..8)
        assertTrue(stockAndroid.microVerticalDp in 3..5)
        assertTrue(samsungOneUi.compactHorizontalDp >= stockAndroid.compactHorizontalDp)
        assertTrue(samsungOneUi.compactVerticalDp in 5..7)
        assertTrue(samsungOneUi.detailedVerticalDp >= 8)
    }

    @Test
    fun `one hour trends and ventilation guidance compute actionable insights`() {
        val t0 = 1_763_247_600L
        val history = listOf(
            com.example.data.model.HistoryPoint(timestamp = t0, pm02Comp = 5.0, rco2 = 620),
            com.example.data.model.HistoryPoint(timestamp = t0 + 1800L, pm02Comp = 9.0, rco2 = 890),
            com.example.data.model.HistoryPoint(timestamp = t0 + 3600L, pm02Comp = 15.0, rco2 = 1120),
        )
        val (aqiTrend, co2Trend) = EnvironmentAnalytics.computeOneHourTrends(
            history = history,
            currentAqi = 57,
            currentCo2 = 1120,
        )
        assertEquals("AQI ↑ +36", aqiTrend)
        assertEquals("CO₂ ↑ +500", co2Trend)

        assertEquals(
            "Open window · CO₂ elevated",
            EnvironmentAnalytics.ventilationGuidance(aqi = 24, co2 = 1120, tempF = 72.0, humidity = 45.0),
        )
        assertEquals(
            "Ventilate · VOCs high",
            EnvironmentAnalytics.ventilationGuidance(
                aqi = 21,
                co2 = 612,
                tempF = 72.0,
                humidity = 45.0,
                tvocIndex = 409,
                noxIndex = 1,
            ),
        )
        assertEquals(
            "Ventilate · VOCs elevated",
            EnvironmentAnalytics.ventilationGuidance(
                aqi = 21,
                co2 = 612,
                tempF = 72.0,
                humidity = 45.0,
                tvocIndex = 285,
                noxIndex = 24,
            ),
        )
        assertEquals(
            "Optimal · No action needed",
            EnvironmentAnalytics.ventilationGuidance(aqi = 21, co2 = 612, tempF = 72.0, humidity = 45.0),
        )
        assertEquals(
            "#047857",
            EnvironmentAnalytics.contrastAdjustedHex("#10B981", darkInkOnLightWallpaper = true),
        )
        assertEquals(
            "#34D399",
            EnvironmentAnalytics.contrastAdjustedHex("#10B981", darkInkOnLightWallpaper = false),
        )
    }

    @Test
    fun `worst air metric follows tray severity order and tie breaks`() {
        val live = LivePayload(
            status = "online",
            timestamp = 1_763_251_200L,
            raw = RawTelemetry(
                pm02Comp = 4.1,
                rco2 = 684,
                tvocIndex = 409,
                noxIndex = 1,
                pm01 = 4.0,
                pm10 = 4.2,
            ),
            processed = ProcessedTelemetry(
                aqiPm25 = 17,
                aqiCategory = "Good",
                aqiColor = "#10B981",
                tempF = 76.5,
                tempC = 24.7,
                humidity = 36.2,
                dewPointF = 47.7,
                dewPointC = 8.7,
                heatIndexF = 76.3,
                heatIndexC = 24.6,
                co2Category = "optimal",
            ),
        )
        val state = EnvironmentAnalytics.fromLivePayload(live, useFahrenheit = true)

        val worst = EnvironmentAnalytics.worstAirMetric(state)!!
        assertEquals(WidgetField.TVOC, worst.field)
        assertEquals("VOC", worst.label)
        assertEquals("409", worst.valueText)
        assertEquals("#F43F5E", worst.colorHex)
        assertEquals("High", worst.statusLabel)
        assertEquals("#F43F5E", EnvironmentAnalytics.worstColorHex(state))
        assertEquals("VOC High", EnvironmentAnalytics.worstStatusHeadline(state))

        val resolved = EnvironmentAnalytics.resolveWidgetMetric(WidgetField.WORST, state)
        assertEquals("VOC", resolved.label)
        assertEquals("409", resolved.value)
        assertEquals("#F43F5E", resolved.valueColorHex)
        assertEquals("High", resolved.subLabel)

        // All Good -> AQI wins the tie ahead of VOC and CO₂.
        val good = WidgetDisplayState.samplePreviewGood(useFahrenheit = true)
        val goodWorst = EnvironmentAnalytics.worstAirMetric(good)!!
        assertEquals(WidgetField.AQI, goodWorst.field)
        assertEquals("21", goodWorst.valueText)
        assertEquals("Good", EnvironmentAnalytics.worstStatusHeadline(good))

        // High CO₂ wins over elevated AQI / VOC; headline names the lane.
        val elevated = WidgetDisplayState.samplePreviewElevated(useFahrenheit = true)
        val elevatedWorst = EnvironmentAnalytics.worstAirMetric(elevated)!!
        assertEquals(WidgetField.CO2, elevatedWorst.field)
        assertEquals("1480", elevatedWorst.valueText)
        assertEquals("#F43F5E", elevatedWorst.colorHex)
        assertEquals("CO₂ High", EnvironmentAnalytics.worstStatusHeadline(elevated))
        val co2Resolved = EnvironmentAnalytics.resolveWidgetMetric(
            WidgetField.WORST,
            elevated,
            detailedSubtitle = true,
        )
        assertEquals("CO₂", co2Resolved.label)
        assertEquals("1480", co2Resolved.value)
        assertEquals("ppm", co2Resolved.compactUnit)
        assertEquals("ppm · High", co2Resolved.subLabel)

        // No telemetry never resolves a worst metric.
        assertNull(EnvironmentAnalytics.worstAirMetric(WidgetDisplayState.unconfigured()))
        assertEquals("--", EnvironmentAnalytics.resolveWidgetMetric(WidgetField.WORST, WidgetDisplayState.unconfigured()).value)
    }

    @Test
    fun `widget payload new fields populate worst metric and old gateways stay compatible`() {
        val moshi = com.squareup.moshi.Moshi.Builder()
            .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
            .build()
        val adapter = moshi.adapter(WidgetPayload::class.java)
        val newJson = """
            {
              "status": "online",
              "last_seen_seconds_ago": 0,
              "timestamp": 1797989700,
              "aqi": 17,
              "aqi_desc": "Good",
              "aqi_color": "#10B981",
              "co2": 684,
              "co2_category": "optimal",
              "tvoc_index": 389,
              "nox_index": 1,
              "pm25": 4.08,
              "temp": "76°F",
              "temp_c": "25°C",
              "humidity": "36%",
              "updated": "01:04 AM"
            }
        """.trimIndent()
        val parsed = adapter.fromJson(newJson)!!
        assertEquals("online", parsed.status)
        assertEquals(389, parsed.tvocIndex)
        assertEquals(1, parsed.noxIndex)
        assertEquals(4.08, parsed.pm25 ?: 0.0, 0.001)
        assertEquals("optimal", parsed.co2Category)
        assertEquals(1797989700L, parsed.timestamp)

        val state = EnvironmentAnalytics.fromWidgetPayload(parsed, useFahrenheit = true, nowEpochSec = 1797989760L)
        assertEquals(ConnectionState.ONLINE, state.connectionState)
        assertEquals("4.1 µg/m³", state.pm25Text)
        assertEquals("389", state.tvocText)
        assertEquals("Elevated", state.vocDesc)
        val worst = EnvironmentAnalytics.worstAirMetric(state)!!
        assertEquals(WidgetField.TVOC, worst.field)
        assertEquals("389", worst.valueText)
        assertEquals("#F59E0B", worst.colorHex)

        val oldJson = """
            {
              "aqi": 12,
              "aqi_desc": "Good",
              "aqi_color": "#10B981",
              "co2": 612,
              "temp": "72°F",
              "temp_c": "22°C",
              "humidity": "45%",
              "updated": "02:14 PM"
            }
        """.trimIndent()
        val old = adapter.fromJson(oldJson)!!
        assertNull(old.status)
        assertNull(old.tvocIndex)
        val oldState = EnvironmentAnalytics.fromWidgetPayload(old, useFahrenheit = true, nowEpochSec = 1_763_251_260L)
        assertEquals(ConnectionState.ONLINE, oldState.connectionState)
        assertEquals("--", oldState.tvocText)
        val oldWorst = EnvironmentAnalytics.worstAirMetric(oldState)!!
        assertEquals(WidgetField.AQI, oldWorst.field)
        assertEquals("12", oldWorst.valueText)
    }

    @Test
    fun `offline and degraded widget payloads are honored`() {
        val base = WidgetPayload(
            status = "offline",
            lastSeenSecondsAgo = 90,
            timestamp = 1_763_251_200L,
            aqi = 21,
            aqiDesc = "Good",
            aqiColor = "#10B981",
            co2 = 612,
            co2Category = "optimal",
            temp = "72°F",
            tempC = "22°C",
            humidity = "45%",
            updated = "02:14 PM",
        )
        val offline = EnvironmentAnalytics.fromWidgetPayload(base, useFahrenheit = true, nowEpochSec = 1_763_251_300L)
        assertEquals(ConnectionState.DISCONNECTED, offline.connectionState)
        assertEquals("--", offline.aqiText)
        assertFalse(offline.hasValidReading)
        assertTrue(offline.footerStatusText.startsWith("Disconnected"))

        val degraded = EnvironmentAnalytics.fromWidgetPayload(
            base.copy(status = "degraded", lastSeenSecondsAgo = 3),
            useFahrenheit = true,
            nowEpochSec = 1_763_251_205L,
        )
        assertEquals(ConnectionState.DEGRADED, degraded.connectionState)
        assertTrue(degraded.hasValidReading)
        assertTrue(degraded.footerStatusText.startsWith("Degraded"))
    }
}
