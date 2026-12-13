package com.spartan30.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.spartan30.anim.AnimKind
import com.spartan30.anim.ExerciseAnimator
import com.spartan30.data.DefaultPlan
import com.spartan30.data.Phase
import com.spartan30.data.SpartanSettings
import com.spartan30.quick.QuickPhase
import com.spartan30.quick.QuickTimerState
import com.spartan30.ui.components.EmblemStyle
import com.spartan30.ui.components.SpartanEmblem
import com.spartan30.ui.screens.HomeContent
import com.spartan30.ui.screens.QuickTimerActions
import com.spartan30.ui.screens.QuickTimerContent
import com.spartan30.ui.screens.SummaryContent
import com.spartan30.ui.screens.WorkoutActions
import com.spartan30.ui.screens.WorkoutContent
import com.spartan30.ui.theme.Spartan
import com.spartan30.ui.theme.SpartanTheme
import com.spartan30.workout.SessionResult
import com.spartan30.workout.WorkoutUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val COVER = "w411dp-h914dp-xxhdpi"
private const val INNER = "w841dp-h934dp-xhdpi"

/**
 * Renders screenshot previews of the real Compose UI with Robolectric native graphics.
 * Run with: ./gradlew testDebugUnitTest -Ppreviews  (output: app/build/previews/)
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = COVER)
class ScreenPreviewTest {
    @get:Rule
    val compose = createComposeRule()

    private val timeline = DefaultPlan.plan.timeline()
    private val noActions = WorkoutActions({}, {}, {}, {}, {})

    private fun shot(name: String, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SpartanTheme {
                Box(Modifier.fillMaxSize().background(Spartan.Obsidian)) { content() }
            }
        }
        compose.mainClock.advanceTimeBy(600)
        compose.onRoot().captureRoboImage("build/previews/$name.png")
    }

    private fun workoutState(index: Int, elapsedMs: Long, running: Boolean = true, lowImpact: Boolean = false): WorkoutUiState {
        val interval = timeline[index]
        val position = timeline.take(index).sumOf { it.durationSec * 1000L } + elapsedMs
        val switchMs = interval.exercise?.switchSidesAtSec?.times(1000L)
        val upNext = interval.preview
            ?: timeline.drop(index + 1).firstOrNull { it.exercise != null }?.exercise
        return WorkoutUiState(
            active = true,
            index = index,
            intervalCount = timeline.size,
            interval = interval,
            upNext = upNext,
            intervalElapsedMs = elapsedMs,
            intervalDurationMs = interval.durationSec * 1000L,
            positionMs = position,
            totalMs = 1_800_000L,
            running = running,
            lowImpact = lowImpact,
            mirrored = switchMs != null && elapsedMs >= switchMs,
            switchBannerVisible = switchMs != null && elapsedMs in switchMs until switchMs + 2_500L,
        )
    }

    private fun indexOf(name: String) = timeline.indexOfFirst { it.exercise?.name == name }

    @Test
    fun home_cover() = shot("01-home-cover") {
        HomeContent(SpartanSettings(), completed = 12, streak = 4, {}, {}, {}, {}, {})
    }

    @Test
    @Config(qualifiers = INNER)
    fun home_inner() = shot("02-home-inner") {
        HomeContent(SpartanSettings(lowImpact = true), completed = 12, streak = 4, {}, {}, {}, {}, {})
    }

    @Test
    fun workout_tempo_pushups_cover() = shot("03-workout-tempo-pushups-cover") {
        WorkoutContent(workoutState(indexOf("Tempo Push-Ups"), 13_400), noActions)
    }

    @Test
    fun workout_switch_sides_cover() = shot("04-workout-switch-sides-cover") {
        WorkoutContent(workoutState(indexOf("Side Plank Hip Dips"), 20_700), noActions)
    }

    @Test
    fun workout_rest_preview_cover() = shot("05-workout-rest-preview-cover") {
        val rest = timeline.indexOfFirst { it.phase == Phase.REST && it.preview?.name == "Burpees" }
        WorkoutContent(workoutState(rest, 6_200), noActions)
    }

    @Test
    @Config(qualifiers = INNER)
    fun workout_inner() = shot("06-workout-burpees-inner") {
        WorkoutContent(workoutState(indexOf("Burpees"), 15_500), noActions)
    }

    @Test
    @Config(qualifiers = INNER)
    fun workout_inner_low_impact_paused() = shot("07-workout-low-impact-paused-inner") {
        WorkoutContent(workoutState(indexOf("Jump Squats"), 22_000, running = false, lowImpact = true), noActions)
    }

    @Test
    @Config(qualifiers = INNER)
    fun workout_box_breathing_inner() = shot("08-workout-box-breathing-inner") {
        WorkoutContent(workoutState(indexOf("Nasal Box Breathing"), 2_600), noActions)
    }

    @Test
    fun summary_cover() = shot("09-summary-cover") {
        SummaryContent(
            SessionResult(0L, 1_800, 1_800, completed = true, lowImpact = false, stationsCompleted = 28, stationsTotal = 28),
            streak = 5, completedSessions = 13, reveal = 1f, onHome = {}, onHistory = {},
        )
    }

    private val quickActions = QuickTimerActions({}, {}, {}, {}, {}, {}, {})

    @Test
    fun quick_timer_setup_cover() = shot("10-quick-timer-setup-cover") {
        QuickTimerContent(QuickTimerState(workSec = 45, restSec = 15, rounds = 10), quickActions) {}
    }

    @Test
    fun quick_timer_running_cover() = shot("11-quick-timer-running-cover") {
        QuickTimerContent(
            QuickTimerState(
                workSec = 45, restSec = 15, rounds = 10, active = true, running = true,
                phase = QuickPhase.WORK, round = 4, remainingMs = 27_300, durationMs = 45_000,
                positionMs = 212_000, totalMs = 590_000,
            ),
            quickActions,
        ) {}
    }

    @Test
    fun splash_emblems() = shot("12-emblems") {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            SpartanEmblem(size = 200.dp, style = EmblemStyle.HELMET)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                SpartanEmblem(size = 140.dp, style = EmblemStyle.SHIELD)
                SpartanEmblem(size = 140.dp, style = EmblemStyle.BADGE)
            }
        }
    }

    /** All 31 animations at one moment, as a contact sheet. */
    @Test
    @Config(qualifiers = "w900dp-h1300dp-mdpi")
    fun all_animations_sheet() = shot("13-all-animations") {
        val kinds = AnimKind.entries
        Column(Modifier.padding(8.dp)) {
            kinds.chunked(5).forEach { row ->
                Row {
                    row.forEach { kind ->
                        Column(Modifier.size(176.dp, 182.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            ExerciseAnimator(kind, elapsedMs = 1_300L, modifier = Modifier.size(170.dp, 150.dp))
                            Text(kind.name.replace('_', ' '), color = Spartan.Ash, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    /** Frame sequences of a few animations, stitched into GIFs afterwards. */
    @Test
    @Config(qualifiers = "w320dp-h240dp-mdpi")
    fun animation_frames() {
        val kinds = listOf(
            AnimKind.TEMPO_PUSH_UP, AnimKind.BURPEE, AnimKind.JUMPING_JACKS, AnimKind.MOUNTAIN_CLIMBERS,
            AnimKind.SKATER_HOPS, AnimKind.BEAR_CRAWL, AnimKind.WORLDS_GREATEST_STRETCH, AnimKind.BOX_BREATHING,
        )
        val elapsed = mutableLongStateOf(0L)
        var kind = kinds.first()
        val current = androidx.compose.runtime.mutableStateOf(kind)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            SpartanTheme {
                Box(Modifier.fillMaxSize().background(Spartan.Obsidian)) {
                    ExerciseAnimator(current.value, elapsed.longValue, Modifier.fillMaxSize())
                }
            }
        }
        kinds.forEach { k ->
            kind = k
            current.value = k
            val period = com.spartan30.anim.AnimationLibrary.all.getValue(k).periodMs.toLong()
            val span = if (k == AnimKind.BOX_BREATHING) 16_000L else period
            val frames = 24
            for (f in 0 until frames) {
                elapsed.longValue = span * f / frames
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
                compose.onRoot().captureRoboImage("build/previews/frames/${k.name.lowercase()}_%02d.png".format(f))
            }
        }
    }
}
