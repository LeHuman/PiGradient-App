package com.example.ui.monitor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.WidgetBackgroundStyle
import com.example.domain.WidgetConfig
import com.example.domain.WidgetContrastMode
import com.example.domain.WidgetField
import com.example.ui.theme.PiAccentBlue
import com.example.ui.theme.PiPrimaryBlue
import com.example.ui.theme.PiTextSecondary
import com.example.ui.theme.piFilterChipBorder
import com.example.ui.theme.piFilterChipColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetConfiguratorPanel(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = config.activeFields

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Presets",
            style = MaterialTheme.typography.labelMedium,
            color = PiTextSecondary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val presets = listOf(
                "Default" to WidgetConfig.DEFAULT_FIELDS,
                "Minimal" to listOf(WidgetField.WORST, WidgetField.CO2),
                "Climate" to listOf(WidgetField.TEMP, WidgetField.HUMIDITY, WidgetField.DEW_POINT, WidgetField.CO2),
                "Particles" to listOf(WidgetField.AQI, WidgetField.PM25, WidgetField.PM01, WidgetField.PM10),
                "Worst" to listOf(WidgetField.WORST, WidgetField.AQI, WidgetField.CO2, WidgetField.TVOC),
                "Full" to listOf(
                    WidgetField.WORST,
                    WidgetField.AQI,
                    WidgetField.CO2,
                    WidgetField.TEMP,
                    WidgetField.HUMIDITY,
                    WidgetField.TVOC,
                ),
            )
            presets.forEach { (label, fields) ->
                val selected = active == fields
                FilterChip(
                    selected = selected,
                    onClick = { onConfigChange(config.copy(fields = fields)) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = piFilterChipColors(),
                    border = piFilterChipBorder(selected = selected),
                    modifier = Modifier.testTag("widget_preset_${label.lowercase()}"),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Display Order (${active.size}/${WidgetConfig.MAX_FIELDS} · 1×1: 1st · 2×1: 1–2 · 4×1: 1–4 · 4×2: 2 rows + 1h trends)",
                style = MaterialTheme.typography.labelMedium,
                color = PiTextSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                active.forEachIndexed { idx, field ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PiPrimaryBlue.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, PiAccentBlue.copy(alpha = 0.45f)),
                        onClick = if (active.size > 1) {
                            {
                                val mutable = active.toMutableList()
                                val nextIdx = (idx + 1) % mutable.size
                                val moved = mutable.removeAt(idx)
                                mutable.add(nextIdx, moved)
                                onConfigChange(config.copy(fields = mutable))
                            }
                        } else {
                            {}
                        },
                        enabled = active.size > 1,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .semantics {
                                contentDescription = if (active.size > 1) {
                                    "Position ${idx + 1}: ${field.fullLabel}. Tap to shift position."
                                } else {
                                    "Position 1: ${field.fullLabel}"
                                }
                            }
                            .testTag("widget_order_${field.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${idx + 1}. ${field.shortLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PiAccentBlue,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (active.size > 1) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = PiAccentBlue,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Fields (choose 1 to ${WidgetConfig.MAX_FIELDS})",
                style = MaterialTheme.typography.labelMedium,
                color = PiTextSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WidgetField.entries.forEach { field ->
                    val isSelected = field in active
                    val canToggle = isSelected && active.size > 1 || (!isSelected && active.size < WidgetConfig.MAX_FIELDS)
                    FilterChip(
                        selected = isSelected,
                        enabled = canToggle,
                        onClick = {
                            val updated = if (isSelected) {
                                if (active.size > 1) active - field else active
                            } else {
                                if (active.size < WidgetConfig.MAX_FIELDS) active + field else active
                            }
                            onConfigChange(config.copy(fields = updated))
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        } else null,
                        label = { Text(field.shortLabel, style = MaterialTheme.typography.labelSmall) },
                        colors = piFilterChipColors(),
                        border = piFilterChipBorder(selected = isSelected, enabled = canToggle),
                        modifier = Modifier.testTag("widget_field_${field.name.lowercase()}"),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Background Style",
                style = MaterialTheme.typography.labelMedium,
                color = PiTextSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WidgetBackgroundStyle.entries.forEach { style ->
                    val selected = config.backgroundStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = { onConfigChange(config.copy(backgroundStyle = style)) },
                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                        colors = piFilterChipColors(),
                        border = piFilterChipBorder(selected = selected),
                        modifier = Modifier.testTag("widget_style_${style.name.lowercase()}"),
                    )
                }
            }
        }

        AnimatedVisibility(visible = config.backgroundStyle != WidgetBackgroundStyle.SOLID) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Wallpaper Contrast (boosts text & status legibility)",
                    style = MaterialTheme.typography.labelMedium,
                    color = PiTextSecondary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WidgetContrastMode.entries.forEach { mode ->
                        val selected = config.contrastMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onConfigChange(config.copy(contrastMode = mode)) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                            colors = piFilterChipColors(),
                            border = piFilterChipBorder(selected = selected),
                            modifier = Modifier.testTag("widget_contrast_${mode.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Widget Elements",
                style = MaterialTheme.typography.labelMedium,
                color = PiTextSecondary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ElementToggleChip(
                    label = "Status Header",
                    selected = config.showHeader,
                    tag = "widget_toggle_header",
                    onClick = { onConfigChange(config.copy(showHeader = !config.showHeader)) },
                )
                ElementToggleChip(
                    label = "Refresh Button",
                    selected = config.showRefresh,
                    tag = "widget_toggle_refresh",
                    onClick = { onConfigChange(config.copy(showRefresh = !config.showRefresh)) },
                )
                ElementToggleChip(
                    label = "Status Line (4×2)",
                    selected = config.showFooter,
                    tag = "widget_toggle_footer",
                    onClick = { onConfigChange(config.copy(showFooter = !config.showFooter)) },
                )
            }
        }
    }
}

@Composable
private fun ElementToggleChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = piFilterChipColors(),
        border = piFilterChipBorder(selected = selected),
        modifier = Modifier.testTag(tag),
    )
}
