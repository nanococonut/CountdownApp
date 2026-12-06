package com.countdown.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.countdown.app.data.SettingsStore
import com.countdown.app.data.TimerRepository
import com.countdown.app.ui.AppTheme

/** Shown when a widget is added (and when it is reconfigured): choose the timer and the look. */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TimerRepository.init(applicationContext)
        SettingsStore.init(applicationContext)

        val widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Default result: cancelled (launcher removes the widget if the user backs out).
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val existing = WidgetStore.get(this, widgetId)

        setContent {
            val theme by SettingsStore.theme.collectAsState()
            AppTheme(theme) {
                ConfigScreen(existing, onCancel = { finish() }, onSave = { cfg ->
                    WidgetStore.put(this, widgetId, cfg)
                    WidgetUpdater.update(this, AppWidgetManager.getInstance(this), widgetId)
                    WidgetScheduler.schedule(this)
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                    finish()
                })
            }
        }
    }
}

@Composable
private fun RadioRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
    }
}

@Composable
private fun ConfigScreen(existing: WidgetConfig?, onCancel: () -> Unit, onSave: (WidgetConfig) -> Unit) {
    val timers by TimerRepository.timers.collectAsState()
    var timerId by remember { mutableIntStateOf(existing?.timerId ?: -1) }
    var style by remember { mutableStateOf(existing?.style ?: WidgetStyle.SYSTEM) }
    var opacity by remember { mutableFloatStateOf((existing?.opacity ?: 100).toFloat()) }
    var interval by remember { mutableIntStateOf(existing?.intervalMinutes ?: 1) }

    val effectiveId = if (timers.any { it.id == timerId }) timerId else timers.firstOrNull()?.id ?: -1

    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Widget settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

                Text("Timer", Modifier.padding(top = 16.dp), fontWeight = FontWeight.SemiBold)
                if (timers.isEmpty()) {
                    Text("You have no timers yet. Open the app and create one first.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                timers.forEach { t ->
                    RadioRow(effectiveId == t.id, t.name) { timerId = t.id }
                }

                Text("Appearance", Modifier.padding(top = 16.dp), fontWeight = FontWeight.SemiBold)
                WidgetStyle.values().forEach { s ->
                    RadioRow(style == s, s.label) { style = s }
                }

                Text("Background opacity: ${opacity.toInt()}%", Modifier.padding(top = 16.dp), fontWeight = FontWeight.SemiBold)
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 20f..100f)

                Text("Update frequency", Modifier.padding(top = 16.dp), fontWeight = FontWeight.SemiBold)
                listOf(1 to "Every minute (most accurate)", 5 to "Every 5 minutes", 15 to "Every 15 minutes", 60 to "Every hour (saves battery)")
                    .forEach { (m, label) -> RadioRow(interval == m, label) { interval = m } }
                Text(
                    "Android may delay updates slightly while the phone is idle.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = { onSave(WidgetConfig(effectiveId, style, opacity.toInt(), interval)) },
                    enabled = effectiveId != -1,
                    modifier = Modifier.weight(1f)
                ) { Text("Save") }
            }
        }
    }
}
