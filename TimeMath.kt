package com.countdown.app.model

import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

object TimeMath {
    const val DAY_MS = 86_400_000L
    private const val MAX_YEAR = 9999
    private const val TOO_FAR = "That is too far in the future (the limit is the year 9999)."

    private val zone: ZoneId get() = ZoneId.systemDefault()

    /**
     * Moves [base] by [spec] (sign = +1 or -1).
     * Years and months are calendar based; days, hours, minutes and seconds are exact
     * 24h/60m/60s blocks, so "943 days" is always exactly 943 x 24 h.
     */
    fun shift(base: Long, spec: DurationSpec, sign: Int): Long {
        try {
            val k = sign.toLong()
            var z = Instant.ofEpochMilli(base).atZone(zone)
            if (spec.years != 0L) z = z.plusYears(k * spec.years)
            if (spec.months != 0L) z = z.plusMonths(k * spec.months)
            val exact = Math.addExact(
                Math.addExact(Math.multiplyExact(spec.days, DAY_MS), Math.multiplyExact(spec.hours, 3_600_000L)),
                Math.addExact(Math.multiplyExact(spec.minutes, 60_000L), Math.multiplyExact(spec.seconds, 1_000L))
            )
            val result = Math.addExact(z.toInstant().toEpochMilli(), Math.multiplyExact(k, exact))
            if (Instant.ofEpochMilli(result).atZone(zone).year > MAX_YEAR) throw IllegalArgumentException(TOO_FAR)
            return result
        } catch (e: ArithmeticException) {
            throw IllegalArgumentException(TOO_FAR)
        } catch (e: DateTimeException) {
            throw IllegalArgumentException(TOO_FAR)
        }
    }

    /** Remaining time, rounded UP to whole seconds so a fresh 943-day timer reads exactly 943 days. */
    fun breakdown(t: CountdownTimer, now: Long): Breakdown {
        val secs = (t.remainingMillis(now) + 999L) / 1000L
        if (secs <= 0L) return Breakdown()
        return when (t.displayMode) {
            DisplayMode.DAYS -> daysBreakdown(secs)
            DisplayMode.CALENDAR -> calendarBreakdown(if (t.paused) t.pausedAt else now, secs)
        }
    }

    private fun daysBreakdown(secs: Long) = Breakdown(
        days = secs / 86_400L, hours = (secs % 86_400L) / 3_600L,
        minutes = (secs % 3_600L) / 60L, seconds = secs % 60L
    )

    private fun calendarBreakdown(startMs: Long, secs: Long): Breakdown = try {
        val s0 = Instant.ofEpochMilli(startMs / 1000L * 1000L).atZone(zone)
        val e = s0.plusSeconds(secs)
        val years = ChronoUnit.YEARS.between(s0, e)
        val s1 = s0.plusYears(years)
        val months = ChronoUnit.MONTHS.between(s1, e)
        val s2 = s1.plusMonths(months)
        val days = ChronoUnit.DAYS.between(s2, e)
        val s3 = s2.plusDays(days)
        val rest = ChronoUnit.SECONDS.between(s3, e)
        Breakdown(years, months, days, rest / 3_600L, (rest % 3_600L) / 60L, rest % 60L)
    } catch (e: DateTimeException) {
        daysBreakdown(secs)
    }
}

object TimeFormat {
    fun clock(b: Breakdown): String =
        String.format(Locale.getDefault(), "%02d:%02d:%02d", b.hours, b.minutes, b.seconds)

    fun headline(b: Breakdown, mode: DisplayMode): String = when (mode) {
        DisplayMode.DAYS -> "${b.days} ${if (b.days == 1L) "day" else "days"}"
        DisplayMode.CALENDAR -> {
            val parts = mutableListOf<String>()
            if (b.years > 0) parts += "${b.years} y"
            if (b.months > 0) parts += "${b.months} mo"
            if (b.days > 0 || parts.isEmpty()) parts += "${b.days} d"
            parts.joinToString(" ")
        }
    }

    fun hm(b: Breakdown): String = "${b.hours}h ${b.minutes}m"

    fun compact(b: Breakdown, mode: DisplayMode): String = headline(b, mode) + " " + hm(b)

    fun intervalLabel(ms: Long): String {
        fun n(v: Long, unit: String) = "$v $unit${if (v == 1L) "" else "s"}"
        return when {
            ms % IntervalUnit.WEEKS.millis == 0L -> n(ms / IntervalUnit.WEEKS.millis, "week")
            ms % IntervalUnit.DAYS.millis == 0L -> n(ms / IntervalUnit.DAYS.millis, "day")
            ms % IntervalUnit.HOURS.millis == 0L -> n(ms / IntervalUnit.HOURS.millis, "hour")
            else -> n(ms / IntervalUnit.MINUTES.millis, "minute")
        }
    }
}
