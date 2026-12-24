import test from 'node:test';
import assert from 'node:assert/strict';
import { IntervalEngine, countdown, mmss } from '../app/js/engine.js';
import { timeline, PLAN } from '../app/js/plan.js';
import { Workout, GATE_POSITION_MS } from '../app/js/workout.js';
import { QuickTimer, quickPlan } from '../app/js/quick.js';
import { Voice, isGoPhrase } from '../app/js/voice.js';
import { currentStreak, bestStreak } from '../app/js/store.js';
import { ANIMATIONS } from '../app/js/animations.js';
import { poseAt, jointsOf } from '../app/js/figure.js';

function rig(settings = {}, extra = {}) {
  const t = { now: 1000 };
  const log = [];
  const cues = {
    beep: () => log.push('beep'), transition: () => log.push('transition'), finish: () => log.push('finish'),
    switchSides: () => log.push('switch'), stopSpeech: () => {},
    speak: (text, { onEnd } = {}) => { log.push(text); onEnd?.(); },
  };
  const voice = { available: true, onGo: null, listen(cb) { this.onGo = cb; }, stop() { this.onGo = null; } };
  const w = new Workout({
    settings: { lowImpact: false, readyCheck: false, voiceGo: true, ...settings },
    cues, voice, clock: () => t.now, random: () => 0.5, ...extra,
  });
  const run = (ms, step = 50) => { for (let i = 0; i < ms; i += step) { t.now += step; w.tick(); } };
  w.tick();
  return { t, log, cues, voice, w, run };
}

test('the timeline is exactly 1,800 seconds', () => {
  assert.equal(timeline().reduce((s, i) => s + i.sec, 0), 1800);
  assert.equal(timeline().filter((i) => i.exercise).length, 28);
});

test('the engine does not drift, and pause freezes it', () => {
  let now = 0;
  const e = new IntervalEngine([10000, 5000], () => now);
  e.start();
  now = 10400;
  assert.deepEqual([e.snapshot().index, e.snapshot().elapsedMs], [1, 400]);
  e.pause();
  now = 99999;
  assert.equal(e.snapshot().positionMs, 10400);
  e.previous();
  assert.equal(e.snapshot().positionMs, 0);
  e.start();
  now += 15000;
  assert.equal(e.snapshot().finished, true);
});

test('time formats', () => {
  assert.equal(countdown(60000), '01:00');
  assert.equal(countdown(59001), '01:00');
  assert.equal(countdown(1), '01');
  assert.equal(mmss(1800), '30:00');
});

test('a full session without ready checks takes 30:00 and is a win', () => {
  const { w, run, log } = rig();
  run(1799000);
  assert.equal(w.result, null);
  run(1100);
  assert.deepEqual([w.result.completed, w.result.sec, w.result.done], [true, 1800, 28]);
  const unilateral = timeline().filter((i) => i.exercise?.switchAt).length;
  assert.equal(log.filter((x) => x === 'Switch sides').length, unilateral);
  assert.equal(log.filter((x) => x === 'beep').length, timeline().length * 3);
});

test('the ready check holds the clock until "Go Spartan"', () => {
  const { w, run, voice } = rig({ readyCheck: true });
  assert.equal(w.view().gate.stage, 'POSITION');
  assert.equal(voice.onGo, null);
  run(GATE_POSITION_MS + 60000);
  assert.equal(w.view().gate.stage, 'ASK');
  assert.equal(w.view().positionMs, 0);
  voice.onGo();
  run(2000);
  assert.equal(w.view().gate, null);
  assert.equal(w.view().positionMs, 2000);
  run(58500);
  assert.equal(w.view().index, 1);
  assert.equal(w.view().gate.stage, 'POSITION');
  assert.equal(w.view().positionMs, 60000);
});

test('without speech recognition the ready check asks for a tap', () => {
  const { w, run, voice, log } = rig({ readyCheck: true });
  voice.available = false;
  run(GATE_POSITION_MS + 100);
  assert.ok(log.includes('Ready? Tap go.'));
  assert.equal(voice.onGo, null);
  w.toggle();
  assert.equal(w.view().running, true);
});

test('skip, previous and +15s', () => {
  const { w, run } = rig();
  for (let i = 0; i < 5; i++) { w.skip(); w.tick(); }
  assert.equal(w.view().interval.phase, 'REST');
  w.addRest();
  assert.equal(w.view().remainingMs, 35000);
  run(1000);
  w.previous();
  assert.equal(w.view().index, 4);
  w.addRest();
  assert.equal(w.view().durationMs, 40000);
});

