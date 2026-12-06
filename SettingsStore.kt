package com.countdown.app.data

import android.content.Context
import android.content.SharedPreferences
import com.countdown.app.model.SortMode
import com.countdown.app.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SettingsStore {
    private var prefs: SharedPreferences? = null
    private val _theme = MutableStateFlow(ThemeMode.SYSTEM)
    private val _sort = MutableStateFlow(SortMode.SOONEST)
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()
    val sort: StateFlow<SortMode> = _sort.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs = p
        _theme.value = runCatching { ThemeMode.valueOf(p.getString("theme", "")!!) }.getOrDefault(ThemeMode.SYSTEM)
        _sort.value = runCatching { SortMode.valueOf(p.getString("sort", "")!!) }.getOrDefault(SortMode.SOONEST)
    }

    fun setTheme(mode: ThemeMode) {
        _theme.value = mode
        prefs?.edit()?.putString("theme", mode.name)?.apply()
    }

    fun setSort(mode: SortMode) {
        _sort.value = mode
        prefs?.edit()?.putString("sort", mode.name)?.apply()
    }

    var askedNotifications: Boolean
        get() = prefs?.getBoolean("askedNotif", false) ?: false
        set(v) { prefs?.edit()?.putBoolean("askedNotif", v)?.apply() }
}
