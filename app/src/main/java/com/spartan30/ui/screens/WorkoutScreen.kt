package com.spartan30.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spartan30.anim.ExerciseAnimator
import com.spartan30.data.Phase
import com.spartan30.data.Quote
import com.spartan30.workout.GateStage
import com.spartan30.workout.ReadyGate
import androidx.compose.ui.draw.alpha
import com.spartan30.timer.TimeFormat
import com.spartan30.ui.KeepScreenOn
import com.spartan30.ui.LocalFoldState
import com.spartan30.ui.components.ControlButton
import com.spartan30.ui.components.ControlIcon
import com.spartan30.ui.components.PhaseBadge
import com.spartan30.ui.components.PrimaryButton
import com.spartan30.ui.components.SessionBar
import com.spartan30.ui.components.SpartanCard
import com.spartan30.ui.components.TimerRing
import com.spartan30.ui.theme.Chamfer
import com.spartan30.ui.theme.Spartan
import com.spartan30.ui.theme.TimerStyle
import com.spartan30.workout.WorkoutUiState
import com.spartan30.workout.WorkoutViewModel

@Composable
fun WorkoutScreen(vm: WorkoutViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmEnd by rememberSaveable { mutableStateOf(false) }

    KeepScreenOn()
    BackHandler { confirmEnd = true }

    if (confirmEnd) {
        EndWorkoutDialog(
            onConfirm = {
                confirmEnd = false
                vm.endWorkout()
            },
            onDismiss = { confirmEnd = false },
        )
    }

    val actions = WorkoutActions(
        onToggle = vm::togglePause,
        onPrevious = vm::previous,
        onSkip = vm::skip,
        onAddRest = { vm.addRest() },
        onEnd = { confirmEnd = true },
        onGo = vm::go,
    )

    WorkoutContent(state, actions)
}

