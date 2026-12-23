package com.example.ui.monitor

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.example.domain.EnvironmentAnalytics
import com.example.domain.WidgetBackgroundStyle
import com.example.domain.WidgetConfig
import com.example.domain.WidgetContrastMode
import com.example.domain.WidgetCornerPadding
import com.example.domain.WidgetDisplayState
import com.example.domain.WidgetField
import com.example.domain.WidgetSizeTier
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiBorderSubtle
import com.example.ui.theme.PiCardSurface
import com.example.ui.theme.PiOfflineSlate
import com.example.ui.theme.PiPreviewBackdrop
import com.example.ui.theme.PiTextMuted
import com.example.ui.theme.PiTextPrimary
import com.example.ui.theme.PiTextPureWhite
import com.example.ui.theme.PiTextSecondary
import com.example.widget.PiGradientWidget

private data class PreviewWidgetPalette(
    val cardBackground: Color,
    val borderColor: Color?,
    val primaryText: Color,
    val labelText: Color,
    val subLabelText: Color,
    val mutedSlate: Color,
    val refreshSurface: Color,
    val refreshTint: Color,
    val useContrastAdjust: Boolean,
    val darkInkOnLightWallpaper: Boolean,
    val elevationDp: Int,
    val outlinedText: Boolean = false,
    val strokeColor: Color = Color(0xEB0B0F17),
) {
    fun semanticColor(hex: String, fallback: Color = primaryText): Color {
        if (useContrastAdjust) {
            val adjustedHex = EnvironmentAnalytics.contrastAdjustedHex(hex, darkInkOnLightWallpaper)
            return parseComposeColor(adjustedHex, fallback)
        }
        return parseComposeColor(hex, fallback)
    }
}

@Composable
private fun rememberPreviewCornerPadding(): WidgetCornerPadding {
    val context = LocalContext.current
    return remember(context) {
        val radius = PiGradientWidget.detectSystemCornerRadiusDp(context)
        EnvironmentAnalytics.computeCornerSafePadding(radius)
    }
}

@Composable
private fun resolvePreviewPalette(
    config: WidgetConfig,
    wallpaperIsLight: Boolean,
): PreviewWidgetPalette {
    val systemDark = isSystemInDarkTheme()
    val isOutlined = config.contrastMode == WidgetContrastMode.LIGHT_OUTLINED
    val darkInkOnLight = when (config.contrastMode) {
        WidgetContrastMode.LIGHT_TEXT,
        WidgetContrastMode.LIGHT_OUTLINED -> false
        WidgetContrastMode.DARK_TEXT -> true
        WidgetContrastMode.AUTO -> if (config.backgroundStyle != WidgetBackgroundStyle.SOLID) wallpaperIsLight else !systemDark
    }

    return when (config.backgroundStyle) {
        WidgetBackgroundStyle.SOLID -> PreviewWidgetPalette(
            cardBackground = PiCardSurface,
            borderColor = PiBorderSubtle,
            primaryText = PiTextPrimary,
            labelText = PiTextMuted,
            subLabelText = PiTextSecondary,
            mutedSlate = PiOfflineSlate,
            refreshSurface = Color(0xFF252A36),
            refreshTint = Color(0xFFCBD5E1),
            useContrastAdjust = false,
            darkInkOnLightWallpaper = false,
            elevationDp = 6,
        )
        WidgetBackgroundStyle.FROSTED -> {
            if (darkInkOnLight) {
                PreviewWidgetPalette(
                    cardBackground = Color(0x9EF1F5F9),
                    borderColor = Color(0x4DFFFFFF),
                    primaryText = Color(0xFF0F172A),
                    labelText = Color(0xFF1E293B),
                    subLabelText = Color(0xFF0F172A),
                    mutedSlate = Color(0xFF334155),
                    refreshSurface = Color(0x3DFFFFFF),
                    refreshTint = Color(0xFF0F172A),
                    useContrastAdjust = true,
                    darkInkOnLightWallpaper = true,
                    elevationDp = 0,
                )
            } else {
                PreviewWidgetPalette(
                    cardBackground = Color(0x8C10141D),
                    borderColor = Color(0x2EFFFFFF),
                    primaryText = Color.White,
                    labelText = if (isOutlined) Color(0xFFF1F5F9) else Color(0xFFE2E8F0),
                    subLabelText = if (isOutlined) Color.White else Color(0xFFF8FAFC),
                    mutedSlate = if (isOutlined) Color(0xFFE2E8F0) else Color(0xFFCBD5E1),
                    refreshSurface = if (isOutlined) Color(0x660B0F17) else Color(0x47000000),
                    refreshTint = Color.White,
                    useContrastAdjust = true,
                    darkInkOnLightWallpaper = false,
                    elevationDp = 0,
                    outlinedText = isOutlined,
                )
            }
        }
        WidgetBackgroundStyle.TRANSPARENT -> {
            if (darkInkOnLight) {
                PreviewWidgetPalette(
                    cardBackground = Color.Transparent,
                    borderColor = Color(0x260F172A),
                    primaryText = Color(0xFF0F172A),
                    labelText = Color(0xFF1E293B),
                    subLabelText = Color(0xFF0F172A),
                    mutedSlate = Color(0xFF334155),
                    refreshSurface = Color(0x3DFFFFFF),
                    refreshTint = Color(0xFF0F172A),
                    useContrastAdjust = true,
                    darkInkOnLightWallpaper = true,
                    elevationDp = 0,
                )
            } else {
                PreviewWidgetPalette(
                    cardBackground = Color.Transparent,
                    borderColor = Color(0x26FFFFFF),
                    primaryText = Color.White,
                    labelText = if (isOutlined) Color(0xFFF1F5F9) else Color(0xFFE2E8F0),
                    subLabelText = if (isOutlined) Color.White else Color(0xFFF8FAFC),
                    mutedSlate = if (isOutlined) Color(0xFFE2E8F0) else Color(0xFFCBD5E1),
                    refreshSurface = if (isOutlined) Color(0x660B0F17) else Color(0x47000000),
                    refreshTint = Color.White,
                    useContrastAdjust = true,
                    darkInkOnLightWallpaper = false,
                    elevationDp = 0,
                    outlinedText = isOutlined,
                )
            }
        }
    }
}

