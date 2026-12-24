import { ANIMATIONS } from './animations.js';

export const C = {
  obsidian: '#080808', charcoal: '#121212', borderIdle: '#2A1111', crimson: '#B71C1C', red: '#E53935',
  bone: '#F5F5F5', ash: '#9E9E9E', ember: '#661414', grid: '#1C0C0C', farSkin: '#BDBDBD',
};
const rgba = (hex, a) => hex + Math.round(a * 255).toString(16).padStart(2, '0');

// ---- Skeleton -----------------------------------------------------------------------------

const TORSO = 0.30, NECK = 0.05, HEAD_R = 0.06, UPPER_ARM = 0.15, FOREARM = 0.14, THIGH = 0.22, SHIN = 0.22;

export const J = {
  HEAD: 0, NECK: 1, SHOULDER1: 2, ELBOW1: 3, HAND1: 4, SHOULDER2: 5, ELBOW2: 6, HAND2: 7,
  HIP1: 8, KNEE1: 9, FOOT1: 10, HIP2: 11, KNEE2: 12, FOOT2: 13, HIPS: 14, SHOULDERS: 15,
};

/** The 13 pose parameters at an elapsed time, interpolated between keyframes. */
export function poseAt(spec, ms) {
  const f = (((ms % spec.periodMs) + spec.periodMs) % spec.periodMs) / spec.periodMs;
  const { keys } = spec;
  let i = 0;
  while (i < keys.length - 2 && f > keys[i + 1][0]) i++;
  const [a, b] = [keys[i], keys[i + 1]];
  let u = (f - a[0]) / (b[0] - a[0]);
  if (spec.easing === 'SMOOTH') u = u * u * (3 - 2 * u);
  return a.slice(1).map((v, k) => v + (b[k + 1] - v) * u);
}

/** Joint positions in figure units (x right, y down); grounded figures stand on y = 0. */
export function jointsOf(pose, grounded) {
  const [x, lift, spread, torso, head, a1u, a1l, a2u, a2l, l1u, l1l, l2u, l2l] = pose;
  const go = (from, deg, len) => {
    const r = (deg * Math.PI) / 180;
    return { x: from.x + len * Math.sin(r), y: from.y + len * Math.cos(r) };
  };
  const hips = { x: 0, y: 0 };
  const sh = go(hips, torso, TORSO);
  const limb = (o, a, b, l1, l2) => { const mid = go(o, a, l1); return [o, mid, go(mid, b, l2)]; };
  const pts = [
    go(sh, torso + head, NECK + HEAD_R), go(sh, torso + head, NECK),
    ...limb({ x: sh.x + spread, y: sh.y }, a1u, a1l, UPPER_ARM, FOREARM),
    ...limb({ x: sh.x - spread, y: sh.y }, a2u, a2l, UPPER_ARM, FOREARM),
    ...limb({ x: spread * 0.6, y: 0 }, l1u, l1l, THIGH, SHIN),
    ...limb({ x: -spread * 0.6, y: 0 }, l2u, l2l, THIGH, SHIN),
    hips, sh,
  ];
  const ys = pts.slice(1).map((p) => p.y);
  const maxY = Math.max(pts[0].y + HEAD_R, ...ys);
  const minY = Math.min(pts[0].y - HEAD_R, ...ys);
  const dy = grounded ? -maxY - lift : -0.45 - (minY + maxY) / 2;
  return pts.map((p) => ({ x: p.x + x, y: p.y + dy }));
}

// ---- Vector and canvas helpers ------------------------------------------------------------

const V = (x, y) => ({ x, y });
const add = (...vs) => V(vs.reduce((s, v) => s + v.x, 0), vs.reduce((s, v) => s + v.y, 0));
const sub = (a, b) => V(a.x - b.x, a.y - b.y);
const mul = (a, k) => V(a.x * k, a.y * k);
const lerp = (a, b, t) => add(a, mul(sub(b, a), t));
const norm = (a) => { const l = Math.hypot(a.x, a.y); return l < 1e-5 ? V(0, 1) : mul(a, 1 / l); };
const perp = (a) => V(a.y, -a.x);