/** Stateless workout UI, also used by the screenshot previews. */
@Composable
fun WorkoutContent(state: WorkoutUiState, actions: WorkoutActions) {
    val gate = state.gate
    if (gate != null) {
        ReadyGateContent(state, gate, actions)
        return
    }
    val fold = LocalFoldState.current
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val wide = maxWidth >= 600.dp && maxWidth > maxHeight * 0.75f
        val tall = maxHeight > 700.dp
        when {
            fold.isTabletop -> {
                // Laptop posture: visuals on the top half, controls on the bottom half.
                val hingeTop = with(density) { fold.tabletopHingeTopPx!!.toDp() }
                val hingeBottom = with(density) { fold.tabletopHingeBottomPx!!.toDp() }
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().height(hingeTop).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        RingPanel(state, Modifier.weight(1f).fillMaxHeight())
                        AnimationPanel(state, Modifier.weight(1f).fillMaxHeight())
                    }
                    Spacer(Modifier.height((hingeBottom - hingeTop).coerceAtLeast(0.dp)))
                    Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Header(state, actions.onEnd)
                        ExerciseInfo(state)
                        Spacer(Modifier.weight(1f))
                        SessionProgress(state)
                        Spacer(Modifier.height(12.dp))
                        Controls(state, actions)
                    }
                }
            }
            wide -> {
                // Unfolded inner screen / tablet: timer and animation side by side.
                // If a vertical hinge is present (book posture), split the panes at the hinge.
                val leftWidth: Dp? = fold.bookHingeLeftPx?.let { with(density) { it.toDp() } }
                val gap: Dp = if (fold.isBook) {
                    with(density) { (fold.bookHingeRightPx!! - fold.bookHingeLeftPx!!).toDp() }.coerceAtLeast(24.dp)
                } else {
                    24.dp
                }
                Row(Modifier.fillMaxSize().padding(20.dp)) {
                    Column(
                        if (leftWidth != null) Modifier.width(leftWidth - 20.dp).fillMaxHeight() else Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        Header(state, actions.onEnd)
                        Spacer(Modifier.height(8.dp))
                        ExerciseInfo(state)
                        RingPanel(state, Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp))
                        SessionProgress(state)
                        Spacer(Modifier.height(14.dp))
                        Controls(state, actions)
                    }
                    Spacer(Modifier.width(gap))
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        AnimationPanel(state, Modifier.weight(1f).fillMaxWidth())
                        Spacer(Modifier.height(14.dp))
                        UpNextCard(state)
                        state.quote?.let {
                            Spacer(Modifier.height(14.dp))
                            QuoteCard(it)
                        }
                    }
                }
            }
            else -> {
                // Portrait phone / Fold cover screen: stacked.
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Header(state, actions.onEnd)
                    Spacer(Modifier.height(6.dp))
                    ExerciseInfo(state)
                    Row(
                        Modifier.fillMaxWidth().weight(1f).padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (tall) {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                RingPanel(state, Modifier.weight(1f).fillMaxWidth())
                                AnimationPanel(state, Modifier.weight(1f).fillMaxWidth())
                            }
                        } else {
                            RingPanel(state, Modifier.weight(1f).fillMaxHeight())
                            AnimationPanel(state, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                    val quote = state.quote
                    if (quote != null) QuoteCard(quote, compact = true) else UpNextCard(state, compact = true)
                    Spacer(Modifier.height(10.dp))
                    SessionProgress(state)
                    Spacer(Modifier.height(10.dp))
                    Controls(state, actions)
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

class WorkoutActions(
    val onToggle: () -> Unit,
    val onPrevious: () -> Unit,
    val onSkip: () -> Unit,
    val onAddRest: () -> Unit,
    val onEnd: () -> Unit,
    val onGo: () -> Unit = {},
)

@Composable
private fun Header(state: WorkoutUiState, onEnd: () -> Unit) {
    val interval = state.interval
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                interval?.stationLabel ?: "",
                style = MaterialTheme.typography.titleLarge,
                color = Spartan.BattleRed,
            )
            Text(
                interval?.sectionTitle?.uppercase() ?: "",
                style = MaterialTheme.typography.labelMedium,
                color = Spartan.Ash,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ControlButton(ControlIcon.CLOSE, "End workout", onEnd, size = 42.dp)
    }
}

@Composable
private fun ExerciseInfo(state: WorkoutUiState) {
    val interval = state.interval ?: return
    val ex = interval.exercise
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PhaseBadge(interval.phase)
            if (state.lowImpact && ex?.lowImpactName != null) {
                Spacer(Modifier.width(8.dp))
                Text("LOW-IMPACT", style = MaterialTheme.typography.labelSmall, color = Spartan.Ash)
            }
        }
        Spacer(Modifier.height(6.dp))
        val title = when {
            ex != null -> ex.displayName(state.lowImpact)
            interval.phase == Phase.BLOCK_REST -> "Hold the line"
            else -> "Recover"
        }
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.displaySmall,
            color = Spartan.Bone,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val cue = ex?.formCue(state.lowImpact)
            ?: "Breathe through the nose. Next: ${interval.preview?.displayName(state.lowImpact) ?: "cooldown"}."
        Text(cue, style = MaterialTheme.typography.bodyMedium, color = Spartan.Ash, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RingPanel(state: WorkoutUiState, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d = min(maxWidth, maxHeight)
        TimerRing(
            progress = state.intervalProgress,
            modifier = Modifier.size(d),
            trackWidth = (d.value * 0.05f).coerceIn(6f, 18f).dp,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    TimeFormat.countdown(state.intervalRemainingMs),
                    style = TimerStyle.copy(fontSize = (d.value * 0.3f).coerceIn(36f, 140f).sp),
                    color = if (state.intervalRemainingMs <= 3_000 && state.running) Spartan.BattleRed else Spartan.Bone,
                )
                Text(
                    if (state.running) "REMAINING" else "PAUSED",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = (d.value * 0.045f).coerceIn(9f, 16f).sp),
                    color = if (state.running) Spartan.Ash else Spartan.BattleRed,
                )
            }
        }
    }
}

