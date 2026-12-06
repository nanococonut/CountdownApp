package com.countdown.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.countdown.app.data.TimerRepository
import com.countdown.app.widget.WidgetUpdater

/** Restores alarms and widgets after reboot, app update, clock/time-zone change or exact-alarm permission change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        TimerRepository.init(ctx)
        NotificationScheduler.syncAll(ctx)
        WidgetUpdater.updateAll(ctx)
    }
}