function line(g, a, b, width, color, cap = 'butt') {
  g.beginPath();
  g.moveTo(a.x, a.y);
  g.lineTo(b.x, b.y);
  g.lineWidth = width;
  g.lineCap = cap;
  g.strokeStyle = color;
  g.stroke();
}
function dot(g, c, r, color) {
  g.beginPath();
  g.arc(c.x, c.y, r, 0, Math.PI * 2);
  g.fillStyle = color;
  g.fill();
}
/** A closed path. Each item is a point to draw to, or [control, end] for a curve. */
function shape(items) {
  const p = new Path2D();
  items.forEach((it, i) => {
    if (Array.isArray(it)) p.quadraticCurveTo(it[0].x, it[0].y, it[1].x, it[1].y);
    else if (i === 0) p.moveTo(it.x, it.y);
    else p.lineTo(it.x, it.y);
  });
  p.closePath();
  return p;
}
function outline(g, path, width, color) {
  g.lineJoin = 'round';
  g.lineWidth = width;
  g.strokeStyle = color;
  g.stroke(path);
}
function gradient(g, a, b, colors) {
  const grad = g.createLinearGradient(a.x, a.y, b.x, b.y);
  colors.forEach((c, i) => grad.addColorStop(i / (colors.length - 1), c));
  return grad;
}

// ---- Scene --------------------------------------------------------------------------------

/** Draws one frame of an exercise into a w by h area. */
export function drawExercise(g, w, h, { anim, ms, mirrored = false, warrior = true, alpha = 1 }) {
  g.save();
  g.globalAlpha = alpha;
  if (anim === 'BOX_BREATHING') {
    drawBreathing(g, w, h, ms);
    g.restore();
    return;
  }
  const spec = ANIMATIONS[anim];
  const floorY = h * 0.88;
  const unit = Math.min(w / 1.25, h / 1.3);
  drawFloor(g, w, h, spec.view !== 'TOP');
  const toPx = (p) => V(w / 2 + p.x * unit, floorY + p.y * unit);
  const at = (t) => jointsOf(poseAt(spec, t), spec.grounded).map(toPx);
  const px = at(ms);
  if (mirrored) {
    g.translate(w, 0);
    g.scale(-1, 1);
  }
  drawProp(g, h, spec, px, unit, floorY);
  drawTrail(g, spec, ms, at, unit);
  if (warrior) {
    // Where the shoulders were about 90 ms ago drives the cape swing.
    const lag = sub(px[J.SHOULDERS], at(ms - 90)[J.SHOULDERS]);
    drawWarrior(g, spec.view, px, unit, lag, floorY);
  } else {
    drawStick(g, spec.view, px, unit);
  }
  g.restore();
}

function drawFloor(g, w, h, withLine) {
  const floorY = h * 0.88;
  const top = h * 0.11;
  for (let i = -12; i <= 12; i++) {
    const dx = (i * w) / 9;
    line(g, V(w / 2 + dx * 0.25, floorY), V(w / 2 + dx, h), 1, C.grid);
  }
  for (let y = floorY, step = 4; y < h; y += step, step *= 1.6) line(g, V(0, y), V(w, y), 1, C.grid);
  const wall = rgba(C.grid, 0.5);
  const cell = w / 14;
  for (let x = 0; x <= w; x += cell) line(g, V(x, top), V(x, floorY), 1, wall);
  for (let y = floorY; y > top; y -= cell) line(g, V(0, y), V(w, y), 1, wall);
  if (withLine) line(g, V(w * 0.06, floorY), V(w * 0.94, floorY), 2, C.ember);
}

