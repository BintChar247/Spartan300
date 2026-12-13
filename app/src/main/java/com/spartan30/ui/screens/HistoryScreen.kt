package com.spartan30.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spartan30.data.HistoryEntry
import com.spartan30.data.Stats
import com.spartan30.timer.TimeFormat
import com.spartan30.ui.components.ControlButton
import com.spartan30.ui.components.ControlIcon
import com.spartan30.ui.components.OutlineButton
import com.spartan30.ui.components.SectionHeader
import com.spartan30.ui.components.SpartanCard
import com.spartan30.ui.components.StatTile
import com.spartan30.ui.theme.Chamfer
import com.spartan30.ui.theme.Spartan
import com.spartan30.workout.WorkoutViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(vm: WorkoutViewModel, onBack: () -> Unit) {
    val history by vm.history.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    val formatter = remember { DateTimeFormatter.ofPattern("EEE d MMM yyyy • HH:mm", Locale.getDefault()) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = Spartan.Charcoal,
            shape = Chamfer,
            title = { Text("CLEAR HISTORY?", style = MaterialTheme.typography.headlineMedium, color = Spartan.Bone) },
            text = { Text("This erases every logged session and resets your streak.", color = Spartan.Ash) },
            confirmButton = {
                TextButton(onClick = { vm.clearHistory(); confirmClear = false }) {
                    Text("CLEAR", style = MaterialTheme.typography.labelLarge, color = Spartan.BattleRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("CANCEL", style = MaterialTheme.typography.labelLarge, color = Spartan.Bone)
                }
            },
        )
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 720.dp).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ControlButton(ControlIcon.BACK, "Back", onBack, size = 42.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("HISTORY", style = MaterialTheme.typography.displaySmall, color = Spartan.Bone)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("${Stats.completedSessions(history)}", "Completed", Modifier.weight(1f))
                    StatTile("${Stats.currentStreak(history, LocalDate.now(zone), zone)}", "Streak", Modifier.weight(1f))
                    StatTile("${Stats.bestStreak(history, zone)}", "Best", Modifier.weight(1f))
                }
            }
            item {
                StatTile(
                    TimeFormat.mmss(Stats.totalTrainingSec(history) / 60).replace(":", "h ") + "m",
                    "Total time trained",
                    Modifier.fillMaxWidth(),
                )
            }
            item { SectionHeader("Battle log") }
            if (history.isEmpty()) {
                item {
                    Text(
                        "No battles logged yet. Press BEGIN on the home screen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Spartan.Ash,
                    )
                }
            }
            items(history, key = { it.timestampMs }) { entry ->
                HistoryRow(entry, formatter.format(Instant.ofEpochMilli(entry.timestampMs).atZone(zone)))
            }
            if (history.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    OutlineButton("Clear history", { confirmClear = true }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry, timestamp: String) {
    SpartanCard(Modifier.fillMaxWidth(), active = entry.completed, contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .background(if (entry.completed) Spartan.BattleRed else Spartan.Ember),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                val title = when {
                    entry.kind == HistoryEntry.KIND_QUICK -> "QUICK TIMER"
                    entry.completed -> "SPARTAN 30 • VICTORY"
                    else -> "SPARTAN 30 • ENDED EARLY"
                }
                Text(title, style = MaterialTheme.typography.titleSmall, color = Spartan.Bone)
                Text(timestamp, style = MaterialTheme.typography.bodySmall, color = Spartan.Ash)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    TimeFormat.elapsed(entry.durationSec * 1000L),
                    style = com.spartan30.ui.theme.TimerStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize),
                    color = Spartan.Bone,
                )
                if (entry.lowImpact) {
                    Text("LOW-IMPACT", style = MaterialTheme.typography.labelSmall, color = Spartan.Ash)
                }
            }
        }
    }
}
