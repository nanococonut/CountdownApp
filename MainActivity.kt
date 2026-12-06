package com.countdown.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.content.ContextCompat
import com.countdown.app.data.AppSync
import com.countdown.app.data.SettingsStore

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val permTick = mutableIntStateOf(0)

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { permTick.intValue++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (!SettingsStore.askedNotifications) {
            SettingsStore.askedNotifications = true
            requestNotificationPermission()
        }
        setContent {
            val theme by SettingsStore.theme.collectAsState()
            AppTheme(theme) {
                CountdownScreen(
                    vm = vm,
                    permTick = permTick.intValue,
                    onNeedNotifPermission = ::requestNotificationPermission,
                    onOpenNotifSettings = ::openNotificationSettings,
                    onOpenExactAlarm = ::openExactAlarmSettings
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permTick.intValue++
        // Re-arm alarms and refresh widgets (also picks up a newly granted exact-alarm permission).
        AppSync.afterChange(this)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        )
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            } catch (ignored: Exception) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }
    }
}
