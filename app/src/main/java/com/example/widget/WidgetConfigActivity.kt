package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.prefs.SettingsRepository
import com.example.domain.EnvironmentAnalytics
import com.example.domain.WidgetBackgroundStyle
import com.example.domain.WidgetConfig
import com.example.domain.WidgetContrastMode
import com.example.domain.WidgetDisplayState
import com.example.domain.WidgetSizeTier
import com.example.ui.monitor.WidgetConfiguratorPanel
import com.example.ui.monitor.WidgetPreviewByTier
import com.example.ui.monitor.WidgetPreviewStageBox
import com.example.ui.theme.PiAccentBlue
import com.example.ui.theme.PiBackground
import com.example.ui.theme.PiBorderStrong
import com.example.ui.theme.PiBorderSubtle
import com.example.ui.theme.PiElevatedSurface
import com.example.ui.theme.PiGradientTheme
import com.example.ui.theme.PiPrimaryBlue
import com.example.ui.theme.PiTextPrimary
import com.example.ui.theme.PiTextPureWhite
import com.example.ui.theme.PiTextSecondary
import com.example.ui.theme.piFilterChipBorder
import com.example.ui.theme.piFilterChipColors
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(Activity.RESULT_CANCELED)

        val repo = SettingsRepository.getInstance(applicationContext)
        val initialSize = detectWidgetSize(appWidgetId)
        val placedIds = runCatching {
            AppWidgetManager.getInstance(this)
                ?.getAppWidgetIds(ComponentName(this, PiGradientWidgetReceiver::class.java))
                ?.toList()
                .orEmpty()
        }.getOrDefault(emptyList())

        setContent {
            PiGradientTheme {
                WidgetConfigScreen(
                    appWidgetId = appWidgetId,
                    initialSize = initialSize,
                    placedIds = placedIds,
                    repo = repo,
                    onCancel = { finish() },
                    onSave = {
                        val resultIntent = Intent().apply {
                            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            }
                        }
                        setResult(Activity.RESULT_OK, resultIntent)
                        finish()
                    },
                )
            }
        }
    }

    private fun detectWidgetSize(widgetId: Int): WidgetSizeTier {
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return WidgetSizeTier.DETAILED_4X2
        val opts = runCatching {
            AppWidgetManager.getInstance(this)?.getAppWidgetOptions(widgetId)
        }.getOrNull() ?: return WidgetSizeTier.DETAILED_4X2
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WidgetSizeTier.WIDTH_STANDARD_DP)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, WidgetSizeTier.HEIGHT_DETAILED_DP)
        return WidgetSizeTier.fromDimensions(minW, minH)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WidgetConfigScreen(
    appWidgetId: Int,
    initialSize: WidgetSizeTier,
    placedIds: List<Int>,
    repo: SettingsRepository,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var draftConfig by remember { mutableStateOf(WidgetConfig()) }
    var selectedSize by remember { mutableStateOf(initialSize) }
    var previewLightWallpaper by remember { mutableStateOf(false) }
    var previewState by remember { mutableStateOf(WidgetDisplayState.samplePreviewGood(useFahrenheit = true)) }

    val isInstance = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID

    LaunchedEffect(appWidgetId) {
        val settings = repo.getSettings()
        val cached = repo.getLastValidLive()
        draftConfig = if (isInstance) {
            repo.getWidgetConfigForId(appWidgetId)
        } else {
            settings.widgetConfig
        }
        previewState = if (cached != null) {
            EnvironmentAnalytics.fromLivePayload(cached, useFahrenheit = settings.useFahrenheit)
        } else {
            WidgetDisplayState.samplePreviewGood(useFahrenheit = settings.useFahrenheit)
        }
        loaded = true
    }

    val isLightStage = when {
        draftConfig.backgroundStyle == WidgetBackgroundStyle.SOLID -> false
        draftConfig.contrastMode == WidgetContrastMode.DARK_TEXT -> true
        draftConfig.contrastMode == WidgetContrastMode.LIGHT_TEXT -> false
        else -> previewLightWallpaper
    }

    Scaffold(
        containerColor = PiBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PiElevatedSurface),
                title = {
                    Text(
                        text = if (isInstance) "Configure Widget" else "Default Widget Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = PiTextPureWhite,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel, enabled = !isSaving) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cancel configuration",
                            tint = PiTextPrimary,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WidgetSizeTier.entries.forEach { size ->
                        val selected = selectedSize == size
                        FilterChip(
                            selected = selected,
                            onClick = { selectedSize = size },
                            label = { Text(size.label, style = MaterialTheme.typography.labelSmall) },
                            colors = piFilterChipColors(),
                            border = piFilterChipBorder(selected = selected),
                        )
                    }
                }

                AnimatedVisibility(visible = draftConfig.backgroundStyle != WidgetBackgroundStyle.SOLID) {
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
                            colors = piFilterChipColors(),
                            border = piFilterChipBorder(selected = !previewLightWallpaper),
                        )
                        FilterChip(
                            selected = previewLightWallpaper,
                            onClick = { previewLightWallpaper = true },
                            label = { Text("Bright", style = MaterialTheme.typography.labelSmall) },
                            colors = piFilterChipColors(),
                            border = piFilterChipBorder(selected = previewLightWallpaper),
                        )
                    }
                }

                WidgetPreviewStageBox(
                    style = draftConfig.backgroundStyle,
                    lightWallpaper = isLightStage,
                ) {
                    WidgetPreviewByTier(
                        tier = selectedSize,
                        state = previewState,
                        config = draftConfig,
                        onRefreshClick = {},
                        wallpaperIsLight = isLightStage,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PiElevatedSurface,
                    border = BorderStroke(1.dp, PiBorderSubtle),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = if (isInstance) {
                                "Settings apply only to this widget instance (1×1 shows your 1st field; 2×1 shows the first 2)."
                            } else {
                                "Default template applied when adding new widgets to your home screen."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = PiTextSecondary,
                        )
                        if (loaded) {
                            WidgetConfiguratorPanel(
                                config = draftConfig,
                                onConfigChange = { draftConfig = it },
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = PiAccentBlue)
                            }
                        }
                    }
                }

                if (placedIds.size > 1 || (!isInstance && placedIds.isNotEmpty())) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isSaving = true
                                repo.setWidgetConfig(draftConfig)
                                placedIds.forEach { id -> repo.setWidgetConfigForId(id, draftConfig) }
                                WidgetSyncManager.pushConfigToAllWidgets(context.applicationContext, draftConfig)
                                isSaving = false
                                onSave()
                            }
                        },
                        enabled = loaded && !isSaving,
                        border = BorderStroke(1.dp, PiBorderStrong),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("apply_all_widgets_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = PiAccentBlue,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Apply to All Placed Widgets (${placedIds.size})",
                            color = PiTextPrimary,
                        )
                    }
                }

                Button(
                    onClick = {
                        scope.launch {
                            isSaving = true
                            if (isInstance) {
                                repo.setWidgetConfigForId(appWidgetId, draftConfig)
                                WidgetSyncManager.pushConfigForWidget(
                                    context = context.applicationContext,
                                    appWidgetId = appWidgetId,
                                    config = draftConfig,
                                )
                            } else {
                                repo.setWidgetConfig(draftConfig)
                            }
                            isSaving = false
                            onSave()
                        }
                    },
                    enabled = loaded && !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PiPrimaryBlue,
                        contentColor = PiTextPureWhite,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_widget_config_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = PiTextPureWhite,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving…", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isInstance) "Apply to This Widget" else "Save Default Settings",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
