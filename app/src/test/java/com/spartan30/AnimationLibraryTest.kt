package com.spartan30

import com.spartan30.anim.AnimKind
import com.spartan30.anim.AnimationLibrary
import com.spartan30.anim.Joint
import com.spartan30.anim.Param
import com.spartan30.anim.PoseMath
import com.spartan30.data.DefaultPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AnimationLibraryTest {
    @Test
    fun everyKindHasAWellFormedSpec() {
        AnimKind.entries.forEach { kind ->
            val spec = AnimationLibrary.all[kind]
            assertTrue("missing $kind", spec != null)
            spec!!
            assertEquals(0f, spec.keys.first().t)
            assertEquals(1f, spec.keys.last().t)
            spec.keys.zipWithNext().forEach { (a, b) -> assertTrue("$kind keys out of order", b.t >= a.t) }
            spec.keys.forEach { assertEquals(Param.COUNT, it.p.size) }
            assertTrue(spec.periodMs > 0)
        }
    }

    @Test
    fun everyPlannedExerciseHasAnAnimation() {
        DefaultPlan.plan.timeline().mapNotNull { it.exercise }.forEach { ex ->
            assertTrue(AnimationLibrary.all.containsKey(ex.anim))
            assertTrue(AnimationLibrary.all.containsKey(ex.animation(lowImpact = true)))
        }
    }

    @Test
    fun groundedFiguresStandOnTheFloor() {
        AnimationLibrary.all.forEach { (kind, spec) ->
            for (i in 0..20) {
                val pose = PoseMath.sample(spec, i / 20f)
                val joints = PoseMath.joints(pose, spec.grounded)
                joints.forEach { assertTrue("$kind produced NaN", !it.isNaN()) }
                if (spec.grounded) {
                    var maxY = joints[Joint.HEAD * 2 + 1] + PoseMath.HEAD_R
                    for (j in 1 until Joint.COUNT) maxY = maxOf(maxY, joints[j * 2 + 1])
                    assertTrue("$kind not grounded", abs(maxY + pose[Param.LIFT]) < 1e-4f)
                }
            }
        }
    }

    @Test
    fun tempoPushUpUsesThreeSecondDescentAndOneSecondPress() {
        val spec = AnimationLibrary.all.getValue(AnimKind.TEMPO_PUSH_UP)
        assertEquals(4000, spec.periodMs)
        assertEquals(0.75f, spec.keys[1].t)
        // Shoulder is lowest at 3s into the loop.
        fun shoulderY(ms: Long): Float {
            val j = PoseMath.joints(PoseMath.sample(spec, PoseMath.loopFraction(spec, ms)), spec.grounded)
            return j[Joint.SHOULDER_CENTER * 2 + 1]
        }
        assertTrue(shoulderY(3000) > shoulderY(0))
        assertTrue(shoulderY(3000) > shoulderY(1500))
        assertTrue(shoulderY(3000) > shoulderY(3500))
    }

    @Test
    fun loopFractionWraps() {
        val spec = AnimationLibrary.all.getValue(AnimKind.HIGH_KNEES)
        assertEquals(0f, PoseMath.loopFraction(spec, spec.periodMs.toLong()))
        assertEquals(0.5f, PoseMath.loopFraction(spec, spec.periodMs * 2L + spec.periodMs / 2))
    }
}
