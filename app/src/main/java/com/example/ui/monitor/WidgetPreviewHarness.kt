package com.example.ui.monitor

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.WidgetBackgroundStyle
import com.example.domain.WidgetConfig
import com.example.domain.WidgetContrastMode
import com.example.domain.WidgetDisplayState
import com.example.domain.WidgetSizeTier
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiAccentBlue
import com.example.ui.theme.PiBorderSubtle
import com.example.ui.theme.PiCardSurface
import com.example.ui.theme.PiElevatedSurface
import com.example.ui.theme.PiPrimaryBlue
import com.example.ui.theme.PiTextMuted
import com.example.ui.theme.PiTextPureWhite
import com.example.ui.theme.PiTextSecondary
import com.example.ui.theme.piFilterChipBorder
import com.example.ui.theme.piFilterChipColors
import com.example.widget.PiGradientWidgetReceiver
import com.example.widget.WidgetConfigActivity

enum class PreviewWidgetSize(val label: String, val tier: WidgetSizeTier?) {
    ALL("All", null),
    MICRO_1X1(WidgetSizeTier.MICRO_1X1.label, WidgetSizeTier.MICRO_1X1),
    COMPACT_2X1(WidgetSizeTier.COMPACT_2X1.label, WidgetSizeTier.COMPACT_2X1),
    STANDARD_4X1(WidgetSizeTier.STANDARD_4X1.label, WidgetSizeTier.STANDARD_4X1),
    DETAILED_4X2(WidgetSizeTier.DETAILED_4X2.label, WidgetSizeTier.DETAILED_4X2),
}

