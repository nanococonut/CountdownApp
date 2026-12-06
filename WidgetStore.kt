package com.countdown.app.widget

import android.content.Context
import org.json.JSONObject

enum class WidgetStyle(val label: String, val bg: Int?) {
    SYSTEM("Follow system theme", null),
    LIGHT("Light", 0xFFFFFFFF.toInt()),
    DARK("Dark", 0xFF1D1D1B.toInt()),
    TIMER("Timer's own color", null),
    BLUE("Deep blue", 0xFF1E3A8A.toInt()),
    GREEN("Forest green", 0xFF14532D.toInt()),
    PURPLE("Violet", 0xFF4C1D95.toInt()),
    ORANGE("Sunset", 0xFF9A3412.toInt())
}

data class WidgetConfig(
    val timerId: Int,
    val style: WidgetStyle = WidgetStyle.SYSTEM,
    val opacity: Int = 100,          // 20..100
    val intervalMinutes: Int = 1     // 1, 5, 15, 60
)

object WidgetStore {
    private const val PREFS = "widget_store"

    fun get(ctx: Context, widgetId: Int): WidgetConfig? {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("w$widgetId", null) ?: return null
        return try {
            val o = JSONObject(raw)
            WidgetConfig(
                timerId = o.getInt("timer"),
                style = runCatching { WidgetStyle.valueOf(o.optString("style")) }.getOrDefault(WidgetStyle.SYSTEM),
                opacity = o.optInt("opacity", 100).coerceIn(20, 100),
                intervalMinutes = o.optInt("interval", 1).coerceAtLeast(1)
            )
        } catch (ignored: Exception) { null }
    }

    fun put(ctx: Context, widgetId: Int, c: WidgetConfig) {
        val o = JSONObject().put("timer", c.timerId).put("style", c.style.name)
            .put("opacity", c.opacity).put("interval", c.intervalMinutes)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("w$widgetId", o.toString()).apply()
    }

    fun remove(ctx: Context, widgetId: Int) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("w$widgetId").apply()
    }
}