@Composable
internal fun WidgetPreviewStageBox(
    style: WidgetBackgroundStyle,
    lightWallpaper: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val stageModifier = if (style == WidgetBackgroundStyle.SOLID) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PiPreviewBackdrop)
            .border(1.dp, PiBorderSubtle, RoundedCornerShape(14.dp))
    } else if (lightWallpaper) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFDCEEFB), Color(0xFFEDE9FE), Color(0xFFFDE68A)),
                ),
            )
            .border(1.dp, Color(0x330F172A), RoundedCornerShape(14.dp))
    } else {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)),
                ),
            )
            .border(1.dp, PiBorderSubtle, RoundedCornerShape(14.dp))
    }

    Box(
        modifier = stageModifier.padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (style == WidgetBackgroundStyle.SOLID) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 22.dp.toPx()
                var x = step / 2f
                while (x < size.width) {
                    var y = step / 2f
                    while (y < size.height) {
                        drawCircle(
                            color = PiTextPureWhite.copy(alpha = 0.05f),
                            radius = 1.2.dp.toPx(),
                            center = Offset(x, y),
                        )
                        y += step
                    }
                    x += step
                }
            }
        }
        content()
    }
}

@Composable
internal fun WidgetPreviewByTier(
    tier: WidgetSizeTier,
    state: WidgetDisplayState,
    config: WidgetConfig,
    onRefreshClick: () -> Unit,
    wallpaperIsLight: Boolean = false,
) {
    val padding = rememberPreviewCornerPadding()
    val palette = resolvePreviewPalette(config = config, wallpaperIsLight = wallpaperIsLight)
    when (tier) {
        WidgetSizeTier.MICRO_1X1 -> Micro1x1WidgetPreview(state, config, palette, padding)
        WidgetSizeTier.COMPACT_2X1 -> Compact2x1WidgetPreview(state, config, palette, padding, onRefreshClick)
        WidgetSizeTier.STANDARD_4X1 -> Standard4x1WidgetPreview(state, config, palette, padding, onRefreshClick)
        WidgetSizeTier.DETAILED_4X2 -> Detailed4x2WidgetPreview(state, config, palette, padding, onRefreshClick)
    }
}

