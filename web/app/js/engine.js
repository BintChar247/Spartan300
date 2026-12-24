/**
 * Drift-free interval engine. It never accumulates ticks: the position is always derived from
 * a monotonic clock, so late or dropped frames can't make the timer drift.
 */
export class IntervalEngine {
  constructor(durationsMs, clock = () => performance.now()) {
    if (!durationsMs.length) throw new Error('At least one interval is required');
    this.durations = [...durationsMs];
    this.clock = clock;
    this.base = 0;
    this.startedAt = null;
  }

  get totalMs() { return this.durations.reduce((a, b) => a + b, 0); }
  get isRunning() { return this.startedAt !== null; }

  startOf(index) { return this.durations.slice(0, Math.max(0, index)).reduce((a, b) => a + b, 0); }

  positionMs() {
    const run = this.startedAt === null ? 0 : this.clock() - this.startedAt;
    return Math.min(Math.max(this.base + run, 0), this.totalMs);
  }

  start() {
    if (this.startedAt === null && this.positionMs() < this.totalMs) this.startedAt = this.clock();
  }

  pause() {
    this.base = this.positionMs();
    this.startedAt = null;
  }

  toggle() { if (this.isRunning) this.pause(); else this.start(); }

  skip() { this.seekTo(this.startOf(this.snapshot().index + 1)); }

  /** Restarts the current interval, or goes back one when it has only just begun. */
  previous(restartThresholdMs = 3000) {
    const s = this.snapshot();
    const back = !s.finished && s.elapsedMs <= restartThresholdMs && s.index > 0;
    this.seekTo(this.startOf(back ? s.index - 1 : s.index));
  }

  extend(index, extraMs) { this.durations[index] += extraMs; }

  seekTo(ms) {
    this.base = Math.min(Math.max(ms, 0), this.totalMs);
    if (this.startedAt !== null) this.startedAt = this.clock();
    if (this.base >= this.totalMs) this.startedAt = null;
  }

  snapshot() {
    const totalMs = this.totalMs;
    const positionMs = this.positionMs();
    if (positionMs >= totalMs) {
      this.base = totalMs;
      this.startedAt = null;
      const index = this.durations.length - 1;
      const d = this.durations[index];
      return { index, elapsedMs: d, durationMs: d, remainingMs: 0, positionMs, totalMs, running: false, finished: true };
    }
    let index = 0;
    let start = 0;
    while (positionMs >= start + this.durations[index]) start += this.durations[index++];
    const durationMs = this.durations[index];
    const elapsedMs = positionMs - start;
    return {
      index, elapsedMs, durationMs, remainingMs: durationMs - elapsedMs, positionMs, totalMs,
      running: this.isRunning, finished: false,
    };
  }
}

/** Seconds remaining, rounded up so "1" shows until the very end. */
export const ceilSeconds = (ms) => Math.max(0, Math.ceil(ms / 1000));

const pad = (n) => String(n).padStart(2, '0');
export const mmss = (sec) => `${pad(Math.floor(sec / 60))}:${pad(Math.floor(sec % 60))}`;

/** "MM:SS" at a minute or more, otherwise a bare "SS". */
export function countdown(ms) {
  const s = ceilSeconds(ms);
  return s >= 60 ? mmss(s) : pad(s);
}
