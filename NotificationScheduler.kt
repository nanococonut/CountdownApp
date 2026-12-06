package com.countdown.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.countdown.app.data.TimerRepository
import com.countdown.app.model.CountdownTimer
import com.countdown.app.model.NotificationPlan

/**
 * One alarm per timer, always pointing at the NEXT event (periodic reminder or finish).
 * When it fires, NotificationReceiver posts the notification and schedules the following one.
 * AlarmManager survives app/process death; BootReceiver restores alarms after a reboot.
 */
object NotificationScheduler {
    const val ACTION = "com.countdown.app.NOTIFY"
    const val EXTRA_ID = "timer_id"
    const val EXTRA_TRIGGER = "trigger_at"

    fun nextTrigger(t: CountdownTimer, now: Long): Long? = NotificationPlan.nextTrigger(t, now)

    fun syncAll(ctx: Context) {
        TimerRepository.timers.value.forEach { schedule(ctx, it) }
    }

    fun schedule(ctx: Context, t: CountdownTimer) {
        val trig = nextTrigger(t, System.currentTimeMillis())
        if (trig == null) {
            cancel(ctx, t.id)
            return
        }
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(ctx, t.id, trig, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trig, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trig, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trig, pi)
        }
    }

    fun cancel(ctx: Context, id: Int) {
        val pi = pendingIntent(ctx, id, 0L, PendingIntent.FLAG_NO_CREATE) ?: return
        ctx.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }

    fun canScheduleExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun pendingIntent(ctx: Context, id: Int, trigger: Long, flag: Int): PendingIntent? {
        val i = Intent(ctx, NotificationReceiver::class.java)
            .setAction(ACTION)
            .setData(Uri.parse("countdown://timer/$id"))
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_TRIGGER, trigger)
        return PendingIntent.getBroadcast(ctx, id, i, flag or PendingIntent.FLAG_IMMUTABLE)
    }
}
