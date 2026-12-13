package com.spartan30.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spartan30.data.DefaultPlan
import com.spartan30.data.SpartanSettings
import com.spartan30.data.Stats
import com.spartan30.ui.components.EmblemStyle
import com.spartan30.ui.components.OutlineButton
import com.spartan30.ui.components.PrimaryButton
import com.spartan30.ui.components.SectionHeader
import com.spartan30.ui.components.SpartanCard
import com.spartan30.ui.components.SpartanEmblem
import com.spartan30.ui.components.SpearDivider
import com.spartan30.ui.components.StatTile
import com.spartan30.ui.components.ToggleRow
import com.spartan30.ui.theme.Spartan
import com.spartan30.workout.WorkoutViewModel
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HomeScreen(
    vm: WorkoutViewModel,
    onBegin: () -> Unit,
    onQuickTimer: () -> Unit,
    onHistory: () -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val context = LocalContext.current
    fun micGranted() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    // Ask for the microphone the first time voice start is needed; the workout starts either way
    // (without the permission the ready check simply uses the GO button).
    val beginAfterPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onBegin() }
    val enableVoice = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setVoiceGo(granted)
    }
    HomeContent(
        settings = settings,
        completed = Stats.completedSessions(history),
        streak = Stats.currentStreak(history, LocalDate.now(zone), zone),
        onLowImpact = { vm.setLowImpact(it) },
        onCues = { vm.setCues(it) },
        onReadyCheck = { vm.setReadyCheck(it) },
        onVoiceGo = { on ->
            if (on && !micGranted()) enableVoice.launch(Manifest.permission.RECORD_AUDIO) else vm.setVoiceGo(on)
        },
        onSpartanFigure = { vm.setSpartanFigure(it) },
        onBegin = {
            if (settings.readyCheck && settings.voiceGo && !micGranted()) {
                beginAfterPermission.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                onBegin()
            }
        },
        onQuickTimer = onQuickTimer,
        onHistory = onHistory,
    )
}

/** Stateless home UI, also used by the screenshot previews. */
@Composable
fun HomeContent(
    settings: SpartanSettings,
    completed: Int,
    streak: Int,
    onLowImpact: (Boolean) -> Unit,
    onCues: (Boolean) -> Unit,
    onReadyCheck: (Boolean) -> Unit,
    onVoiceGo: (Boolean) -> Unit,
    onSpartanFigure: (Boolean) -> Unit,
    onBegin: () -> Unit,
    onQuickTimer: () -> Unit,
    onHistory: () -> Unit,
) {

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(Spartan.Crimson.copy(alpha = 0.16f), Color.Transparent),
                        center = center.copy(y = size.height * 0.2f),
                        radius = size.maxDimension * 0.6f,
                    ),
                )
            }
            .safeDrawingPadding(),
    ) {
        val wide = maxWidth >= 600.dp

        val hero: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                SpartanEmblem(size = if (wide) 150.dp else 116.dp, style = EmblemStyle.SHIELD)
                Spacer(Modifier.height(12.dp))
                Text("SPARTAN 30", style = MaterialTheme.typography.displayLarge, color = Spartan.Bone, textAlign = TextAlign.Center)
                Text(
                    "30-MINUTE BODYWEIGHT • ZERO EQUIPMENT",
                    style = MaterialTheme.typography.labelMedium,
                    color = Spartan.Ash,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                SpearDivider(Modifier.fillMaxWidth(0.7f).height(8.dp))
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("$completed", "Sessions completed", Modifier.weight(1f))
                    StatTile("$streak", "Day streak", Modifier.weight(1f))
                }
                Spacer(Modifier.height(18.dp))
                PrimaryButton("BEGIN", onBegin, Modifier.fillMaxWidth(), height = 72.dp, textStyle = MaterialTheme.typography.displaySmall)
            }
        }

        val controls: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth()) {
                SpartanCard(Modifier.fillMaxWidth()) {
                    ToggleRow(
                        "Low-impact",
                        "No jumping: air squats, step-back burpees, standard push-ups",
                        settings.lowImpact,
                        onLowImpact,
                    )
                    SpearDivider(Modifier.fillMaxWidth().height(6.dp))
                    ToggleRow(
                        "Audio & haptics",
                        "3-2-1 beeps, spoken exercise names, vibration pulses",
                        settings.audioEnabled || settings.hapticEnabled,
                        onCues,
                    )
                    SpearDivider(Modifier.fillMaxWidth().height(6.dp))
                    ToggleRow(
                        "Ready check",
                        "Pause before each exercise: 5s to get in position, then go when you're ready",
                        settings.readyCheck,
                        onReadyCheck,
                    )
                    if (settings.readyCheck) {
                        ToggleRow(
                            "Voice start",
                            "Say \u201cGO SPARTAN\u201d to start each exercise (uses the microphone)",
                            settings.voiceGo,
                            onVoiceGo,
                        )
                    }
                    SpearDivider(Modifier.fillMaxWidth().height(6.dp))
                    ToggleRow(
                        "Spartan warrior figure",
                        "Helmet, crest and cape. Off for the classic stick figure",
                        settings.spartanFigure,
                        onSpartanFigure,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlineButton("Quick timer", onQuickTimer, Modifier.weight(1f))
                    OutlineButton("History", onHistory, Modifier.weight(1f))
                }
                Spacer(Modifier.height(20.dp))
                SectionHeader("Battle plan")
                Spacer(Modifier.height(10.dp))
                PlanOverview()
            }
        }

        if (wide) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { hero() }
                Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { controls() }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.widthIn(max = 560.dp)) {
                    Column {
                        hero()
                        Spacer(Modifier.height(20.dp))
                        controls()
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanOverview() {
    val plan = DefaultPlan.plan
    val rows = buildList {
        add(Triple("WARM-UP", "Prepare for battle", "4:00"))
        plan.blocks.forEach { add(Triple("BLOCK ${it.number}", it.title, "5:30")) }
        add(Triple("COOLDOWN", "Recover like a king", "4:00"))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { i, (tag, title, dur) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (i in 1..4) Spartan.Charcoal else Spartan.Obsidian)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(4.dp).height(22.dp).background(if (i in 1..4) Spartan.Crimson else Spartan.Ember))
                Spacer(Modifier.width(10.dp))
                Text(tag, style = MaterialTheme.typography.titleSmall, color = Spartan.Bone, modifier = Modifier.width(96.dp))
                Text(title, style = MaterialTheme.typography.bodyMedium, color = Spartan.Ash, modifier = Modifier.weight(1f))
                Text(dur, style = MaterialTheme.typography.titleSmall, color = Spartan.Bone)
            }
        }
    }
}
