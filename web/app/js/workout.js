import { IntervalEngine, ceilSeconds } from './engine.js';
import { timeline, isRest, variant, PHASE } from './plan.js';
import { shuffled, APP_AUTHOR } from './quotes.js';

export const GATE_POSITION_MS = 5000;
const BANNER_MS = 2500;
const MIN_LOGGED_SEC = 10;

const spokenQuote = (q) => (q.author === APP_AUTHOR ? q.text : `${q.text} ${q.author.split(',')[0]}.`);

/**
 * One Spartan 30 session: the timer, the ready check, and every cue. It knows nothing about
 * the page, so it can be tested with a fake clock. Call tick() once per frame.
 */
export class Workout {
  /**
   * @param settings  { lowImpact, readyCheck, voiceGo }
   * @param cues      see cues.js
   * @param voice     see voice.js
   * @param resume    an earlier save() to continue from
   */
  constructor({ settings, cues, voice, clock = () => performance.now(), random = Math.random, resume = null }) {
    this.timeline = timeline();
    this.lowImpact = resume ? resume.lowImpact : settings.lowImpact;
    this.readyCheck = settings.readyCheck;
    this.voiceGo = settings.voiceGo;
    this.cues = cues;
    this.voice = voice;
    this.clock = clock;
    this.engine = new IntervalEngine(resume ? resume.durations : this.timeline.map((i) => i.sec * 1000), clock);
    if (resume) this.engine.seekTo(resume.positionMs);
    this.lastIndex = -1;
    this.lastSecond = -1;
    this.switchFired = -1;
    this.gatedIndex = -1;
    this.gate = null; // { stage: 'POSITION' | 'ASK', startedAt }
    this.quotes = shuffled(random);
    this.quoteByIndex = new Map();
    this.result = null;
    this.engine.start();
  }

  quoteFor(index) {
    if (!this.quoteByIndex.has(index)) {
      this.quoteByIndex.set(index, this.quotes[this.quoteByIndex.size % this.quotes.length]);
    }
    return this.quoteByIndex.get(index);
  }

  // ---- Controls ---------------------------------------------------------------------------

  toggle() {
    if (this.result) return;
    if (this.gate) { this.go(); return; }
    this.engine.toggle();
    if (!this.engine.isRunning) this.cues.stopSpeech();
  }

  /** Used when the app leaves the screen: iOS stops sounds and timers there. */
  pause() {
    if (this.result) return;
    this.engine.pause();
    this.cues.stopSpeech();
  }

  skip() {
    if (this.result) return;
    if (this.gate) { this.closeGate(); this.engine.start(); }
    this.engine.skip();
  }

  previous() {
    if (this.result) return;
    if (this.gate) this.closeGate();
    const paused = !this.engine.isRunning;
    this.engine.previous();
    // Going back to an exercise asks "ready?" again, also when only restarting it.
    this.gatedIndex = -1;
    this.lastIndex = -1;
    this.switchFired = -1;
    if (paused) this.engine.start();
  }

  addRest(ms = 15000) {
    const { index } = this.engine.snapshot();
    if (this.result || this.gate || !isRest(this.timeline[index])) return;
    this.engine.extend(index, ms);
    this.lastSecond = -1;
  }

  /** Leaves the ready check: heard "Go Spartan", or the button. */
  go() {
    if (!this.gate || this.result) return;
    this.closeGate();
    this.engine.start();
    this.cues.transition();
    this.cues.speak('Go!');
  }

  closeGate() {
    this.gate = null;
    this.voice.stop();
  }

  end() { if (!this.result) this.finish(false); }

  save() {
    const { positionMs } = this.engine.snapshot();
    return { positionMs, durations: this.engine.durations, lowImpact: this.lowImpact };
  }

  // ---- Frame ------------------------------------------------------------------------------

  tick() {
    if (this.result) return;
    const s = this.engine.snapshot();
    if (s.finished) { this.finish(true); return; }
    this.processCues(s);
  }

