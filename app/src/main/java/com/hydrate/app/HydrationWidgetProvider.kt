package com.hydrate.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.NumberFormat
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
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_DRINK_250) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val lastDate = prefs.getString(KEY_LAST_DATE, "")
            val currentMl = if (lastDate == today) prefs.getInt(KEY_DRUNK_ML, 0) else 0
            val nextMl = (currentMl + 250).coerceAtMost(MAX_ML)

            prefs.edit()
                .putInt(KEY_DRUNK_ML, nextMl)
                .putString(KEY_LAST_DATE, today)
                .apply()

            updateAllWidgets(context)
            HydrationBarWidgetProvider.updateAllWidgets(context)
            context.sendBroadcast(Intent(ACTION_HYDRATION_UPDATED).setPackage(context.packageName))
        }
    }

    companion object {
        const val PREFS_NAME = "daily_hydrate_prefs"
        const val KEY_DRUNK_ML = "drunk_ml"
        const val KEY_LAST_DATE = "last_date"
        const val GOAL_ML = 3000
        const val MAX_ML = 6000
        const val ACTION_DRINK_250 = "com.hydrate.app.ACTION_WIDGET_DRINK_250"
        const val ACTION_HYDRATION_UPDATED = "com.hydrate.app.HYDRATION_UPDATED"

        fun getTodayMl(context: Context): Int {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val lastDate = prefs.getString(KEY_LAST_DATE, "")
            return if (lastDate == today) prefs.getInt(KEY_DRUNK_ML, 0) else 0
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, HydrationWidgetProvider::class.java)
            )
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val ml = getTodayMl(context)
            val formattedMl = NumberFormat.getNumberInstance(Locale.US).format(ml)
            val views = RemoteViews(context.packageName, R.layout.widget_hydrate_3d)

            views.setTextViewText(R.id.widget_ml_text, "$formattedMl ml")
            views.setTextViewText(R.id.widget_goal_text, "of 3,000 ml")

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                101,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            val drinkIntent = Intent(context, HydrationWidgetProvider::class.java).apply {
                action = ACTION_DRINK_250
            }
            val drinkPending = PendingIntent.getBroadcast(
                context,
                102,
                drinkIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_drink_btn, drinkPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
