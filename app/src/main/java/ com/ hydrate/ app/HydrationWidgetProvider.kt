package com.hydrate.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HydrationWidgetProvider : AppWidgetProvider() {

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
        if (intent.action == ACTION_LOG_WATER) {
            val prefs = context.getSharedPreferences("daily_hydrate_widget", Context.MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val savedDate = prefs.getString("last_date", "")
            val current = if (savedDate == today) prefs.getInt("glasses", 0) else 0
            val next = (current + 1).coerceAtMost(24)
            prefs.edit().putString("last_date", today).putInt("glasses", next).apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, HydrationWidgetProvider::class.java)
            )
            onUpdate(context, manager, ids)
        }
    }

    companion object {
        const val ACTION_LOG_WATER = "com.hydrate.app.ACTION_LOG_WATER"

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = context.getSharedPreferences("daily_hydrate_widget", Context.MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val savedDate = prefs.getString("last_date", "")
            val glasses = if (savedDate == today) prefs.getInt("glasses", 0) else 0
            val ml = glasses * 250
            val pct = ((glasses.toFloat() / 12f) * 100f).toInt().coerceIn(0, 100)

            val views = RemoteViews(context.packageName, R.layout.widget_daily_hydrate)
            views.setTextViewText(R.id.widgetHoursText, "$glasses/12 hrs")
            views.setTextViewText(R.id.widgetPercentText, "$pct%")
            views.setTextViewText(R.id.widgetMlText, "$ml / 3000 ml")

            val logIntent = Intent(context, HydrationWidgetProvider::class.java).apply {
                action = ACTION_LOG_WATER
            }
            val logPending = PendingIntent.getBroadcast(
                context, 0, logIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetLogBtn, logPending)

            val openIntent = Intent(context, MainActivity::class.java)
            val openPending = PendingIntent.getActivity(
                context, 1, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, openPending)

            manager.updateAppWidget(widgetId, views)
        }
    }
}
