package com.spartan30.quick

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spartan30.cues.CuePlayer
import com.spartan30.data.HistoryEntry
import com.spartan30.data.SpartanRepository
import com.spartan30.timer.IntervalEngine
import com.spartan30.timer.TimeFormat
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class QuickPhase(val label: String) { READY("GET READY"), WORK("WORK"), REST("REST"), DONE("DONE") }

data class QuickSegment(val phase: QuickPhase, val round: Int, val durationSec: Int)

object QuickTimerPlan {
    const val PREP_SEC = 5

    /** Get-ready countdown, then rounds of work/rest with no rest after the final round. */
    fun build(workSec: Int, restSec: Int, rounds: Int): List<QuickSegment> {
        val list = mutableListOf(QuickSegment(QuickPhase.READY, 1, PREP_SEC))
        for (r in 1..rounds) {
            list += QuickSegment(QuickPhase.WORK, r, workSec)
            if (r < rounds && restSec > 0) list += QuickSegment(QuickPhase.REST, r, restSec)
        }
        return list
    }
}

data class QuickTimerState(
    val workSec: Int = 40,
    val restSec: Int = 20,
    val rounds: Int = 8,
    val active: Boolean = false,
    val running: Boolean = false,
    val phase: QuickPhase = QuickPhase.READY,
    val round: Int = 1,
    val remainingMs: Long = 0L,
    val durationMs: Long = 1L,
    val positionMs: Long = 0L,
    val totalMs: Long = 1L,
) {
    val progress: Float get() = (remainingMs.toFloat() / durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val sessionProgress: Float get() = (positionMs.toFloat() / totalMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
}

class QuickTimerViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SpartanRepository.get(app)
    private val cues = CuePlayer(app)

    private val _state = MutableStateFlow(QuickTimerState())
    val state: StateFlow<QuickTimerState> = _state.asStateFlow()

    private var segments: List<QuickSegment> = emptyList()
    private var engine: IntervalEngine? = null
    private var ticker: Job? = null
    private var lastIndex = -1
    private var lastBeepSec = -1L

    init {
        viewModelScope.launch {
            val s = repo.settings.first()
            cues.audioEnabled = s.audioEnabled
            cues.hapticEnabled = s.hapticEnabled
            if (!_state.value.active) {
                _state.value = _state.value.copy(workSec = s.quickWorkSec, restSec = s.quickRestSec, rounds = s.quickRounds)
            }
        }
    }

    fun adjustWork(delta: Int) = update(work = (_state.value.workSec + delta).coerceIn(5, 600))
    fun adjustRest(delta: Int) = update(rest = (_state.value.restSec + delta).coerceIn(0, 600))
    fun adjustRounds(delta: Int) = update(rounds = (_state.value.rounds + delta).coerceIn(1, 50))

    private fun update(work: Int = _state.value.workSec, rest: Int = _state.value.restSec, rounds: Int = _state.value.rounds) {
        if (_state.value.active) return
        _state.value = _state.value.copy(workSec = work, restSec = rest, rounds = rounds)
        viewModelScope.launch { repo.setQuickTimer(work, rest, rounds) }
    }

    fun start() {
        viewModelScope.launch {
            val s = repo.settings.first()
            cues.audioEnabled = s.audioEnabled
            cues.hapticEnabled = s.hapticEnabled
        }
        val st = _state.value
        segments = QuickTimerPlan.build(st.workSec, st.restSec, st.rounds)
        engine = IntervalEngine(segments.map { it.durationSec * 1000L }) { SystemClock.elapsedRealtime() }.also { it.start() }
        lastIndex = -1
        lastBeepSec = -1L
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                val e = engine ?: break
                val snap = e.snapshot()
                if (snap.finished) {
                    finish(snap)
                    break
                }
                tick(snap)
                delay(if (snap.running) 16L else 120L)
            }
        }
    }

    fun togglePause() {
        val e = engine ?: return
        e.toggle()
        tick(e.snapshot())
    }

    fun skip() {
        val e = engine ?: return
        e.skip()
        tick(e.snapshot())
    }

    fun reset() {
        ticker?.cancel()
        engine = null
        _state.value = _state.value.copy(active = false, running = false, phase = QuickPhase.READY, round = 1, remainingMs = 0L, positionMs = 0L)
    }

    private fun tick(s: IntervalEngine.Snapshot) {
        val seg = segments[s.index]
        if (s.index != lastIndex) {
            lastIndex = s.index
            lastBeepSec = -1L
            if (seg.phase != QuickPhase.READY) {
                cues.transitionTone()
                cues.pulse(80)
                cues.speak(if (seg.phase == QuickPhase.WORK) "Round ${seg.round}. Work" else "Rest")
            }
        }
        if (s.running) {
            val remSec = TimeFormat.ceilSeconds(s.intervalRemainingMs)
            if (remSec in 1..3 && remSec != lastBeepSec) cues.countdownBeep()
            lastBeepSec = remSec
        }
        _state.value = _state.value.copy(
            active = true,
            running = s.running,
            phase = seg.phase,
            round = seg.round,
            remainingMs = s.intervalRemainingMs,
            durationMs = s.intervalDurationMs,
            positionMs = s.positionMs,
            totalMs = s.totalMs,
        )
    }

    private fun finish(s: IntervalEngine.Snapshot) {
        cues.finishTone()
        cues.speak("Done")
        cues.doublePulse()
        _state.value = _state.value.copy(
            running = false, phase = QuickPhase.DONE, remainingMs = 0L, positionMs = s.totalMs, totalMs = s.totalMs,
        )
        viewModelScope.launch {
            repo.addHistory(
                HistoryEntry(
                    timestampMs = System.currentTimeMillis(),
                    durationSec = (s.totalMs / 1000L).toInt(),
                    plannedSec = (s.totalMs / 1000L).toInt(),
                    completed = true,
                    lowImpact = false,
                    kind = HistoryEntry.KIND_QUICK,
                ),
            )
        }
    }

    override fun onCleared() {
        cues.release()
        super.onCleared()
    }
}
