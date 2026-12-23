package com.example.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PiGradientWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = PiGradientWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetSyncManager.enqueuePeriodicSync(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        val appContext = context.applicationContext
        val idsCopy = appWidgetIds.copyOf()
        // GlanceAppWidgetReceiver.onUpdate already claims goAsync(); do not call goAsync() again.
        receiverScope.launch {
            runCatching {
                SettingsRepository.getInstance(appContext).ensureWidgetInstancesInitialized(idsCopy)
            }
        }
        WidgetSyncManager.enqueuePeriodicSync(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val appContext = context.applicationContext
        val idsCopy = appWidgetIds.copyOf()
        // GlanceAppWidgetReceiver.onDeleted already claims goAsync(); do not call goAsync() again.
        receiverScope.launch {
            runCatching {
                SettingsRepository.getInstance(appContext).removeWidgetConfigs(idsCopy)
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
