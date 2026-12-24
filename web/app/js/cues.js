/**
 * Beeps and spoken cues. iPhones don't let web apps vibrate, so there are no haptics.
 * unlock() must run inside a tap, or iOS keeps the sound off.
 */
export class Cues {
  constructor() {
    this.enabled = true;
    this.ctx = null;
    this.current = null;
  }

  unlock() {
    // "ambient" plays alongside his music instead of stopping it.
    if (navigator.audioSession) navigator.audioSession.type = 'ambient';
    const AC = window.AudioContext ?? window.webkitAudioContext;
    if (!this.ctx && AC) this.ctx = new AC();
    this.wake();
  }

  /** iOS suspends audio after calls, alarms and app switches. */
  wake() {
    if (this.ctx && this.ctx.state !== 'running') this.ctx.resume().catch(() => {});
  }

  tone(freq, ms, delayMs = 0, type = 'square', gain = 0.16) {
    if (!this.enabled || !this.ctx) return;
    this.wake();
    const t = this.ctx.currentTime + delayMs / 1000;
    const osc = this.ctx.createOscillator();
    const vol = this.ctx.createGain();
    osc.type = type;
    osc.frequency.value = freq;
    vol.gain.setValueAtTime(0, t);
    vol.gain.linearRampToValueAtTime(gain, t + 0.008);
    vol.gain.setValueAtTime(gain, t + ms / 1000 - 0.03);
    vol.gain.linearRampToValueAtTime(0, t + ms / 1000);
    osc.connect(vol).connect(this.ctx.destination);
    osc.start(t);
    osc.stop(t + ms / 1000);
  }

  beep() { this.tone(880, 140); }
  transition() { this.tone(1320, 380); }
  switchSides() { this.tone(1040, 120); this.tone(1040, 120, 180); }
  finish() { [660, 880, 1320].forEach((f, i) => this.tone(f, i === 2 ? 500 : 180, i * 200)); }

  /**
   * Speaks text, replacing what is being said unless queue is set. onEnd always fires once,
   * also with sound off, and after a timeout if iOS forgets to report the end.
   */
  speak(text, { queue = false, onEnd } = {}) {
    let timer;
    let called = false;
    const done = () => {
      clearTimeout(timer);
      if (!called) { called = true; onEnd?.(); }
    };
    if (!this.enabled || !('speechSynthesis' in window)) { done(); return; }
    if (!queue) this.stopSpeech();
    const u = new SpeechSynthesisUtterance(text);
    u.lang = 'en-US';
    u.rate = 1.05;
    u.onend = done;
    u.onerror = done;
    this.current = u; // Safari can garbage-collect an utterance mid-sentence and never end it.
    if (onEnd) timer = setTimeout(done, 1500 + text.length * 110);
    speechSynthesis.speak(u);
  }

  stopSpeech() {
    if ('speechSynthesis' in window) speechSynthesis.cancel();
  }
}
