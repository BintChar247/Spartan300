package com.spartan30

import com.spartan30.data.HistoryCodec
import com.spartan30.data.HistoryEntry
import com.spartan30.data.Stats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class HistoryStatsTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private fun at(date: LocalDate, completed: Boolean = true, kind: String = HistoryEntry.KIND_SPARTAN) =
        HistoryEntry(date.atTime(7, 30).toInstant(ZoneOffset.UTC).toEpochMilli(), 1800, 1800, completed, false, kind)

    @Test
    fun codecRoundTrip() {
        val list = listOf(
            HistoryEntry(1L, 1800, 1800, true, false),
            HistoryEntry(2L, 600, 1800, false, true),
            HistoryEntry(3L, 500, 500, true, false, HistoryEntry.KIND_QUICK),
        )
        assertEquals(list, HistoryCodec.decode(HistoryCodec.encode(list)))
        assertEquals(emptyList<HistoryEntry>(), HistoryCodec.decode(null))
        assertEquals(1, HistoryCodec.decode("garbage\n5;1800;1800;1;0").size)
    }

    @Test
    fun streakCountsConsecutiveCompletedDays() {
        val today = LocalDate.of(2026, 12, 13)
        val entries = listOf(
            at(today), at(today.minusDays(1)), at(today.minusDays(2)),
            at(today.minusDays(4)),
            at(today.minusDays(3), completed = false),
        )
        assertEquals(3, Stats.currentStreak(entries, today, zone))
        assertEquals(3, Stats.bestStreak(entries, zone))
        assertEquals(4, Stats.completedSessions(entries))
    }

    @Test
    fun streakSurvivesUntilYouTrainToday() {
        val today = LocalDate.of(2026, 12, 13)
        assertEquals(2, Stats.currentStreak(listOf(at(today.minusDays(1)), at(today.minusDays(2))), today, zone))
        assertEquals(0, Stats.currentStreak(listOf(at(today.minusDays(2))), today, zone))
    }

    @Test
    fun quickTimerSessionsDoNotCountTowardStreak() {
        val today = LocalDate.of(2026, 12, 13)
        assertEquals(0, Stats.currentStreak(listOf(at(today, kind = HistoryEntry.KIND_QUICK)), today, zone))
    }
}
