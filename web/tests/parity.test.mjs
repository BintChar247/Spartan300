// The iPhone and Android apps must teach the same workout.
import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { PLAN } from '../app/js/plan.js';
import { QUOTES, APP_AUTHOR } from '../app/js/quotes.js';

const kotlin = (name) =>
  readFileSync(new URL(`../../app/src/main/java/com/spartan30/data/${name}`, import.meta.url), 'utf8');

test('exercises match Workout.kt, in order', () => {
  const src = kotlin('Workout.kt').split('object DefaultPlan')[1];
  const names = [...src.matchAll(/Exercise\(\s*"([^"]+)",\s*"([^"]+)",\s*AnimKind\.(\w+)/g)].map((m) => m.slice(1, 4));
  const all = [...PLAN.warmUp, ...PLAN.blocks.flatMap((b) => b.exercises), ...PLAN.cooldown];
  assert.deepEqual(all.map((e) => [e.name, e.cue, e.anim]), names);
  assert.deepEqual(
    all.filter((e) => e.switchAt).map((e) => e.switchAt),
    [...src.matchAll(/switchSidesAtSec = (\d+)/g)].map((m) => Number(m[1])));
  assert.deepEqual(
    all.filter((e) => e.low).map((e) => e.low.name),
    [...src.matchAll(/lowImpactName = "([^"]+)"/g)].map((m) => m[1]));
});

test('quotes match Quotes.kt', () => {
  const src = kotlin('Quotes.kt').split('val quotes')[1];
  const texts = [...src.matchAll(/Quote\(\s*"((?:[^"\\]|\\.)*)",\s*(?:"((?:[^"\\]|\\.)*)"|APP)/g)]
    .map((m) => [m[1], m[2] ?? APP_AUTHOR]);
  assert.deepEqual(QUOTES.map((q) => [q.text, q.author]), texts);
});
