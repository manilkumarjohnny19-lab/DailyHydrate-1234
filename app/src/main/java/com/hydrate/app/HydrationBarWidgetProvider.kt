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

class HydrationBarWidgetProvider : AppWidgetProvider() {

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
        if (intent.action == ACTION_BAR_DRINK_250) {
            val prefs = context.getSharedPreferences(
                HydrationWidgetProvider.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val lastDate = prefs.getString(HydrationWidgetProvider.KEY_LAST_DATE, "")
            val currentMl = if (lastDate == today) {
                prefs.getInt(HydrationWidgetProvider.KEY_DRUNK_ML, 0)
            } else {
                0
            }
            val nextMl = (currentMl + 250).coerceAtMost(HydrationWidgetProvider.MAX_ML)

            prefs.edit()
                .putInt(HydrationWidgetProvider.KEY_DRUNK_ML, nextMl)
                .putString(HydrationWidgetProvider.KEY_LAST_DATE, today)
                .apply()

            updateAllWidgets(context)
            HydrationWidgetProvider.updateAllWidgets(context)
            context.sendBroadcast(
                Intent(HydrationWidgetProvider.ACTION_HYDRATION_UPDATED)
                    .setPackage(context.packageName)
            )
        }
    }

    companion object {
        private const val ACTION_BAR_DRINK_250 = "com.hydrate.app.ACTION_BAR_DRINK_250"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, HydrationBarWidgetProvider::class.java)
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
            val ml = HydrationWidgetProvider.getTodayMl(context)
            val formattedMl = NumberFormat.getNumberInstance(Locale.US).format(ml)
            val views = RemoteViews(context.packageName, R.layout.widget_hydrate_bar)

            views.setTextViewText(R.id.widget_bar_ml_text, "$formattedMl / 3,000 ml")
            views.setProgressBar(
                R.id.widget_bar_progress,
                HydrationWidgetProvider.GOAL_ML,
                ml.coerceAtMost(HydrationWidgetProvider.GOAL_ML),
                false
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                201,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_bar_root, openPending)

            val drinkIntent = Intent(context, HydrationBarWidgetProvider::class.java).apply {
                action = ACTION_BAR_DRINK_250
            }
            val drinkPending = PendingIntent.getBroadcast(
                context,
                202,
                drinkIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_bar_drink_btn, drinkPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