test('previous asks "ready?" again, from a gate and mid-exercise', () => {
  const { w, run } = rig({ readyCheck: true });
  w.go(); run(10000);
  w.previous(); w.tick();
  assert.deepEqual([w.view().index, w.view().positionMs, w.view().gate?.stage], [0, 0, 'POSITION']);
  w.skip(); w.tick();
  assert.deepEqual([w.view().index, w.view().gate?.stage], [1, 'POSITION']);
  w.previous(); w.tick();
  assert.deepEqual([w.view().index, w.view().gate?.stage], [0, 'POSITION']);
});

test('low impact swaps the jumping moves', () => {
  const { w } = rig({ lowImpact: true });
  while (w.view().interval.exercise?.name !== 'Burpees') w.skip();
  assert.equal(w.view().shown.name, 'Step-Back Burpees');
  assert.equal(w.view().shown.anim, 'STEP_BACK_BURPEE');
});

test('ending early and resuming a saved session', () => {
  const a = rig({ lowImpact: true });
  a.run(250000);
  const saved = JSON.parse(JSON.stringify(a.w.save()));
  a.w.end();
  assert.deepEqual([a.w.result.completed, a.w.result.done, a.w.result.logged], [false, 4, true]);
  const b = rig({}, { resume: saved });
  assert.equal(b.w.view().positionMs, 250000);
  assert.equal(b.w.lowImpact, true);
});

test('quick timer: rounds, no rest after the last, finishes once', () => {
  const total = (c) => quickPlan(c).reduce((s, x) => s + x.sec, 0);
  assert.equal(total({ work: 40, rest: 20, rounds: 8 }), 5 + 8 * 40 + 7 * 20);
  let now = 0;
  const quiet = { beep() {}, transition() {}, finish() {}, speak() {} };
  const q = new QuickTimer({ work: 5, rest: 5, rounds: 2 }, quiet, () => now);
  now = 20000;
  assert.equal(q.tick(), true);
  assert.equal(q.tick(), false);
  assert.equal(q.view().phase, 'DONE');
});

test('recognizes "Go Spartan" and ignores other speech', () => {
  for (const s of ['Go Spartan', 'go spartan!', 'GO SPARTANS', "let's go spartan", 'go Sparta', 'gospartan', 'Spartan go']) {
    assert.ok(isGoPhrase(s), s);
  }
  for (const s of ['spartan', 'go', "I'm going to rest", 'good morning', '']) assert.ok(!isGoPhrase(s), s);
});

test('voice: reopens after silence, never cuts a session, ignores late results', async () => {
  const made = [];
  class Fake {
    constructor() { made.push(this); }
    start() { this.onstart(); }
    stop() { assert.fail('must not cut a session (WebKit bug 321436)'); }
    abort() { assert.fail('must not cut a session (WebKit bug 321436)'); }
  }
  const say = (r, text) => r.onresult({ results: [[{ transcript: text }]] });
  const voice = new Voice(Fake);
  let went = 0;
  voice.listen(() => went++);
  made[0].onend();
  await new Promise((r) => setTimeout(r, 350));
  assert.equal(made.length, 2);
  say(made[1], 'hello');
  assert.equal(voice.heard, 'hello');
  voice.stop();
  say(made[1], 'go spartan');
  assert.equal(went, 0);
  voice.listen(() => went++); // the old session is still open, so it is reused
  assert.equal(made.length, 2);
  say(made[1], 'go spartan');
  say(made[1], 'go spartan');
  assert.equal(went, 1);
  voice.listen(() => went++);
  made[1].onerror({ error: 'not-allowed' });
  assert.equal(voice.available, false);
  voice.stop();
});

test('streaks', () => {
  const today = new Date(2026, 2, 2, 9);
  const on = (daysAgo, kind = 'S30', completed = true) =>
    ({ at: new Date(2026, 2, 2 - daysAgo, 20).getTime(), kind, completed });
  assert.equal(currentStreak([], today), 0);
  assert.equal(currentStreak([on(1), on(2), on(3), on(5)], today), 3);
  assert.equal(currentStreak([on(0), on(1, 'QT'), on(1, 'S30', false)], today), 1);
  assert.equal(currentStreak([on(2)], today), 0);
  assert.equal(bestStreak([on(0), on(5), on(6), on(7)]), 3);
});

test('every exercise has an animation that loops and stays finite', () => {
  const all = [...PLAN.warmUp, ...PLAN.blocks.flatMap((b) => b.exercises), ...PLAN.cooldown];
  for (const ex of all.flatMap((e) => (e.low ? [e, e.low] : [e]))) {
    const spec = ANIMATIONS[ex.anim];
    assert.ok(spec, ex.anim);
    for (let ms = 0; ms <= spec.periodMs; ms += spec.periodMs / 50) {
      const pts = jointsOf(poseAt(spec, ms), spec.grounded);
      assert.equal(pts.length, 16);
      assert.ok(pts.every((p) => Math.abs(p.x) < 1.5 && Math.abs(p.y) < 1.5), ex.anim);
    }
  }
});
