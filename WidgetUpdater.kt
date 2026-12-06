package com.countdown.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.countdown.app.R
import com.countdown.app.data.TimerRepository
import com.countdown.app.model.TimeFormat
import com.countdown.app.model.TimeMath
import com.countdown.app.ui.MainActivity

object WidgetUpdater {

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, CountdownWidgetProvider::class.java))
        for (id in ids) update(ctx, mgr, id)
        WidgetScheduler.schedule(ctx)
    }

    fun update(ctx: Context, mgr: AppWidgetManager, widgetId: Int) {
        try {
            mgr.updateAppWidget(widgetId, build(ctx, widgetId))
        } catch (ignored: Exception) { /* never crash because of a launcher hiccup */ }
    }

    private fun build(ctx: Context, widgetId: Int): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_countdown)
        val cfg = WidgetStore.get(ctx, widgetId)
        val timer = cfg?.let { TimerRepository.get(it.timerId) }

        if (cfg == null || timer == null) {
            rv.setTextViewText(R.id.w_name, ctx.getString(R.string.widget_missing))
            rv.setTextViewText(R.id.w_main, "—")
            rv.setTextViewText(R.id.w_sub, ctx.getString(R.string.widget_tap_to_choose))
            rv.setOnClickPendingIntent(R.id.w_root, configureIntent(ctx, widgetId))
            return rv
        }

        val now = System.currentTimeMillis()
        val b = TimeMath.breakdown(timer, now)
        val finished = timer.isFinished(now)

        rv.setTextViewText(R.id.w_name, timer.name)
        rv.setTextViewText(R.id.w_main, if (finished) "Finished" else TimeFormat.headline(b, timer.displayMode))
        rv.setTextViewText(
            R.id.w_sub,
            when {
                finished -> "Countdown ended"
                timer.paused -> "Paused · ${TimeFormat.hm(b)}"
                else -> TimeFormat.hm(b)
            }
        )

        val bg: Int? = when (cfg.style) {
            WidgetStyle.SYSTEM -> null
            WidgetStyle.TIMER -> timer.color
            else -> cfg.style.bg
        }
        if (bg != null) {
            val solid = bg or 0xFF000000.toInt()
            val light = ColorUtils.calculateLuminance(solid) > 0.55
            val main = if (light) 0xFF1D1D1B.toInt() else 0xFFFFFFFF.toInt()
            val secondary = (main and 0x00FFFFFF) or 0xB3000000.toInt()
            rv.setInt(R.id.w_bg, "setColorFilter", solid)
            rv.setTextColor(R.id.w_main, main)
            rv.setTextColor(R.id.w_name, secondary)
            rv.setTextColor(R.id.w_sub, secondary)
        }
        rv.setInt(R.id.w_bg, "setImageAlpha", cfg.opacity * 255 / 100)

        val open = PendingIntent.getActivity(
            ctx, widgetId,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        rv.setOnClickPendingIntent(R.id.w_root, open)
        return rv
    }

    private fun configureIntent(ctx: Context, widgetId: Int): PendingIntent {
        val i = Intent(ctx, WidgetConfigActivity::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        return PendingIntent.getActivity(ctx, widgetId, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

}