@Composable
private fun AnimationPanel(state: WorkoutUiState, modifier: Modifier) {
    val interval = state.interval ?: return
    val shown = interval.shownExercise
    val isRest = interval.exercise == null
    SpartanCard(modifier, active = !isRest && state.running, contentPadding = 0.dp) {
        Box(Modifier.fillMaxSize()) {
            if (shown != null) {
                ExerciseAnimator(
                    kind = shown.animation(state.lowImpact),
                    elapsedMs = state.intervalElapsedMs,
                    mirrored = state.mirrored,
                    alpha = if (isRest) 0.35f else 1f,
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                )
            }
            if (isRest && shown != null) {
                Column(Modifier.align(Alignment.TopStart).padding(10.dp)) {
                    Text("UP NEXT PREVIEW", style = MaterialTheme.typography.labelSmall, color = Spartan.BattleRed)
                    Text(
                        shown.displayName(state.lowImpact).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = Spartan.Bone.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (interval.exercise?.switchSidesAtSec != null) {
                Text(
                    if (state.mirrored) "SIDE 2" else "SIDE 1",
                    style = MaterialTheme.typography.labelSmall,
                    color = Spartan.Ash,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                )
            }
            SwitchSidesBanner(state.switchBannerVisible, Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun SwitchSidesBanner(visible: Boolean, modifier: Modifier) {
    val pulse = rememberInfiniteTransition(label = "switch")
    val flash by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(260), RepeatMode.Reverse),
        label = "flash",
    )
    AnimatedVisibility(visible, modifier, enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut()) {
        Box(
            Modifier
                .clip(Chamfer)
                .background(Spartan.BattleRed.copy(alpha = flash))
                .border(1.dp, Spartan.Bone, Chamfer)
                .padding(horizontal = 22.dp, vertical = 10.dp),
        ) {
            Text("SWITCH SIDES", style = MaterialTheme.typography.headlineMedium, color = Spartan.Bone)
        }
    }
}

@Composable
private fun UpNextCard(state: WorkoutUiState, compact: Boolean = false) {
    val next = state.upNext
    SpartanCard(Modifier.fillMaxWidth(), contentPadding = if (compact) 10.dp else 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("UP NEXT", style = MaterialTheme.typography.labelMedium, color = Spartan.BattleRed)
            Spacer(Modifier.width(12.dp))
            Text(
                next?.displayName(state.lowImpact)?.uppercase() ?: "VICTORY",
                style = MaterialTheme.typography.titleMedium,
                color = Spartan.Bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!compact && next != null) {
                ExerciseAnimator(
                    kind = next.animation(state.lowImpact),
                    elapsedMs = state.positionMs,
                    alpha = 0.6f,
                    modifier = Modifier.size(width = 84.dp, height = 56.dp),
                )
            }
        }
    }
}

@Composable
private fun SessionProgress(state: WorkoutUiState) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                "${TimeFormat.elapsed(state.positionMs)} / ${TimeFormat.elapsed(state.totalMs)}",
                style = TimerStyle.copy(fontSize = 26.sp),
                color = Spartan.Bone,
                modifier = Modifier.weight(1f),
            )
            Text(
                "INTERVAL ${state.index + 1}/${state.intervalCount}",
                style = MaterialTheme.typography.labelSmall,
                color = Spartan.Ash,
            )
        }
        Spacer(Modifier.height(6.dp))
        // Markers at the end of warm-up, each block and before cooldown (base 30:00 plan).
        val total = state.totalMs.toFloat().coerceAtLeast(1f)
        val marks = listOf(240f, 570f, 900f, 1230f, 1560f).map { it * 1000f / total }
        SessionBar(state.sessionProgress, Modifier.fillMaxWidth(), marks)
    }
}

@Composable
private fun Controls(state: WorkoutUiState, a: WorkoutActions) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ControlButton(ControlIcon.PREVIOUS, "Previous", a.onPrevious, size = 52.dp)
        ControlButton(
            if (state.running) ControlIcon.PAUSE else ControlIcon.PLAY,
            if (state.running) "Pause" else "Resume",
            a.onToggle,
            size = 76.dp,
            primary = true,
        )
        ControlButton(ControlIcon.NEXT, "Skip", a.onSkip, size = 52.dp)
        ControlButton(
            icon = null,
            description = "Add 15 seconds rest",
            onClick = a.onAddRest,
            size = 52.dp,
            enabled = state.canAddRest,
            label = "+15s",
        )
    }
}

@Composable
private fun EndWorkoutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Spartan.Charcoal,
        shape = Chamfer,
        title = { Text("END WORKOUT?", style = MaterialTheme.typography.headlineMedium, color = Spartan.Bone) },
        text = {
            Text(
                "A Spartan never retreats... but your progress so far will be logged in your history.",
                style = MaterialTheme.typography.bodyMedium,
                color = Spartan.Ash,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("END", style = MaterialTheme.typography.labelLarge, color = Spartan.BattleRed)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("KEEP FIGHTING", style = MaterialTheme.typography.labelLarge, color = Spartan.Bone)
            }
        },
    )
}


