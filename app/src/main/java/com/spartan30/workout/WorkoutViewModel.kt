package com.spartan30.workout

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spartan30.cues.CuePlayer
import com.spartan30.data.DefaultPlan
import com.spartan30.data.Exercise
import com.spartan30.data.HistoryEntry
import com.spartan30.data.Interval
import com.spartan30.data.Phase
import com.spartan30.data.Quote
import com.spartan30.data.SpartanWisdom
import com.spartan30.cues.GoSpartanListener
import com.spartan30.data.SpartanRepository
import com.spartan30.data.SpartanSettings
import com.spartan30.timer.IntervalEngine
import com.spartan30.timer.TimeFormat
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SessionResult(
    val timestampMs: Long,
    val elapsedSec: Int,
    val plannedSec: Int,
    val completed: Boolean,
    val lowImpact: Boolean,
    val stationsCompleted: Int,
    val stationsTotal: Int,
)

enum class GateStage { POSITION, ASK }

/** The pause before an exercise: time to get into position, then wait for "Go Spartan". */
data class ReadyGate(
    val stage: GateStage,
    val elapsedMs: Long,
    val positionMs: Long,
    val voiceEnabled: Boolean,
    val listening: Boolean = false,
    val heard: String? = null,
) {
    val positionRemainingMs: Long get() = (positionMs - elapsedMs).coerceAtLeast(0L)
}

