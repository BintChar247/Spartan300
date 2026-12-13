package com.spartan30.data

import com.spartan30.anim.AnimKind

enum class Phase(val label: String) {
    WARM_UP("WARM-UP"),
    WORK("WORK"),
    REST("REST"),
    BLOCK_REST("BLOCK REST"),
    COOLDOWN("COOLDOWN"),
    ;

    val isRest: Boolean get() = this == REST || this == BLOCK_REST
}

data class Exercise(
    val name: String,
    val cue: String,
    val anim: AnimKind,
    /** Seconds into the interval at which a unilateral exercise switches sides. */
    val switchSidesAtSec: Int? = null,
    val lowImpactName: String? = null,
    val lowImpactCue: String? = null,
    val lowImpactAnim: AnimKind? = null,
) {
    fun displayName(lowImpact: Boolean): String = if (lowImpact && lowImpactName != null) lowImpactName else name
    fun formCue(lowImpact: Boolean): String = if (lowImpact && lowImpactCue != null) lowImpactCue else cue
    fun animation(lowImpact: Boolean): AnimKind = if (lowImpact && lowImpactAnim != null) lowImpactAnim else anim
}

data class Block(val number: Int, val title: String, val exercises: List<Exercise>)

/**
 * One timed segment of the flattened session.
 * For rest intervals [exercise] is null and [preview] is the exercise that comes next.
 */
data class Interval(
    val phase: Phase,
    val durationSec: Int,
    val exercise: Exercise?,
    val preview: Exercise?,
    /** e.g. "WARM-UP", "BLOCK 2", "COOLDOWN". */
    val section: String,
    /** e.g. "Shield & Rotation". */
    val sectionTitle: String,
    /** 1-based station within its section. */
    val station: Int,
    val stationCount: Int,
) {
    val stationLabel: String get() = "$section • $station/$stationCount"

    /** The exercise to show in the animation panel (the upcoming one during rests). */
    val shownExercise: Exercise? get() = exercise ?: preview
}

data class WorkoutPlan(
    val name: String,
    val warmUp: List<Exercise>,
    val blocks: List<Block>,
    val cooldown: List<Exercise>,
    val warmUpSec: Int = 60,
    val workSec: Int = 40,
    val restSec: Int = 20,
    val blockRestSec: Int = 30,
    val cooldownSec: Int = 60,
) {
    /** Flattens the plan into the exact sequence of timed intervals. */
    fun timeline(): List<Interval> {
        val raw = mutableListOf<Interval>()
        warmUp.forEachIndexed { i, ex ->
            raw += Interval(Phase.WARM_UP, warmUpSec, ex, null, "WARM-UP", "Prepare for battle", i + 1, warmUp.size)
        }
        blocks.forEach { block ->
            val section = "BLOCK ${block.number}"
            val n = block.exercises.size
            block.exercises.forEachIndexed { i, ex ->
                raw += Interval(Phase.WORK, workSec, ex, null, section, block.title, i + 1, n)
                raw += Interval(Phase.REST, restSec, null, null, section, block.title, i + 1, n)
            }
            raw += Interval(Phase.BLOCK_REST, blockRestSec, null, null, section, block.title, n, n)
        }
        cooldown.forEachIndexed { i, ex ->
            raw += Interval(Phase.COOLDOWN, cooldownSec, ex, null, "COOLDOWN", "Recover like a king", i + 1, cooldown.size)
        }
        // Fill the "up next" preview for every rest with the next exercise in the timeline.
        return raw.mapIndexed { index, interval ->
            if (interval.exercise != null) {
                interval
            } else {
                val next = raw.subList(index + 1, raw.size).firstOrNull { it.exercise != null }?.exercise
                interval.copy(preview = next)
            }
        }
    }

    fun totalSeconds(): Int = timeline().sumOf { it.durationSec }
}