@Composable
fun QuoteCard(quote: Quote, modifier: Modifier = Modifier, compact: Boolean = false) {
    SpartanCard(modifier.fillMaxWidth(), contentPadding = if (compact) 10.dp else 16.dp) {
        Text("SPARTAN WISDOM", style = MaterialTheme.typography.labelSmall, color = Spartan.BattleRed)
        Spacer(Modifier.height(4.dp))
        Text(
            "\u201c${quote.text}\u201d",
            style = if (compact) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleLarge.copy(letterSpacing = 0.02.sp),
            color = Spartan.Bone,
            maxLines = if (compact) 2 else 4,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "\u2014 ${quote.author.uppercase()}" + if (quote.source != "Original") "  \u2022  ${quote.source}" else "",
            style = MaterialTheme.typography.labelSmall,
            color = Spartan.Ash,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Pause before an exercise: get into position, then "Ready? Say GO SPARTAN". */
@Composable
private fun ReadyGateContent(state: WorkoutUiState, gate: ReadyGate, actions: WorkoutActions) {
    val interval = state.interval ?: return
    val ex = interval.exercise ?: return
    val asking = gate.stage == GateStage.ASK
    val pulse = rememberInfiniteTransition(label = "gate")
    val glow by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "glow",
    )

    val ring: @Composable (Modifier) -> Unit = { m ->
        BoxWithConstraints(m, contentAlignment = Alignment.Center) {
            val d = min(maxWidth, maxHeight)
            TimerRing(
                progress = if (asking) 1f else gate.positionRemainingMs / gate.positionMs.toFloat(),
                modifier = Modifier.size(d).alpha(if (asking) 0.55f + 0.45f * glow else 1f),
                trackWidth = (d.value * 0.05f).coerceIn(6f, 18f).dp,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (asking) {
                        Text("READY?", style = TimerStyle.copy(fontSize = (d.value * 0.2f).coerceIn(30f, 96f).sp))
                        Text(
                            if (gate.voiceEnabled) "SAY \u201cGO SPARTAN\u201d" else "TAP GO",
                            style = MaterialTheme.typography.labelLarge,
                            color = Spartan.BattleRed,
                        )
                    } else {
                        Text(
                            "${TimeFormat.ceilSeconds(gate.positionRemainingMs)}",
                            style = TimerStyle.copy(fontSize = (d.value * 0.32f).coerceIn(40f, 150f).sp),
                        )
                        Text("GET INTO POSITION", style = MaterialTheme.typography.labelMedium, color = Spartan.Ash)
                    }
                }
            }
        }
    }
    val demo: @Composable (Modifier) -> Unit = { m ->
        SpartanCard(m, active = asking, contentPadding = 0.dp) {
            ExerciseAnimator(
                kind = ex.animation(state.lowImpact),
                elapsedMs = gate.elapsedMs,
                modifier = Modifier.fillMaxSize().padding(8.dp),
            )
        }
    }
    val bottom: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            state.quote?.let {
                QuoteCard(it)
                Spacer(Modifier.height(12.dp))
            }
            val status = when {
                !asking -> "STRETCH, SET YOUR STANCE, BREATHE"
                !gate.voiceEnabled -> "VOICE START IS OFF \u2022 TAP GO WHEN READY"
                gate.listening && gate.heard != null -> "HEARD: \u201c${gate.heard.uppercase()}\u201d"
                gate.listening -> "LISTENING\u2026"
                else -> "WAITING FOR THE MICROPHONE\u2026"
            }
            Text(status, style = MaterialTheme.typography.labelMedium, color = if (gate.listening) Spartan.BattleRed else Spartan.Ash)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton("GO SPARTAN", actions.onGo, Modifier.weight(1f), height = 68.dp)
                Spacer(Modifier.width(12.dp))
                ControlButton(ControlIcon.NEXT, "Skip exercise", actions.onSkip, size = 56.dp)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val wide = maxWidth >= 600.dp && maxWidth > maxHeight * 0.75f
        val tallScreen = maxHeight > 700.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Header(state, actions.onEnd)
            Spacer(Modifier.height(6.dp))
            PhaseBadgeText(if (asking) "READY CHECK" else "POSITION")
            Text(
                ex.displayName(state.lowImpact).uppercase(),
                style = MaterialTheme.typography.displaySmall,
                color = Spartan.Bone,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(ex.formCue(state.lowImpact), style = MaterialTheme.typography.bodyMedium, color = Spartan.Ash, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    ring(Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        demo(Modifier.weight(1f).fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        bottom()
                    }
                }
            } else {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (tallScreen) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ring(Modifier.weight(1f).fillMaxWidth())
                            demo(Modifier.weight(1f).fillMaxWidth())
                        }
                    } else {
                        ring(Modifier.weight(1f).fillMaxHeight())
                        demo(Modifier.weight(1f).fillMaxHeight())
                    }
                }
                Spacer(Modifier.height(10.dp))
                bottom()
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun PhaseBadgeText(text: String) {
    Box(
        Modifier
            .clip(Chamfer)
            .background(Spartan.Charcoal)
            .border(1.dp, Spartan.BattleRed, Chamfer)
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Spartan.Bone)
    }
}