function drawProp(g, h, spec, px, unit, floorY) {
  g.lineWidth = 1.5;
  g.strokeStyle = C.crimson;
  g.fillStyle = C.charcoal;
  if (spec.prop === 'BOX') {
    const x = (px[J.FOOT1].x + px[J.FOOT2].x) / 2 - 0.11 * unit;
    const y = Math.min(px[J.FOOT1].y, px[J.FOOT2].y) + 0.015 * unit;
    g.fillRect(x, y, 0.2 * unit, floorY - y);
    g.strokeRect(x, y, 0.2 * unit, floorY - y);
  } else if (spec.prop === 'WALL') {
    const x = px[J.HIPS].x - 0.05 * unit;
    g.fillRect(x - 0.06 * unit, h * 0.08, 0.06 * unit, floorY - h * 0.08);
    line(g, V(x, h * 0.08), V(x, floorY), 1.5, C.crimson);
  }
}

/** Fading trail and direction arrow on the joint that travels the most. */
function drawTrail(g, spec, ms, at, unit) {
  const step = Math.max(12, spec.periodMs / 40);
  const joint = (t) => at(t)[spec.keyJoint];
  let prev = joint(ms - step * 8);
  for (let i = 7; i >= 0; i--) {
    const p = joint(ms - step * i);
    const a = (8 - i) / 8;
    line(g, prev, p, 3 * a, rgba(C.red, 0.45 * a), 'round');
    prev = p;
  }
  const delta = sub(joint(ms + step * 3), prev);
  if (Math.hypot(delta.x, delta.y) <= unit * 0.012) return;
  const u = norm(delta);
  const end = add(prev, mul(u, unit * 0.16));
  line(g, add(prev, mul(u, unit * 0.05)), end, 2.5, C.red, 'round');
  const ang = Math.atan2(u.y, u.x);
  const head = unit * 0.045;
  const barb = (d) => add(end, V(Math.cos(ang + d) * head, Math.sin(ang + d) * head));
  g.fillStyle = C.red;
  g.fill(shape([add(end, mul(u, head * 0.6)), barb(2.5), barb(-2.5)]));
}

function drawStick(g, view, px, unit) {
  const w = unit * 0.036;
  const far = rgba(C.ash, 0.75);
  const seg = (a, b, color = C.bone, width = w) => line(g, px[a], px[b], width, color, 'round');
  seg(J.SHOULDER2, J.ELBOW2, far); seg(J.ELBOW2, J.HAND2, far);
  seg(J.HIP2, J.KNEE2, far); seg(J.KNEE2, J.FOOT2, far);
  seg(J.HIPS, J.SHOULDERS, C.bone, unit * 0.05);
  seg(J.SHOULDERS, J.NECK, C.bone, w * 0.8);
  if (view !== 'SIDE') { seg(J.SHOULDER1, J.SHOULDER2); seg(J.HIP1, J.HIP2); }
  seg(J.SHOULDER1, J.ELBOW1); seg(J.ELBOW1, J.HAND1);
  seg(J.HIP1, J.KNEE1); seg(J.KNEE1, J.FOOT1);
  dot(g, px[J.HEAD], HEAD_R * unit + w * 0.35, C.bone);
  dot(g, px[J.HEAD], HEAD_R * unit - w * 0.35, C.obsidian);
  const r = unit * 0.017;
  for (let j = J.SHOULDER1; j <= J.FOOT2; j++) { dot(g, px[j], r * 1.5, C.obsidian); dot(g, px[j], r, C.red); }
  dot(g, px[J.HIPS], r * 1.3, C.crimson);
}

// ---- Cartoon Spartan ----------------------------------------------------------------------

const OUT = 1.6; // outline width

