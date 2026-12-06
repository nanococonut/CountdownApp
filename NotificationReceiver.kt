package com.countdown.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.countdown.app.data.TimerRepository
import com.countdown.app.widget.WidgetUpdater

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        TimerRepository.init(ctx)
        val id = intent.getIntExtra(NotificationScheduler.EXTRA_ID, -1)
        val trigger = intent.getLongExtra(NotificationScheduler.EXTRA_TRIGGER, 0L)
        val t = TimerRepository.get(id) ?: return
        if (t.paused) return
        val now = System.currentTimeMillis()

        if (now >= t.targetMillis - 1_500L) {
            // Finish event
            if (t.notifyOnFinish && !t.finishedNotified) {
                Notifications.postFinished(ctx, t)
                TimerRepository.update(id) { it.copy(finishedNotified = true) }
            }
        } else if (t.notifyEnabled && trigger > t.lastNotifiedAt) {
            // Periodic event; lastNotifiedAt guards against duplicates
            Notifications.postPeriodic(ctx, t, now)
            TimerRepository.update(id) { it.copy(lastNotifiedAt = trigger) }
        }

        TimerRepository.get(id)?.let { NotificationScheduler.schedule(ctx, it) }
        WidgetUpdater.updateAll(ctx)
    }
}
