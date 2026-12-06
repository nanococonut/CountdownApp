@file:OptIn(ExperimentalMaterial3Api::class)

package com.countdown.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.countdown.app.data.SettingsStore
import com.countdown.app.model.CountdownTimer
import com.countdown.app.model.SortMode
import com.countdown.app.model.TimeFormat
import com.countdown.app.model.TimeMath
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/** Ticks once per second, but only while the screen is visible (saves battery). */
@Composable
fun rememberNow(): State<Long> {
    val owner = LocalLifecycleOwner.current
    val state = remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val n = System.currentTimeMillis()
                state.value = n
                delay(1000L - (n % 1000L) + 5L)
            }
        }
    }
    return state
}

@Composable
fun CountdownScreen(
    vm: MainViewModel,
    permTick: Int,
    onNeedNotifPermission: () -> Unit,
    onOpenNotifSettings: () -> Unit,
    onOpenExactAlarm: () -> Unit
) {
    val timers by vm.timers.collectAsState()
    val sort by SettingsStore.sort.collectAsState()
    val theme by SettingsStore.theme.collectAsState()
    val now by rememberNow()

    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CountdownTimer?>(null) }
    var adjusting by remember { mutableStateOf<CountdownTimer?>(null) }
    var deleting by remember { mutableStateOf<CountdownTimer?>(null) }
    var resetting by remember { mutableStateOf<CountdownTimer?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Countdowns", fontWeight = FontWeight.Bold) },
                actions = {
                    Box {
                        TextButton(onClick = { sortMenu = true }) { Text("Sort: ${sort.label}") }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            SortMode.values().forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.label) },
                                    onClick = { SettingsStore.setSort(m); sortMenu = false }
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) {
                Icon(Icons.Filled.Add, contentDescription = "New countdown")
            }
        }
    ) { padding ->
        if (timers.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No countdowns yet.\nTap + to create one.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(timers, key = { it.id }) { t ->
                    TimerCard(
                        t = t, now = now,
                        onPauseResume = { vm.pauseResume(t.id) },
                        onAdjust = { adjusting = t },
                        onEdit = { editing = t },
                        onReset = { resetting = t },
                        onDelete = { deleting = t }
                    )
                }
            }
        }
    }

    if (showCreate) {
        TimerEditorDialog(
            existing = null,
            onDismiss = { showCreate = false },
            onSave = { vm.create(it) },
            onNeedNotifPermission = onNeedNotifPermission
        )
    }
    editing?.let { t ->
        TimerEditorDialog(
            existing = t,
            onDismiss = { editing = null },
            onSave = { vm.edit(t.id, it) },
            onNeedNotifPermission = onNeedNotifPermission
        )
    }
    adjusting?.let { t ->
        AdjustDialog(
            timer = t,
            onDismiss = { adjusting = null },
            onApply = { spec, sign -> vm.adjust(t.id, spec, sign) }
        )
    }
    deleting?.let { t ->
        ConfirmDialog(
            title = "Delete timer?",
            text = "“${t.name}” will be permanently deleted. Widgets using it will stop working.",
            confirmLabel = "Delete",
            onConfirm = { vm.delete(t.id); deleting = null },
            onDismiss = { deleting = null }
        )
    }
    resetting?.let { t ->
        ConfirmDialog(
            title = "Reset timer?",
            text = "“${t.name}” will restart from its original duration.",
            confirmLabel = "Reset",
            onConfirm = { message = vm.reset(t.id); resetting = null },
            onDismiss = { resetting = null }
        )
    }
    if (showSettings) {
        SettingsDialog(
            theme = theme,
            permTick = permTick,
            onDismiss = { showSettings = false },
            onOpenNotifSettings = onOpenNotifSettings,
            onOpenExactAlarm = onOpenExactAlarm
        )
    }
    message?.let { m ->
        ConfirmDialog(title = "Couldn’t complete", text = m, confirmLabel = "OK", onConfirm = { message = null }, onDismiss = { message = null }, showCancel = false)
    }
}

@Composable
private fun TimerCard(
    t: CountdownTimer,
    now: Long,
    onPauseResume: () -> Unit,
    onAdjust: () -> Unit,
    onEdit: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    val finished = t.isFinished(now)
    val b = TimeMath.breakdown(t, now)
    val accent = Color(t.color)
    var menu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(accent))
            Column(Modifier.weight(1f).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        t.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    if (t.paused) StatusTag("PAUSED", accent)
                    if (finished) StatusTag("FINISHED", accent)
                }
                if (t.description.isNotBlank()) {
                    Text(
                        t.description, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (finished) "Finished" else TimeFormat.headline(b, t.displayMode),
                    fontSize = 38.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
                )
                if (!finished) {
                    Text(TimeFormat.clock(b), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = accent)
                }
                Spacer(Modifier.height(4.dp))
                val info = buildList {
                    if (!t.paused && !finished) add("Ends " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(t.targetMillis)))
                    if (t.notifyEnabled) add("Notifies every " + TimeFormat.intervalLabel(t.notifyIntervalMillis))
                }
                if (info.isNotEmpty()) {
                    Text(
                        info.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (finished) {
                        Button(onClick = onReset) { Text("Restart") }
                    } else {
                        FilledTonalButton(onClick = onPauseResume) { Text(if (t.paused) "Resume" else "Pause") }
                    }
                    TextButton(onClick = onAdjust) { Text("± Time") }
                    Spacer(Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(text = { Text("Reset") }, onClick = { menu = false; onReset() })
                            DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusTag(text: String, color: Color) {
    Text(
        text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color,
        modifier = Modifier.padding(start = 8.dp)
    )
}