enum class PreviewSourceMode(val label: String) {
    LIVE_STATE("Live State"),
    SAMPLE_GOOD("Sample: Good"),
    SAMPLE_ELEVATED("Sample: Elevated"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetPreviewHarness(
    liveState: WidgetDisplayState,
    useFahrenheit: Boolean,
    onRefreshLive: () -> Unit,
    modifier: Modifier = Modifier,
    defaultWidgetConfig: WidgetConfig = WidgetConfig(),
    widgetInstanceConfigs: Map<Int, WidgetConfig> = emptyMap(),
    placedWidgets: List<PlacedWidgetInfo> = emptyList(),
    onOpenWidgetConfig: ((Int?) -> Unit)? = null,
) {
    val context = LocalContext.current
    var selectedSize by remember { mutableStateOf(PreviewWidgetSize.ALL) }
    var sourceMode by remember { mutableStateOf(PreviewSourceMode.LIVE_STATE) }
    var showLauncherGuide by remember { mutableStateOf(false) }
    var selectedTargetId by remember {
        mutableStateOf(if (placedWidgets.size == 1) placedWidgets.first().appWidgetId else null)
    }
    var explicitlyChoseDefault by remember { mutableStateOf(false) }
    var previewLightWallpaper by remember { mutableStateOf(false) }

    LaunchedEffect(placedWidgets, explicitlyChoseDefault) {
        val stillValid = selectedTargetId?.takeIf { id -> placedWidgets.any { it.appWidgetId == id } }
        if (stillValid == null && !explicitlyChoseDefault && placedWidgets.size == 1) {
            selectedTargetId = placedWidgets.first().appWidgetId
        }
    }

    val validTargetId = selectedTargetId?.takeIf { id -> placedWidgets.any { it.appWidgetId == id } }
    val activeConfig = if (validTargetId != null) {
        widgetInstanceConfigs[validTargetId] ?: defaultWidgetConfig
    } else {
        defaultWidgetConfig
    }
    val effectiveLightWallpaper = when {
        activeConfig.backgroundStyle == WidgetBackgroundStyle.SOLID -> false
        activeConfig.contrastMode == WidgetContrastMode.DARK_TEXT -> true
        activeConfig.contrastMode == WidgetContrastMode.LIGHT_TEXT -> false
        else -> previewLightWallpaper
    }

    val previewState = remember(liveState, sourceMode, useFahrenheit) {
        when (sourceMode) {
            PreviewSourceMode.LIVE_STATE -> liveState
            PreviewSourceMode.SAMPLE_GOOD -> WidgetDisplayState.samplePreviewGood(useFahrenheit)
            PreviewSourceMode.SAMPLE_ELEVATED -> WidgetDisplayState.samplePreviewElevated(useFahrenheit)
        }
    }

    val openConfigScreen: (Int?) -> Unit = onOpenWidgetConfig ?: { widgetId ->
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            if (widgetId != null && widgetId > 0) {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
        }
        context.startActivity(intent)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Preview & Pin Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = PiCardSurface,
            border = BorderStroke(1.dp, PiBorderSubtle),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Home-Screen Widget",
                        style = MaterialTheme.typography.titleMedium,
                        color = PiTextPureWhite,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "One adaptive widget (1×1 to 4×2). Add to your home screen, then resize or customize each widget.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PiTextSecondary,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Preview Layout Size",
                        style = MaterialTheme.typography.labelMedium,
                        color = PiTextSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PreviewWidgetSize.entries.forEach { size ->
                            val selected = selectedSize == size
                            FilterChip(
                                selected = selected,
                                onClick = { selectedSize = size },
                                label = { Text(size.label, style = MaterialTheme.typography.labelSmall) },
                                colors = piFilterChipColors(unselectedContainer = PiElevatedSurface),
                                border = piFilterChipBorder(selected = selected),
                                modifier = Modifier.testTag("preview_size_${size.name.lowercase()}"),
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PreviewSourceMode.entries.forEach { mode ->
                        val selected = sourceMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { sourceMode = mode },
                            leadingIcon = if (mode != PreviewSourceMode.LIVE_STATE) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            } else null,
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                            colors = piFilterChipColors(unselectedContainer = PiElevatedSurface),
                            border = piFilterChipBorder(selected = selected),
                            modifier = Modifier.testTag("preview_source_${mode.name.lowercase()}"),
                        )
                    }
                }

                if (placedWidgets.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val defaultSelected = validTargetId == null
                        FilterChip(
                            selected = defaultSelected,
                            onClick = {
                                explicitlyChoseDefault = true
                                selectedTargetId = null
                            },
                            label = { Text("Default Style", style = MaterialTheme.typography.labelSmall) },
                            colors = piFilterChipColors(unselectedContainer = PiElevatedSurface),
                            border = piFilterChipBorder(selected = defaultSelected),
                            modifier = Modifier.testTag("widget_target_default"),
                        )
                        placedWidgets.forEachIndexed { idx, placed ->
                            val isSelected = validTargetId == placed.appWidgetId
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    explicitlyChoseDefault = false
                                    selectedTargetId = placed.appWidgetId
                                },
                                label = {
                                    Text(
                                        text = "Widget #${idx + 1} (${placed.sizeLabel})",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = piFilterChipColors(unselectedContainer = PiElevatedSurface),
                                border = piFilterChipBorder(selected = isSelected),
                                modifier = Modifier.testTag("widget_target_${placed.appWidgetId}"),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = activeConfig.backgroundStyle != WidgetBackgroundStyle.SOLID) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Wallpaper:",
                            style = MaterialTheme.typography.labelSmall,
                            color = PiTextSecondary,
                        )
                        FilterChip(
                            selected = !previewLightWallpaper,
                            onClick = { previewLightWallpaper = false },
                            label = { Text("Dark", style = MaterialTheme.typography.labelSmall) },
                            colors = piFilterChipColors(unselectedContainer = PiElevatedSurface),
                            border = piFilterChipBorder(selected = !previewLightWallpaper),
                            modifier = Modifier.testTag("preview_wallpaper_dark"),
                        )
                        FilterChip(
                            selected = previewLightWallpaper,
                            onClick = { previewLightWallpaper = true },
                            label = { Text("Bright", style = MaterialTheme.typography.labelSmall) },
                            colors = piFilterChipColors(unselectedContainer = PiElevatedSurface),
                            border = piFilterChipBorder(selected = previewLightWallpaper),
                            modifier = Modifier.testTag("preview_wallpaper_light"),
                        )
                    }
                }

                WidgetPreviewStageBox(
                    style = activeConfig.backgroundStyle,
                    lightWallpaper = effectiveLightWallpaper,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val onRefreshPreview: () -> Unit = {
                            if (!previewState.isSamplePreview) onRefreshLive()
                        }
                        val stageLabelColor = if (effectiveLightWallpaper) Color(0xFF334155) else PiTextMuted
                        if (selectedSize == PreviewWidgetSize.ALL || selectedSize == PreviewWidgetSize.MICRO_1X1) {
                            PreviewSectionLabel("1×1 MICRO", color = stageLabelColor)
                            WidgetPreviewByTier(
                                WidgetSizeTier.MICRO_1X1,
                                previewState,
                                activeConfig,
                                onRefreshPreview,
                                wallpaperIsLight = effectiveLightWallpaper,
                            )
                        }
                        if (selectedSize == PreviewWidgetSize.ALL || selectedSize == PreviewWidgetSize.COMPACT_2X1) {
                            PreviewSectionLabel("2×1 COMPACT", color = stageLabelColor)
                            WidgetPreviewByTier(
                                WidgetSizeTier.COMPACT_2X1,
                                previewState,
                                activeConfig,
                                onRefreshPreview,
                                wallpaperIsLight = effectiveLightWallpaper,
                            )
                        }
                        if (selectedSize == PreviewWidgetSize.ALL || selectedSize == PreviewWidgetSize.STANDARD_4X1) {
                            PreviewSectionLabel("4×1 STANDARD", color = stageLabelColor)
                            WidgetPreviewByTier(
                                WidgetSizeTier.STANDARD_4X1,
                                previewState,
                                activeConfig,
                                onRefreshPreview,
                                wallpaperIsLight = effectiveLightWallpaper,
                            )
                        }
                        if (selectedSize == PreviewWidgetSize.ALL || selectedSize == PreviewWidgetSize.DETAILED_4X2) {
                            PreviewSectionLabel("4×2 DETAILED", color = stageLabelColor)
                            WidgetPreviewByTier(
                                WidgetSizeTier.DETAILED_4X2,
                                previewState,
                                activeConfig,
                                onRefreshPreview,
                                wallpaperIsLight = effectiveLightWallpaper,
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        if (!requestPinPiGradientWidget(context)) {
                            showLauncherGuide = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PiPrimaryBlue,
                        contentColor = PiTextPureWhite,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pin_widget_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.AddToHomeScreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.pin_widget_cta),
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Text(
                    text = "Android places new widgets at 4×2 by default — long-press the widget on your home screen to resize down to 1×1.",
                    style = MaterialTheme.typography.labelSmall,
                    color = PiTextMuted,
                )
            }
        }

        // Single consolidated entry point to per-widget settings (WidgetConfigActivity)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = PiCardSurface,
            border = BorderStroke(1.dp, PiBorderSubtle),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Configure Home-Screen Widgets",
                        style = MaterialTheme.typography.titleMedium,
                        color = PiTextPureWhite,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = if (placedWidgets.isEmpty()) {
                            "Each widget on your home screen has independent fields, background, and contrast settings."
                        } else {
                            "Tap any placed widget to customize its fields, transparency, and contrast."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = PiTextSecondary,
                    )
                }

                placedWidgets.forEachIndexed { idx, placed ->
                    val cfg = widgetInstanceConfigs[placed.appWidgetId] ?: defaultWidgetConfig
                    HorizontalDivider(color = PiBorderSubtle)
                    WidgetConfigRow(
                        title = "Widget #${idx + 1} · ${placed.sizeLabel}",
                        subtitle = "${cfg.backgroundStyle.label} · ${cfg.activeFields.joinToString(" · ") { it.shortLabel }}",
                        onClick = { openConfigScreen(placed.appWidgetId) },
                        modifier = Modifier.testTag("configure_widget_${placed.appWidgetId}"),
                    )
                }

                HorizontalDivider(color = PiBorderSubtle)
                WidgetConfigRow(
                    title = "New Widget Default Settings",
                    subtitle = "${defaultWidgetConfig.backgroundStyle.label} · ${defaultWidgetConfig.activeFields.joinToString(" · ") { it.shortLabel }}",
                    onClick = { openConfigScreen(null) },
                    isDefaultRow = true,
                    modifier = Modifier.testTag("configure_widget_default"),
                )
            }
        }
    }

    if (showLauncherGuide) {
        AlertDialog(
            onDismissRequest = { showLauncherGuide = false },
            containerColor = PiCardSurface,
            title = { Text("Add Widget Manually", color = PiTextPureWhite) },
            text = {
                Text(
                    text = "Your launcher didn't open the direct add dialog. Long-press an empty spot on your Android home screen, tap Widgets, and drag \"PiGradient App\" onto your screen. Resize between 1×1, 2×1, 4×1, and 4×2.",
                    color = PiTextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { showLauncherGuide = false }) {
                    Text("Got it", color = PiAccentBlue)
                }
            },
        )
    }
}

@Composable
private fun WidgetConfigRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDefaultRow: Boolean = false,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (isDefaultRow) Icons.Default.Tune else Icons.Default.Widgets,
                contentDescription = null,
                tint = PiAccentBlue,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = PiTextPureWhite,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = PiTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Edit $title",
                tint = PiTextMuted,
            )
        }
    }
}

@Composable
private fun PreviewSectionLabel(text: String, color: Color = PiTextMuted) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontFamily = JetBrainsMonoFontFamily,
    )
}

private fun requestPinPiGradientWidget(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val appWidgetManager = AppWidgetManager.getInstance(context) ?: return false
    if (!appWidgetManager.isRequestPinAppWidgetSupported) return false
    val provider = ComponentName(context, PiGradientWidgetReceiver::class.java)
    return runCatching {
        appWidgetManager.requestPinAppWidget(provider, null, null)
    }.getOrDefault(false)
}
