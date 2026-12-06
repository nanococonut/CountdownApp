package com.countdown.app.model

enum class DisplayMode(val label: String) {
    DAYS("Days only (943 days stays 943 days)"),
    CALENDAR("Years / months / days")
}

enum class ThemeMode(val label: String) { SYSTEM("Follow system"), LIGHT("Light"), DARK("Dark") }

enum class SortMode(val label: String) {
    SOONEST("Ending soonest"),
    NAME("Name (A–Z)"),
    NEWEST("Newest first"),
    OLDEST("Oldest first")
}

enum class IntervalUnit(val label: String, val millis: Long) {
    MINUTES("Minutes", 60_000L),
    HOURS("Hours", 3_600_000L),
    DAYS("Days", 86_400_000L),
    WEEKS("Weeks", 604_800_000L)
}

/** Amounts entered by the user. Each unit is independent: 943 days is never converted to years/months. */
data class DurationSpec(
    val years: Long = 0,
    val months: Long = 0,
    val days: Long = 0,
    val hours: Long = 0,
    val minutes: Long = 0,
    val seconds: Long = 0
) {
    val isZero: Boolean
        get() = years == 0L && months == 0L && days == 0L && hours == 0L && minutes == 0L && seconds == 0L
}

/** Remaining time split into display units. */
data class Breakdown(
    val years: Long = 0,
    val months: Long = 0,
    val days: Long = 0,
    val hours: Long = 0,
    val minutes: Long = 0,
    val seconds: Long = 0
)

object Palette {
    val colors: List<Int> = listOf(
        0xFF2F6FED, 0xFF0F9D58, 0xFFE8710A, 0xFFD93078,
        0xFF8E44AD, 0xFF00897B, 0xFFC0392B, 0xFF546E7A
    ).map { it.toInt() }
    val default: Int = colors[0]
}

const val MIN_NOTIFY_INTERVAL_MS = 5 * 60_000L

data class CountdownTimer(
    val id: Int,
    val name: String,
    val description: String = "",
    val createdAt: Long,
    /** Original duration, used by "Reset". */
    val initial: DurationSpec,
    /** Absolute end instant (epoch ms). Only meaningful while running. */
    val targetMillis: Long,
    val paused: Boolean = false,
    val pausedAt: Long = 0L,
    val pausedRemainingMillis: Long = 0L,
    val displayMode: DisplayMode = DisplayMode.DAYS,
    val color: Int = Palette.default,
    val notifyEnabled: Boolean = false,
    val notifyIntervalMillis: Long = IntervalUnit.DAYS.millis,
    val notifyAnchor: Long = createdAt,
    val notifyOnFinish: Boolean = true,
    val lastNotifiedAt: Long = 0L,
    val finishedNotified: Boolean = false
) {
    fun remainingMillis(now: Long): Long =
        if (paused) pausedRemainingMillis else maxOf(0L, targetMillis - now)

    fun isFinished(now: Long): Boolean = !paused && now >= targetMillis

    fun withPause(now: Long): CountdownTimer =
        if (paused || now >= targetMillis) this
        else copy(paused = true, pausedAt = now, pausedRemainingMillis = targetMillis - now)

    fun withResume(now: Long): CountdownTimer =
        if (!paused) this
        else copy(
            paused = false, targetMillis = now + pausedRemainingMillis,
            pausedAt = 0L, pausedRemainingMillis = 0L,
            notifyAnchor = now, lastNotifiedAt = 0L
        )

    fun withReset(now: Long): CountdownTimer = copy(
        paused = false, pausedAt = 0L, pausedRemainingMillis = 0L,
        targetMillis = TimeMath.shift(now, initial, +1),
        notifyAnchor = now, lastNotifiedAt = 0L, finishedNotified = false
    )

    /** Adds (sign=+1) or subtracts (sign=-1) time without restarting the timer. */
    fun withAdjustment(spec: DurationSpec, sign: Int, now: Long): CountdownTimer {
        val base = if (paused) pausedAt else now
        val end = if (paused) pausedAt + pausedRemainingMillis else maxOf(targetMillis, now)
        val newEnd = TimeMath.shift(end, spec, sign)
        val remaining = newEnd - base
        return when {
            !paused && targetMillis <= now && remaining <= 0L -> this // already finished
            remaining <= 0L -> copy(
                paused = false, pausedAt = 0L, pausedRemainingMillis = 0L,
                targetMillis = now, finishedNotified = false
            )
            paused -> copy(pausedRemainingMillis = remaining)
            else -> copy(targetMillis = newEnd, finishedNotified = false)
        }
    }
}

/** Values collected by the create/edit dialog. */
data class TimerForm(
    val name: String,
    val description: String,
    val spec: DurationSpec,
    val displayMode: DisplayMode,
    val color: Int,
    val notifyEnabled: Boolean,
    val notifyIntervalMillis: Long,
    val notifyOnFinish: Boolean
)
