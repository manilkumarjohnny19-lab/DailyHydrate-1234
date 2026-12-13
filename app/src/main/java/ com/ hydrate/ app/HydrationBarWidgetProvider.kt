package com.hydrate.app

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class HydrationBarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    companion object {
        private const val GOAL_ML = 3000

        fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val ml = HydrationWidgetProvider.getDrunkMl(context)
            val pct = ((ml * 100) / GOAL_ML).coerceIn(0, 100)

            val views = RemoteViews(context.packageName, R.layout.widget_hydrate_bar).apply {
                setTextViewText(R.id.widgetBarPercentText, "$pct%")
                setTextViewText(R.id.widgetBarMlText, "$ml / $GOAL_ML ml")
                setOnClickPendingIntent(R.id.widgetBarAddBtn, HydrationWidgetProvider.createAddPendingIntent(context, 2))
                setOnClickPendingIntent(R.id.widgetBarRoot, HydrationWidgetProvider.createOpenAppPendingIntent(context, 20))
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }
}