@Composable
private fun Micro1x1WidgetPreview(
    state: WidgetDisplayState,
    config: WidgetConfig,
    palette: PreviewWidgetPalette,
    padding: WidgetCornerPadding,
) {
    val primaryField = config.activeFields.first()
    val metric = EnvironmentAnalytics.resolveWidgetMetric(primaryField, state)
    val aqiColor by animateColorAsState(
        palette.semanticColor(EnvironmentAnalytics.worstColorHex(state), palette.mutedSlate),
        label = "microAccent",
    )
    val valueColor = if (metric.value == "--") palette.primaryText else palette.semanticColor(metric.valueColorHex, palette.primaryText)
    val dotColor = if (metric.value == "--") palette.mutedSlate else aqiColor
    val valueSizeSp = when {
        metric.value.length <= 2 -> 30
        metric.value.length == 3 -> 25
        else -> 20
    }

    WidgetCardShell(
        palette = palette,
        cornerRadiusDp = padding.cornerRadiusDp,
        modifier = Modifier
            .defaultMinSize(minWidth = 76.dp, minHeight = 76.dp)
            .widthIn(min = 76.dp, max = 100.dp),
    ) {
        Column(
            modifier = Modifier
                .defaultMinSize(minWidth = 76.dp, minHeight = 76.dp)
                .padding(horizontal = padding.microHorizontalDp.dp, vertical = padding.microVerticalDp.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (config.showHeader) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(dotColor, CircleShape)
                            .then(
                                if (palette.outlinedText) {
                                    Modifier.border(1.dp, palette.strokeColor, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                PreviewWidgetText(
                    text = metric.label,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.labelText,
                    palette = palette,
                    maxLines = 1,
                )
            }
            PreviewWidgetText(
                text = metric.value,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = valueSizeSp.sp,
                lineHeight = (valueSizeSp + 2).sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                palette = palette,
                maxLines = 1,
            )
            PreviewWidgetText(
                text = metric.subLabel,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = palette.subLabelText,
                palette = palette,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Compact2x1WidgetPreview(
    state: WidgetDisplayState,
    config: WidgetConfig,
    palette: PreviewWidgetPalette,
    padding: WidgetCornerPadding,
    onRefreshClick: () -> Unit,
) {
    val worstColorHex = EnvironmentAnalytics.worstColorHex(state)
    val accent by animateColorAsState(palette.semanticColor(worstColorHex, palette.mutedSlate), label = "compactAccent")
    val headerStatus = EnvironmentAnalytics.worstStatusHeadline(state)
    val compactFields = config.activeFields.take(2)
    val firstMetric = EnvironmentAnalytics.resolveWidgetMetric(compactFields[0], state)
    val secondMetric = compactFields.getOrNull(1)?.let {
        EnvironmentAnalytics.resolveWidgetMetric(it, state)
    }

    WidgetCardShell(
        palette = palette,
        cornerRadiusDp = padding.cornerRadiusDp,
        modifier = Modifier.widthIn(max = 204.dp).fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = padding.compactHorizontalDp.dp, vertical = padding.compactVerticalDp.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (config.showHeader || config.showRefresh) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (config.showHeader) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(accent, CircleShape)
                                .then(
                                    if (palette.outlinedText) {
                                        Modifier.border(1.dp, palette.strokeColor, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        PreviewWidgetText(
                            text = headerStatus,
                            fontSize = 12.sp,
                            color = accent,
                            palette = palette,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    if (config.showRefresh) {
                        Spacer(modifier = Modifier.width(6.dp))
                        PreviewRefreshPill(
                            palette = palette,
                            containerDp = 32,
                            iconDp = 18,
                            cornerDp = 16,
                            onClick = onRefreshClick,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    PreviewWidgetText(
                        text = firstMetric.value,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = if (secondMetric == null) 28.sp else 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (firstMetric.value == "--") palette.primaryText else palette.semanticColor(firstMetric.valueColorHex),
                        palette = palette,
                        maxLines = 1,
                    )
                    if (firstMetric.compactUnit.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        PreviewWidgetText(
                            text = firstMetric.compactUnit,
                            fontSize = 11.sp,
                            color = palette.labelText,
                            palette = palette,
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                }
                if (secondMetric != null) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        PreviewWidgetText(
                            text = secondMetric.value,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (secondMetric.value == "--") palette.primaryText else palette.semanticColor(secondMetric.valueColorHex),
                            palette = palette,
                            maxLines = 1,
                        )
                        if (secondMetric.compactUnit.isNotBlank()) {
                            Spacer(modifier = Modifier.width(3.dp))
                            PreviewWidgetText(
                                text = secondMetric.compactUnit,
                                fontSize = 10.sp,
                                color = palette.labelText,
                                palette = palette,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Standard4x1WidgetPreview(
    state: WidgetDisplayState,
    config: WidgetConfig,
    palette: PreviewWidgetPalette,
    padding: WidgetCornerPadding,
    onRefreshClick: () -> Unit,
) {
    val fields = config.activeFields.take(4)

    WidgetCardShell(
        palette = palette,
        cornerRadiusDp = padding.cornerRadiusDp,
        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                WidgetColumnMetric(
                    modifier = Modifier.weight(1f),
                    label = resolved.label,
                    value = resolved.value,
                    valueColor = if (resolved.value == "--") palette.primaryText else palette.semanticColor(resolved.valueColorHex),
                    sub = resolved.subLabel,
                    palette = palette,
                    valueSizeSp = if (fields.size <= 2) 24 else 22,
                )
            }
            if (config.showRefresh) {
                Spacer(modifier = Modifier.width(4.dp))
                PreviewRefreshPill(
                    palette = palette,
                    containerDp = 42,
                    iconDp = 22,
                    cornerDp = 14,
                    onClick = onRefreshClick,
                )
            }
        }
    }
}

@Composable
private fun Detailed4x2WidgetPreview(
    state: WidgetDisplayState,
    config: WidgetConfig,
    palette: PreviewWidgetPalette,
    padding: WidgetCornerPadding,
    onRefreshClick: () -> Unit,
) {
    val worstColorHex = EnvironmentAnalytics.worstColorHex(state)
    val accent by animateColorAsState(palette.semanticColor(worstColorHex, palette.mutedSlate), label = "detAccent")
    val fields = config.activeFields
    val hasTwoMetricRows = fields.size > 4
    val topRowFields = if (hasTwoMetricRows) fields.take(3) else fields
    val bottomRowFields = if (hasTwoMetricRows) fields.drop(3) else emptyList()

    val headerVerdict = when {
        state.guidanceText.isNotBlank() && state.hasValidReading -> state.guidanceText
        else -> EnvironmentAnalytics.worstStatusHeadline(state)
    }

    WidgetCardShell(
        palette = palette,
        cornerRadiusDp = padding.cornerRadiusDp,
        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = padding.detailedHorizontalDp.dp, vertical = padding.detailedVerticalDp.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (config.showHeader || config.showRefresh) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (config.showHeader) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(accent, CircleShape)
                                .then(
                                    if (palette.outlinedText) {
                                        Modifier.border(1.dp, palette.strokeColor, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        PreviewWidgetText(
                            text = headerVerdict,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primaryText,
                            palette = palette,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        PreviewWidgetText(
                            text = state.updatedText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = palette.labelText,
                            palette = palette,
                            maxLines = 1,
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    if (config.showRefresh) {
                        Spacer(modifier = Modifier.width(8.dp))
                        PreviewRefreshPill(
                            palette = palette,
                            containerDp = 36,
                            iconDp = 20,
                            cornerDp = 12,
                            onClick = onRefreshClick,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                topRowFields.forEach { field ->
                    val resolved = EnvironmentAnalytics.resolveWidgetMetric(
                        field = field,
                        state = state,
                        detailedSubtitle = true,
                    )
                    WidgetColumnMetric(
                        modifier = Modifier.weight(1f),
                        label = resolved.label,
                        value = resolved.value,
                        valueColor = if (resolved.value == "--") palette.primaryText else palette.semanticColor(resolved.valueColorHex),
                        sub = resolved.subLabel,
                        palette = palette,
                        valueSizeSp = if (topRowFields.size <= 3) 26 else 24,
                    )
                }
            }

            if (hasTwoMetricRows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    bottomRowFields.forEach { field ->
                        val resolved = EnvironmentAnalytics.resolveWidgetMetric(
                            field = field,
                            state = state,
                            detailedSubtitle = true,
                        )
                        WidgetColumnMetric(
                            modifier = Modifier.weight(1f),
                            label = resolved.label,
                            value = resolved.value,
                            valueColor = if (resolved.value == "--") palette.primaryText else palette.semanticColor(resolved.valueColorHex),
                            sub = resolved.subLabel,
                            palette = palette,
                            valueSizeSp = 20,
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
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WidgetColumnMetric(
                        modifier = Modifier.weight(1f),
                        label = "1H TREND",
                        value = if (state.hasValidReading) trendPrimary else "--",
                        valueColor = palette.primaryText,
                        sub = if (state.hasValidReading) trendSub else "Waiting for data",
                        palette = palette,
                        valueSizeSp = 15,
                    )
                    secondaryPool.forEach { field ->
                        val resolved = EnvironmentAnalytics.resolveWidgetMetric(
                            field = field,
                            state = state,
                            detailedSubtitle = false,
                        )
                        WidgetColumnMetric(
                            modifier = Modifier.weight(1f),
                            label = resolved.label,
                            value = resolved.value,
                            valueColor = if (resolved.value == "--") palette.primaryText else palette.semanticColor(resolved.valueColorHex),
                            sub = resolved.subLabel,
                            palette = palette,
                            valueSizeSp = 16,
                        )
                    }
                }
            }

            if (config.showFooter) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val leftFooter = when {
                        hasTwoMetricRows && state.summaryTrendText.isNotBlank() -> state.summaryTrendText
                        state.hasValidReading -> "PM1 ${state.pm01Text} · PM10 ${state.pm10Text} µg/m³"
                        else -> ""
                    }
                    if (leftFooter.isNotBlank()) {
                        PreviewWidgetText(
                            text = leftFooter,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = palette.labelText,
                            palette = palette,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    PreviewWidgetText(
                        text = state.footerStatusText,
                        fontSize = 11.sp,
                        color = palette.labelText,
                        palette = palette,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetCardShell(
    palette: PreviewWidgetPalette,
    cornerRadiusDp: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = palette.cardBackground,
        border = palette.borderColor?.let { BorderStroke(1.dp, it) },
        shadowElevation = palette.elevationDp.dp,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            content()
        }
    }
}

@Composable
private fun WidgetColumnMetric(
    modifier: Modifier,
    label: String,
    value: String,
    valueColor: Color,
    sub: String,
    palette: PreviewWidgetPalette,
    valueSizeSp: Int = 22,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        PreviewWidgetText(
            text = label,
            fontSize = 10.sp,
            color = palette.labelText,
            palette = palette,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        PreviewWidgetText(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = valueSizeSp.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            palette = palette,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        PreviewWidgetText(
            text = sub,
            fontSize = 11.sp,
            color = palette.subLabelText,
            palette = palette,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PreviewWidgetText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    palette: PreviewWidgetPalette,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    if (!palette.outlinedText) {
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            lineHeight = lineHeight,
            maxLines = maxLines,
            overflow = overflow,
            modifier = modifier,
        )
    } else {
        val density = LocalDensity.current
        val strokeDp = when {
            fontSize.value >= 22f -> 2.1.dp
            fontSize.value >= 15f -> 1.75.dp
            else -> 1.35.dp
        }
        val strokePx = with(density) { strokeDp.toPx() }
        val baseStyle = TextStyle(
            fontSize = fontSize,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            lineHeight = lineHeight,
        )
        Box(modifier = modifier) {
            Text(
                text = text,
                color = palette.strokeColor,
                style = baseStyle.copy(
                    drawStyle = Stroke(
                        width = strokePx,
                        join = StrokeJoin.Round,
                    ),
                ),
                maxLines = maxLines,
                overflow = overflow,
                modifier = Modifier.clearAndSetSemantics {},
            )
            Text(
                text = text,
                color = color,
                style = baseStyle,
                maxLines = maxLines,
                overflow = overflow,
            )
        }
    }
}

@Composable
private fun PreviewRefreshPill(
    palette: PreviewWidgetPalette,
    containerDp: Int,
    iconDp: Int,
    cornerDp: Int,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(containerDp.dp)
            .clip(RoundedCornerShape(cornerDp.dp))
            .background(palette.refreshSurface)
            .clickable(
                role = Role.Button,
                onClickLabel = "Refresh widget preview",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = "Refresh widget preview",
            tint = palette.refreshTint,
            modifier = Modifier.size(iconDp.dp),
        )
    }
}

fun parseComposeColor(hex: String, fallback: Color = PiOfflineSlate): Color {
    return runCatching { Color(hex.toColorInt()) }.getOrDefault(fallback)
}
