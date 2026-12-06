package com.countdown.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.countdown.app.R
import com.countdown.app.model.CountdownTimer
import com.countdown.app.model.TimeFormat
import com.countdown.app.model.TimeMath
import com.countdown.app.ui.MainActivity

object Notifications {
    private const val CH_PERIODIC = "periodic"
    private const val CH_FINISH = "finish"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_PERIODIC, "Countdown updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Periodic reminders showing the time remaining"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_FINISH, "Countdown finished", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shown when a countdown reaches zero"
            }
        )
    }

    fun postPeriodic(ctx: Context, t: CountdownTimer, now: Long) {
        val b = TimeMath.breakdown(t, now)
        post(ctx, t, CH_PERIODIC, t.name, "Time remaining: ${TimeFormat.compact(b, t.displayMode)}")
    }

    fun postFinished(ctx: Context, t: CountdownTimer) {
        post(ctx, t, CH_FINISH, "${t.name} — finished", "Your countdown has ended.")
    }

    @SuppressLint("MissingPermission")
    private fun post(ctx: Context, t: CountdownTimer, channel: String, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return

        val open = PendingIntent.getActivity(
            ctx, t.id,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (t.description.isNotBlank()) "$text\n${t.description}" else text
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setColor(t.color)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        try {
            // One notification id per timer: a newer one replaces the older one (no duplicates).
            NotificationManagerCompat.from(ctx).notify(t.id, n)
        } catch (ignored: SecurityException) { }
    }
}