data class WorkoutUiState(
    val active: Boolean = false,
    val index: Int = 0,
    val intervalCount: Int = 0,
    val interval: Interval? = null,
    val upNext: Exercise? = null,
    val intervalElapsedMs: Long = 0L,
    val intervalDurationMs: Long = 1L,
    val positionMs: Long = 0L,
    val totalMs: Long = 1L,
    val running: Boolean = false,
    val finished: Boolean = false,
    val lowImpact: Boolean = false,
    val mirrored: Boolean = false,
    val switchBannerVisible: Boolean = false,
    val result: SessionResult? = null,
    val gate: ReadyGate? = null,
    val quote: Quote? = null,
) {
    val intervalRemainingMs: Long get() = (intervalDurationMs - intervalElapsedMs).coerceAtLeast(0L)
    val intervalProgress: Float get() = (intervalRemainingMs.toFloat() / intervalDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val sessionProgress: Float get() = (positionMs.toFloat() / totalMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val canAddRest: Boolean get() = interval?.phase?.isRest == true && !finished
}

/**
 * Owns the Spartan 30 session. The ViewModel survives configuration changes (rotation,
 * Fold cover/inner screen switches, multi-window resizes), and the engine derives all time
 * from SystemClock.elapsedRealtime(), so nothing is lost or drifts across them.
 */
class WorkoutViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SpartanRepository.get(app)
    private val cues = CuePlayer(app)
    private val plan = DefaultPlan.plan

    val settings: StateFlow<SpartanSettings> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, SpartanSettings())
    val history: StateFlow<List<HistoryEntry>> =
        repo.history.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var timeline: List<Interval> = plan.timeline()
    private var engine = newEngine()

    private val _state = MutableStateFlow(WorkoutUiState())
    val state: StateFlow<WorkoutUiState> = _state.asStateFlow()

    private var ticker: Job? = null
    private var lowImpact = false
    private var lastIndex = -1
    private var lastCountdownSec = -1L
    private var switchFiredForIndex = -1
    private var finalized = false

    // Ready check ("Go Spartan") state
    private var readyCheck = true
    private var voiceGo = true
    private var gatedIndex = -1
    private var gateStartedAt = 0L
    private var gateStage: GateStage? = null
    private var listenAt = 0L
    private var listening = false
    private var heard: String? = null
    private val listener = GoSpartanListener(
        app,
        onGo = { go() },
        onStatus = { isListening, text ->
            listening = isListening
            if (text != null) heard = text
        },
    )

    // Wisdom quotes, one per rest / ready check, no repeats until all are used.
    private var quoteOrder: List<Quote> = SpartanWisdom.sessionOrder(0L)
    private var quoteCursor = 0
    private val quoteByIndex = HashMap<Int, Quote>()

    init {
        viewModelScope.launch {
            settings.collect {
                cues.audioEnabled = it.audioEnabled
                cues.hapticEnabled = it.hapticEnabled
            }
        }
    }

    private fun newEngine() = IntervalEngine(timeline.map { it.durationSec * 1000L }) { SystemClock.elapsedRealtime() }

    // ---- Settings passthrough ----------------------------------------------------------
    fun setLowImpact(v: Boolean) = viewModelScope.launch { repo.setLowImpact(v) }
    fun setAudio(v: Boolean) = viewModelScope.launch { repo.setAudio(v) }
    fun setHaptic(v: Boolean) = viewModelScope.launch { repo.setHaptic(v) }

    /** Enables or disables both audio and haptic cues together (Home screen toggle). */
    fun setCues(v: Boolean) = viewModelScope.launch {
        repo.setAudio(v)
        repo.setHaptic(v)
    }

    fun clearHistory() = viewModelScope.launch { repo.clearHistory() }
    fun setReadyCheck(v: Boolean) = viewModelScope.launch { repo.setReadyCheck(v) }
    fun setVoiceGo(v: Boolean) = viewModelScope.launch { repo.setVoiceGo(v) }
    fun setSpartanFigure(v: Boolean) = viewModelScope.launch { repo.setSpartanFigure(v) }

    // ---- Session control -----------------------------------------------------------------
    fun begin() {
        lowImpact = settings.value.lowImpact
        cues.audioEnabled = settings.value.audioEnabled
        cues.hapticEnabled = settings.value.hapticEnabled
        timeline = plan.timeline()
        engine = newEngine()
        lastIndex = -1
        lastCountdownSec = -1L
        switchFiredForIndex = -1
        finalized = false
        readyCheck = settings.value.readyCheck
        voiceGo = settings.value.voiceGo
        clearGateState()
        gatedIndex = -1
        quoteOrder = SpartanWisdom.sessionOrder(System.currentTimeMillis())
        quoteCursor = 0
        quoteByIndex.clear()
        engine.start()
        _state.value = WorkoutUiState()
        publish(engine.snapshot())
        startTicker()
    }

    fun togglePause() {
        if (finalized) return
        if (gateStage != null) {
            go()
            return
        }
        engine.toggle()
        if (!engine.isRunning) cues.stopSpeech()
        cues.pulse(30)
        publish(engine.snapshot())
    }

    fun skip() {
        if (finalized) return
        if (gateStage != null) {
            // Skipping from the ready check skips the exercise it was guarding.
            clearGateState()
            engine.start()
        }
        engine.skip()
        publish(engine.snapshot())
    }

    fun previous() {
        if (finalized) return
        if (gateStage != null) {
            clearGateState()
            engine.start()
            gatedIndex = -1
        }
        engine.previous()
        publish(engine.snapshot())
    }

    fun addRest(extraMs: Long = 15_000L) {
        if (finalized) return
        val s = engine.snapshot()
        if (timeline[s.index].phase.isRest) {
            engine.extend(s.index, extraMs)
            lastCountdownSec = -1L
            cues.pulse(25)
            publish(engine.snapshot())
        }
    }

    /** Leaves the ready check and starts the exercise (voice "Go Spartan" or the GO button). */
    fun go() {
        if (gateStage == null || finalized) return
        clearGateState()
        engine.start()
        cues.transitionTone()
        cues.doublePulse()
        cues.speak("Go!")
        publish(engine.snapshot())
    }

    private fun clearGateState() {
        gateStage = null
        listener.stop()
        listening = false
        heard = null
    }

    private fun quoteFor(index: Int): Quote = quoteByIndex.getOrPut(index) {
        quoteOrder[quoteCursor++ % quoteOrder.size]
    }

    private fun Quote.spokenForm(): String =
        if (author == "Spartan 30") text else text + " " + author.substringBefore(',') + "."

    /** End early (after the confirmation dialog). */
    fun endWorkout() {
        if (finalized || !_state.value.active) return
        finalize(completed = false)
    }

    /** Leave the summary and return to Home. */
    fun dismissSession() {
        clearGateState()
        ticker?.cancel()
        engine.pause()
        _state.value = WorkoutUiState()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                val snap = engine.snapshot()
                if (snap.finished) {
                    publish(snap)
                    finalize(completed = true)
                    break
                }
                processCues(snap)
                publish(snap)
                delay(if (snap.running || gateStage != null) FRAME_MS else PAUSED_POLL_MS)
            }
        }
    }

    private fun processCues(s: IntervalEngine.Snapshot) {
        val interval = timeline[s.index]
        if (s.index != lastIndex) {
            lastIndex = s.index
            lastCountdownSec = -1L
            val ex = interval.exercise
            if (readyCheck && ex != null && gatedIndex != s.index && s.running) {
                // Freeze exactly at the start of the exercise and open the ready check.
                gatedIndex = s.index
                engine.seekTo(engine.startOf(s.index))
                engine.pause()
                gateStage = GateStage.POSITION
                gateStartedAt = SystemClock.elapsedRealtime()
                cues.transitionTone()
                cues.pulse(80)
                cues.speak("Get into position. " + ex.displayName(lowImpact))
                return
            }
            announce(interval)
        }
        val stage = gateStage
        if (stage != null) {
            val now = SystemClock.elapsedRealtime()
            if (stage == GateStage.POSITION && now - gateStartedAt >= GATE_POSITION_MS) {
                gateStage = GateStage.ASK
                cues.countdownBeep()
                cues.speak(if (voiceGo && listener.canListen()) "Ready? Say Go Spartan." else "Ready? Tap go.")
                listenAt = now + LISTEN_DELAY_MS
            }
            if (gateStage == GateStage.ASK && voiceGo && !listening && now >= listenAt && !cues.isSpeaking) {
                listenAt = Long.MAX_VALUE
                listener.start()
            }
            return
        }
        if (!s.running) return

        val remSec = TimeFormat.ceilSeconds(s.intervalRemainingMs)
        if (remSec in 1..3 && remSec != lastCountdownSec && s.intervalDurationMs > 5_000L) {
            cues.countdownBeep()
            if (remSec == 1L) cues.pulse(40)
        }
        lastCountdownSec = remSec

        val switchAt = interval.exercise?.switchSidesAtSec
        if (switchAt != null && switchFiredForIndex != s.index) {
            val switchMs = switchAt * 1000L
            if (s.intervalElapsedMs >= switchMs) {
                switchFiredForIndex = s.index
                // Only cue on a natural crossing, not when jumping into the second half.
                if (s.intervalElapsedMs < switchMs + 1_500L) {
                    cues.switchTone()
                    cues.speak("Switch sides")
                    cues.doublePulse()
                }
            }
        }
    }

    private fun announce(interval: Interval) {
        cues.transitionTone()
        cues.pulse(80)
        val text = when (interval.phase) {
            Phase.WORK, Phase.WARM_UP, Phase.COOLDOWN ->
                interval.exercise?.displayName(lowImpact) ?: interval.phase.label
            Phase.REST -> "Rest. Up next, ${interval.preview?.displayName(lowImpact) ?: "cooldown"}"
            Phase.BLOCK_REST -> "${interval.section.lowercase().replaceFirstChar { it.uppercase() }} complete. " +
                "Rest. Up next, ${interval.preview?.displayName(lowImpact) ?: "cooldown"}"
        }
        cues.speak(text)
        if (interval.phase.isRest) cues.speak(quoteFor(lastIndex).spokenForm(), queue = true)
    }

    private fun upNextFor(index: Int): Exercise? {
        val current = timeline[index]
        if (current.exercise == null) return current.preview
        return timeline.subList(index + 1, timeline.size).firstOrNull { it.exercise != null }?.exercise
    }

    private fun publish(s: IntervalEngine.Snapshot) {
        val interval = timeline[s.index]
        val switchMs = interval.exercise?.switchSidesAtSec?.times(1000L)
        val mirrored = switchMs != null && s.intervalElapsedMs >= switchMs
        val banner = switchMs != null && s.intervalElapsedMs >= switchMs && s.intervalElapsedMs < switchMs + BANNER_MS
        _state.value = _state.value.copy(
            active = true,
            index = s.index,
            intervalCount = timeline.size,
            interval = interval,
            upNext = upNextFor(s.index),
            intervalElapsedMs = s.intervalElapsedMs,
            intervalDurationMs = s.intervalDurationMs,
            positionMs = s.positionMs,
            totalMs = s.totalMs,
            running = s.running,
            finished = s.finished,
            lowImpact = lowImpact,
            mirrored = mirrored,
            switchBannerVisible = banner,
            gate = gateStage?.let {
                ReadyGate(
                    stage = it,
                    elapsedMs = SystemClock.elapsedRealtime() - gateStartedAt,
                    positionMs = GATE_POSITION_MS,
                    voiceEnabled = voiceGo && listener.canListen(),
                    listening = listening,
                    heard = heard,
                )
            },
            quote = if (interval.phase.isRest || gateStage != null) quoteFor(s.index) else null,
        )
    }

    private fun finalize(completed: Boolean) {
        if (finalized) return
        finalized = true
        clearGateState()
        ticker?.cancel()
        engine.pause()
        val s = engine.snapshot()
        val elapsedSec = (s.positionMs / 1000L).toInt()
        val stationsTotal = timeline.count { it.exercise != null }
        val stationsDone = if (completed) {
            stationsTotal
        } else {
            timeline.take(s.index).count { it.exercise != null }
        }
        val result = SessionResult(
            timestampMs = System.currentTimeMillis(),
            elapsedSec = elapsedSec,
            plannedSec = (s.totalMs / 1000L).toInt(),
            completed = completed,
            lowImpact = lowImpact,
            stationsCompleted = stationsDone,
            stationsTotal = stationsTotal,
        )
        if (completed) {
            cues.finishTone()
            cues.speak("Workout complete. Victory, Spartan.")
            cues.doublePulse()
        } else {
            cues.stopSpeech()
        }
        _state.value = _state.value.copy(running = false, finished = true, result = result)
        if (elapsedSec >= MIN_LOGGED_SEC) {
            viewModelScope.launch {
                repo.addHistory(
                    HistoryEntry(
                        timestampMs = result.timestampMs,
                        durationSec = elapsedSec,
                        plannedSec = result.plannedSec,
                        completed = completed,
                        lowImpact = lowImpact,
                    ),
                )
            }
        }
    }

    override fun onCleared() {
        listener.release()
        cues.release()
        super.onCleared()
    }

    private companion object {
        const val FRAME_MS = 16L
        const val PAUSED_POLL_MS = 120L
        const val BANNER_MS = 2_500L
        const val MIN_LOGGED_SEC = 10
        const val GATE_POSITION_MS = 5_000L
        const val LISTEN_DELAY_MS = 1_200L
    }
}
