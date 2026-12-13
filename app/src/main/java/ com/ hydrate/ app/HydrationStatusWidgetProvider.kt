package com.hydrate.app

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class HydrationStatusWidgetProvider : AppWidgetProvider() {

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

            val views = RemoteViews(context.packageName, R.layout.widget_hydrate_3d).apply {
                setTextViewText(R.id.widget3dPercentText, "$pct%")
                setOnClickPendingIntent(R.id.widget3dAddBtn, HydrationWidgetProvider.createAddPendingIntent(context, 3))
                setOnClickPendingIntent(R.id.widget3dRoot, HydrationWidgetProvider.createOpenAppPendingIntent(context, 30))
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }
}
