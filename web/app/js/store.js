const DEFAULTS = {
  lowImpact: false, audio: true, readyCheck: true, voiceGo: true, warrior: true,
  quick: { work: 40, rest: 20, rounds: 8 },
};
const RESUME_WINDOW_MS = 2 * 60 * 60 * 1000;

function read(key, fallback) {
  try { return JSON.parse(localStorage.getItem(key)) ?? fallback; } catch { return fallback; }
}
function write(key, value) {
  try { localStorage.setItem(key, JSON.stringify(value)); } catch { /* private mode or full: keep going */ }
}

export const loadSettings = () => ({ ...DEFAULTS, ...read('s30.settings', {}) });
export const saveSettings = (settings) => write('s30.settings', settings);

/** Newest first: { at, sec, completed, lowImpact, kind: 'S30' | 'QT' } */
export const loadHistory = () => read('s30.history', []);
export const addHistory = (entry) => write('s30.history', [entry, ...loadHistory()]);
export const clearHistory = () => write('s30.history', []);

/** iOS can close an app that is in the background, so a session is saved as it runs. */
export const saveSession = (session) => write('s30.session', { ...session, savedAt: Date.now() });
export const clearSession = () => write('s30.session', null);
export function loadSession() {
  const s = read('s30.session', null);
  return s && s.positionMs > 0 && Date.now() - s.savedAt < RESUME_WINDOW_MS ? s : null;
}

// ---- Stats --------------------------------------------------------------------------------

const wins = (history) => history.filter((e) => e.completed && e.kind === 'S30');
const dayKey = (d) => `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
const dayBefore = (d) => new Date(d.getFullYear(), d.getMonth(), d.getDate() - 1);

export const completedSessions = (history) => wins(history).length;

const streakEndingOn = (days, day) => {
  let n = 0;
  for (let d = day; days.has(dayKey(d)); d = dayBefore(d)) n++;
  return n;
};
const winDays = (history) => new Set(wins(history).map((e) => dayKey(new Date(e.at))));

/** Days in a row up to today, or up to yesterday so it survives until today's session. */
export function currentStreak(history, today = new Date()) {
  const days = winDays(history);
  return streakEndingOn(days, today) || streakEndingOn(days, dayBefore(today));
}

export function bestStreak(history) {
  const days = winDays(history);
  return Math.max(0, ...wins(history).map((e) => streakEndingOn(days, new Date(e.at))));
}
