import { Cues } from './cues.js';
import { Voice } from './voice.js';
import { Workout, GATE_POSITION_MS } from './workout.js';
import { QuickTimer, quickPlan, PREP_SEC } from './quick.js';
import { PLAN, PHASE } from './plan.js';
import { countdown, ceilSeconds, mmss } from './engine.js';
import { drawExercise, drawRing, drawShield } from './figure.js';
import * as store from './store.js';

const app = document.getElementById('app');
const dialog = document.getElementById('dialog');
const cues = new Cues();
const voice = new Voice();
let settings = store.loadSettings();
let frame = null; // called on every animation frame by the current screen
let session = null; // the running Workout or QuickTimer
let wakeLock = null;

// ---- Small DOM helpers --------------------------------------------------------------------

const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);

/** Shows a screen. Buttons carry data-act and call the matching handler. */
function show(html, actions = {}, onFrame = null) {
  app.innerHTML = html;
  app.onclick = (event) => {
    const button = event.target.closest('[data-act]');
    if (!button || button.disabled) return;
    cues.unlock();
    actions[button.dataset.act]?.(button);
  };
  frame = onFrame;
  onFrame?.();
}

const refs = () => Object.fromEntries([...app.querySelectorAll('[data-ref]')].map((el) => [el.dataset.ref, el]));
const setText = (el, text) => { if (el.textContent !== text) el.textContent = text; };
const setHidden = (el, hidden) => { if (el.hidden !== hidden) el.hidden = hidden; };

/** Clears a canvas at the screen's real resolution, then calls draw(context, width, height). */
function paint(canvas, draw) {
  const w = canvas.clientWidth;
  const h = canvas.clientHeight;
  if (!w || !h) return;
  const scale = Math.min(3, window.devicePixelRatio || 1);
  const [pw, ph] = [Math.round(w * scale), Math.round(h * scale)];
  if (canvas.width !== pw || canvas.height !== ph) { canvas.width = pw; canvas.height = ph; }
  const g = canvas.getContext('2d');
  g.setTransform(scale, 0, 0, scale, 0, 0);
  g.clearRect(0, 0, w, h);
  draw(g, w, h);
}

const ICONS = {
  play: '<path d="M5 2l16 10L5 22z"/>',
  pause: '<path d="M5 3h5v18H5zM14 3h5v18h-5z"/>',
  next: '<path d="M4 4l12 8-12 8zM17 4h3v16h-3z"/>',
  prev: '<path d="M20 4L8 12l12 8zM4 4h3v16H4z"/>',
  close: '<path d="M4 6l2-2 6 6 6-6 2 2-6 6 6 6-2 2-6-6-6 6-2-2 6-6z"/>',
  back: '<path d="M15 3l2 2-7 7 7 7-2 2-9-9z"/>',
  minus: '<path d="M4 10.5h16v3H4z"/>',
  plus: '<path d="M4 10.5h6.5V4h3v6.5H20v3h-6.5V20h-3v-6.5H4z"/>',
};
const icon = (name) => `<svg viewBox="0 0 24 24" aria-hidden="true">${ICONS[name]}</svg>`;
const round = (act, name, label, cls = '') =>
  `<button class="round ${cls}" data-act="${act}" aria-label="${label}">${icon(name)}</button>`;
const tile = (value, label) =>
  `<div class="card tile"><div class="num">${value}</div><div class="label small">${label}</div></div>`;
const SPEAR = '<div class="spear"></div>';
const topBar = (title) =>
  `<div class="row">${round('back', 'back', 'Back', 'sm')}<h1 class="display">${title}</h1></div>`;

function confirmDialog({ title, body, yes, no }, onYes) {
  dialog.innerHTML = `<div class="col"><h2 class="display">${title}</h2><p class="muted">${body}</p>
    <button class="btn primary" value="no">${no}</button><button class="btn" value="yes">${yes}</button></div>`;
  dialog.onclick = (event) => {
    const value = event.target.closest('button')?.value;
    if (!value) return;
    dialog.close();
    if (value === 'yes') onYes();
  };
  dialog.showModal();
}

