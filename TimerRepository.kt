package com.countdown.app.data

import android.content.Context
import android.content.SharedPreferences
import com.countdown.app.model.CountdownTimer
import com.countdown.app.model.DisplayMode
import com.countdown.app.model.DurationSpec
import com.countdown.app.model.Palette
import com.countdown.app.model.TimeMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Single source of truth for timers. Persisted as JSON in SharedPreferences. */
object TimerRepository {
    private const val PREFS = "timers_store"
    private var prefs: SharedPreferences? = null
    private val _timers = MutableStateFlow<List<CountdownTimer>>(emptyList())
    val timers: StateFlow<List<CountdownTimer>> = _timers.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _timers.value = load(p)
        if (!p.getBoolean("seeded", false)) {
            val now = System.currentTimeMillis()
            val spec = DurationSpec(days = 943)
            _timers.value = _timers.value + CountdownTimer(
                id = nextId(), name = "943-day countdown", description = "The original countdown",
                createdAt = now, initial = spec, targetMillis = TimeMath.shift(now, spec, +1), notifyAnchor = now
            )
            persist()
            p.edit().putBoolean("seeded", true).apply()
        }
    }

    @Synchronized fun get(id: Int): CountdownTimer? = _timers.value.firstOrNull { it.id == id }

    @Synchronized
    fun nextId(): Int {
        val p = prefs!!
        val n = p.getInt("nextId", 1)
        p.edit().putInt("nextId", n + 1).apply()
        return n
    }

    @Synchronized
    fun add(t: CountdownTimer) {
        _timers.value = _timers.value + t
        persist()
    }

    @Synchronized
    fun remove(id: Int) {
        _timers.value = _timers.value.filterNot { it.id == id }
        persist()
    }

    /** Applies [f] to the timer. Returns the new value, or null if it no longer exists. */
    @Synchronized
    fun update(id: Int, f: (CountdownTimer) -> CountdownTimer): CountdownTimer? {
        val old = get(id) ?: return null
        val new = f(old)
        _timers.value = _timers.value.map { if (it.id == id) new else it }
        persist()
        return new
    }

    private fun persist() {
        val arr = JSONArray()
        _timers.value.forEach { arr.put(it.toJson()) }
        prefs?.edit()?.putString("timers", arr.toString())?.apply()
    }

    private fun load(p: SharedPreferences): List<CountdownTimer> {
        val raw = p.getString("timers", null) ?: return emptyList()
        val out = mutableListOf<CountdownTimer>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                runCatching { out += arr.getJSONObject(i).toTimer() }
            }
        } catch (ignored: Exception) { }
        return out
    }

    private fun CountdownTimer.toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("description", description); put("createdAt", createdAt)
        put("initial", JSONObject().apply {
            put("y", initial.years); put("mo", initial.months); put("d", initial.days)
            put("h", initial.hours); put("mi", initial.minutes); put("s", initial.seconds)
        })
        put("target", targetMillis); put("paused", paused); put("pausedAt", pausedAt)
        put("pausedRem", pausedRemainingMillis); put("mode", displayMode.name); put("color", color)
        put("nOn", notifyEnabled); put("nInt", notifyIntervalMillis); put("nAnchor", notifyAnchor)
        put("nFin", notifyOnFinish); put("lastN", lastNotifiedAt); put("finN", finishedNotified)
    }

    private fun JSONObject.toTimer(): CountdownTimer {
        val i = getJSONObject("initial")
        val created = optLong("createdAt", System.currentTimeMillis())
        return CountdownTimer(
            id = getInt("id"),
            name = optString("name", "Countdown"),
            description = optString("description", ""),
            createdAt = created,
            initial = DurationSpec(
                i.optLong("y"), i.optLong("mo"), i.optLong("d"),
                i.optLong("h"), i.optLong("mi"), i.optLong("s")
            ),
            targetMillis = getLong("target"),
            paused = optBoolean("paused", false),
            pausedAt = optLong("pausedAt", 0L),
            pausedRemainingMillis = optLong("pausedRem", 0L),
            displayMode = runCatching { DisplayMode.valueOf(optString("mode")) }.getOrDefault(DisplayMode.DAYS),
            color = optInt("color", Palette.default),
            notifyEnabled = optBoolean("nOn", false),
            notifyIntervalMillis = optLong("nInt", 86_400_000L),
            notifyAnchor = optLong("nAnchor", created),
            notifyOnFinish = optBoolean("nFin", true),
            lastNotifiedAt = optLong("lastN", 0L),
            finishedNotified = optBoolean("finN", false)
        )
    }
}
