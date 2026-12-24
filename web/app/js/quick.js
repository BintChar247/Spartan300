import { IntervalEngine, ceilSeconds } from './engine.js';

export const PREP_SEC = 5;

/** Get-ready countdown, then rounds of work/rest with no rest after the final round. */
export function quickPlan({ work, rest, rounds }) {
  const list = [{ phase: 'GET READY', round: 1, sec: PREP_SEC }];
  for (let round = 1; round <= rounds; round++) {
    list.push({ phase: 'WORK', round, sec: work });
    if (round < rounds && rest > 0) list.push({ phase: 'REST', round, sec: rest });
  }
  return list;
}

export class QuickTimer {
  constructor(config, cues, clock = () => performance.now()) {
    this.rounds = config.rounds;
    this.segments = quickPlan(config);
    this.engine = new IntervalEngine(this.segments.map((s) => s.sec * 1000), clock);
    this.cues = cues;
    this.lastIndex = -1;
    this.lastSecond = -1;
    this.done = false;
    this.engine.start();
  }

  toggle() { this.engine.toggle(); }
  pause() { this.engine.pause(); }
  skip() { this.engine.skip(); }

  /** Returns true on the frame the timer completes. */
  tick() {
    if (this.done) return false;
    const s = this.engine.snapshot();
    if (s.finished) {
      this.done = true;
      this.cues.finish();
      this.cues.speak('Done');
      return true;
    }
    const seg = this.segments[s.index];
    if (s.index !== this.lastIndex) {
      this.lastIndex = s.index;
      this.lastSecond = -1;
      if (seg.phase !== 'GET READY') {
        this.cues.transition();
        this.cues.speak(seg.phase === 'WORK' ? `Round ${seg.round}. Work` : 'Rest');
      }
    }
    if (s.running) {
      const second = ceilSeconds(s.remainingMs);
      if (second !== this.lastSecond && second >= 1 && second <= 3) this.cues.beep();
      this.lastSecond = second;
    }
    return false;
  }

  view() {
    const s = this.engine.snapshot();
    const seg = this.segments[s.index];
    return { ...s, phase: this.done ? 'DONE' : seg.phase, round: seg.round, rounds: this.rounds };
  }
}
