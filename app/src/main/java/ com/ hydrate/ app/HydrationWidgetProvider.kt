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

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_ADD_WATER) {
            addWaterAndSyncAll(context, 250)
        }
    }

    companion object {
        const val ACTION_ADD_WATER = "com.hydrate.app.WIDGET_ADD_WATER"
        private const val PREFS_NAME = "daily_hydrate_prefs"
        private const val GOAL_ML = 3000

        fun getDrunkMl(context: Context): Int {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            if (prefs.getString("last_date", "") != today) {
                prefs.edit().putString("last_date", today).putInt("drunk_ml", 0).apply()
                return 0
            }
            return prefs.getInt("drunk_ml", 0)
        }

        fun addWaterAndSyncAll(context: Context, addMl: Int) {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val updated = (getDrunkMl(context) + addMl).coerceAtMost(GOAL_ML * 2)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("last_date", today)
                .putInt("drunk_ml", updated)
                .apply()
            refreshAllWidgets(context)
        }

        fun refreshAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            mgr.getAppWidgetIds(ComponentName(context, HydrationWidgetProvider::class.java)).forEach {
                updateWidget(context, mgr, it)
            }
            mgr.getAppWidgetIds(ComponentName(context, HydrationBarWidgetProvider::class.java)).forEach {
                HydrationBarWidgetProvider.updateWidget(context, mgr, it)
            }
            mgr.getAppWidgetIds(ComponentName(context, HydrationStatusWidgetProvider::class.java)).forEach {
                HydrationStatusWidgetProvider.updateWidget(context, mgr, it)
            }
        }

        fun createAddPendingIntent(context: Context, reqCode: Int): PendingIntent {
            val i = Intent(context, HydrationWidgetProvider::class.java).apply {
                action = ACTION_ADD_WATER
            }
            return PendingIntent.getBroadcast(
                context, reqCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun createOpenAppPendingIntent(context: Context, reqCode: Int): PendingIntent {
            val i = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context, reqCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val ml = getDrunkMl(context)
            val pct = ((ml * 100) / GOAL_ML).coerceIn(0, 100)
            val hrs = (ml / 250).coerceIn(0, 12)

            val views = RemoteViews(context.packageName, R.layout.widget_daily_hydrate).apply {
                setTextViewText(R.id.widgetHoursText, "$hrs/12 hrs")
                setTextViewText(R.id.widgetPercentText, "$pct%")
                setTextViewText(R.id.widgetMlText, "$ml / $GOAL_ML ml")
                setOnClickPendingIntent(R.id.widgetLogBtn, createAddPendingIntent(context, 1))
                setOnClickPendingIntent(R.id.widgetRoot, createOpenAppPendingIntent(context, 10))
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }
}