object DefaultPlan {
    val plan: WorkoutPlan = WorkoutPlan(
        name = "Spartan 30",
        warmUp = listOf(
            Exercise("Jumping Jacks", "Light on the toes, full arm reach overhead.", AnimKind.JUMPING_JACKS),
            Exercise(
                "World's Greatest Stretch", "Deep lunge, elbow to instep, rotate and reach to the sky.",
                AnimKind.WORLDS_GREATEST_STRETCH, switchSidesAtSec = 30,
            ),
            Exercise("Inchworm Walkouts", "Hinge, walk the hands out to plank, walk back with soft knees.", AnimKind.INCHWORM),
            Exercise("Bodyweight Squats + Arm Circles", "Chest proud, sit between the heels, big slow circles.", AnimKind.SQUAT_ARM_CIRCLES),
        ),
        blocks = listOf(
            Block(
                1, "Phalanx Push & Drive",
                listOf(
                    Exercise("Tempo Push-Ups", "Three seconds down, one second up. Body like a spear.", AnimKind.TEMPO_PUSH_UP),
                    Exercise("Reverse Lunges", "Step back, back knee kisses the floor, alternate legs.", AnimKind.REVERSE_LUNGE),
                    Exercise("Forearm Plank Shoulder Taps", "Hips square and still. Tap, plant, switch.", AnimKind.PLANK_SHOULDER_TAPS),
                    Exercise("Glute Bridge March", "Hips high and level while the knees march.", AnimKind.GLUTE_BRIDGE_MARCH),
                    Exercise("Mountain Climbers", "Shoulders over wrists, drive the knees fast.", AnimKind.MOUNTAIN_CLIMBERS),
                ),
            ),
            Block(
                2, "Shield & Rotation",
                listOf(
                    Exercise("Pike Push-Ups", "Hips high, lower the crown of the head between the hands.", AnimKind.PIKE_PUSH_UP),
                    Exercise(
                        "Split Squat Pulses", "Stay low, short pulses, front knee tracks the toes.",
                        AnimKind.SPLIT_SQUAT_PULSES, switchSidesAtSec = 20,
                    ),
                    Exercise(
                        "Side Plank Hip Dips", "Elbow under shoulder, dip the hip and drive it high.",
                        AnimKind.SIDE_PLANK_HIP_DIPS, switchSidesAtSec = 20,
                    ),
                    Exercise("Superman Swimmers", "Chest and thighs lifted, sweep the arms like oars.", AnimKind.SUPERMAN_SWIMMERS),
                    Exercise("Skater Hops", "Bound side to side, land soft on one leg.", AnimKind.SKATER_HOPS),
                ),
            ),
            Block(
                3, "Spear Power",
                listOf(
                    Exercise(
                        "Decline Push-Ups", "Feet raised, ribs down, press the floor away.", AnimKind.DECLINE_PUSH_UP,
                        lowImpactName = "Standard Push-Ups", lowImpactCue = "Hands under shoulders, chest to fist height.",
                        lowImpactAnim = AnimKind.PUSH_UP,
                    ),
                    Exercise(
                        "Jump Squats", "Load the hips, explode up, land soft.", AnimKind.JUMP_SQUAT,
                        lowImpactName = "Fast Air Squats", lowImpactCue = "Quick tempo, full depth, no jump.",
                        lowImpactAnim = AnimKind.AIR_SQUAT,
                    ),
                    Exercise("Bear Crawl Forward & Back", "Knees hover an inch off the floor, opposite hand and foot.", AnimKind.BEAR_CRAWL),
                    Exercise(
                        "Bird-Dog Crunch", "Reach long, then crunch elbow to knee under the body.",
                        AnimKind.BIRD_DOG_CRUNCH, switchSidesAtSec = 20,
                    ),
                    Exercise(
                        "Burpees", "Chest to floor, snap the feet in, jump and clap overhead.", AnimKind.BURPEE,
                        lowImpactName = "Step-Back Burpees", lowImpactCue = "Step back one leg at a time, stand tall and reach.",
                        lowImpactAnim = AnimKind.STEP_BACK_BURPEE,
                    ),
                ),
            ),
            Block(
                4, "Last Stand Finisher",
                listOf(
                    Exercise("Diamond Push-Ups", "Hands close, elbows brush the ribs. Close-grip is fine.", AnimKind.DIAMOND_PUSH_UP),
                    Exercise("Wall Sit", "Thighs parallel, back flat on the wall. Hold the line.", AnimKind.WALL_SIT),
                    Exercise("Hollow-Body Hold", "Low back glued to the floor, arms and legs long.", AnimKind.HOLLOW_BODY_HOLD),
                    Exercise("Prone Y-T-W Raises", "Thumbs up, squeeze the shoulder blades on every letter.", AnimKind.PRONE_YTW),
                    Exercise("High Knees", "Knees to hip height, fast arms. Empty the tank.", AnimKind.HIGH_KNEES),
                ),
            ),
        ),
        cooldown = listOf(
            Exercise(
                "Child's Pose with Lateral Reach", "Sink the hips to the heels, walk both hands to one side.",
                AnimKind.CHILDS_POSE_REACH, switchSidesAtSec = 30,
            ),
            Exercise(
                "Supine Figure-4 Stretch", "Ankle over knee, pull the thigh in gently.",
                AnimKind.FIGURE_FOUR, switchSidesAtSec = 30,
            ),
            Exercise(
                "Open-Book Thoracic Rotations", "Knees stacked, open the top arm and follow it with the eyes.",
                AnimKind.OPEN_BOOK, switchSidesAtSec = 30,
            ),
            Exercise("Nasal Box Breathing", "In 4, hold 4, out 4, hold 4. Through the nose.", AnimKind.BOX_BREATHING),
        ),
    )
}
