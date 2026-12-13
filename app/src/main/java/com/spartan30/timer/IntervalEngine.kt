package com.spartan30.timer

/**
 * Drift-free interval engine. It never accumulates ticks: the session position is always
 * derived from a monotonic clock (SystemClock.elapsedRealtime() in the app), so delayed or
 * dropped UI frames can never make the timer drift.
 *
 * Pure Kotlin with an injected clock so it is fully unit-testable.
 */
class IntervalEngine(
    durationsMs: List<Long>,
    private val clock: () -> Long,
) {
    data class Snapshot(
        val index: Int,
        val intervalElapsedMs: Long,
        val intervalDurationMs: Long,
        val positionMs: Long,
        val totalMs: Long,
        val running: Boolean,
        val finished: Boolean,
    ) {
        val intervalRemainingMs: Long get() = (intervalDurationMs - intervalElapsedMs).coerceAtLeast(0)
    }

    private val durations = durationsMs.toMutableList()
    private var basePositionMs = 0L
    private var runStartedAt: Long? = null

    init {
        require(durations.isNotEmpty()) { "At least one interval is required" }
    }

    val intervalCount: Int get() = durations.size
    val totalMs: Long get() = durations.sum()
    val isRunning: Boolean get() = runStartedAt != null

    fun durationOf(index: Int): Long = durations[index]

    fun startOf(index: Int): Long {
        var acc = 0L
        for (i in 0 until index.coerceIn(0, durations.size)) acc += durations[i]
        return acc
    }

    fun positionMs(): Long {
        val running = runStartedAt?.let { clock() - it } ?: 0L
        return (basePositionMs + running).coerceIn(0L, totalMs)
    }

    fun start() {
        if (runStartedAt == null && positionMs() < totalMs) runStartedAt = clock()
    }

    fun pause() {
        val started = runStartedAt ?: return
        basePositionMs = (basePositionMs + clock() - started).coerceIn(0L, totalMs)
        runStartedAt = null
    }

    fun toggle() = if (isRunning) pause() else start()

    /** Jumps to the start of the next interval (or to the end of the session). */
    fun skip() {
        val s = snapshot()
        seekTo(startOf(s.index + 1))
    }

    /**
     * Restarts the current interval, or goes back one interval when fewer than
     * [restartThresholdMs] have elapsed in the current one.
     */
    fun previous(restartThresholdMs: Long = 3_000L) {
        val s = snapshot()
        val target = if (s.finished) {
            startOf(durations.size - 1)
        } else if (s.intervalElapsedMs > restartThresholdMs || s.index == 0) {
            startOf(s.index)
        } else {
            startOf(s.index - 1)
        }
        seekTo(target)
    }

    /** Extends interval [index] by [extraMs]; used by the +15s rest button. */
    fun extend(index: Int, extraMs: Long) {
        if (index in durations.indices && extraMs > 0) durations[index] += extraMs
    }

    fun seekTo(positionMs: Long) {
        basePositionMs = positionMs.coerceIn(0L, totalMs)
        if (runStartedAt != null) runStartedAt = clock()
        if (basePositionMs >= totalMs) runStartedAt = null
    }

    fun snapshot(): Snapshot {
        val total = totalMs
        val pos = positionMs()
        if (pos >= total) {
            if (runStartedAt != null) {
                basePositionMs = total
                runStartedAt = null
            }
            val last = durations.size - 1
            return Snapshot(last, durations[last], durations[last], total, total, running = false, finished = true)
        }
        var acc = 0L
        for (i in durations.indices) {
            val d = durations[i]
            if (pos < acc + d) {
                return Snapshot(i, pos - acc, d, pos, total, running = runStartedAt != null, finished = false)
            }
            acc += d
        }
        val last = durations.size - 1
        return Snapshot(last, durations[last], durations[last], total, total, running = false, finished = true)
    }
}