// ---- Home ---------------------------------------------------------------------------------

const installed = () => navigator.standalone === true || matchMedia('(display-mode: standalone)').matches;
const isIPhone = () => /iPhone|iPad|iPod/.test(navigator.userAgent)
  || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);

const INSTALL = `<div class="card active install"><div class="title">Put it on your Home Screen</div>
  <ol><li>Open this page in <b>Safari</b></li>
  <li>Tap <b>Share</b> (on newer iPhones, tap <b>•••</b> first)</li>
  <li>Tap <b>Add to Home Screen</b>, then <b>Add</b></li></ol>
  <p class="muted">Then open Spartan 30 from its icon. It runs full screen and works offline.</p></div>`;

const TOGGLES = [
  ['lowImpact', 'Low-impact', 'No jumping: air squats, step-back burpees, standard push-ups'],
  ['audio', 'Sound', '3-2-1 beeps and spoken exercise names. Turn silent mode off to hear the beeps'],
  ['readyCheck', 'Ready check', "Pause before each exercise: 5s to get in position, then go when you're ready"],
  ['voiceGo', 'Voice start', 'Say “GO SPARTAN” to start each exercise. Uses the microphone and Apple speech recognition'],
  ['warrior', 'Spartan warrior figure', 'Helmet, crest and cape. Off for the classic stick figure'],
];

function home() {
  stopSession();
  const history = store.loadHistory();
  const saved = store.loadSession();
  const toggles = TOGGLES
    .filter(([key]) => key !== 'voiceGo' || (settings.readyCheck && voice.available))
    .map(([key, title, text]) => `<button class="toggle row" role="switch" aria-checked="${settings[key]}" data-act="toggle" data-key="${key}">
      <span class="grow"><span class="title">${title}</span><br><span class="muted">${text}</span></span><i></i></button>`)
    .join(SPEAR);
  const plan = [['WARM-UP', 'Prepare for battle', '4:00'],
    ...PLAN.blocks.map((b) => [`BLOCK ${b.number}`, b.title, '5:30']),
    ['COOLDOWN', 'Recover like a king', '4:00']]
    .map(([tag, title, time], i) => `<div class="plan row ${i > 0 && i < 5 ? 'block' : ''}"><b>${tag}</b>
      <span class="grow muted">${esc(title)}</span>${time}</div>`).join('');

  show(`<div class="screen scroll home"><div class="col">
    <div class="col center" style="gap:8px">
      <canvas data-ref="shield" style="width:112px;height:112px" role="img" aria-label="Spartan shield"></canvas>
      <h1 class="display hero">Spartan 30</h1>
      <div class="label">30-minute bodyweight • zero equipment</div>
      <div class="spear" style="width:70%"></div>
    </div>
    ${isIPhone() && !installed() ? INSTALL : ''}
    <div class="row">${tile(store.completedSessions(history), 'Sessions completed')}${tile(store.currentStreak(history), 'Day streak')}</div>
    ${saved ? `<button class="btn primary big" data-act="resume">Resume ${mmss(saved.positionMs / 1000)}</button>
      <button class="btn" data-act="begin">Start over</button>`
    : '<button class="btn primary big" data-act="begin">Begin</button>'}
    <div class="card" data-ref="toggles">${toggles}</div>
    <div class="row"><button class="btn" data-act="quick">Quick timer</button><button class="btn" data-act="history">History</button></div>
    <div><div class="title muted">Battle plan</div>${SPEAR}<div class="col" style="gap:6px;margin-top:8px">${plan}</div></div>
  </div></div>`, {
    begin: () => startWorkout(null),
    resume: () => startWorkout(saved),
    quick: quickSetup,
    history: historyScreen,
    toggle: ({ dataset: { key } }) => {
      settings = { ...settings, [key]: !settings[key] };
      store.saveSettings(settings);
      const top = app.firstElementChild.scrollTop;
      home();
      app.firstElementChild.scrollTop = top;
      app.querySelector(`[data-key="${key}"]`)?.focus({ preventScroll: true });
    },
  });
  paint(refs().shield, (g, w) => drawShield(g, w));
}

