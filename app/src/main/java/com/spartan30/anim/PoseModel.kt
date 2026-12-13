package com.spartan30.anim

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Every looping figure animation in the app. Keyframes live in [AnimationLibrary]. */
enum class AnimKind {
    JUMPING_JACKS, WORLDS_GREATEST_STRETCH, INCHWORM, SQUAT_ARM_CIRCLES,
    TEMPO_PUSH_UP, REVERSE_LUNGE, PLANK_SHOULDER_TAPS, GLUTE_BRIDGE_MARCH, MOUNTAIN_CLIMBERS,
    PIKE_PUSH_UP, SPLIT_SQUAT_PULSES, SIDE_PLANK_HIP_DIPS, SUPERMAN_SWIMMERS, SKATER_HOPS,
    DECLINE_PUSH_UP, PUSH_UP, JUMP_SQUAT, AIR_SQUAT, BEAR_CRAWL, BIRD_DOG_CRUNCH, BURPEE, STEP_BACK_BURPEE,
    DIAMOND_PUSH_UP, WALL_SIT, HOLLOW_BODY_HOLD, PRONE_YTW, HIGH_KNEES,
    CHILDS_POSE_REACH, FIGURE_FOUR, OPEN_BOOK, BOX_BREATHING,
}

enum class FigureView { SIDE, FRONT, TOP }
enum class Prop { NONE, BOX, WALL }
enum class Easing { SMOOTH, LINEAR }

/**
 * One keyframe: [t] is the normalized loop position (0f..1f) and [p] holds the 13 pose
 * parameters in the order of [Param].
 */
class Keyframe(val t: Float, val p: FloatArray)

class AnimSpec(
    val periodMs: Int,
    val view: FigureView,
    val grounded: Boolean,
    val prop: Prop,
    val easing: Easing,
    /** Index into [Joint] of the joint that travels the most; it carries the motion arrow. */
    val keyJoint: Int,
    val keys: List<Keyframe>,
)

/** Pose parameter indices. Angles are absolute degrees; see tools/gen_poses.py. */
object Param {
    const val X = 0
    const val LIFT = 1
    const val SPREAD = 2
    const val TORSO = 3
    const val HEAD = 4
    const val ARM1_UPPER = 5
    const val ARM1_LOWER = 6
    const val ARM2_UPPER = 7
    const val ARM2_LOWER = 8
    const val LEG1_UPPER = 9
    const val LEG1_LOWER = 10
    const val LEG2_UPPER = 11
    const val LEG2_LOWER = 12
    const val COUNT = 13
}

/** Joint indices in the array returned by [PoseMath.joints]. */
object Joint {
    const val HEAD = 0
    const val NECK = 1
    const val SHOULDER1 = 2
    const val ELBOW1 = 3
    const val HAND1 = 4
    const val SHOULDER2 = 5
    const val ELBOW2 = 6
    const val HAND2 = 7
    const val HIP1 = 8
    const val KNEE1 = 9
    const val FOOT1 = 10
    const val HIP2 = 11
    const val KNEE2 = 12
    const val FOOT2 = 13
    const val HIP_CENTER = 14
    const val SHOULDER_CENTER = 15
    const val COUNT = 16
}

/** Forward kinematics and keyframe interpolation, pure Kotlin so it is unit-testable. */
object PoseMath {
    const val TORSO = 0.30f
    const val NECK = 0.05f
    const val HEAD_R = 0.06f
    const val UPPER_ARM = 0.15f
    const val FOREARM = 0.14f
    const val THIGH = 0.22f
    const val SHIN = 0.22f

    private fun ease(e: Easing, u: Float): Float = when (e) {
        Easing.LINEAR -> u
        Easing.SMOOTH -> u * u * (3f - 2f * u)
    }

