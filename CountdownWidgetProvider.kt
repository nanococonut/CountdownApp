package com.countdown.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.countdown.app.data.TimerRepository

class CountdownWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        TimerRepository.init(context)
        appWidgetIds.forEach { WidgetUpdater.update(context, manager, it) }
        WidgetScheduler.schedule(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        TimerRepository.init(context)
        WidgetUpdater.update(context, manager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetStore.remove(context, it) }
        WidgetScheduler.schedule(context)
    }

    override fun onDisabled(context: Context) {
        WidgetScheduler.cancel(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetScheduler.ACTION_TICK) {
            TimerRepository.init(context)
            WidgetUpdater.updateAll(context)
        } else {
            super.onReceive(context, intent)
        }
    }
}
