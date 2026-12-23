package com.example.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.data.prefs.SettingsRepository
import com.example.domain.ConnectionState
import com.example.domain.EnvironmentAnalytics
import com.example.domain.WidgetBackgroundStyle
import com.example.domain.WidgetConfig
import com.example.domain.WidgetContrastMode
import com.example.domain.WidgetCornerPadding
import com.example.domain.WidgetDisplayState
import com.example.domain.WidgetField
import com.example.domain.WidgetSizeTier

class PiGradientWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(MICRO_TINY_1X1, MICRO_1X1, COMPACT_2X1, STANDARD_4X1, DETAILED_4X2),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = SettingsRepository.getInstance(context)
        val settings = repo.getSettings()
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrNull()
        val perWidgetDefault = settings.configForWidget(appWidgetId)
        val cachedLive = repo.getLastValidLive()
        val nowSec = System.currentTimeMillis() / 1000L
        val detectedRadiusDp = detectSystemCornerRadiusDp(context)
        val cornerPadding = EnvironmentAnalytics.computeCornerSafePadding(detectedRadiusDp)

        val initialFallback = when {
            !settings.isConfigured -> WidgetDisplayState.unconfigured()
            cachedLive != null -> EnvironmentAnalytics.fromLivePayload(
                payload = cachedLive,
                useFahrenheit = settings.useFahrenheit,
                nowEpochSec = nowSec,
            )
            else -> WidgetDisplayState.disconnected(
                lastValidEpochSec = settings.lastValidEpochSec,
                nowEpochSec = nowSec,
            )
        }

        provideContent {
            val prefs = currentState<Preferences>()
            val revision = prefs[KEY_REVISION] ?: 0
            val state = readDisplayState(prefs, initialFallback)
            val config = readWidgetConfig(prefs, perWidgetDefault)
            if (revision >= 0) {
                WidgetRoot(
                    state = state,
                    config = config,
                    cornerPadding = cornerPadding,
                )
            }
        }
    }

    private fun readDisplayState(
        prefs: Preferences,
        fallback: WidgetDisplayState,
    ): WidgetDisplayState {
        val connStr = prefs[KEY_CONN_STATE] ?: return fallback
        val connState = runCatching { ConnectionState.valueOf(connStr) }.getOrDefault(fallback.connectionState)
        return WidgetDisplayState(
            connectionState = connState,
            aqiValue = prefs[KEY_AQI_TEXT]?.toIntOrNull(),
            aqiText = prefs[KEY_AQI_TEXT] ?: fallback.aqiText,
            aqiDesc = prefs[KEY_AQI_DESC] ?: fallback.aqiDesc,
            aqiColorHex = prefs[KEY_AQI_COLOR] ?: fallback.aqiColorHex,
            pm25Text = prefs[KEY_PM25_TEXT] ?: fallback.pm25Text,
            co2Value = prefs[KEY_CO2_TEXT]?.toIntOrNull(),
            co2Text = prefs[KEY_CO2_TEXT] ?: fallback.co2Text,
            co2Desc = prefs[KEY_CO2_DESC] ?: fallback.co2Desc,
            co2ColorHex = prefs[KEY_CO2_COLOR] ?: fallback.co2ColorHex,
            tempText = prefs[KEY_TEMP_TEXT] ?: fallback.tempText,
            humidityText = prefs[KEY_HUMIDITY_TEXT] ?: fallback.humidityText,
            tvocText = prefs[KEY_TVOC_TEXT] ?: fallback.tvocText,
            noxText = prefs[KEY_NOX_TEXT] ?: fallback.noxText,
            vocDesc = prefs[KEY_VOC_DESC] ?: fallback.vocDesc,
            vocColorHex = prefs[KEY_VOC_COLOR] ?: fallback.vocColorHex,
            pm01Text = prefs[KEY_PM01_TEXT] ?: fallback.pm01Text,
            pm10Text = prefs[KEY_PM10_TEXT] ?: fallback.pm10Text,
            dewPointText = prefs[KEY_DEW_TEXT] ?: fallback.dewPointText,
            heatIndexText = prefs[KEY_HEAT_TEXT] ?: fallback.heatIndexText,
            updatedText = prefs[KEY_UPDATED_TEXT] ?: fallback.updatedText,
            footerStatusText = prefs[KEY_FOOTER_TEXT] ?: fallback.footerStatusText,
            co2TrendText = prefs[KEY_CO2_TREND] ?: fallback.co2TrendText,
            aqiTrendText = prefs[KEY_AQI_TREND] ?: fallback.aqiTrendText,
            guidanceText = prefs[KEY_GUIDANCE] ?: fallback.guidanceText,
            isRefreshing = prefs[KEY_IS_REFRESHING] ?: false,
            timestampSec = prefs[KEY_TIMESTAMP_SEC] ?: fallback.timestampSec,
        )
    }

    private fun readWidgetConfig(
        prefs: Preferences,
        fallback: WidgetConfig,
    ): WidgetConfig {
        val fieldsCsv = prefs[KEY_WIDGET_FIELDS] ?: return fallback
        return WidgetConfig(
            fields = WidgetConfig.parseFields(fieldsCsv),
            showHeader = prefs[KEY_WIDGET_SHOW_HEADER] ?: fallback.showHeader,
            showRefresh = prefs[KEY_WIDGET_SHOW_REFRESH] ?: fallback.showRefresh,
            showFooter = prefs[KEY_WIDGET_SHOW_FOOTER] ?: fallback.showFooter,
            backgroundStyle = WidgetConfig.parseBackgroundStyle(prefs[KEY_WIDGET_BG_STYLE])
                .takeIf { prefs[KEY_WIDGET_BG_STYLE] != null } ?: fallback.backgroundStyle,
            contrastMode = WidgetConfig.parseContrastMode(prefs[KEY_WIDGET_CONTRAST])
                .takeIf { prefs[KEY_WIDGET_CONTRAST] != null } ?: fallback.contrastMode,
        )
    }

    @Composable
    private fun WidgetRoot(
        state: WidgetDisplayState,
        config: WidgetConfig,
        cornerPadding: WidgetCornerPadding,
    ) {
        val size = LocalSize.current
        val palette = resolveGlancePalette(config)

        val baseModifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionStartActivity<MainActivity>())
        val rootModifier = when (config.backgroundStyle) {
            WidgetBackgroundStyle.SOLID -> baseModifier
                .appWidgetBackground()
                .background(ImageProvider(R.drawable.bg_widget_solid))
            WidgetBackgroundStyle.FROSTED -> baseModifier
                .appWidgetBackground()
                .background(palette.background)
                .cornerRadius(cornerPadding.cornerRadiusDp.dp)
            // Omit background & appWidgetBackground so Samsung One UI / Pixel Launcher render true transparency
            WidgetBackgroundStyle.TRANSPARENT -> baseModifier
        }

        Column(modifier = rootModifier) {
            when {
                size.height >= DETAILED_4X2.height && size.width >= DETAILED_4X2.width -> {
                    Detailed4x2Content(
                        state = state,
                        config = config,
                        palette = palette,
                        padding = cornerPadding,
                    )
                }
                size.width >= STANDARD_4X1.width -> {
                    Standard4x1Content(
                        state = state,
                        config = config,
                        palette = palette,
                        padding = cornerPadding,
                    )
                }
                size.width >= COMPACT_2X1.width -> {
                    Compact2x1Content(
                        state = state,
                        config = config,
                        palette = palette,
                        padding = cornerPadding,
                    )
                }
                else -> {
                    Micro1x1Content(
                        state = state,
                        config = config,
                        palette = palette,
                        padding = cornerPadding,
                    )
                }
            }
        }
    }

    @Composable
    private fun Micro1x1Content(
        state: WidgetDisplayState,
        config: WidgetConfig,
        palette: GlanceWidgetPalette,
        padding: WidgetCornerPadding,
    ) {
        val widgetSize = LocalSize.current
        val isTinyCell = widgetSize.width < 52.dp || widgetSize.height < 48.dp
        val isCompactCell = widgetSize.width < 80.dp || widgetSize.height < 80.dp
        val primaryField = config.activeFields.first()
        val metric = EnvironmentAnalytics.resolveWidgetMetric(primaryField, state)
        val worstColor = palette.semanticColor(EnvironmentAnalytics.worstColorHex(state))
        val dotColor = if (metric.value == "--") palette.mutedSlateProvider else worstColor
        val valueColor = if (metric.value == "--") palette.primaryText else palette.semanticColor(metric.valueColorHex)
        val valueStaticColor = if (metric.value == "--") palette.primaryInkColor else palette.semanticColorValue(metric.valueColorHex)

        val baseSizeSp = when {
            metric.value.length <= 2 -> if (isCompactCell) 24 else 28
            metric.value.length == 3 -> if (isCompactCell) 20 else 24
            else -> if (isCompactCell) 16 else 19
        }
        val valueSizeSp = if (isTinyCell) (baseSizeSp - 4).coerceAtLeast(14) else baseSizeSp
        val labelSizeSp = when {
            isTinyCell -> 9
            isCompactCell -> 10
            else -> 11
        }
        val subSizeSp = labelSizeSp

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isTinyCell) 3.dp else padding.microHorizontalDp.dp,
                    vertical = if (isTinyCell) 2.dp else padding.microVerticalDp.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (config.showHeader) {
                    StatusDot(
                        sizeDp = if (isTinyCell) 5 else 6,
                        color = dotColor,
                        palette = palette,
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                }
                WidgetText(
                    text = metric.label,
                    colorProvider = palette.labelText,
                    staticFillColor = palette.labelInkColor,
                    fontSizeSp = labelSizeSp,
                    palette = palette,
                    medium = true,
                )
            }

            WidgetText(
                text = metric.value,
                colorProvider = valueColor,
                staticFillColor = valueStaticColor,
                fontSizeSp = valueSizeSp,
                palette = palette,
                bold = true,
            )

            WidgetText(
                text = metric.subLabel,
                colorProvider = palette.subLabelText,
                staticFillColor = palette.subLabelInkColor,
                fontSizeSp = subSizeSp,
                palette = palette,
            )
        }
    }

    @Composable
    private fun Compact2x1Content(
        state: WidgetDisplayState,
        config: WidgetConfig,
        palette: GlanceWidgetPalette,
        padding: WidgetCornerPadding,
    ) {
        val isShortRow = LocalSize.current.height < 84.dp
        val worstColorHex = EnvironmentAnalytics.worstColorHex(state)
        val aqiColor = palette.semanticColor(worstColorHex)
        val headerStatus = EnvironmentAnalytics.worstStatusHeadline(state)
        val compactFields = config.activeFields.take(2)
        val firstMetric = EnvironmentAnalytics.resolveWidgetMetric(compactFields[0], state)
        val secondMetric = compactFields.getOrNull(1)?.let {
            EnvironmentAnalytics.resolveWidgetMetric(it, state)
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(
                    horizontal = padding.compactHorizontalDp.dp,
                    vertical = padding.compactVerticalDp.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (config.showHeader || config.showRefresh) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (config.showHeader) {
                        StatusDot(
                            sizeDp = 7,
                            color = aqiColor,
                            palette = palette,
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier.defaultWeight(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            WidgetText(
                                text = headerStatus,
                                colorProvider = aqiColor,
                                staticFillColor = palette.semanticColorValue(worstColorHex),
                                fontSizeSp = if (isShortRow) 11 else 12,
                                palette = palette,
                                medium = true,
                                maxWidthDp = 115f,
                            )
                        }
                    } else {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                    }
                    if (config.showRefresh) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        RefreshPillButton(
                            isRefreshing = state.isRefreshing,
                            palette = palette,
                            containerDp = if (isShortRow) 26 else 32,
                            iconDp = if (isShortRow) 15 else 18,
                            cornerDp = if (isShortRow) 13 else 16,
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.height(if (isShortRow) 2.dp else 4.dp))
            }

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    modifier = GlanceModifier.defaultWeight(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    WidgetText(
                        text = firstMetric.value,
                        colorProvider = if (firstMetric.value == "--") palette.primaryText else palette.semanticColor(firstMetric.valueColorHex),
                        staticFillColor = if (firstMetric.value == "--") palette.primaryInkColor else palette.semanticColorValue(firstMetric.valueColorHex),
                        fontSizeSp = when {
                            isShortRow && secondMetric == null -> 24
                            isShortRow -> 22
                            secondMetric == null -> 28
                            else -> 26
                        },
                        palette = palette,
                        bold = true,
                    )
                    if (firstMetric.compactUnit.isNotBlank()) {
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        WidgetText(
                            text = firstMetric.compactUnit,
                            colorProvider = palette.labelText,
                            staticFillColor = palette.labelInkColor,
                            fontSizeSp = if (isShortRow) 10 else 11,
                            palette = palette,
                            modifier = GlanceModifier.padding(bottom = 2.dp),
                        )
                    }
                }

                if (secondMetric != null) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        WidgetText(
                            text = secondMetric.value,
                            colorProvider = if (secondMetric.value == "--") palette.primaryText else palette.semanticColor(secondMetric.valueColorHex),
                            staticFillColor = if (secondMetric.value == "--") palette.primaryInkColor else palette.semanticColorValue(secondMetric.valueColorHex),
                            fontSizeSp = if (isShortRow) 17 else 18,
                            palette = palette,
                            bold = true,
                        )
                        if (secondMetric.compactUnit.isNotBlank()) {
                            Spacer(modifier = GlanceModifier.width(3.dp))
                            WidgetText(
                                text = secondMetric.compactUnit,
                                colorProvider = palette.labelText,
                                staticFillColor = palette.labelInkColor,
                                fontSizeSp = 10,
                                palette = palette,
                                modifier = GlanceModifier.padding(bottom = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Standard4x1Content(
        state: WidgetDisplayState,
        config: WidgetConfig,
        palette: GlanceWidgetPalette,
        padding: WidgetCornerPadding,
    ) {
        val isShortRow = LocalSize.current.height < 84.dp
        val fields = config.activeFields.take(4)

        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(
                    start = padding.standardStartDp.dp,
                    end = if (config.showRefresh) padding.standardEndDp.dp else padding.standardStartDp.dp,
                    top = padding.standardVerticalDp.dp,
                    bottom = padding.standardVerticalDp.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            fields.forEach { field ->
                val resolved = EnvironmentAnalytics.resolveWidgetMetric(field, state)
                MetricColumn(
                    modifier = GlanceModifier.defaultWeight(),
                    label = resolved.label,
                    value = resolved.value,
                    valueColor = if (resolved.value == "--") palette.primaryText else palette.semanticColor(resolved.valueColorHex),
                    valueStaticColor = if (resolved.value == "--") palette.primaryInkColor else palette.semanticColorValue(resolved.valueColorHex),
                    subLabel = resolved.subLabel,
                    palette = palette,
                    labelSizeSp = if (isShortRow) 9 else 10,
                    valueSizeSp = when {
                        isShortRow && fields.size <= 2 -> 21
                        isShortRow -> 19
                        fields.size <= 2 -> 24
                        else -> 22
                    },
                    subSizeSp = if (isShortRow) 10 else 11,
                )
            }
            if (config.showRefresh) {
                Spacer(modifier = GlanceModifier.width(4.dp))
                RefreshPillButton(
                    isRefreshing = state.isRefreshing,
                    palette = palette,
                    containerDp = if (isShortRow) 36 else 42,
                    iconDp = if (isShortRow) 18 else 22,
                    cornerDp = if (isShortRow) 12 else 14,
                )
            }
        }
    }

    @Composable
    private fun Detailed4x2Content(
        state: WidgetDisplayState,
        config: WidgetConfig,
        palette: GlanceWidgetPalette,
        padding: WidgetCornerPadding,
    ) {
        val isCompactDetailed = LocalSize.current.height < 168.dp
        val worstColorHex = EnvironmentAnalytics.worstColorHex(state)
        val aqiColor = palette.semanticColor(worstColorHex)
        val fields = config.activeFields
        val hasTwoMetricRows = fields.size > 4
        val topRowFields = if (hasTwoMetricRows) fields.take(3) else fields
        val bottomRowFields = if (hasTwoMetricRows) fields.drop(3) else emptyList()

        val headerVerdict = when {
            state.guidanceText.isNotBlank() && state.hasValidReading -> state.guidanceText
            else -> EnvironmentAnalytics.worstStatusHeadline(state)
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(
                    horizontal = padding.detailedHorizontalDp.dp,
                    vertical = padding.detailedVerticalDp.dp,
                ),
        ) {
            if (config.showHeader || config.showRefresh) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (config.showHeader) {
                        StatusDot(
                            sizeDp = 8,
                            color = aqiColor,
                            palette = palette,
                        )
                        Spacer(modifier = GlanceModifier.width(7.dp))
                        Box(
                            modifier = GlanceModifier.defaultWeight(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            WidgetText(
                                text = headerVerdict,
                                colorProvider = palette.primaryText,
                                staticFillColor = palette.primaryInkColor,
                                fontSizeSp = 12,
                                palette = palette,
                                bold = true,
                                maxWidthDp = 185f,
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        WidgetText(
                            text = state.updatedText,
                            colorProvider = palette.labelText,
                            staticFillColor = palette.labelInkColor,
                            fontSizeSp = if (isCompactDetailed) 10 else 11,
                            palette = palette,
                        )
                    } else {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                    }
                    if (config.showRefresh) {
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        RefreshPillButton(
                            isRefreshing = state.isRefreshing,
                            palette = palette,
                            containerDp = if (isCompactDetailed) 30 else 36,
                            iconDp = if (isCompactDetailed) 16 else 20,
                            cornerDp = if (isCompactDetailed) 10 else 12,
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                topRowFields.forEach { field ->
                    val resolved = EnvironmentAnalytics.resolveWidgetMetric(
                        field = field,
                        state = state,
                        detailedSubtitle = true,
                    )
                    MetricColumn(
                        modifier = GlanceModifier.defaultWeight(),
                        label = resolved.label,
                        value = resolved.value,
                        valueColor = if (resolved.value == "--") palette.primaryText else palette.semanticColor(resolved.valueColorHex),
                        valueStaticColor = if (resolved.value == "--") palette.primaryInkColor else palette.semanticColorValue(resolved.valueColorHex),
                        subLabel = resolved.subLabel,
                        palette = palette,
                        valueSizeSp = when {
                            isCompactDetailed && topRowFields.size <= 3 -> 22
                            isCompactDetailed -> 20
                            topRowFields.size <= 3 -> 26
                            else -> 24
                        },
                        subSizeSp = if (isCompactDetailed) 10 else 11,
                    )
                }
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            if (hasTwoMetricRows) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    bottomRowFields.forEach { field ->
                        val resolved = EnvironmentAnalytics.resolveWidgetMetric(
                            field = field,
                            state = state,
                            detailedSubtitle = true,
                        )
                        MetricColumn(
                            modifier = GlanceModifier.defaultWeight(),
                            label = resolved.label,
                            value = resolved.value,
                            valueColor = if (resolved.value == "--") palette.primaryText else palette.semanticColor(resolved.valueColorHex),
                            valueStaticColor = if (resolved.value == "--") palette.primaryInkColor else palette.semanticColorValue(resolved.valueColorHex),
                            subLabel = resolved.subLabel,
                            palette = palette,
                            labelSizeSp = if (isCompactDetailed) 9 else 10,
                            valueSizeSp = if (isCompactDetailed) 17 else 20,
                            subSizeSp = if (isCompactDetailed) 10 else 11,
                        )
                    }
                }
            } else {
                val secondaryPool = listOf(
                    WidgetField.WORST,
                    WidgetField.HUMIDITY,
                    WidgetField.PM25,
                    WidgetField.DEW_POINT,
                    WidgetField.PM01,
                    WidgetField.NOX,
                    WidgetField.PM10,
                ).filter { it !in topRowFields }.take(2)
                val trendPrimary = state.co2TrendText.ifBlank { "Live" }
                val trendSub = state.aqiTrendText.ifBlank { "1h delta" }

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MetricColumn(
                        modifier = GlanceModifier.defaultWeight(),
                        label = "1H TREND",
                        value = if (state.hasValidReading) trendPrimary else "--",
                        valueColor = palette.primaryText,
                        valueStaticColor = palette.primaryInkColor,
                        subLabel = if (state.hasValidReading) trendSub else "Waiting for data",
                        palette = palette,
                        labelSizeSp = if (isCompactDetailed) 9 else 10,
                        valueSizeSp = if (isCompactDetailed) 14 else 15,
                        subSizeSp = if (isCompactDetailed) 10 else 11,
                    )
                    secondaryPool.forEach { field ->
                        val resolved = EnvironmentAnalytics.resolveWidgetMetric(
                            field = field,
                            state = state,
                            detailedSubtitle = false,
                        )
                        MetricColumn(
                            modifier = GlanceModifier.defaultWeight(),
                            label = resolved.label,
                            value = resolved.value,
                            valueColor = if (resolved.value == "--") palette.primaryText else palette.semanticColor(resolved.valueColorHex),
                            valueStaticColor = if (resolved.value == "--") palette.primaryInkColor else palette.semanticColorValue(resolved.valueColorHex),
                            subLabel = resolved.subLabel,
                            palette = palette,
                            labelSizeSp = if (isCompactDetailed) 9 else 10,
                            valueSizeSp = if (isCompactDetailed) 15 else 16,
                            subSizeSp = if (isCompactDetailed) 10 else 11,
                        )
                    }
                }
            }

            if (config.showFooter) {
                Spacer(modifier = GlanceModifier.height(if (isCompactDetailed) 2.dp else 4.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val leftFooter = when {
                        hasTwoMetricRows && state.summaryTrendText.isNotBlank() -> state.summaryTrendText
                        state.hasValidReading -> "PM1 ${state.pm01Text} · PM10 ${state.pm10Text} µg/m³"
                        else -> ""
                    }
                    if (leftFooter.isNotBlank()) {
                        Box(
                            modifier = GlanceModifier.defaultWeight(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            WidgetText(
                                text = leftFooter,
                                colorProvider = palette.labelText,
                                staticFillColor = palette.labelInkColor,
                                fontSizeSp = if (isCompactDetailed) 10 else 11,
                                palette = palette,
                                maxWidthDp = 175f,
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                    } else {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                    }
                    WidgetText(
                        text = state.footerStatusText,
                        colorProvider = palette.labelText,
                        staticFillColor = palette.labelInkColor,
                        fontSizeSp = if (isCompactDetailed) 10 else 11,
                        palette = palette,
                        maxWidthDp = 155f,
                    )
                }
            }
        }
    }

    @Composable
    private fun MetricColumn(
        modifier: GlanceModifier,
        label: String,
        value: String,
        valueColor: ColorProvider,
        valueStaticColor: Color,
        subLabel: String,
        palette: GlanceWidgetPalette,
        labelSizeSp: Int = 10,
        valueSizeSp: Int = 22,
        subSizeSp: Int = 11,
    ) {
        Column(modifier = modifier) {
            WidgetText(
                text = label,
                colorProvider = palette.labelText,
                staticFillColor = palette.labelInkColor,
                fontSizeSp = labelSizeSp,
                palette = palette,
                medium = true,
                maxWidthDp = 92f,
            )
            Spacer(modifier = GlanceModifier.height(1.dp))
            WidgetText(
                text = value,
                colorProvider = valueColor,
                staticFillColor = valueStaticColor,
                fontSizeSp = valueSizeSp,
                palette = palette,
                bold = true,
                maxWidthDp = 96f,
            )
            WidgetText(
                text = subLabel,
                colorProvider = palette.subLabelText,
                staticFillColor = palette.subLabelInkColor,
                fontSizeSp = subSizeSp,
                palette = palette,
                maxWidthDp = 96f,
            )
        }
    }

    @Composable
    private fun StatusDot(
        sizeDp: Int,
        color: ColorProvider,
        palette: GlanceWidgetPalette,
    ) {
        if (palette.outlinedText) {
            Box(
                modifier = GlanceModifier
                    .size((sizeDp + 2).dp)
                    .cornerRadius(((sizeDp + 2) / 2 + 1).dp)
                    .background(ColorProvider(palette.strokeColor))
                    .padding(1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(sizeDp.dp)
                        .cornerRadius((sizeDp / 2 + 1).dp)
                        .background(color),
                ) {}
            }
        } else {
            Box(
                modifier = GlanceModifier
                    .size(sizeDp.dp)
                    .cornerRadius((sizeDp / 2 + 1).dp)
                    .background(color),
            ) {}
        }
    }

    @Composable
    private fun WidgetText(
        text: String,
        colorProvider: ColorProvider,
        staticFillColor: Color,
        fontSizeSp: Int,
        palette: GlanceWidgetPalette,
        modifier: GlanceModifier = GlanceModifier,
        bold: Boolean = false,
        medium: Boolean = false,
        maxWidthDp: Float? = null,
    ) {
        if (palette.outlinedText) {
            val resources = LocalContext.current.resources
            val rendered = OutlinedTextRenderer.render(
                text = text,
                fillColor = staticFillColor,
                strokeColor = palette.strokeColor,
                fontSizeSp = fontSizeSp.toFloat(),
                bold = bold || medium,
                density = resources.displayMetrics.density,
                fontScale = resources.configuration.fontScale,
                maxWidthDp = maxWidthDp,
            )
            Image(
                provider = ImageProvider(rendered.bitmap),
                contentDescription = text,
                modifier = modifier
                    .width(rendered.widthDp.dp)
                    .height(rendered.heightDp.dp),
            )
        } else {
            Text(
                text = text,
                maxLines = 1,
                modifier = modifier,
                style = TextStyle(
                    color = colorProvider,
                    fontSize = fontSizeSp.sp,
                    fontWeight = when {
                        bold -> FontWeight.Bold
                        medium -> FontWeight.Medium
                        else -> FontWeight.Normal
                    },
                ),
            )
        }
    }

    @Composable
    private fun RefreshPillButton(
        isRefreshing: Boolean,
        palette: GlanceWidgetPalette,
        containerDp: Int,
        iconDp: Int,
        cornerDp: Int,
    ) {
        Box(
            modifier = GlanceModifier
                .size(containerDp.dp)
                .cornerRadius(cornerDp.dp)
                .background(palette.refreshSurface)
                .clickable(actionRunCallback<RefreshWidgetAction>()),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = "Refresh air quality widget",
                modifier = GlanceModifier.size(iconDp.dp),
                colorFilter = ColorFilter.tint(
                    if (isRefreshing) palette.refreshActiveTint else palette.refreshTint,
                ),
            )
        }
    }

    private data class GlanceWidgetPalette(
        val background: ColorProvider,
        val primaryText: ColorProvider,
        val labelText: ColorProvider,
        val subLabelText: ColorProvider,
        val mutedSlateProvider: ColorProvider,
        val refreshSurface: ColorProvider,
        val refreshTint: ColorProvider,
        val refreshActiveTint: ColorProvider,
        val style: WidgetBackgroundStyle,
        val contrastMode: WidgetContrastMode,
        val outlinedText: Boolean = false,
        val strokeColor: Color = Color(0xEB0B0F17),
        val primaryInkColor: Color = Color.White,
        val labelInkColor: Color = Color(0xFFF1F5F9),
        val subLabelInkColor: Color = Color.White,
    ) {
        fun semanticColorValue(hex: String): Color {
            return parseHexColor(
                EnvironmentAnalytics.contrastAdjustedHex(hex, darkInkOnLightWallpaper = false),
                Color.White,
            )
        }

        fun semanticColor(hex: String): ColorProvider {
            return when (style) {
                WidgetBackgroundStyle.SOLID -> ColorProvider(parseHexColor(hex, Color(0xFFE6E8EE)))
                WidgetBackgroundStyle.FROSTED,
                WidgetBackgroundStyle.TRANSPARENT -> when (contrastMode) {
                    WidgetContrastMode.LIGHT_TEXT,
                    WidgetContrastMode.LIGHT_OUTLINED -> ColorProvider(
                        parseHexColor(
                            EnvironmentAnalytics.contrastAdjustedHex(hex, darkInkOnLightWallpaper = false),
                            Color.White,
                        ),
                    )
                    WidgetContrastMode.DARK_TEXT -> ColorProvider(
                        parseHexColor(
                            EnvironmentAnalytics.contrastAdjustedHex(hex, darkInkOnLightWallpaper = true),
                            Color(0xFF0F172A),
                        ),
                    )
                    WidgetContrastMode.AUTO -> DayNightColorProvider(
                        day = parseHexColor(
                            EnvironmentAnalytics.contrastAdjustedHex(hex, darkInkOnLightWallpaper = true),
                            Color(0xFF0F172A),
                        ),
                        night = parseHexColor(
                            EnvironmentAnalytics.contrastAdjustedHex(hex, darkInkOnLightWallpaper = false),
                            Color.White,
                        ),
                    )
                }
            }
        }
    }

    private fun resolveGlancePalette(config: WidgetConfig): GlanceWidgetPalette {
        val style = config.backgroundStyle
        val contrast = config.contrastMode
        if (style == WidgetBackgroundStyle.SOLID) {
            return GlanceWidgetPalette(
                background = ColorProvider(Color(0xFF181B22)),
                primaryText = ColorProvider(Color(0xFFE6E8EE)),
                labelText = ColorProvider(Color(0xFF94A3B8)),
                subLabelText = ColorProvider(Color(0xFFB0BAC9)),
                mutedSlateProvider = ColorProvider(Color(0xFF475569)),
                refreshSurface = ColorProvider(Color(0xFF252A36)),
                refreshTint = ColorProvider(Color(0xFFCBD5E1)),
                refreshActiveTint = ColorProvider(Color(0xFF60A5FA)),
                style = style,
                contrastMode = contrast,
            )
        }

        val bgProvider = when (style) {
            WidgetBackgroundStyle.SOLID -> ColorProvider(Color(0xFF181B22))
            WidgetBackgroundStyle.FROSTED -> when (contrast) {
                WidgetContrastMode.LIGHT_TEXT,
                WidgetContrastMode.LIGHT_OUTLINED -> ColorProvider(Color(0x8C10141D))
                WidgetContrastMode.DARK_TEXT -> ColorProvider(Color(0x9EF1F5F9))
                WidgetContrastMode.AUTO -> DayNightColorProvider(
                    day = Color(0x9EF1F5F9),
                    night = Color(0x8C10141D),
                )
            }
            WidgetBackgroundStyle.TRANSPARENT -> ColorProvider(Color.Transparent)
        }

        val lightInkPrimary = Color.White
        val lightInkLabel = Color(0xFFE2E8F0)
        val lightInkSub = Color(0xFFF8FAFC)
        val lightPill = Color(0x47000000)

        val darkInkPrimary = Color(0xFF0F172A)
        val darkInkLabel = Color(0xFF1E293B)
        val darkInkSub = Color(0xFF0F172A)
        val darkPill = Color(0x3DFFFFFF)

        return when (contrast) {
            WidgetContrastMode.LIGHT_TEXT -> GlanceWidgetPalette(
                background = bgProvider,
                primaryText = ColorProvider(lightInkPrimary),
                labelText = ColorProvider(lightInkLabel),
                subLabelText = ColorProvider(lightInkSub),
                mutedSlateProvider = ColorProvider(Color(0xFFCBD5E1)),
                refreshSurface = ColorProvider(lightPill),
                refreshTint = ColorProvider(Color.White),
                refreshActiveTint = ColorProvider(Color(0xFF7DD3FC)),
                style = style,
                contrastMode = contrast,
            )
            WidgetContrastMode.LIGHT_OUTLINED -> GlanceWidgetPalette(
                background = bgProvider,
                primaryText = ColorProvider(Color.White),
                labelText = ColorProvider(Color(0xFFF1F5F9)),
                subLabelText = ColorProvider(Color.White),
                mutedSlateProvider = ColorProvider(Color(0xFFE2E8F0)),
                refreshSurface = ColorProvider(Color(0x660B0F17)),
                refreshTint = ColorProvider(Color.White),
                refreshActiveTint = ColorProvider(Color(0xFF7DD3FC)),
                style = style,
                contrastMode = contrast,
                outlinedText = true,
                strokeColor = Color(0xEB0B0F17),
                primaryInkColor = Color.White,
                labelInkColor = Color(0xFFF1F5F9),
                subLabelInkColor = Color.White,
            )
            WidgetContrastMode.DARK_TEXT -> GlanceWidgetPalette(
                background = bgProvider,
                primaryText = ColorProvider(darkInkPrimary),
                labelText = ColorProvider(darkInkLabel),
                subLabelText = ColorProvider(darkInkSub),
                mutedSlateProvider = ColorProvider(Color(0xFF334155)),
                refreshSurface = ColorProvider(darkPill),
                refreshTint = ColorProvider(darkInkPrimary),
                refreshActiveTint = ColorProvider(Color(0xFF1D4ED8)),
                style = style,
                contrastMode = contrast,
            )
            WidgetContrastMode.AUTO -> GlanceWidgetPalette(
                background = bgProvider,
                primaryText = DayNightColorProvider(day = darkInkPrimary, night = lightInkPrimary),
                labelText = DayNightColorProvider(day = darkInkLabel, night = lightInkLabel),
                subLabelText = DayNightColorProvider(day = darkInkSub, night = lightInkSub),
                mutedSlateProvider = DayNightColorProvider(day = Color(0xFF334155), night = Color(0xFFCBD5E1)),
                refreshSurface = DayNightColorProvider(day = darkPill, night = lightPill),
                refreshTint = DayNightColorProvider(day = darkInkPrimary, night = Color.White),
                refreshActiveTint = DayNightColorProvider(day = Color(0xFF1D4ED8), night = Color(0xFF7DD3FC)),
                style = style,
                contrastMode = contrast,
            )
        }
    }

    companion object {
        private fun parseHexColor(hex: String, fallback: Color): Color {
            return runCatching { Color(hex.toColorInt()) }.getOrDefault(fallback)
        }

        val MICRO_TINY_1X1 = DpSize(40.dp, 40.dp)
        val MICRO_1X1 = DpSize(54.dp, 50.dp)
        val COMPACT_2X1 = DpSize(WidgetSizeTier.WIDTH_COMPACT_DP.dp, 40.dp)
        val STANDARD_4X1 = DpSize(WidgetSizeTier.WIDTH_STANDARD_DP.dp, 40.dp)
        val DETAILED_4X2 = DpSize(WidgetSizeTier.WIDTH_STANDARD_DP.dp, WidgetSizeTier.HEIGHT_DETAILED_DP.dp)

        fun detectSystemCornerRadiusDp(context: Context): Float {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 22f
            val px = runCatching {
                context.resources.getDimension(android.R.dimen.system_app_widget_background_radius)
            }.getOrDefault(0f)
            val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
            return (px / density).takeIf { it > 0f }?.coerceIn(12f, 36f) ?: 22f
        }

        fun writeConfigToPrefs(prefs: MutablePreferences, config: WidgetConfig) {
            prefs[KEY_WIDGET_FIELDS] = config.serializeFields()
            prefs[KEY_WIDGET_SHOW_HEADER] = config.showHeader
            prefs[KEY_WIDGET_SHOW_REFRESH] = config.showRefresh
            prefs[KEY_WIDGET_SHOW_FOOTER] = config.showFooter
            prefs[KEY_WIDGET_BG_STYLE] = config.backgroundStyle.name
            prefs[KEY_WIDGET_CONTRAST] = config.contrastMode.name
        }

        val KEY_CONN_STATE = stringPreferencesKey("widget_conn_state")
        val KEY_AQI_TEXT = stringPreferencesKey("widget_aqi_text")
        val KEY_AQI_DESC = stringPreferencesKey("widget_aqi_desc")
        val KEY_AQI_COLOR = stringPreferencesKey("widget_aqi_color")
        val KEY_PM25_TEXT = stringPreferencesKey("widget_pm25_text")
        val KEY_CO2_TEXT = stringPreferencesKey("widget_co2_text")
        val KEY_CO2_DESC = stringPreferencesKey("widget_co2_desc")
        val KEY_CO2_COLOR = stringPreferencesKey("widget_co2_color")
        val KEY_TEMP_TEXT = stringPreferencesKey("widget_temp_text")
        val KEY_HUMIDITY_TEXT = stringPreferencesKey("widget_humidity_text")
        val KEY_TVOC_TEXT = stringPreferencesKey("widget_tvoc_text")
        val KEY_NOX_TEXT = stringPreferencesKey("widget_nox_text")
        val KEY_VOC_DESC = stringPreferencesKey("widget_voc_desc")
        val KEY_VOC_COLOR = stringPreferencesKey("widget_voc_color")
        val KEY_PM01_TEXT = stringPreferencesKey("widget_pm01_text")
        val KEY_PM10_TEXT = stringPreferencesKey("widget_pm10_text")
        val KEY_DEW_TEXT = stringPreferencesKey("widget_dew_text")
        val KEY_HEAT_TEXT = stringPreferencesKey("widget_heat_text")
        val KEY_UPDATED_TEXT = stringPreferencesKey("widget_updated_text")
        val KEY_FOOTER_TEXT = stringPreferencesKey("widget_footer_text")
        val KEY_CO2_TREND = stringPreferencesKey("widget_co2_trend")
        val KEY_AQI_TREND = stringPreferencesKey("widget_aqi_trend")
        val KEY_GUIDANCE = stringPreferencesKey("widget_guidance")
        val KEY_IS_REFRESHING = booleanPreferencesKey("widget_is_refreshing")
        val KEY_TIMESTAMP_SEC = longPreferencesKey("widget_timestamp_sec")
        val KEY_WIDGET_FIELDS = stringPreferencesKey("widget_fields")
        val KEY_WIDGET_SHOW_HEADER = booleanPreferencesKey("widget_show_header")
        val KEY_WIDGET_SHOW_REFRESH = booleanPreferencesKey("widget_show_refresh")
        val KEY_WIDGET_SHOW_FOOTER = booleanPreferencesKey("widget_show_footer")
        val KEY_WIDGET_BG_STYLE = stringPreferencesKey("widget_bg_style")
        val KEY_WIDGET_CONTRAST = stringPreferencesKey("widget_contrast")
        val KEY_REVISION = intPreferencesKey("widget_revision")
    }
}
