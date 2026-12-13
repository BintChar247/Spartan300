package com.spartan30

import com.spartan30.timer.IntervalEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntervalEngineTest {
    private var now = 1_000_000L
    private fun engine(vararg secs: Int) = IntervalEngine(secs.map { it * 1000L }) { now }

    @Test
    fun positionFollowsTheClockWithoutDrift() {
        val e = engine(40, 20, 40)
        e.start()
        // Simulate irregular, late ticks: position must depend only on the clock.
        repeat(1000) { now += 37 }
        assertEquals(37_000L, e.positionMs())
        val s = e.snapshot()
        assertEquals(0, s.index)
        assertEquals(3_000L, s.intervalRemainingMs)
        now += 3_500
        assertEquals(1, e.snapshot().index)
        assertEquals(500L, e.snapshot().intervalElapsedMs)
    }

    @Test
    fun pauseFreezesAndResumeContinues() {
        val e = engine(60)
        e.start()
        now += 10_000
        e.pause()
        now += 50_000
        assertEquals(10_000L, e.positionMs())
        assertFalse(e.isRunning)
        e.start()
        now += 5_000
        assertEquals(15_000L, e.positionMs())
    }

    @Test
    fun skipAndPrevious() {
        val e = engine(40, 20, 40)
        e.start()
        now += 5_000
        e.skip()
        assertEquals(1, e.snapshot().index)
        assertEquals(0L, e.snapshot().intervalElapsedMs)
        now += 1_000
        e.previous() // under 3s into interval 1 -> back to interval 0
        assertEquals(0, e.snapshot().index)
        assertEquals(0L, e.snapshot().intervalElapsedMs)
        now += 10_000
        e.previous() // more than 3s in -> restart current interval
        assertEquals(0, e.snapshot().index)
        assertEquals(0L, e.snapshot().intervalElapsedMs)
    }

    @Test
    fun extendAddsTimeToTheCurrentInterval() {
        val e = engine(40, 20, 40)
        e.start()
        now += 45_000
        assertEquals(1, e.snapshot().index)
        e.extend(1, 15_000)
        assertEquals(115_000L, e.totalMs)
        assertEquals(30_000L, e.snapshot().intervalRemainingMs)
    }

    @Test
    fun finishesAtTheEnd() {
        val e = engine(1, 1)
        e.start()
        now += 5_000
        val s = e.snapshot()
        assertTrue(s.finished)
        assertFalse(s.running)
        assertEquals(2_000L, s.positionMs)
    }

    @Test
    fun skippingPastTheLastIntervalFinishes() {
        val e = engine(10)
        e.start()
        e.skip()
        assertTrue(e.snapshot().finished)
    }
}