function drawWarrior(g, view, px, unit, lag, floorY) {
  if (view !== 'TOP') {
    g.save();
    g.beginPath();
    g.rect(-1e4, -1e4, 2e4, 1e4 + floorY); // the cape lies on the floor, never through it
    g.clip();
    drawCape(g, view, px, unit, lag);
    g.restore();
  }
  drawArm(g, px[J.SHOULDER2], px[J.ELBOW2], px[J.HAND2], unit, C.farSkin);
  drawLeg(g, view, px[J.HIP2], px[J.KNEE2], px[J.FOOT2], unit, C.farSkin);
  drawTorso(g, view, px, unit);
  drawLeg(g, view, px[J.HIP1], px[J.KNEE1], px[J.FOOT1], unit, C.bone);
  drawArm(g, px[J.SHOULDER1], px[J.ELBOW1], px[J.HAND1], unit, C.bone);
  drawHead(g, view, px[J.NECK], px[J.HEAD], unit);
  for (const j of [J.ELBOW1, J.KNEE1, J.ELBOW2, J.KNEE2]) dot(g, px[j], unit * 0.011, C.red);
}

function limb(g, a, b, w, color) {
  line(g, a, b, w + OUT * 2, C.obsidian, 'round');
  line(g, a, b, w, color, 'round');
}

function drawArm(g, shoulder, elbow, hand, unit, color) {
  limb(g, shoulder, elbow, unit * 0.055, color);
  limb(g, elbow, hand, unit * 0.045, color);
  line(g, lerp(elbow, hand, 0.45), lerp(elbow, hand, 0.85), unit * 0.05, C.crimson);
  dot(g, hand, unit * 0.032, C.obsidian);
  dot(g, hand, unit * 0.026, color);
}

function drawLeg(g, view, hip, knee, foot, unit, color) {
  limb(g, hip, knee, unit * 0.07, color);
  limb(g, knee, foot, unit * 0.055, color);
  const a = lerp(knee, foot, 0.12);
  const b = lerp(knee, foot, 0.82);
  line(g, a, b, unit * 0.064 + OUT, C.obsidian, 'round');
  line(g, a, b, unit * 0.06, gradient(g, a, b, [C.red, C.crimson]), 'round');
  if (view === 'SIDE') {
    let fwd = perp(norm(sub(foot, knee)));
    if (fwd.x < 0) fwd = mul(fwd, -1);
    line(g, foot, add(foot, mul(fwd, unit * 0.075)), unit * 0.05, C.obsidian, 'round');
    line(g, foot, add(foot, mul(fwd, unit * 0.07)), unit * 0.034, C.ember, 'round');
  }
}

function drawTorso(g, view, px, unit) {
  const sh = px[J.SHOULDERS];
  const hip = px[J.HIPS];
  const axis = norm(sub(sh, hip));
  const n = perp(axis);
  const wide = view !== 'SIDE';
  const shW = unit * (wide ? 0.12 : 0.07);
  const waist = unit * (wide ? 0.075 : 0.05);
  const off = (p, k) => add(p, mul(n, k));
  const body = shape([off(sh, shW), off(sh, -shW), off(hip, -waist), off(hip, waist)]);
  outline(g, body, OUT * 2, C.obsidian);
  g.fillStyle = C.bone;
  g.fill(body);
  const chest = add(sh, mul(axis, -unit * 0.09));
  line(g, off(chest, shW * 0.7), off(chest, -shW * 0.5), 1.2, C.ash);
  if (wide) line(g, chest, add(hip, mul(axis, unit * 0.05)), 1, C.ash);
  const belt = add(hip, mul(axis, unit * 0.035));
  line(g, off(belt, waist * 1.15), off(belt, -waist * 1.15), unit * 0.042, C.obsidian);
  line(g, off(belt, waist * 1.1), off(belt, -waist * 1.1), unit * 0.032, C.crimson);
  // Leather strips hanging toward the thighs.
  const thighs = norm(add(norm(sub(px[J.KNEE1], hip)), norm(sub(px[J.KNEE2], hip))));
  const strips = wide ? 5 : 3;
  for (let i = 0; i < strips; i++) {
    const top = off(hip, waist * 0.9 * ((i / (strips - 1)) * 2 - 1));
    const bottom = add(top, mul(thighs, unit * 0.085));
    line(g, top, bottom, unit * 0.034, C.obsidian);
    line(g, top, bottom, unit * 0.026, i % 2 ? C.ember : C.crimson);
  }
}