// ---- Sessions: keep the screen on, pause when the app is left ------------------------------

async function keepAwake() {
  if (!session || wakeLock || document.hidden || !navigator.wakeLock) return;
  try {
    const lock = await navigator.wakeLock.request('screen');
    if (!session) { lock.release(); return; }
    wakeLock = lock;
    lock.addEventListener('release', () => { wakeLock = null; });
  } catch { /* low power mode, or an iPhone before iOS 16.4 */ }
}

function startSession(next) {
  session = next;
  keepAwake();
}

function stopSession() {
  session = null;
  wakeLock?.release();
}

document.addEventListener('visibilitychange', () => {
  if (document.hidden) {
    session?.pause();
    if (session instanceof Workout && !session.result) store.saveSession(session.save());
  } else {
    cues.wake();
    keepAwake();
  }
});

// ---- Workout ------------------------------------------------------------------------------

function startWorkout(resume) {
  cues.enabled = settings.audio;
  store.clearSession();
  const workout = new Workout({ settings, cues, voice, resume });
  startSession(workout);
  workoutScreen(workout);
}

const MARKS = [240, 570, 900, 1230, 1560]; // seconds at which each section of the plan ends

function workoutScreen(workout) {
  show(`<div class="screen workout">
    <div class="row">
      <div class="grow"><div class="title red" style="font-size:20px" data-ref="station"></div><div class="label" data-ref="section"></div></div>
      ${round('end', 'close', 'End workout', 'sm')}
    </div>
    <div><span class="badge" data-ref="badge"></span>
      <h1 class="display" style="margin-top:6px" data-ref="name"></h1><p class="muted" data-ref="cue"></p></div>
    <div class="stage">
      <div class="ring"><canvas data-ref="ring"></canvas><div class="face" data-ref="face"><div class="num" data-ref="time"></div><div class="label small" data-ref="state"></div></div></div>
      <div class="demo" data-ref="demoBox"><canvas data-ref="demo"></canvas>
        <div class="tl" data-ref="preview"><div class="label small red">Up next preview</div><div class="title clip" data-ref="previewName"></div></div>
        <div class="tr label small" data-ref="side"></div>
        <div class="banner" data-ref="banner">SWITCH SIDES</div></div>
    </div>
    <div class="card quote" data-ref="quote" style="padding:10px 12px"><div class="label small red">Spartan wisdom</div>
      <p data-ref="quoteText"></p><div class="label small clip" data-ref="quoteBy"></div></div>
    <div class="card row" data-ref="next" style="padding:10px 12px"><span class="label red">Up next</span><span class="title grow clip" data-ref="nextName"></span></div>
    <div data-ref="timerUi" class="col" style="gap:10px">
      <div><div class="row" style="align-items:end;margin-bottom:6px"><span class="num grow" style="font-size:26px" data-ref="total"></span><span class="label small" data-ref="count"></span></div>
        <div class="bar"><i data-ref="bar"></i><span data-ref="marks"></span></div></div>
      <div class="controls">${round('previous', 'prev', 'Previous')}${round('toggle', 'pause', 'Pause', 'play')}${round('skip', 'next', 'Skip')}
        <button class="round" data-act="addRest" data-ref="addRest" aria-label="Add 15 seconds rest">+15s</button></div>
    </div>
    <div data-ref="gateUi"><div class="label clip" style="margin-bottom:8px" data-ref="gateStatus"></div>
      <div class="row"><button class="btn primary" data-act="go">Go Spartan</button>${round('skip', 'next', 'Skip exercise')}</div></div>
  </div>`, {
    toggle: () => workout.toggle(),
    previous: () => workout.previous(),
    skip: () => workout.skip(),
    addRest: () => workout.addRest(),
    go: () => workout.go(),
    end: () => confirmDialog({
      title: 'End workout?',
      body: 'A Spartan never retreats... but your progress so far will be logged in your history.',
      yes: 'End', no: 'Keep fighting',
    }, () => workout.end()),
  });

  const r = refs();
  const playButton = app.querySelector('.play');
  let playing = null;
  let marksFor = 0;
  let savedAt = 0;

  frame = () => {
    workout.tick();
    if (workout.result) { finishWorkout(workout.result); return; }
    const v = workout.view();
    const { interval, gate, rest } = v;
    const asking = gate?.stage === 'ASK';

    setText(r.station, `${interval.section} • ${interval.station}/${interval.count}`);
    setText(r.section, interval.title);
    setText(r.badge, gate ? (asking ? 'READY CHECK' : 'POSITION') : interval.phase);
    r.badge.classList.toggle('fill', !gate && (interval.phase === PHASE.WORK || interval.phase === PHASE.WARM_UP));
    setText(r.name, rest ? (interval.phase === PHASE.BLOCK_REST ? 'Hold the line' : 'Recover') : v.shown.name);
    setText(r.cue, rest ? `Breathe through the nose. Next: ${v.next.name}.` : v.shown.cue);

    // Ring
    r.face.classList.toggle('word', asking);
    if (gate) {
      const left = Math.max(0, GATE_POSITION_MS - gate.elapsedMs);
      setText(r.time, asking ? 'READY?' : String(ceilSeconds(left)));
      setText(r.state, asking ? (gate.voice && voice.status !== 'silent' ? 'Say “Go Spartan”' : 'Tap go') : 'Get into position');
      const glow = 0.775 + 0.225 * Math.sin((gate.elapsedMs / 700) * Math.PI);
      paint(r.ring, (g, w, h) => drawRing(g, w, h, asking ? 1 : left / GATE_POSITION_MS, asking ? glow : 1));
    } else {
      setText(r.time, countdown(v.remainingMs));
      setText(r.state, v.running ? 'Remaining' : 'Paused');
      paint(r.ring, (g, w, h) => drawRing(g, w, h, v.remainingMs / v.durationMs));
    }
    r.time.classList.toggle('red', !gate && v.running && v.remainingMs <= 3000);

    // Demo
    r.demoBox.classList.toggle('active', !rest);
    paint(r.demo, (g, w, h) => drawExercise(g, w, h, {
      anim: v.shown.anim, ms: gate ? gate.elapsedMs : v.elapsedMs, mirrored: v.mirrored, warrior: settings.warrior, alpha: rest ? 0.35 : 1,
    }));
    setHidden(r.preview, !rest);
    if (rest) setText(r.previewName, v.shown.name);
    setText(r.side, interval.exercise?.switchAt ? (v.mirrored ? 'Side 2' : 'Side 1') : '');
    setHidden(r.banner, !v.banner);

    // Below the stage
    setHidden(r.quote, !v.quote);
    if (v.quote) {
      setText(r.quoteText, `“${v.quote.text}”`);
      setText(r.quoteBy, `— ${v.quote.author}${v.quote.source === 'Original' ? '' : ` • ${v.quote.source}`}`);
    }
    setHidden(r.next, Boolean(v.quote));
    setText(r.nextName, v.next?.name ?? 'Victory');
    setHidden(r.timerUi, Boolean(gate));
    setHidden(r.gateUi, !gate);
    if (gate) setText(r.gateStatus, gateStatus(gate, asking));
    setText(r.total, `${mmss(v.positionMs / 1000)} / ${mmss(v.totalMs / 1000)}`);
    setText(r.count, `Interval ${v.index + 1}/${v.count}`);
    r.bar.style.transform = `scaleX(${v.positionMs / v.totalMs})`;
    if (marksFor !== v.totalMs) {
      marksFor = v.totalMs;
      r.marks.innerHTML = MARKS.map((m) => `<b style="left:${(m * 1e5) / v.totalMs}%"></b>`).join('');
    }
    r.addRest.disabled = !rest;
    if (playing !== v.running) {
      playing = v.running;
      playButton.innerHTML = icon(playing ? 'pause' : 'play');
      playButton.setAttribute('aria-label', playing ? 'Pause' : 'Resume');
    }
    if (performance.now() - savedAt > 3000) {
      savedAt = performance.now();
      store.saveSession(workout.save());
    }
  };
  frame();
}

