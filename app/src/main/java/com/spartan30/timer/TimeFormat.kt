package com.spartan30.timer

import java.util.Locale

object TimeFormat {
    /** Seconds remaining, rounded up so "1" shows until the very end of the interval. */
    fun ceilSeconds(ms: Long): Long = if (ms <= 0) 0 else (ms + 999) / 1000

    /** "MM:SS" from whole seconds. */
    fun mmss(totalSec: Long): String {
        val s = totalSec.coerceAtLeast(0)
        return "%02d:%02d".format(Locale.US, s / 60, s % 60)
    }

    /** Countdown readout: "MM:SS" at a minute or more, otherwise a bare "SS". */
    fun countdown(remainingMs: Long): String {
        val s = ceilSeconds(remainingMs)
        return if (s >= 60) mmss(s) else "%02d".format(Locale.US, s)
    }

    /** Elapsed readout, floored: "00:00". */
    fun elapsed(ms: Long): String = mmss(ms.coerceAtLeast(0) / 1000)
}
