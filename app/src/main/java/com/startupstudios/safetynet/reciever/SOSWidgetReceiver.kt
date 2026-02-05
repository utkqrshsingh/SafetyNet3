package com.startupstudios.safetynet.receiver

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.startupstudios.safetynet.R
import com.startupstudios.safetynet.ui.sos.QuickSOSActivity

/**
 * Widget provider for the home screen SOS button.
 * Allows users to trigger SOS directly from home screen.
 */
class SOSWidgetReceiver : AppWidgetProvider() {

    companion object {
        const val ACTION_SOS_WIDGET_CLICK = "com.startupstudios.safetynet.action.SOS_WIDGET_CLICK"
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        if (intent.action == ACTION_SOS_WIDGET_CLICK) {
            // Launch Quick SOS Activity
            val sosIntent = Intent(context, QuickSOSActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            context.startActivity(sosIntent)
        }
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_sos)

        // Set click listener for the SOS button
        val intent = Intent(context, SOSWidgetReceiver::class.java).apply {
            action = ACTION_SOS_WIDGET_CLICK
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        views.setOnClickPendingIntent(R.id.btn_widget_sos, pendingIntent)

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    override fun onEnabled(context: Context) {
        // Widget added to home screen
    }

    override fun onDisabled(context: Context) {
        // Last widget removed from home screen
    }
}