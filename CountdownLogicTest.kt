package com.countdown.app

import com.countdown.app.model.CountdownTimer
import com.countdown.app.model.DisplayMode
import com.countdown.app.model.DurationSpec
import com.countdown.app.model.NotificationPlan
import com.countdown.app.model.TimeFormat
import com.countdown.app.model.TimeMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownLogicTest {
    private val now = 1_800_000_000_000L // fixed instant
    private val hour = 3_600_000L
    private val day = 86_400_000L

    private fun timer(target: Long, spec: DurationSpec = DurationSpec(days = 1), mode: DisplayMode = DisplayMode.DAYS) =
        CountdownTimer(id = 1, name = "t", createdAt = now, initial = spec, targetMillis = target, displayMode = mode, notifyAnchor = now)

    @Test fun days_are_exact_and_independent() {
        assertEquals(now + 943 * day, TimeMath.shift(now, DurationSpec(days = 943), +1))
        assertEquals(now + 30 * day, TimeMath.shift(now, DurationSpec(days = 30), +1))
    }

    @Test fun fresh_943_day_timer_shows_exactly_943_days() {
        val t = timer(TimeMath.shift(now, DurationSpec(days = 943), +1))
        val b = TimeMath.breakdown(t, now + 37) // a few ms after creation
        assertEquals(943L, b.days); assertEquals(0L, b.years); assertEquals(0L, b.months)
        assertEquals(0L, b.hours + b.minutes + b.seconds)
        assertEquals("943 days", TimeFormat.headline(b, DisplayMode.DAYS))
    }

    @Test fun thirty_days_is_not_one_month() {
        val b = TimeMath.breakdown(timer(now + 30 * day), now)
        assertEquals("30 days", TimeFormat.headline(b, DisplayMode.DAYS))
    }

    @Test fun counts_down_each_second() {
        val t = timer(now + 90_000L)
        val b = TimeMath.breakdown(t, now + 1_000)
        assertEquals(89L, b.minutes * 60 + b.seconds)
    }

    @Test fun finished_has_zero_remaining() {
        val t = timer(now + 1_000)
        assertTrue(t.isFinished(now + 1_000))
        assertEquals(0L, t.remainingMillis(now + 5_000))
    }

    @Test fun pause_and_resume_keep_exact_remaining() {
        val t = timer(now + 10_000)
        val p = t.withPause(now + 3_000)
        assertTrue(p.paused); assertEquals(7_000L, p.pausedRemainingMillis)
        assertEquals(7_000L, p.remainingMillis(now + 999_999)) // frozen
        val r = p.withResume(now + 60_000)
        assertFalse(r.paused); assertEquals(now + 67_000, r.targetMillis)
    }

    @Test fun add_time_while_running_does_not_restart() {
        val t = timer(now + 10_000).withAdjustment(DurationSpec(hours = 1), +1, now + 2_000)
        assertEquals(now + 10_000 + hour, t.targetMillis)
    }

    @Test fun subtract_time_while_paused_stays_paused() {
        val p = timer(now + 10_000).withPause(now + 1_000) // 9s left
        val t = p.withAdjustment(DurationSpec(seconds = 4), -1, now + 50_000)
        assertTrue(t.paused); assertEquals(5_000L, t.pausedRemainingMillis)
    }

    @Test fun subtracting_more_than_remaining_finishes_timer() {
        val t = timer(now + 10_000).withAdjustment(DurationSpec(days = 1), -1, now)
        assertTrue(t.isFinished(now)); assertFalse(t.paused)
    }

    @Test fun adding_time_to_finished_timer_revives_it() {
        val t = timer(now - 5_000).copy(finishedNotified = true).withAdjustment(DurationSpec(hours = 2), +1, now)
        assertEquals(now + 2 * hour, t.targetMillis); assertFalse(t.finishedNotified)
    }

    @Test fun reset_restores_original_duration() {
        val spec = DurationSpec(days = 5)
        val t = timer(now + 1_000, spec).withReset(now + 500)
        assertEquals(now + 500 + 5 * day, t.targetMillis)
    }

    @Test fun huge_values_are_rejected_not_crashing() {
        try { TimeMath.shift(now, DurationSpec(years = 999_999_999), +1); throw AssertionError("expected failure") }
        catch (e: IllegalArgumentException) { /* expected */ }
        try { TimeMath.shift(now, DurationSpec(days = 999_999_999), +1); throw AssertionError("expected failure") }
        catch (e: IllegalArgumentException) { /* expected */ }
    }

    @Test fun calendar_mode_breaks_into_years_months_days() {
        val spec = DurationSpec(years = 2, months = 3, days = 4)
        val t = timer(TimeMath.shift(now, spec, +1), spec, DisplayMode.CALENDAR)
        val b = TimeMath.breakdown(t, now)
        assertEquals(2L, b.years); assertEquals(3L, b.months)
    }

    // ---- notification planning ----
    private fun notifying(target: Long, intervalMs: Long) =
        timer(target).copy(notifyEnabled = true, notifyIntervalMillis = intervalMs, notifyAnchor = 0L, notifyOnFinish = false)

    @Test fun periodic_trigger_is_next_slot_after_now() {
        val t = notifying(100 * hour, hour)
        assertEquals(3 * hour, NotificationPlan.nextTrigger(t, 2 * hour + 30 * 60_000L))
    }

    @Test fun already_notified_slot_is_not_repeated() {
        val t = notifying(100 * hour, hour).copy(lastNotifiedAt = 3 * hour)
        assertEquals(4 * hour, NotificationPlan.nextTrigger(t, 3 * hour))
    }

    @Test fun paused_timer_has_no_trigger() {
        assertNull(NotificationPlan.nextTrigger(notifying(100 * hour, hour).copy(paused = true), 0L))
    }

    @Test fun finish_comes_before_a_later_periodic_slot() {
        val t = notifying(2 * hour + 1_000, hour).copy(notifyOnFinish = true)
        assertEquals(2 * hour, NotificationPlan.nextTrigger(t, hour + 1))      // periodic slot first
        assertEquals(2 * hour + 1_000, NotificationPlan.nextTrigger(t.copy(lastNotifiedAt = 2 * hour), 2 * hour))
    }

    @Test fun nothing_pending_after_finish_notified() {
        val t = notifying(5 * hour, hour).copy(notifyEnabled = false, notifyOnFinish = true, finishedNotified = true)
        assertNull(NotificationPlan.nextTrigger(t, 6 * hour))
    }

    @Test fun missed_finish_fires_soon() {
        val t = notifying(5 * hour, hour).copy(notifyEnabled = false, notifyOnFinish = true)
        assertEquals(6 * hour + 2_000, NotificationPlan.nextTrigger(t, 6 * hour))
    }
}
