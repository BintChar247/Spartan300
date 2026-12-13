package com.spartan30

import com.spartan30.data.DefaultPlan
import com.spartan30.data.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutPlanTest {
    private val timeline = DefaultPlan.plan.timeline()

    @Test
    fun flattenedTimelineSumsToExactly1800Seconds() {
        assertEquals(1_800, timeline.sumOf { it.durationSec })
        assertEquals(1_800, DefaultPlan.plan.totalSeconds())
    }

    @Test
    fun warmUpIsFourMinutesWithNoRest() {
        val warm = timeline.takeWhile { it.phase == Phase.WARM_UP }
        assertEquals(4, warm.size)
        assertTrue(warm.all { it.durationSec == 60 })
        assertEquals(Phase.WORK, timeline[4].phase)
    }

    @Test
    fun eachBlockIsFiveStationsOf40On20OffPlus30SecondTransition() {
        for (block in 1..4) {
            val segs = timeline.filter { it.section == "BLOCK $block" }
            assertEquals(11, segs.size)
            assertEquals(330, segs.sumOf { it.durationSec })
            assertEquals(5, segs.count { it.phase == Phase.WORK && it.durationSec == 40 })
            assertEquals(5, segs.count { it.phase == Phase.REST && it.durationSec == 20 })
            assertEquals(Phase.BLOCK_REST, segs.last().phase)
            assertEquals(30, segs.last().durationSec)
        }
    }

    @Test
    fun cooldownIsFourMinutesWithNoRest() {
        val cool = timeline.takeLastWhile { it.phase == Phase.COOLDOWN }
        assertEquals(4, cool.size)
        assertTrue(cool.all { it.durationSec == 60 })
        assertEquals("Nasal Box Breathing", cool.last().exercise?.name)
    }

    @Test
    fun everyRestPreviewsTheNextExercise() {
        timeline.forEachIndexed { i, interval ->
            if (interval.exercise == null) {
                val expected = timeline.drop(i + 1).first { it.exercise != null }.exercise
                assertNotNull(interval.preview)
                assertEquals(expected, interval.preview)
            }
        }
    }

    @Test
    fun unilateralExercisesSwitchAtTheHalfwayMark() {
        timeline.filter { it.exercise?.switchSidesAtSec != null }.forEach {
            assertEquals(it.durationSec / 2, it.exercise!!.switchSidesAtSec)
        }
        val switching = timeline.mapNotNull { it.exercise }.filter { it.switchSidesAtSec != null }.map { it.name }
        assertTrue("World's Greatest Stretch" in switching)
        assertTrue("Split Squat Pulses" in switching)
        assertTrue("Side Plank Hip Dips" in switching)
        assertTrue("Bird-Dog Crunch" in switching)
    }

    @Test
    fun lowImpactSwapsTheJumpingMoves() {
        val names = timeline.mapNotNull { it.exercise?.displayName(lowImpact = true) }
        assertTrue("Fast Air Squats" in names)
        assertTrue("Step-Back Burpees" in names)
        assertTrue("Standard Push-Ups" in names)
    }

    @Test
    fun stationLabelFormat() {
        val b2s3 = timeline.first { it.section == "BLOCK 2" && it.station == 3 && it.phase == Phase.WORK }
        assertEquals("BLOCK 2 • 3/5", b2s3.stationLabel)
    }
}