    /** Interpolated pose at loop position [frac] (0f..1f). Writes into [out] if given. */
    fun sample(spec: AnimSpec, frac: Float, out: FloatArray = FloatArray(Param.COUNT)): FloatArray {
        val f = frac.coerceIn(0f, 1f)
        val keys = spec.keys
        for (i in 0 until keys.size - 1) {
            val a = keys[i]
            val b = keys[i + 1]
            if (f >= a.t && f <= b.t) {
                val span = b.t - a.t
                val u = if (span <= 0f) 0f else ease(spec.easing, (f - a.t) / span)
                for (k in 0 until Param.COUNT) out[k] = a.p[k] + (b.p[k] - a.p[k]) * u
                return out
            }
        }
        keys.last().p.copyInto(out)
        return out
    }

    /** Loop position for an elapsed time in milliseconds. */
    fun loopFraction(spec: AnimSpec, elapsedMs: Long): Float {
        val period = spec.periodMs.toLong().coerceAtLeast(1)
        val m = ((elapsedMs % period) + period) % period
        return m.toFloat() / period
    }

    /**
     * Joint positions in figure units (x right, y down). For grounded animations the
     * lowest point sits on y = 0 minus the lift. Returns 2 * [Joint.COUNT] floats (x, y pairs).
     */
    fun joints(p: FloatArray, grounded: Boolean, out: FloatArray = FloatArray(Joint.COUNT * 2)): FloatArray {
        fun dx(a: Float) = sin(Math.toRadians(a.toDouble())).toFloat()
        fun dy(a: Float) = cos(Math.toRadians(a.toDouble())).toFloat()

        val sx = TORSO * dx(p[Param.TORSO])
        val sy = TORSO * dy(p[Param.TORSO])
        val headA = p[Param.TORSO] + p[Param.HEAD]
        val sp = p[Param.SPREAD]

        fun set(j: Int, x: Float, y: Float) { out[j * 2] = x; out[j * 2 + 1] = y }
        set(Joint.HIP_CENTER, 0f, 0f)
        set(Joint.SHOULDER_CENTER, sx, sy)
        set(Joint.NECK, sx + NECK * dx(headA), sy + NECK * dy(headA))
        set(Joint.HEAD, sx + (NECK + HEAD_R) * dx(headA), sy + (NECK + HEAD_R) * dy(headA))
        set(Joint.SHOULDER1, sx + sp, sy)
        set(Joint.SHOULDER2, sx - sp, sy)
        set(Joint.HIP1, sp * 0.6f, 0f)
        set(Joint.HIP2, -sp * 0.6f, 0f)

        fun limb(origin: Int, mid: Int, end: Int, a: Float, b: Float, l1: Float, l2: Float) {
            val ox = out[origin * 2]
            val oy = out[origin * 2 + 1]
            val mx = ox + l1 * dx(a)
            val my = oy + l1 * dy(a)
            set(mid, mx, my)
            set(end, mx + l2 * dx(b), my + l2 * dy(b))
        }
        limb(Joint.SHOULDER1, Joint.ELBOW1, Joint.HAND1, p[Param.ARM1_UPPER], p[Param.ARM1_LOWER], UPPER_ARM, FOREARM)
        limb(Joint.SHOULDER2, Joint.ELBOW2, Joint.HAND2, p[Param.ARM2_UPPER], p[Param.ARM2_LOWER], UPPER_ARM, FOREARM)
        limb(Joint.HIP1, Joint.KNEE1, Joint.FOOT1, p[Param.LEG1_UPPER], p[Param.LEG1_LOWER], THIGH, SHIN)
        limb(Joint.HIP2, Joint.KNEE2, Joint.FOOT2, p[Param.LEG2_UPPER], p[Param.LEG2_LOWER], THIGH, SHIN)

        var maxY = out[Joint.HEAD * 2 + 1] + HEAD_R
        var minY = out[Joint.HEAD * 2 + 1] - HEAD_R
        for (j in 1 until Joint.COUNT) {
            val y = out[j * 2 + 1]
            maxY = max(maxY, y)
            minY = min(minY, y)
        }
        val shiftY = if (grounded) -maxY - p[Param.LIFT] else -0.45f - (minY + maxY) / 2f
        val shiftX = p[Param.X]
        for (j in 0 until Joint.COUNT) {
            out[j * 2] += shiftX
            out[j * 2 + 1] += shiftY
        }
        return out
    }
}
