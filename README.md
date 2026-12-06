# Countdown (Android, Kotlin)

Native Android app: multiple independent countdown timers, per-timer notifications,
pause/resume, add/subtract time, dark mode and real home-screen widgets.
The original **943-day countdown** is created automatically on first launch.

## Build & install
1. Install **Android Studio** (Koala or newer; JDK 17 is bundled).
2. *File > Open* this folder, let Gradle sync (it downloads Gradle 8.7 and dependencies).
3. Plug in your phone (USB debugging on) and press **Run**, or build an APK:
   *Build > Build Bundle(s) / APK(s) > Build APK(s)* and copy
   `app/build/outputs/apk/debug/app-debug.apk` to your phone.
Requires Android 8.0 (API 26) or newer.

## Using it
* **+** creates a timer (name, description, duration in any units, color, display style, notifications).
* **Pause/Resume**, **± Time** (add or subtract any units, applied instantly), and the **⋮** menu (Edit, Reset, Delete with confirmation).
* **Sort** (top bar): ending soonest, name, newest, oldest.
* **Settings** (gear): Light / Dark / Follow system, notification and exact-alarm status.
* **Widgets**: long-press the home screen > Widgets > Countdown. Pick the timer, style, opacity
  and update frequency. Add as many widgets as you like, each bound to a different timer.
  Long-press a widget > Reconfigure (Android 9+) to change it later.

## Time units
Days, hours, minutes, seconds are exact (943 days = exactly 943 x 24 h and is shown as "943 days").
Years and months are calendar-based when you enter them. Per timer you can display the remainder as
*Days only* (default) or *Years / months / days*.

## Architecture
```
model/    CountdownTimer, DurationSpec, TimeMath (all date math), TimeFormat
data/     TimerRepository (JSON in SharedPreferences, StateFlow), TimerActions (validated operations),
          SettingsStore
notify/   NotificationScheduler (AlarmManager), NotificationReceiver, BootReceiver, Notifications
widget/   CountdownWidgetProvider, WidgetUpdater (RemoteViews), WidgetScheduler, WidgetConfigActivity
ui/       Compose UI: MainActivity, CountdownScreen, Dialogs, Theme, MainViewModel
```
* Timers store an **absolute end timestamp**, so the countdown is correct whether or not the app is open.
  Pausing stores the exact remaining milliseconds; it survives restarts.
* **Notifications** use one `AlarmManager` alarm per timer pointing at the next event
  (reminder or finish). Exact alarms when permitted, otherwise `setAndAllowWhileIdle`.
  Boot, app update, clock and time-zone changes re-arm everything. Duplicates are prevented by a
  per-timer "last notified" marker and one notification id per timer.
* **Widgets** use one non-waking inexact alarm, active only while a widget shows a running timer.