function drawCape(g, view, px, unit, lag) {
  const sh = px[J.SHOULDERS];
  const hip = px[J.HIPS];
  if (view === 'FRONT') {
    const sway = lag.x * -0.6;
    const y = hip.y + unit * 0.14;
    g.fillStyle = gradient(g, sh, V(sh.x, hip.y + unit * 0.2), [C.crimson, C.ember]);
    g.fill(shape([
      add(px[J.SHOULDER1], V(unit * 0.02, 0)), add(px[J.SHOULDER2], V(-unit * 0.02, 0)),
      V(hip.x - unit * 0.17 + sway, y),
      [V(hip.x + sway, hip.y + unit * 0.2), V(hip.x + unit * 0.17 + sway, y)],
    ]));
    return;
  }
  const down = norm(sub(hip, sh));
  const dir = norm(add(mul(down, 0.5), V(-0.25, 0.55), mul(lag, -2.2 / unit)));
  const len = unit * 0.38;
  const anchor = add(sh, V(-unit * 0.02, 0));
  const end = add(anchor, mul(dir, len));
  const side = perp(dir);
  const off = (p, k) => add(p, mul(side, k * unit));
  const mid = off(add(anchor, mul(dir, len * 0.55)), 0.03);
  const cape = shape([
    off(anchor, 0.03), [off(mid, 0.08), off(end, 0.1)],
    [add(end, mul(dir, unit * 0.03)), off(end, -0.1)], [off(mid, -0.06), off(anchor, -0.03)],
  ]);
  g.fillStyle = gradient(g, anchor, end, [C.red, C.crimson, C.ember]);
  g.fill(cape);
  outline(g, cape, 1.2, C.obsidian);
  for (const f of [-0.4, 0.35]) {
    line(g, off(add(anchor, mul(dir, len * 0.3)), 0.05 * f), off(end, 0.1 * f), 1, C.ember);
  }
}

