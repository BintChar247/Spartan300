package com.spartan30.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spartan30.data.Stats
import com.spartan30.timer.TimeFormat
import com.spartan30.ui.components.EmblemStyle
import com.spartan30.ui.components.OutlineButton
import com.spartan30.ui.components.PrimaryButton
import com.spartan30.ui.components.SpartanEmblem
import com.spartan30.ui.components.SpearDivider
import com.spartan30.ui.components.StatTile
import com.spartan30.ui.theme.Spartan
import com.spartan30.workout.SessionResult
import com.spartan30.workout.WorkoutViewModel
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun SummaryScreen(vm: WorkoutViewModel, onHome: () -> Unit, onHistory: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val result = state.result ?: return
    val zone = ZoneId.systemDefault()
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(1200, easing = FastOutSlowInEasing)) }
    SummaryContent(
        result = result,
        streak = Stats.currentStreak(history, LocalDate.now(zone), zone),
        completedSessions = Stats.completedSessions(history),
        reveal = reveal.value,
        onHome = onHome,
        onHistory = onHistory,
    )
}

/** Stateless summary UI, also used by the screenshot previews. */
@Composable
fun SummaryContent(
    result: SessionResult,
    streak: Int,
    completedSessions: Int,
    reveal: Float,
    onHome: () -> Unit,
    onHistory: () -> Unit,
) {

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SpartanEmblem(size = 170.dp, style = EmblemStyle.BADGE, reveal = reveal)
            Spacer(Modifier.height(12.dp))
            Text(
                if (result.completed) "VICTORY" else "WORKOUT ENDED",
                style = MaterialTheme.typography.displayLarge,
                color = Spartan.Bone,
                textAlign = TextAlign.Center,
            )
            Text(
                if (result.completed) "30 MINUTES OF WAR. COME BACK WITH YOUR SHIELD." else "LIVE TO FIGHT ANOTHER DAY.",
                style = MaterialTheme.typography.labelMedium,
                color = Spartan.Ash,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            SpearDivider(Modifier.fillMaxWidth(0.7f).height(8.dp))
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(TimeFormat.elapsed(result.elapsedSec * 1000L), "Time under fire", Modifier.weight(1f))
                StatTile("${result.stationsCompleted}/${result.stationsTotal}", "Exercises", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("$streak", "Day streak", Modifier.weight(1f))
                StatTile("$completedSessions", "Sessions completed", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                if (result.lowImpact) "LOW-IMPACT MODE" else "FULL-IMPACT MODE",
                style = MaterialTheme.typography.labelSmall,
                color = Spartan.Ash,
            )
            Spacer(Modifier.height(24.dp))
            PrimaryButton("Home", onHome, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            OutlineButton("View history", onHistory, Modifier.fillMaxWidth())
        }
    }
}
