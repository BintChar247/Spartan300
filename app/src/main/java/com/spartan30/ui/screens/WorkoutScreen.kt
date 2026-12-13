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
import com.spartan30.timer.TimeFormat
import com.spartan30.ui.KeepScreenOn
import com.spartan30.ui.LocalFoldState
import com.spartan30.ui.components.ControlButton
import com.spartan30.ui.components.ControlIcon
import com.spartan30.ui.components.PhaseBadge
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
    )

    WorkoutContent(state, actions)
}

/** Stateless workout UI, also used by the screenshot previews. */
@Composable
fun WorkoutContent(state: WorkoutUiState, actions: WorkoutActions) {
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
                    UpNextCard(state, compact = true)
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