  processCues(s) {
    const interval = this.timeline[s.index];
    if (s.index !== this.lastIndex) {
      this.lastIndex = s.index;
      this.lastSecond = -1;
      if (this.readyCheck && interval.exercise && this.gatedIndex !== s.index && s.running) {
        // Freeze exactly at the start of the exercise and open the ready check.
        this.gatedIndex = s.index;
        this.engine.seekTo(this.engine.startOf(s.index));
        this.engine.pause();
        this.gate = { stage: 'POSITION', startedAt: this.clock() };
        this.cues.transition();
        this.cues.speak(`Get into position. ${variant(interval.exercise, this.lowImpact).name}`);
        return;
      }
      this.announce(interval, s.index);
    }
    if (this.gate) {
      if (this.gate.stage === 'POSITION' && this.clock() - this.gate.startedAt >= GATE_POSITION_MS) this.ask();
      return;
    }
    if (!s.running) return;

    const second = ceilSeconds(s.remainingMs);
    if (second !== this.lastSecond && second >= 1 && second <= 3) this.cues.beep();
    this.lastSecond = second;

    const switchMs = (interval.exercise?.switchAt ?? Infinity) * 1000;
    if (s.elapsedMs >= switchMs && this.switchFired !== s.index) {
      this.switchFired = s.index;
      this.cues.switchSides();
      this.cues.speak('Switch sides');
    }
  }

  ask() {
    const gate = this.gate;
    gate.stage = 'ASK';
    this.cues.beep();
    const useVoice = this.voiceGo && this.voice.available;
    // The microphone opens only once the phone has stopped talking, so it can't hear itself.
    this.cues.speak(useVoice ? 'Ready? Say Go Spartan.' : 'Ready? Tap go.', {
      onEnd: () => {
        if (useVoice && this.gate === gate) this.voice.listen(() => { if (this.gate === gate) this.go(); });
      },
    });
  }

  announce(interval, index) {
    this.cues.transition();
    if (interval.exercise) {
      this.cues.speak(variant(interval.exercise, this.lowImpact).name);
      return;
    }
    const next = `Rest. Up next, ${variant(interval.next, this.lowImpact).name}`;
    this.cues.speak(interval.phase === PHASE.BLOCK_REST
      ? `Block ${interval.section.split(' ')[1]} complete. ${next}` : next);
    this.cues.speak(spokenQuote(this.quoteFor(index)), { queue: true });
  }

  /** Everything the screen needs to draw this frame. */
  view() {
    const s = this.engine.snapshot();
    const interval = this.timeline[s.index];
    const switchMs = (interval.exercise?.switchAt ?? Infinity) * 1000;
    const shown = interval.exercise ?? interval.next;
    const next = interval.next;
    return {
      ...s,
      count: this.timeline.length,
      interval,
      rest: isRest(interval),
      shown: shown && variant(shown, this.lowImpact),
      next: next && variant(next, this.lowImpact),
      mirrored: s.elapsedMs >= switchMs,
      banner: s.elapsedMs >= switchMs && s.elapsedMs < switchMs + BANNER_MS,
      quote: isRest(interval) || this.gate ? this.quoteFor(s.index) : null,
      gate: this.gate && {
        stage: this.gate.stage,
        elapsedMs: this.clock() - this.gate.startedAt,
        voice: this.voiceGo && this.voice.available,
      },
    };
  }

  finish(completed) {
    const s = this.engine.snapshot();
    this.engine.pause();
    this.closeGate();
    const done = this.timeline.filter((x, i) => x.exercise && (completed || i < s.index)).length;
    this.result = {
      at: Date.now(),
      sec: Math.floor(s.positionMs / 1000),
      completed,
      lowImpact: this.lowImpact,
      done,
      stations: this.timeline.filter((x) => x.exercise).length,
      logged: Math.floor(s.positionMs / 1000) >= MIN_LOGGED_SEC,
    };
    if (completed) {
      this.cues.finish();
      this.cues.speak('Workout complete. Victory, Spartan.');
    } else {
      this.cues.stopSpeech();
    }
  }
}
