const GO = /\b(go|goes|let'?s go)\b/;

/** Matches "Go Spartan" and the ways a recognizer tends to mishear it. */
export function isGoPhrase(heard) {
  const t = heard.toLowerCase().replaceAll('-', ' ').replaceAll('’', "'");
  return t.replaceAll(' ', '').includes('gospart') || (t.includes('spart') && GO.test(t));
}

const SILENT_AFTER_MS = 12000;

/**
 * Listens for "Go Spartan" with Safari's speech recognition.
 *
 * On iOS 26 and 27 a recognition session that is cut off with stop() or abort() can leave
 * the microphone deaf until the app restarts (WebKit bug 321436). So sessions are single
 * phrase and always end on their own, results that arrive after stop() are ignored, and if a
 * session goes silent the screen says to tap instead. The GO button always works.
 */
export class Voice {
  constructor(Recognition = globalThis.SpeechRecognition ?? globalThis.webkitSpeechRecognition) {
    this.Recognition = Recognition;
    this.available = Boolean(Recognition);
    this.status = 'idle'; // idle | starting | listening | silent
    this.heard = '';
    this.onGo = null;
    this.session = null;
    this.watchdog = 0;
  }

  listen(onGo) {
    if (!this.available) return;
    this.onGo = onGo;
    this.heard = '';
    this.status = this.session ? 'listening' : 'starting';
    this.watch();
    if (!this.session) this.open();
  }

  stop() {
    this.onGo = null;
    this.status = 'idle';
    clearTimeout(this.watchdog);
  }

  watch() {
    clearTimeout(this.watchdog);
    this.watchdog = setTimeout(() => { if (this.onGo) this.status = 'silent'; }, SILENT_AFTER_MS);
  }

  open() {
    const r = new this.Recognition();
    this.session = r;
    r.lang = 'en-US';
    r.continuous = false;
    r.interimResults = true;
    r.maxAlternatives = 5;
    r.onstart = () => { if (this.onGo) this.status = 'listening'; };
    r.onresult = (event) => {
      if (!this.onGo) return;
      this.watch();
      this.status = 'listening';
      const said = [...event.results].flatMap((result) => [...result].map((alt) => alt.transcript));
      this.heard = said[0] ?? '';
      if (said.some(isGoPhrase)) {
        const go = this.onGo;
        this.stop();
        go();
      }
    };
    r.onerror = (event) => {
      if (event.error === 'not-allowed' || event.error === 'service-not-allowed') {
        this.available = false;
        this.stop();
      }
    };
    r.onend = () => {
      this.release();
      if (this.onGo) setTimeout(() => { if (this.onGo && !this.session) this.open(); }, 300);
    };
    this.audioSession('auto');
    try { r.start(); } catch { this.release(); this.status = 'silent'; }
  }

  release() {
    this.session = null;
    this.audioSession('ambient');
  }

  /** iOS refuses the microphone while the page's audio is marked as playback only. */
  audioSession(type) {
    if (globalThis.navigator?.audioSession) navigator.audioSession.type = type;
  }
}
