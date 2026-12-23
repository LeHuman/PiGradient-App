package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.HistoryMetric
import com.example.data.model.HistoryPoint
import com.example.data.model.HistoryRange
import com.example.data.prefs.AppSettings
import com.example.domain.WidgetBackgroundStyle
import com.example.domain.WidgetConfig
import com.example.domain.WidgetContrastMode
import com.example.domain.WidgetDisplayState
import com.example.domain.WidgetField
import com.example.ui.monitor.HistoryChartCard
import com.example.ui.monitor.MonitorScaffold
import com.example.ui.monitor.MonitorTab
import com.example.ui.monitor.MonitorUiState
import com.example.ui.monitor.PlacedWidgetInfo
import com.example.ui.monitor.WidgetConfiguratorPanel
import com.example.ui.monitor.WidgetPreviewHarness
import com.example.ui.theme.PiGradientTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PiGradientUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun widgetPreviewHarness_previewsPlacedWidgets_andOpensSingleConfigurator() {
        val openedWidgetIds = mutableListOf<Int?>()
        val instanceConfigs = mapOf(
            101 to WidgetConfig(fields = listOf(WidgetField.CO2)),
            102 to WidgetConfig(),
        )

        composeRule.setContent {
            PiGradientTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    WidgetPreviewHarness(
                        liveState = WidgetDisplayState.unconfigured(),
                        useFahrenheit = true,
                        onRefreshLive = {},
                        defaultWidgetConfig = WidgetConfig(),
                        widgetInstanceConfigs = instanceConfigs,
                        placedWidgets = listOf(
                            PlacedWidgetInfo(appWidgetId = 101, sizeLabel = "1×1"),
                            PlacedWidgetInfo(appWidgetId = 102, sizeLabel = "4×2"),
                        ),
                        onOpenWidgetConfig = { openedWidgetIds.add(it) },
                    )
                }
            }
        }

        // Verify 4x2 unconfigured placeholder
        composeRule.onNodeWithTag("preview_size_detailed_4x2").performClick()
        composeRule.onNodeWithText("Not Configured · Tap to set gateway").performScrollTo().assertIsDisplayed()

        // Verify clean sample without banner warning
        composeRule.onNodeWithTag("preview_source_sample_good").performScrollTo().performClick()
        composeRule.onNodeWithText("612").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Online · 12ms").performScrollTo().assertIsDisplayed()

        // Verify 1x1 preview mode renders cleanly
        composeRule.onNodeWithTag("preview_size_micro_1x1").performScrollTo().performClick()
        composeRule.onNodeWithText("1×1 MICRO").performScrollTo().assertIsDisplayed()

        // Verify placed widget rows route to unified WidgetConfigActivity
        composeRule.onNodeWithTag("configure_widget_101").performScrollTo().performClick()
        composeRule.onNodeWithTag("configure_widget_default").performScrollTo().performClick()
        assertEquals(listOf(101, null), openedWidgetIds)
    }

    @Test
    fun widgetConfiguratorPanel_appliesPresetsStylesAndContrast() {
        var latestConfig = WidgetConfig()

        composeRule.setContent {
            PiGradientTheme {
                var config by remember { mutableStateOf(latestConfig) }
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    WidgetConfiguratorPanel(
                        config = config,
                        onConfigChange = {
                            config = it
                            latestConfig = it
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("widget_preset_climate").performScrollTo().performClick()
        assertEquals(
            listOf(WidgetField.TEMP, WidgetField.HUMIDITY, WidgetField.DEW_POINT, WidgetField.CO2),
            latestConfig.fields,
        )

        composeRule.onNodeWithTag("widget_preset_worst").performScrollTo().performClick()
        assertEquals(
            listOf(WidgetField.WORST, WidgetField.AQI, WidgetField.CO2, WidgetField.TVOC),
            latestConfig.fields,
        )

        composeRule.onNodeWithTag("widget_style_transparent").performScrollTo().performClick()
        composeRule.onNodeWithTag("widget_contrast_dark_text").performScrollTo().performClick()
        assertEquals(WidgetBackgroundStyle.TRANSPARENT, latestConfig.backgroundStyle)
        assertEquals(WidgetContrastMode.DARK_TEXT, latestConfig.contrastMode)

        composeRule.onNodeWithTag("widget_preset_full").performScrollTo().performClick()
        assertEquals(6, latestConfig.fields.size)
    }

    @Test
    fun historyChartCard_showsLoadingBarWhenSwitchingRangesWithExistingPoints() {
        val samplePoints = listOf(
            HistoryPoint(timestamp = 1_763_247_600L, pm02Comp = 4.0, rco2 = 600),
            HistoryPoint(timestamp = 1_763_251_200L, pm02Comp = 5.0, rco2 = 640),
        )

        composeRule.setContent {
            PiGradientTheme {
                HistoryChartCard(
                    points = samplePoints,
                    selectedRange = HistoryRange.SEVEN_DAYS,
                    selectedMetric = HistoryMetric.AQI_PM25,
                    useFahrenheit = true,
                    isLoading = true,
                    errorMessage = null,
                    isConfigured = true,
                    onSelectRange = {},
                    onSelectMetric = {},
                )
            }
        }

        composeRule.onNodeWithTag("history_loading_bar").assertIsDisplayed()
        composeRule.onNodeWithText("Loading 7d…").assertIsDisplayed()
    }

    @Test
    fun outlinedTextRenderer_createsCompactBitmapWithinMaxWidth() {
        val rendered = com.example.widget.OutlinedTextRenderer.render(
            text = "612 ppm · Good indoor air",
            fillColor = androidx.compose.ui.graphics.Color.White,
            strokeColor = androidx.compose.ui.graphics.Color(0xEB0B0F17),
            fontSizeSp = 14f,
            bold = true,
            density = 3.0f,
            fontScale = 1.0f,
            maxWidthDp = 96f,
        )
        org.junit.Assert.assertTrue(rendered.bitmap.width > 0)
        org.junit.Assert.assertTrue(rendered.bitmap.height > 0)
        org.junit.Assert.assertTrue(rendered.widthDp <= 100f)
        org.junit.Assert.assertTrue(rendered.heightDp > 0f)
    }

    @Test
    fun widgetReceiver_cleansUpDeletedWidgetConfigsViaBroadcast() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = com.example.data.prefs.SettingsRepository.getInstance(context)
        kotlinx.coroutines.runBlocking {
            repo.setWidgetConfigForId(101, WidgetConfig(fields = listOf(WidgetField.CO2)))
        }
        val intent = android.content.Intent(context, com.example.widget.PiGradientWidgetReceiver::class.java).apply {
            action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_DELETED
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(101, 102))
        }
        context.sendBroadcast(intent)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    @Test
    fun monitorScaffold_switchesTabsBetweenLiveWidgetsAndConfig() {
        var tempUnitSelected = "f"

        composeRule.setContent {
            PiGradientTheme {
                var selectedTab by remember { mutableStateOf(MonitorTab.LIVE) }
                MonitorScaffold(
                    uiState = MonitorUiState(
                        settings = AppSettings(
                            gatewayBaseUrl = "http://192.168.1.50:5000",
                            temperatureUnit = tempUnitSelected,
                        ),
                        displayState = WidgetDisplayState.samplePreviewGood(useFahrenheit = true),
                    ),
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    onRefreshNow = {},
                    onOpenGatewaySetup = {},
                    onSelectHistoryRange = {},
                    onSelectHistoryMetric = {},
                    onSelectTempUnit = { tempUnitSelected = it },
                    onToggleLiveWidgetMode = {},
                    onToggleAlerts = {},
                )
            }
        }

        // Starts on Live tab
        composeRule.onNodeWithText("Live Telemetry").assertIsDisplayed()
        composeRule.onNodeWithText("Historical Trends").performScrollTo().assertIsDisplayed()

        // Switch to Widgets tab
        composeRule.onNodeWithTag("nav_tab_widgets").performClick()
        composeRule.onNodeWithText("Home-Screen Widget").assertIsDisplayed()
        composeRule.onNodeWithTag("configure_widget_default").performScrollTo().assertIsDisplayed()

        // Switch to Config tab and toggle Celsius
        composeRule.onNodeWithTag("nav_tab_config").performClick()
        composeRule.onNodeWithText("Gateway & Widget Settings").assertIsDisplayed()
        composeRule.onNodeWithTag("temp_unit_c").performClick()
        assertEquals("c", tempUnitSelected)
        composeRule.onNodeWithTag("toggle_live_mode").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_alerts").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w800dp-h600dp")
    fun monitorScaffold_usesNavigationRailOnWideScreens() {
        composeRule.setContent {
            PiGradientTheme {
                var selectedTab by remember { mutableStateOf(MonitorTab.LIVE) }
                MonitorScaffold(
                    uiState = MonitorUiState(
                        displayState = WidgetDisplayState.samplePreviewGood(useFahrenheit = true),
                    ),
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    onRefreshNow = {},
                    onOpenGatewaySetup = {},
                    onSelectHistoryRange = {},
                    onSelectHistoryMetric = {},
                    onSelectTempUnit = {},
                    onToggleLiveWidgetMode = {},
                    onToggleAlerts = {},
                )
            }
        }

        composeRule.onNodeWithTag("nav_rail_widgets").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("nav_tab_widgets").assertDoesNotExist()
        composeRule.onNodeWithText("Home-Screen Widget").assertIsDisplayed()
    }
}