function drawHead(g, view, neck, head, unit) {
  const r = HEAD_R * unit * 1.12;
  const up = norm(sub(head, neck));
  let fwd = V(-up.y, up.x);
  if (view === 'SIDE' && fwd.x < 0 && Math.abs(up.y) > 0.5) fwd = mul(fwd, -1);
  const l = (a, b) => add(head, mul(fwd, a * r), mul(up, b * r)); // a: forward, b: up
  const front = view !== 'SIDE';

  if (front) {
    const crest = shape([l(-0.22, 0.7), [l(-0.3, 1.9), l(0, 1.95)], [l(0.3, 1.9), l(0.22, 0.7)]]);
    outline(g, crest, OUT * 2, C.obsidian);
    g.fillStyle = C.red;
    g.fill(crest);
  } else {
    const steps = 14;
    const ray = (i) => {
      const t = i / steps;
      return { ang: (0.35 - 1.75 * t) * Math.PI * 0.5, len: 1.05 + 0.75 * Math.max(0.25, Math.sin(t * Math.PI)) };
    };
    const polar = (ang, len) => l(Math.sin(ang) * len, Math.cos(ang) * len);
    const all = Array.from({ length: steps + 1 }, (_, i) => ray(i));
    const crest = shape([
      ...all.map(({ ang, len }) => polar(ang, len)),
      ...[...all].reverse().map(({ ang }) => polar(ang, 0.85)),
    ]);
    outline(g, crest, OUT * 2, C.obsidian);
    g.fillStyle = gradient(g, l(0.4, 1.6), l(-1.4, 0.4), [C.red, C.crimson]);
    g.fill(crest);
    for (let i = 1; i < steps; i += 2) {
      const { ang, len } = all[i];
      line(g, polar(ang, 1), polar(ang, len - 0.1), 1, C.ember);
    }
  }

  const shell = front
    ? shape([l(-1, 0.1), [l(-1.05, 1.15), l(0, 1.1)], [l(1.05, 1.15), l(1, 0.1)],
      l(0.8, -1.15), l(0.25, -1.25), l(-0.25, -1.25), l(-0.8, -1.15)])
    : shape([l(-1, 0.05), [l(-1.05, 1.12), l(0.05, 1.08)], [l(1.05, 1), l(1.05, 0.05)],
      l(0.95, -0.85), l(0.55, -1.2), l(-0.35, -1.05), l(-1.05, -0.75)]);
  outline(g, shell, OUT * 2.2, C.obsidian);
  g.fillStyle = gradient(g, l(-0.6, 1.1), l(0.7, -1.2), [C.red, C.crimson, C.ember]);
  g.fill(shell);
  outline(g, shell, OUT * 0.8, rgba(C.bone, 0.85));

  g.fillStyle = C.obsidian; // the T-shaped face opening
  g.fill(front
    ? shape([l(-0.75, 0.2), l(-0.12, 0.02), l(-0.12, -1.2), l(0.12, -1.2), l(0.12, 0.02), l(0.75, 0.2),
      l(0.7, -0.12), l(0.3, -0.18), l(-0.3, -0.18), l(-0.7, -0.12)])
    : shape([l(0.15, 0.15), l(1.08, 0.12), l(1.04, -0.2), l(0.8, -0.22), l(0.78, -0.95), l(0.62, -1.1),
      l(0.55, -0.2), l(0.2, -0.15)]));
  line(g, front ? l(-0.6, 0.45) : l(0.1, 0.42), front ? l(0.6, 0.45) : l(0.9, 0.4), 1.2, rgba(C.bone, 0.7), 'round');
}

// ---- Box breathing ------------------------------------------------------------------------

/** 4s in, 4s hold, 4s out, 4s hold. */
function drawBreathing(g, w, h, ms) {
  const t = ms % 16000;
  const phase = Math.floor(t / 4000);
  const within = (t % 4000) / 4000;
  const eased = within * within * (3 - 2 * within);
  const scale = [0.45 + 0.55 * eased, 1, 1 - 0.55 * eased, 0.45][phase];
  drawFloor(g, w, h, false);
  const max = Math.min(w, h) * 0.8;
  const x = (w - max) / 2;
  const y = (h - max) / 2;
  g.lineWidth = 2;
  g.strokeStyle = C.ember;
  g.strokeRect(x, y, max, max);
  const side = max * scale;
  g.fillStyle = rgba(C.crimson, phase % 2 ? 0.5 : 0.35);
  g.fillRect((w - side) / 2, (h - side) / 2, side, side);
  g.lineWidth = 3;
  g.strokeStyle = C.red;
  g.strokeRect((w - side) / 2, (h - side) / 2, side, side);
  const run = max * within;
  const pacer = [V(x + run, y), V(x + max, y + run), V(x + max - run, y + max), V(x, y + max - run)][phase];
  dot(g, pacer, 9, C.obsidian);
  dot(g, pacer, 6, C.bone);
  g.fillStyle = C.bone;
  g.textAlign = 'center';
  g.textBaseline = 'middle';
  g.font = `${max * 0.15}px Bebas`;
  g.fillText(['INHALE', 'HOLD', 'EXHALE', 'HOLD'][phase], w / 2, h / 2 - max * 0.09);
  g.font = `${max * 0.2}px Bebas`;
  g.fillText(String(4 - Math.floor((t % 4000) / 1000)), w / 2, h / 2 + max * 0.1);
}

// ---- Timer ring and emblem ----------------------------------------------------------------

