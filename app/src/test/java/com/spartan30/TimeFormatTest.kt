package com.spartan30

import com.spartan30.timer.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test
    fun countdownRoundsUpAndSwitchesFormatAtOneMinute() {
        assertEquals("01:00", TimeFormat.countdown(60_000))
        assertEquals("59", TimeFormat.countdown(59_000))
        assertEquals("40", TimeFormat.countdown(39_001))
        assertEquals("01", TimeFormat.countdown(1))
        assertEquals("00", TimeFormat.countdown(0))
    }

    @Test
    fun elapsedFloors() {
        assertEquals("00:00", TimeFormat.elapsed(999))
        assertEquals("30:00", TimeFormat.elapsed(1_800_000))
        assertEquals("12:34", TimeFormat.elapsed(754_900))
    }
}
