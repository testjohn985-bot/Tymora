package com.cadence.tasks.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

open class BaseTymoraWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        TymoraWidgetUpdater.updateAllWidgetsAsync(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { id ->
            WidgetPreferences.removeConfig(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == TymoraWidgetUpdater.ACTION_REFRESH_WIDGETS ||
            intent.action == Intent.ACTION_TIME_CHANGED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED ||
            intent.action == Intent.ACTION_DATE_CHANGED
        ) {
            TymoraWidgetUpdater.updateAllWidgetsAsync(context)
        }
    }
}

class TymoraSmallWidgetProvider : BaseTymoraWidgetProvider()

class TymoraMediumWidgetProvider : BaseTymoraWidgetProvider()

class TymoraLargeWidgetProvider : BaseTymoraWidgetProvider()
