package com.example.ui.monitor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Co2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.domain.ConnectionState
import com.example.domain.EnvironmentAnalytics
import com.example.domain.WidgetDisplayState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PiAccentBlue
import com.example.ui.theme.PiAmber
import com.example.ui.theme.PiCyan
import com.example.ui.theme.PiEmerald
import com.example.ui.theme.PiOfflineSlate
import com.example.ui.theme.PiTextMuted
import com.example.ui.theme.TelemetryNumberLarge

enum class MonitorTab(val stringRes: Int) {
    LIVE(R.string.tab_live),
    WIDGETS(R.string.tab_widgets),
    CONFIG(R.string.tab_config),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorScreen(
    onOpenGatewaySetup: () -> Unit,
    requestedTab: MonitorTab? = null,
    onTabRequestConsumed: () -> Unit = {},
    viewModel: MonitorViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(MonitorTab.LIVE) }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            selectedTab = requestedTab
            onTabRequestConsumed()
        }
    }

    BackHandler(enabled = selectedTab != MonitorTab.LIVE) {
        selectedTab = MonitorTab.LIVE
    }

    DisposableEffect(Unit) {
        viewModel.startLiveSession()
        onDispose {
            viewModel.stopLiveSession()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.startLiveSession()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPlacedWidgets()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.stopLiveSession()
    }

    MonitorScaffold(
        uiState = uiState,
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        onRefreshNow = viewModel::refreshNow,
        onOpenGatewaySetup = onOpenGatewaySetup,
        onSelectHistoryRange = viewModel::selectHistoryRange,
        onSelectHistoryMetric = viewModel::selectHistoryMetric,
        onSelectTempUnit = viewModel::setTemperatureUnit,
        onToggleLiveWidgetMode = viewModel::setLiveWidgetMode,
        onToggleAlerts = viewModel::setAlertsEnabled,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonitorScaffold(
    uiState: MonitorUiState,
    selectedTab: MonitorTab,
    onSelectTab: (MonitorTab) -> Unit,
    onRefreshNow: () -> Unit,
    onOpenGatewaySetup: () -> Unit,
    onSelectHistoryRange: (com.example.data.model.HistoryRange) -> Unit,
    onSelectHistoryMetric: (com.example.data.model.HistoryMetric) -> Unit,
    onSelectTempUnit: (String) -> Unit,
    onToggleLiveWidgetMode: (Boolean) -> Unit,
    onToggleAlerts: (Boolean) -> Unit,
) {
    val display = uiState.displayState
    val liveScrollState = rememberScrollState()
    val widgetsScrollState = rememberScrollState()
    val configScrollState = rememberScrollState()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (useNavRail) {
                MonitorNavigationRail(
                    selectedTab = selectedTab,
                    onSelectTab = onSelectTab,
                )
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = if (useNavRail) {
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.End + WindowInsetsSides.Bottom,
                    )
                } else {
                    WindowInsets.safeDrawing
                },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.hub_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                StatusPill(display = display)
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onRefreshNow,
                                enabled = !uiState.isRefreshing,
                                modifier = Modifier.testTag("monitor_refresh_button"),
                            ) {
                                if (uiState.isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Refresh telemetry",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        MonitorNavigationBar(
                            selectedTab = selectedTab,
                            onSelectTab = onSelectTab,
                        )
                    }
                },
            ) { innerPadding ->
                val activeScrollState = when (selectedTab) {
                    MonitorTab.LIVE -> liveScrollState
                    MonitorTab.WIDGETS -> widgetsScrollState
                    MonitorTab.CONFIG -> configScrollState
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (uiState.isRefreshing && selectedTab == MonitorTab.LIVE) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .testTag("live_loading_bar"),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(activeScrollState),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 840.dp)
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            if (selectedTab != MonitorTab.CONFIG && !uiState.settings.isConfigured) {
                                UnconfiguredBanner(onConnectClick = onOpenGatewaySetup)
                            }

                            when (selectedTab) {
                                MonitorTab.LIVE -> {
                                    KpiGridSection(display = display, uiState = uiState)
                                    HistoryChartCard(
                                        points = uiState.historyPoints,
                                        selectedRange = uiState.historyRange,
                                        selectedMetric = uiState.historyMetric,
                                        useFahrenheit = uiState.settings.useFahrenheit,
                                        isLoading = uiState.isHistoryLoading,
                                        errorMessage = uiState.historyError,
                                        isConfigured = uiState.settings.isConfigured,
                                        onSelectRange = onSelectHistoryRange,
                                        onSelectMetric = onSelectHistoryMetric,
                                    )
                                }
                                MonitorTab.WIDGETS -> {
                                    WidgetPreviewHarness(
                                        liveState = display,
                                        useFahrenheit = uiState.settings.useFahrenheit,
                                        onRefreshLive = onRefreshNow,
                                        defaultWidgetConfig = uiState.settings.widgetConfig,
                                        widgetInstanceConfigs = uiState.settings.widgetInstanceConfigs,
                                        placedWidgets = uiState.placedWidgets,
                                    )
                                }
                                MonitorTab.CONFIG -> {
                                    ConfigTabContent(
                                        settings = uiState.settings,
                                        placedWidgetCount = uiState.placedWidgets.size,
                                        onEditGateway = onOpenGatewaySetup,
                                        onSelectTempUnit = onSelectTempUnit,
                                        onToggleLiveWidgetMode = onToggleLiveWidgetMode,
                                        onToggleAlerts = onToggleAlerts,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitorNavigationBar(
    selectedTab: MonitorTab,
    onSelectTab: (MonitorTab) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        MonitorTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            val label = stringResource(tab.stringRes)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = tabIcon(tab, selected),
                        contentDescription = label,
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun MonitorNavigationRail(
    selectedTab: MonitorTab,
    onSelectTab: (MonitorTab) -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxHeight(),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        MonitorTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            val label = stringResource(tab.stringRes)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = tabIcon(tab, selected),
                        contentDescription = label,
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}"),
            )
        }
    }
}

private fun tabIcon(tab: MonitorTab, selected: Boolean): ImageVector = when (tab) {
    MonitorTab.LIVE -> if (selected) Icons.Filled.Sensors else Icons.Outlined.Sensors
    MonitorTab.WIDGETS -> if (selected) Icons.Filled.Widgets else Icons.Outlined.Widgets
    MonitorTab.CONFIG -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
}

@Composable
private fun StatusPill(display: WidgetDisplayState) {
    val dotColor = when (display.connectionState) {
        ConnectionState.ONLINE -> PiEmerald
        ConnectionState.DEGRADED -> PiAmber
        else -> PiOfflineSlate
    }
    val text = when (display.connectionState) {
        ConnectionState.ONLINE -> display.footerStatusText
        ConnectionState.DEGRADED -> display.footerStatusText
        ConnectionState.NOT_CONFIGURED -> "Not Configured"
        ConnectionState.OFF_LAN -> "Off LAN"
        ConnectionState.NO_TELEMETRY -> "No Data"
        ConnectionState.DISCONNECTED -> "Disconnected"
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Gateway status: $text"
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(dotColor, CircleShape),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun UnconfiguredBanner(onConnectClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = "Open gateway setup",
                onClick = onConnectClick,
            )
            .testTag("connect_gateway_banner"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Default.Router, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Gateway Not Configured",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Text(
                    text = "Tap here to enter your PiGradient LAN URL. Widgets show '--' until paired.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun KpiGridSection(
    display: WidgetDisplayState,
    uiState: MonitorUiState,
) {
    val aqiColor = parseComposeColor(display.aqiColorHex)
    val co2Color = parseComposeColor(display.co2ColorHex)
    val vocColor = parseComposeColor(display.vocColorHex)
    val co2Fraction = display.co2Value?.let { EnvironmentAnalytics.co2GaugeFraction(it) } ?: 0f

    val raw = uiState.latestLivePayload?.raw
    val proc = uiState.latestLivePayload?.processed
    val comfortBadge = if (display.hasValidReading && proc != null) {
        EnvironmentAnalytics.comfortLabel(proc.tempF, proc.humidity).label
    } else {
        "--"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Live Telemetry",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (display.hasValidReading) "Updated ${display.updatedText}" else display.footerStatusText,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = PiTextMuted,
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 640.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AqiKpiCard(Modifier.weight(1f), display, aqiColor, raw?.pm01, raw?.pm10)
                    Co2KpiCard(Modifier.weight(1f), display, co2Color, co2Fraction)
                    ClimateKpiCard(Modifier.weight(1f), display, comfortBadge)
                    VocKpiCard(Modifier.weight(1f), display, vocColor)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AqiKpiCard(Modifier.weight(1f), display, aqiColor, raw?.pm01, raw?.pm10)
                        Co2KpiCard(Modifier.weight(1f), display, co2Color, co2Fraction)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ClimateKpiCard(Modifier.weight(1f), display, comfortBadge)
                        VocKpiCard(Modifier.weight(1f), display, vocColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun AqiKpiCard(
    modifier: Modifier,
    display: WidgetDisplayState,
    accent: Color,
    pm01: Double?,
    pm10: Double?,
) {
    KpiCardShell(
        modifier = modifier,
        title = "PM2.5 AQI",
        icon = Icons.Default.Air,
        accent = accent,
    ) {
        Text(
            text = display.aqiText,
            style = TelemetryNumberLarge,
            color = if (display.aqiText == "--") MaterialTheme.colorScheme.onSurface else accent,
        )
        Text(
            text = "${display.aqiDesc} · ${display.pm25Text}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = if (display.hasValidReading && pm01 != null && pm10 != null) {
                "PM1 ${display.pm01Text} · PM10 ${display.pm10Text}"
            } else {
                "PM1 -- · PM10 --"
            },
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = PiTextMuted,
        )
    }
}

@Composable
private fun Co2KpiCard(
    modifier: Modifier,
    display: WidgetDisplayState,
    accent: Color,
    fraction: Float,
) {
    KpiCardShell(
        modifier = modifier,
        title = "CO₂ NDIR",
        icon = Icons.Default.Co2,
        accent = accent,
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = display.co2Text,
                style = TelemetryNumberLarge,
                color = if (display.co2Text == "--") MaterialTheme.colorScheme.onSurface else accent,
            )
            Text(
                text = "ppm",
                style = MaterialTheme.typography.labelMedium,
                color = PiTextMuted,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
        Text(
            text = display.co2Desc,
            style = MaterialTheme.typography.bodyMedium,
            color = accent,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .semantics {
                    contentDescription = "CO2 gauge: ${display.co2Text} parts per million, ${display.co2Desc}"
                },
            color = accent,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

@Composable
private fun ClimateKpiCard(
    modifier: Modifier,
    display: WidgetDisplayState,
    comfortLabel: String,
) {
    KpiCardShell(
        modifier = modifier,
        title = "CLIMATE",
        icon = Icons.Default.Thermostat,
        accent = if (display.hasValidReading) PiCyan else PiOfflineSlate,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = display.tempText,
                style = TelemetryNumberLarge,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Text(
                text = display.humidityText,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                color = if (display.hasValidReading) PiCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Text(
            text = "Comfort: $comfortLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = "Dew ${display.dewPointText} · Heat ${display.heatIndexText}",
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = PiTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VocKpiCard(
    modifier: Modifier,
    display: WidgetDisplayState,
    accent: Color,
) {
    KpiCardShell(
        modifier = modifier,
        title = "TVOC / NOx",
        icon = Icons.Default.Science,
        accent = accent,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = display.tvocText,
                style = TelemetryNumberLarge,
                color = if (display.tvocText == "--") MaterialTheme.colorScheme.onSurface else accent,
            )
            Text(
                text = "/ ${display.noxText}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Text(
            text = "SGP41 · ${display.vocDesc}",
            style = MaterialTheme.typography.bodyMedium,
            color = accent,
            maxLines = 1,
        )
        Text(
            text = "Baselines: TVOC 100 · NOx 1",
            style = MaterialTheme.typography.labelSmall,
            color = PiTextMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun KpiCardShell(
    modifier: Modifier,
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accent),
            )
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                content()
            }
        }
    }
}