/** Countdown ring; progress is the fraction of time left, 1 to 0. */
export function drawRing(g, w, h, progress, alpha = 1) {
  const c = V(w / 2, h / 2);
  const r = Math.min(w, h) / 2;
  const stroke = Math.min(18, Math.max(6, r * 0.1));
  const rr = r - stroke * 1.15;
  g.save();
  g.globalAlpha = alpha;
  const glow = g.createRadialGradient(c.x, c.y, 0, c.x, c.y, r);
  glow.addColorStop(0, rgba(C.crimson, 0.34));
  glow.addColorStop(0.6, rgba(C.crimson, 0.08));
  glow.addColorStop(1, rgba(C.crimson, 0));
  dot(g, c, r, glow);
  const arc = (width, color, sweep) => {
    g.beginPath();
    g.arc(c.x, c.y, rr, -Math.PI / 2, -Math.PI / 2 + sweep);
    g.lineCap = 'butt';
    g.lineWidth = width;
    g.strokeStyle = color;
    g.stroke();
  };
  arc(stroke, C.ember, Math.PI * 2);
  for (let i = 0; i < 60; i++) {
    const a = (i * Math.PI) / 30;
    const d = V(Math.cos(a), Math.sin(a));
    const major = i % 5 === 0;
    line(g, add(c, mul(d, r - stroke * 2.1)), add(c, mul(d, r - stroke * (major ? 2.9 : 2.5))), 1, major ? C.ember : C.borderIdle);
  }
  const sweep = Math.PI * 2 * Math.min(1, Math.max(0, progress));
  arc(stroke * 2.2, rgba(C.red, 0.25), sweep);
  let color = C.red;
  if (g.createConicGradient) {
    color = g.createConicGradient(0, c.x, c.y);
    [C.crimson, C.red, C.crimson].forEach((x, i) => color.addColorStop(i / 2, x));
  }
  arc(stroke, color, sweep);
  if (sweep > 0.01) {
    const a = sweep - Math.PI / 2;
    dot(g, add(c, V(Math.cos(a) * rr, Math.sin(a) * rr)), stroke * 0.42, C.bone);
  }
  g.restore();
}

/** Round hoplite shield with the lambda, optionally with victory rays. */
export function drawShield(g, size, { rays = false } = {}) {
  const c = V(size / 2, size / 2);
  let r = size / 2;
  if (rays) {
    for (let i = 0; i < 24; i++) {
      g.save();
      g.translate(c.x, c.y);
      g.rotate((i * Math.PI) / 12);
      g.fillStyle = i % 2 ? C.ember : C.red;
      g.fill(shape([V(-r * 0.04, -r * 0.7), V(0, -r * 0.98), V(r * 0.04, -r * 0.7)]));
      g.restore();
    }
    r *= 0.72;
  }
  const f = V(c.x - r * 0.25, c.y - r * 0.3);
  const face = g.createRadialGradient(f.x, f.y, 0, f.x, f.y, r * 1.4);
  [C.red, C.crimson, C.ember].forEach((x, i) => face.addColorStop(i / 2, x));
  dot(g, c, r * 0.97, face);
  const ring = (radius, width, color) => {
    g.beginPath();
    g.arc(c.x, c.y, radius, 0, Math.PI * 2);
    g.lineWidth = width;
    g.strokeStyle = color;
    g.stroke();
  };
  ring(r * 0.9, r * 0.05, C.bone);
  ring(r * 0.95, r * 0.05, rgba(C.obsidian, 0.55));
  ring(r * 0.8, r * 0.015, C.ember);
  const u = (x, y) => V(c.x + (x - 0.5) * 2 * r, c.y + (y - 0.5) * 2 * r);
  g.fillStyle = C.bone;
  g.fill(shape([u(0.5, 0.2), u(0.76, 0.77), u(0.64, 0.77), u(0.5, 0.44), u(0.36, 0.77), u(0.24, 0.77)]));
}
