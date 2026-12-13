package com.spartan30.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class HistoryEntry(
    val timestampMs: Long,
    val durationSec: Int,
    val plannedSec: Int,
    val completed: Boolean,
    val lowImpact: Boolean,
    val kind: String = KIND_SPARTAN,
) {
    companion object {
        const val KIND_SPARTAN = "S30"
        const val KIND_QUICK = "QT"
    }
}

/** Compact line-based encoding for the DataStore string preference. */
object HistoryCodec {
    private const val SEP = ";"

    fun encode(entries: List<HistoryEntry>): String = entries.joinToString("\n") {
        listOf(
            it.timestampMs, it.durationSec, it.plannedSec,
            if (it.completed) 1 else 0, if (it.lowImpact) 1 else 0, it.kind,
        ).joinToString(SEP)
    }

    fun decode(raw: String?): List<HistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val f = line.split(SEP)
            if (f.size < 5) return@mapNotNull null
            runCatching {
                HistoryEntry(
                    timestampMs = f[0].toLong(),
                    durationSec = f[1].toInt(),
                    plannedSec = f[2].toInt(),
                    completed = f[3] == "1",
                    lowImpact = f[4] == "1",
                    kind = f.getOrNull(5) ?: HistoryEntry.KIND_SPARTAN,
                )
            }.getOrNull()
        }.toList()
    }
}

object Stats {
    fun completedSessions(entries: List<HistoryEntry>): Int =
        entries.count { it.completed && it.kind == HistoryEntry.KIND_SPARTAN }

    /**
     * Consecutive days, ending today (or yesterday, so the streak survives until you
     * train today), with at least one completed Spartan 30 session.
     */
    fun currentStreak(entries: List<HistoryEntry>, today: LocalDate, zone: ZoneId): Int {
        val days = entries
            .filter { it.completed && it.kind == HistoryEntry.KIND_SPARTAN }
            .map { Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate() }
            .toSet()
        var day = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (day in days) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    fun bestStreak(entries: List<HistoryEntry>, zone: ZoneId): Int {
        val days = entries
            .filter { it.completed && it.kind == HistoryEntry.KIND_SPARTAN }
            .map { Instant.ofEpochMilli(it.timestampMs).atZone(zone).toLocalDate() }
            .toSortedSet()
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in days) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }

    fun totalTrainingSec(entries: List<HistoryEntry>): Long = entries.sumOf { it.durationSec.toLong() }
}
