package com.countdown.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.countdown.app.data.SettingsStore
import com.countdown.app.data.TimerActions
import com.countdown.app.data.TimerRepository
import com.countdown.app.model.CountdownTimer
import com.countdown.app.model.DurationSpec
import com.countdown.app.model.SortMode
import com.countdown.app.model.TimerForm
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val timers: StateFlow<List<CountdownTimer>> =
        combine(TimerRepository.timers, SettingsStore.sort) { list, sort -> sortTimers(list, sort) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun sortTimers(list: List<CountdownTimer>, sort: SortMode): List<CountdownTimer> {
        val now = System.currentTimeMillis()
        return when (sort) {
            SortMode.SOONEST -> list.sortedBy { if (it.isFinished(now)) Long.MAX_VALUE else it.remainingMillis(now) }
            SortMode.NAME -> list.sortedBy { it.name.lowercase() }
            SortMode.NEWEST -> list.sortedByDescending { it.createdAt }
            SortMode.OLDEST -> list.sortedBy { it.createdAt }
        }
    }

    private val ctx get() = getApplication<Application>()

    fun create(f: TimerForm): String? = TimerActions.create(ctx, f)
    fun edit(id: Int, f: TimerForm): String? = TimerActions.edit(ctx, id, f)
    fun delete(id: Int) = TimerActions.delete(ctx, id)
    fun pauseResume(id: Int) = TimerActions.pauseResume(ctx, id)
    fun reset(id: Int): String? = TimerActions.reset(ctx, id)
    fun adjust(id: Int, spec: DurationSpec, sign: Int): String? = TimerActions.adjust(ctx, id, spec, sign)
}
