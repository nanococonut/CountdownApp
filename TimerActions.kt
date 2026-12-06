package com.countdown.app.data

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.countdown.app.model.CountdownTimer
import com.countdown.app.model.DurationSpec
import com.countdown.app.model.MIN_NOTIFY_INTERVAL_MS
import com.countdown.app.model.TimeMath
import com.countdown.app.model.TimerForm
import com.countdown.app.notify.NotificationScheduler
import com.countdown.app.widget.WidgetUpdater

/** Re-syncs everything that depends on timer state (alarms + widgets). */
object AppSync {
    fun afterChange(ctx: Context) {
        val app = ctx.applicationContext
        NotificationScheduler.syncAll(app)
        WidgetUpdater.updateAll(app)
    }
}

/** All user-facing timer operations. Each returns an error message, or null on success. */
object TimerActions {

    private fun validate(f: TimerForm): String? {
        if (f.notifyEnabled && f.notifyIntervalMillis < MIN_NOTIFY_INTERVAL_MS)
            return "Notification interval must be at least 5 minutes."
        return null
    }

    fun create(ctx: Context, f: TimerForm): String? {
        validate(f)?.let { return it }
        if (f.spec.isZero) return "Enter a duration greater than zero."
        val now = System.currentTimeMillis()
        val target = try { TimeMath.shift(now, f.spec, +1) } catch (e: IllegalArgumentException) { return e.message }
        if (target <= now) return "Enter a duration greater than zero."
        TimerRepository.add(
            CountdownTimer(
                id = TimerRepository.nextId(),
                name = f.name.trim().ifEmpty { "Countdown" },
                description = f.description.trim(),
                createdAt = now, initial = f.spec, targetMillis = target,
                displayMode = f.displayMode, color = f.color,
                notifyEnabled = f.notifyEnabled, notifyIntervalMillis = f.notifyIntervalMillis,
                notifyAnchor = now, notifyOnFinish = f.notifyOnFinish
            )
        )
        AppSync.afterChange(ctx)
        return null
    }

    fun edit(ctx: Context, id: Int, f: TimerForm): String? {
        validate(f)?.let { return it }
        val now = System.currentTimeMillis()
        TimerRepository.update(id) { t ->
            val notifChanged = t.notifyEnabled != f.notifyEnabled || t.notifyIntervalMillis != f.notifyIntervalMillis
            t.copy(
                name = f.name.trim().ifEmpty { "Countdown" }, description = f.description.trim(),
                displayMode = f.displayMode, color = f.color,
                notifyEnabled = f.notifyEnabled, notifyIntervalMillis = f.notifyIntervalMillis,
                notifyOnFinish = f.notifyOnFinish,
                notifyAnchor = if (notifChanged) now else t.notifyAnchor,
                lastNotifiedAt = if (notifChanged) 0L else t.lastNotifiedAt
            )
        } ?: return "This timer no longer exists."
        AppSync.afterChange(ctx)
        return null
    }

    fun delete(ctx: Context, id: Int) {
        NotificationScheduler.cancel(ctx, id)
        NotificationManagerCompat.from(ctx).cancel(id)
        TimerRepository.remove(id)
        AppSync.afterChange(ctx)
    }

    fun pauseResume(ctx: Context, id: Int) {
        val now = System.currentTimeMillis()
        TimerRepository.update(id) { if (it.paused) it.withResume(now) else it.withPause(now) }
        AppSync.afterChange(ctx)
    }

    fun reset(ctx: Context, id: Int): String? {
        val now = System.currentTimeMillis()
        try {
            TimerRepository.update(id) { it.withReset(now) } ?: return "This timer no longer exists."
        } catch (e: IllegalArgumentException) {
            return e.message
        }
        NotificationManagerCompat.from(ctx).cancel(id)
        AppSync.afterChange(ctx)
        return null
    }

    fun adjust(ctx: Context, id: Int, spec: DurationSpec, sign: Int): String? {
        if (spec.isZero) return "Enter an amount greater than zero."
        val now = System.currentTimeMillis()
        try {
            TimerRepository.update(id) { it.withAdjustment(spec, sign, now) } ?: return "This timer no longer exists."
        } catch (e: IllegalArgumentException) {
            return e.message
        }
        AppSync.afterChange(ctx)
        return null
    }
}
