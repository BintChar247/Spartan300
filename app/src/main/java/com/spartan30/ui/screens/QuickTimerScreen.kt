package com.spartan30.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spartan30.quick.QuickPhase
import com.spartan30.quick.QuickTimerPlan
import com.spartan30.quick.QuickTimerState
import com.spartan30.quick.QuickTimerViewModel
import com.spartan30.timer.TimeFormat
import com.spartan30.ui.KeepScreenOn
import com.spartan30.ui.components.ControlButton
import com.spartan30.ui.components.ControlIcon
import com.spartan30.ui.components.OutlineButton
import com.spartan30.ui.components.PrimaryButton
import com.spartan30.ui.components.SessionBar
import com.spartan30.ui.components.SpearDivider
import com.spartan30.ui.components.Stepper
import com.spartan30.ui.components.TimerRing
import com.spartan30.ui.theme.Spartan
import com.spartan30.ui.theme.TimerStyle

@Composable
fun QuickTimerScreen(vm: QuickTimerViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (state.active) KeepScreenOn()
    QuickTimerContent(
        state = state,
        actions = QuickTimerActions(
            adjustWork = vm::adjustWork, adjustRest = vm::adjustRest, adjustRounds = vm::adjustRounds,
            start = vm::start, togglePause = vm::togglePause, skip = vm::skip, reset = vm::reset,
        ),
        onBack = onBack,
    )
}

class QuickTimerActions(
    val adjustWork: (Int) -> Unit,
    val adjustRest: (Int) -> Unit,
    val adjustRounds: (Int) -> Unit,
    val start: () -> Unit,
    val togglePause: () -> Unit,
    val skip: () -> Unit,
    val reset: () -> Unit,
)

/** Stateless quick-timer UI, also used by the screenshot previews. */
@Composable
fun QuickTimerContent(state: QuickTimerState, actions: QuickTimerActions, onBack: () -> Unit) {
    val vm = actions

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ControlButton(ControlIcon.BACK, "Back", onBack, size = 42.dp)
                Spacer(Modifier.width(14.dp))
                Text("QUICK TIMER", style = MaterialTheme.typography.displaySmall, color = Spartan.Bone)
            }
            Spacer(Modifier.height(10.dp))
            SpearDivider(Modifier.fillMaxWidth().height(8.dp))
            Spacer(Modifier.height(16.dp))
            if (!state.active) Setup(state, vm) else Running(state, vm, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Setup(state: QuickTimerState, vm: QuickTimerActions) {
    val total = QuickTimerPlan.build(state.workSec, state.restSec, state.rounds).sumOf { it.durationSec }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Stepper("Work", TimeFormat.mmss(state.workSec.toLong()), { vm.adjustWork(-5) }, { vm.adjustWork(5) })
        Stepper("Rest", TimeFormat.mmss(state.restSec.toLong()), { vm.adjustRest(-5) }, { vm.adjustRest(5) })
        Stepper("Rounds", "${state.rounds}", { vm.adjustRounds(-1) }, { vm.adjustRounds(1) })
        Text(
            "TOTAL ${TimeFormat.mmss(total.toLong())} • INCLUDES ${QuickTimerPlan.PREP_SEC}s GET-READY",
            style = MaterialTheme.typography.labelMedium,
            color = Spartan.Ash,
        )
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Start", vm.start, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Running(state: QuickTimerState, vm: QuickTimerActions, modifier: Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            state.phase.label,
            style = MaterialTheme.typography.displayMedium,
            color = if (state.phase == QuickPhase.WORK) Spartan.BattleRed else Spartan.Bone,
        )
        Text(
            if (state.phase == QuickPhase.DONE) "ALL ${state.rounds} ROUNDS COMPLETE" else "ROUND ${state.round}/${state.rounds}",
            style = MaterialTheme.typography.titleMedium,
            color = Spartan.Ash,
        )
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
            val d = min(maxWidth, maxHeight)
            TimerRing(state.progress, Modifier.size(d), trackWidth = (d.value * 0.05f).coerceIn(6f, 18f).dp) {
                Text(
                    TimeFormat.countdown(state.remainingMs),
                    style = TimerStyle.copy(fontSize = (d.value * 0.32f).coerceIn(40f, 160f).sp),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                "${TimeFormat.elapsed(state.positionMs)} / ${TimeFormat.elapsed(state.totalMs)}",
                style = TimerStyle.copy(fontSize = 24.sp),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(6.dp))
        SessionBar(state.sessionProgress, Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
        if (state.phase == QuickPhase.DONE) {
            OutlineButton("New timer", vm.reset, Modifier.fillMaxWidth())
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                ControlButton(ControlIcon.CLOSE, "Reset", vm.reset, size = 52.dp)
                ControlButton(
                    if (state.running) ControlIcon.PAUSE else ControlIcon.PLAY,
                    if (state.running) "Pause" else "Resume",
                    vm.togglePause,
                    size = 76.dp,
                    primary = true,
                )
                ControlButton(ControlIcon.NEXT, "Skip", vm.skip, size = 52.dp)
            }
        }
    }
}