function gateStatus(gate, asking) {
  if (!asking) return 'Stretch, set your stance, breathe';
  if (!gate.voice) return 'Tap go when ready';
  if (voice.status === 'silent') return "Can't hear you • tap go when ready";
  if (voice.heard) return `Heard: “${voice.heard}”`;
  return voice.status === 'listening' ? 'Listening…' : 'Waiting for the microphone…';
}

function finishWorkout(result) {
  stopSession();
  store.clearSession();
  if (dialog.open) dialog.close();
  if (result.logged) {
    store.addHistory({ at: result.at, sec: result.sec, completed: result.completed, lowImpact: result.lowImpact, kind: 'S30' });
  }
  const history = store.loadHistory();
  show(`<div class="screen scroll"><div class="col center">
    <canvas data-ref="shield" style="width:170px;height:170px"></canvas>
    <h1 class="display hero" style="font-size:min(56px,14vw)">${result.completed ? 'Victory' : 'Workout ended'}</h1>
    <div class="label">${result.completed ? '30 minutes of war. Come back with your shield.' : 'Live to fight another day.'}</div>
    <div class="spear" style="width:70%"></div>
    <div class="row" style="width:100%;text-align:left">${tile(mmss(result.sec), 'Time under fire')}${tile(`${result.done}/${result.stations}`, 'Exercises')}</div>
    <div class="row" style="width:100%;text-align:left">${tile(store.currentStreak(history), 'Day streak')}${tile(store.completedSessions(history), 'Sessions completed')}</div>
    <div class="label small">${result.lowImpact ? 'Low' : 'Full'}-impact mode</div>
    <button class="btn primary" data-act="home">Home</button>
    <button class="btn" data-act="history">View history</button>
  </div></div>`, { home, history: historyScreen });
  paint(refs().shield, (g, w) => drawShield(g, w, { rays: true }));
}

