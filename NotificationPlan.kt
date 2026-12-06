package com.countdown.app.model

/** Pure scheduling math (no Android classes) so it can be unit-tested on the JVM. */
object NotificationPlan {
    /** The next moment (epoch ms) something must be notified for [t], or null if nothing is pending. */
    fun nextTrigger(t: CountdownTimer, now: Long): Long? {
        if (t.paused) return null
        var best: Long? = null
        if (t.notifyOnFinish && !t.finishedNotified) {
            best = if (t.targetMillis > now) t.targetMillis else now + 2_000L
        }
        val iv = t.notifyIntervalMillis
        if (t.notifyEnabled && iv >= MIN_NOTIFY_INTERVAL_MS) {
            val from = maxOf(now, t.lastNotifiedAt)
            val k = maxOf(1L, Math.floorDiv(from - t.notifyAnchor, iv) + 1L)
            val trig = t.notifyAnchor + k * iv
            if (trig < t.targetMillis && (best == null || trig < best)) best = trig
        }
        return best
    }
}
