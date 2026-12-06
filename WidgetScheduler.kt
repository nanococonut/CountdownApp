package com.countdown.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.countdown.app.data.TimerRepository

/**
 * Keeps widgets fresh with ONE non-waking inexact alarm (battery friendly).
 * It only runs while at least one widget shows a running timer, and always includes the finish moment.
 */
object WidgetScheduler {
    const val ACTION_TICK = "com.countdown.app.WIDGET_TICK"

    private fun pendingIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, CountdownWidgetProvider::class.java).setAction(ACTION_TICK)
        return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun cancel(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pendingIntent(ctx))
    }

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val ids = AppWidgetManager.getInstance(ctx)
            .getAppWidgetIds(ComponentName(ctx, CountdownWidgetProvider::class.java))
        val now = System.currentTimeMillis()
        var delay = Long.MAX_VALUE

        for (id in ids) {
            val cfg = WidgetStore.get(ctx, id) ?: continue
            val t = TimerRepository.get(cfg.timerId) ?: continue
            if (t.paused || t.targetMillis <= now) continue
            val ms = cfg.intervalMinutes * 60_000L
            delay = minOf(delay, ms - (now % ms), t.targetMillis - now + 500L)
        }

        if (delay == Long.MAX_VALUE) {
            cancel(ctx)
            return
        }
        am.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + maxOf(delay, 1_000L),
            pendingIntent(ctx)
        )
    }
}