// ---- History ------------------------------------------------------------------------------

function historyScreen() {
  const history = store.loadHistory();
  const when = new Intl.DateTimeFormat(undefined, { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  const minutes = Math.floor(history.reduce((sum, e) => sum + e.sec, 0) / 60);
  const name = (e) => (e.kind === 'QT' ? 'Quick timer' : `Spartan 30 • ${e.completed ? 'victory' : 'ended early'}`);
  const rows = history.map((e) => `<div class="card row ${e.completed ? 'active' : ''}">
    <span class="grow"><span class="title">${name(e)}</span><br><span class="muted">${when.format(e.at)}${e.lowImpact ? ' • low-impact' : ''}</span></span>
    <span class="num" style="font-size:24px">${mmss(e.sec)}</span></div>`).join('');
  show(`<div class="screen scroll"><div class="col">${topBar('History')}
    <div class="row">${tile(store.completedSessions(history), 'Completed')}${tile(store.currentStreak(history), 'Streak')}${tile(store.bestStreak(history), 'Best')}</div>
    <div class="row">${tile(`${Math.floor(minutes / 60)}h ${minutes % 60}m`, 'Total time trained')}</div>
    <div><div class="title muted">Battle log</div>${SPEAR}</div>
    ${rows || '<p class="muted">No battles logged yet. Press BEGIN on the home screen.</p>'}
    ${rows ? '<button class="btn" data-act="clear">Clear history</button>' : ''}
  </div></div>`, {
    back: home,
    clear: () => confirmDialog({
      title: 'Clear history?', body: 'This erases every logged session and resets your streak.', yes: 'Clear', no: 'Cancel',
    }, () => { store.clearHistory(); historyScreen(); }),
  });
}

// ---- Quick timer --------------------------------------------------------------------------

const LIMITS = { work: [5, 600, 5], rest: [0, 600, 5], rounds: [1, 50, 1] };

function quickSetup() {
  stopSession();
  const q = settings.quick;
  const total = quickPlan(q).reduce((sum, s) => sum + s.sec, 0);
  const stepper = (key) => `<div class="card row"><span class="title grow">${key}</span>
    <button class="round sm" data-act="step" data-key="${key}" data-dir="-1" aria-label="Less ${key}">${icon('minus')}</button>
    <span class="num center" style="font-size:30px;width:84px">${key === 'rounds' ? q[key] : mmss(q[key])}</span>
    <button class="round sm" data-act="step" data-key="${key}" data-dir="1" aria-label="More ${key}">${icon('plus')}</button></div>`;
  show(`<div class="screen scroll"><div class="col">${topBar('Quick timer')}${SPEAR}
    ${stepper('work')}${stepper('rest')}${stepper('rounds')}
    <div class="label">Total ${mmss(total)} • includes ${PREP_SEC}s get-ready</div>
    <button class="btn primary" data-act="start">Start</button></div></div>`, {
    back: home,
    step: ({ dataset: { key, dir } }) => {
      const [min, max, by] = LIMITS[key];
      settings = { ...settings, quick: { ...q, [key]: Math.min(max, Math.max(min, q[key] + by * dir)) } };
      store.saveSettings(settings);
      quickSetup();
      app.querySelector(`[data-key="${key}"][data-dir="${dir}"]`).focus();
    },
    start: () => {
      cues.enabled = settings.audio;
      const timer = new QuickTimer(settings.quick, cues);
      startSession(timer);
      quickScreen(timer);
    },
  });
}

function quickScreen(timer) {
  show(`<div class="screen workout">${topBar('Quick timer')}${SPEAR}
    <div class="center"><div class="display" style="font-size:48px" data-ref="phase"></div><div class="title muted" data-ref="round"></div></div>
    <div class="stage"><div class="ring"><canvas data-ref="ring"></canvas><div class="face"><div class="num" data-ref="time"></div><div class="label small" data-ref="state"></div></div></div></div>
    <div><div class="num" style="font-size:24px;margin-bottom:6px" data-ref="total"></div><div class="bar"><i data-ref="bar"></i></div></div>
    <div class="controls" data-ref="controls">${round('reset', 'close', 'Stop')}${round('toggle', 'pause', 'Pause', 'play')}${round('skip', 'next', 'Skip')}</div>
    <button class="btn" data-act="reset" data-ref="again">New timer</button>
  </div>`, {
    back: quickSetup, reset: quickSetup, toggle: () => timer.toggle(), skip: () => timer.skip(),
  });
  const r = refs();
  const playButton = app.querySelector('.play');
  let playing = null;
  frame = () => {
    if (timer.tick()) {
      const sec = Math.round(timer.view().totalMs / 1000);
      store.addHistory({ at: Date.now(), sec, completed: true, lowImpact: false, kind: 'QT' });
      stopSession();
    }
    const v = timer.view();
    setText(r.phase, v.phase);
    r.phase.classList.toggle('red', v.phase === 'WORK');
    setText(r.round, timer.done ? `All ${v.rounds} rounds complete` : `Round ${v.round}/${v.rounds}`);
    setText(r.time, countdown(v.remainingMs));
    setText(r.state, timer.done || v.running ? '' : 'Paused');
    paint(r.ring, (g, w, h) => drawRing(g, w, h, v.remainingMs / v.durationMs));
    setText(r.total, `${mmss(v.positionMs / 1000)} / ${mmss(v.totalMs / 1000)}`);
    r.bar.style.transform = `scaleX(${v.positionMs / v.totalMs})`;
    setHidden(r.controls, timer.done);
    setHidden(r.again, !timer.done);
    if (playing !== v.running) {
      playing = v.running;
      playButton.innerHTML = icon(playing ? 'pause' : 'play');
      playButton.setAttribute('aria-label', playing ? 'Pause' : 'Resume');
    }
  };
  frame();
}

// ---- Start --------------------------------------------------------------------------------

function loop() {
  frame?.();
  requestAnimationFrame(loop);
}
home();
loop();

if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js');
// Ask the browser to keep the history even when the phone is low on space.
navigator.storage?.persist?.();
