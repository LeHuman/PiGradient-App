package com.example.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.CancellationException

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[PiGradientWidget.KEY_IS_REFRESHING] = true
            prefs[PiGradientWidget.KEY_REVISION] = (prefs[PiGradientWidget.KEY_REVISION] ?: 0) + 1
        }
        PiGradientWidget().update(context, glanceId)

        var syncSucceeded = false
        try {
            WidgetSyncManager.syncNow(context)
            syncSucceeded = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Ensure refresh indicator never stays stuck true on failure.
        } finally {
            if (!syncSucceeded) {
                updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[PiGradientWidget.KEY_IS_REFRESHING] = false
                    prefs[PiGradientWidget.KEY_REVISION] = (prefs[PiGradientWidget.KEY_REVISION] ?: 0) + 1
                }
                PiGradientWidget().update(context, glanceId)
            }
        }
    }
}
