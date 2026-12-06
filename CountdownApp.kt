package com.countdown.app

import android.app.Application
import com.countdown.app.data.SettingsStore
import com.countdown.app.data.TimerRepository
import com.countdown.app.notify.Notifications

class CountdownApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TimerRepository.init(this)
        SettingsStore.init(this)
        Notifications.createChannels(this)
    }
}
