@file:OptIn(ExperimentalMaterial3Api::class)

package com.countdown.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.countdown.app.data.SettingsStore
import com.countdown.app.model.CountdownTimer
import com.countdown.app.model.DisplayMode
import com.countdown.app.model.DurationSpec
import com.countdown.app.model.IntervalUnit
import com.countdown.app.model.Palette
import com.countdown.app.model.ThemeMode
import com.countdown.app.model.TimerForm
import com.countdown.app.notify.NotificationScheduler

/** Text state for the six duration fields. Each unit is kept separate (days are never merged into months/years). */
class DurationInput {
    var years by mutableStateOf("")
    var months by mutableStateOf("")
    var days by mutableStateOf("")
    var hours by mutableStateOf("")
    var minutes by mutableStateOf("")
    var seconds by mutableStateOf("")

    fun toSpec() = DurationSpec(
        years = years.toLongOrNull() ?: 0L, months = months.toLongOrNull() ?: 0L,
        days = days.toLongOrNull() ?: 0L, hours = hours.toLongOrNull() ?: 0L,
        minutes = minutes.toLongOrNull() ?: 0L, seconds = seconds.toLongOrNull() ?: 0L
    )
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c in '0'..'9' }.take(9)) },
        label = { Text(label) },
        placeholder = { Text("0") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
fun DurationFields(input: DurationInput) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Days", input.days, { input.days = it }, Modifier.weight(1f))
            NumberField("Years", input.years, { input.years = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Months", input.months, { input.months = it }, Modifier.weight(1f))
            NumberField("Hours", input.hours, { input.hours = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Minutes", input.minutes, { input.minutes = it }, Modifier.weight(1f))
            NumberField("Seconds", input.seconds, { input.seconds = it }, Modifier.weight(1f))
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    showCancel: Boolean = true
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { if (showCancel) TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AdjustDialog(timer: CountdownTimer, onDismiss: () -> Unit, onApply: (DurationSpec, Int) -> String?) {
    val input = remember { DurationInput() }
    var sign by remember { mutableStateOf(+1) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust “${timer.name}”") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = sign > 0, onClick = { sign = +1 }, label = { Text("Add time") })
                    FilterChip(selected = sign < 0, onClick = { sign = -1 }, label = { Text("Subtract time") })
                }
                DurationFields(input)
                Text(
                    "The countdown keeps running; the change applies immediately.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val err = onApply(input.toSpec(), sign)
                if (err == null) onDismiss() else error = err
            }) { Text(if (sign > 0) "Add" else "Subtract") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun splitInterval(ms: Long): Pair<Long, IntervalUnit> {
    for (u in listOf(IntervalUnit.WEEKS, IntervalUnit.DAYS, IntervalUnit.HOURS, IntervalUnit.MINUTES)) {
        if (ms % u.millis == 0L) return (ms / u.millis) to u
    }
    return (ms / IntervalUnit.MINUTES.millis) to IntervalUnit.MINUTES
}

private val presets = listOf(
    "1 hour" to (1L to IntervalUnit.HOURS),
    "6 hours" to (6L to IntervalUnit.HOURS),
    "12 hours" to (12L to IntervalUnit.HOURS),
    "1 day" to (1L to IntervalUnit.DAYS),
    "1 week" to (1L to IntervalUnit.WEEKS)
)

/** Create (existing == null) or edit a timer. */
@Composable
fun TimerEditorDialog(
    existing: CountdownTimer?,
    onDismiss: () -> Unit,
    onSave: (TimerForm) -> String?,
    onNeedNotifPermission: () -> Unit
) {
    val isNew = existing == null
    val duration = remember { DurationInput() }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var mode by remember { mutableStateOf(existing?.displayMode ?: DisplayMode.DAYS) }
    var color by remember { mutableStateOf(existing?.color ?: Palette.default) }
    var notifyOn by remember { mutableStateOf(existing?.notifyEnabled ?: false) }
    var notifyFinish by remember { mutableStateOf(existing?.notifyOnFinish ?: true) }
    val initial = remember { splitInterval(existing?.notifyIntervalMillis ?: IntervalUnit.DAYS.millis) }
    var intervalText by remember { mutableStateOf(initial.first.toString()) }
    var unit by remember { mutableStateOf(initial.second) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New countdown" else "Edit countdown") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(60) },
                    label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description, onValueChange = { description = it.take(300) },
                    label = { Text("Description (optional)") }, minLines = 2, maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isNew) {
                    Text("Duration", fontWeight = FontWeight.SemiBold)
                    DurationFields(duration)
                }

                Text("Display", fontWeight = FontWeight.SemiBold)
                DisplayMode.values().forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = mode == m, role = Role.RadioButton, onClick = { mode = m }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = mode == m, onClick = null)
                        Text(m.label, Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp))
                    }
                }

                Text("Color", fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Palette.colors.forEach { c ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(Color(c), CircleShape)
                                .then(if (c == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { color = c }
                        )
                    }
                }

                Text("Notifications", fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Periodic reminders", Modifier.weight(1f))
                    Switch(checked = notifyOn, onCheckedChange = { notifyOn = it; if (it) onNeedNotifPermission() })
                }
                if (notifyOn) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { (label, p) ->
                            FilterChip(
                                selected = intervalText == p.first.toString() && unit == p.second,
                                onClick = { intervalText = p.first.toString(); unit = p.second },
                                label = { Text(label) }
                            )
                        }
                    }
                    NumberField("Every", intervalText, { intervalText = it }, Modifier.fillMaxWidth())
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IntervalUnit.values().forEach { u ->
                            FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) })
                        }
                    }
                    Text(
                        "Minimum 5 minutes. Each reminder shows the remaining time.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Notify when finished", Modifier.weight(1f))
                    Switch(checked = notifyFinish, onCheckedChange = { notifyFinish = it })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val form = TimerForm(
                    name = name, description = description, spec = duration.toSpec(),
                    displayMode = mode, color = color, notifyEnabled = notifyOn,
                    notifyIntervalMillis = (intervalText.toLongOrNull() ?: 0L) * unit.millis,
                    notifyOnFinish = notifyFinish
                )
                val err = onSave(form)
                if (err == null) onDismiss() else error = err
            }) { Text(if (isNew) "Create" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


@Composable
fun SettingsDialog(
    theme: ThemeMode,
    permTick: Int,
    onDismiss: () -> Unit,
    onOpenNotifSettings: () -> Unit,
    onOpenExactAlarm: () -> Unit
) {
    val ctx = LocalContext.current
    val notifOn = remember(permTick) { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val exactOk = remember(permTick) { NotificationScheduler.canScheduleExact(ctx) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme", fontWeight = FontWeight.SemiBold)
                ThemeMode.values().forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = theme == m, role = Role.RadioButton, onClick = { SettingsStore.setTheme(m) }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = theme == m, onClick = null)
                        Text(m.label, Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Reliability", fontWeight = FontWeight.SemiBold)
                Text(
                    "Notifications: " + if (notifOn) "allowed" else "blocked",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!notifOn) {
                    OutlinedButton(onClick = onOpenNotifSettings) { Text("Open notification settings") }
                }
                Text(
                    "Exact alarms: " + if (exactOk) "allowed (reminders fire on time)" else "not allowed (reminders may be a few minutes late)",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!exactOk) {
                    OutlinedButton(onClick = onOpenExactAlarm) { Text("Allow exact alarms") }
                }
                Spacer(Modifier.height(4.dp))
                Text("Widgets", fontWeight = FontWeight.SemiBold)
                Text(
                    "Long-press your home screen, choose Widgets, then drag “Countdown” onto it and pick a timer.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
