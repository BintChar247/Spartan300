#!/usr/bin/env python3
"""
Pose authoring tool for Spartan 30.

Defines every exercise animation as a list of keyframes of joint angles,
renders a contact sheet (PNG) for visual QA, and emits the Kotlin source
file app/src/main/java/com/spartan30/anim/AnimationLibrary.kt.

Usage:
    python3 tools/gen_poses.py [--sheet out.png]

Angle convention (degrees, screen coordinates with y pointing down):
    dir(a) = (sin a, cos a)
    0   = pointing straight down
    90  = pointing forward (+x, the way the figure faces)
    180 = pointing straight up
    -90 = pointing backward (-x)
Every angle is absolute (not relative to the parent segment), except `h`,
the head tilt, which is relative to the torso.
"""
import math
import sys
import os

# Segment lengths, in figure units (a standing figure is ~0.95 tall).
TORSO, NECK, HEAD_R = 0.30, 0.05, 0.06
UPPER_ARM, FOREARM = 0.15, 0.14
THIGH, SHIN = 0.22, 0.22

PARAMS = ["x", "lift", "sp", "t", "h", "a1u", "a1l", "a2u", "a2l", "l1u", "l1l", "l2u", "l2l"]
STAND = dict(x=0, lift=0, sp=0, t=180, h=0, a1u=8, a1l=12, a2u=-6, a2l=-2, l1u=3, l1l=0, l2u=-3, l2l=-4)


def P(**kw):
    p = dict(STAND)
    p.update(kw)
    return p


def d(a):
    r = math.radians(a)
    return math.sin(r), math.cos(r)


def fk(p, ground=True):
    """Returns 16 joints: head, neck, sh1, el1, ha1, sh2, el2, ha2, hip1, kn1, ft1, hip2, kn2, ft2, hipC, shC"""
    hx, hy = 0.0, 0.0
    tx, ty = d(p["t"])
    sx, sy = hx + TORSO * tx, hy + TORSO * ty
    nx, ny = d(p["t"] + p["h"])
    neck = (sx + NECK * nx, sy + NECK * ny)
    head = (sx + (NECK + HEAD_R) * nx, sy + (NECK + HEAD_R) * ny)
    sp = p["sp"]
    sh1, sh2 = (sx + sp, sy), (sx - sp, sy)
    hp1, hp2 = (hx + sp * 0.6, hy), (hx - sp * 0.6, hy)

    def limb(o, a, b, l1, l2):
        ax, ay = d(a)
        m = (o[0] + l1 * ax, o[1] + l1 * ay)
        bx, by = d(b)
        e = (m[0] + l2 * bx, m[1] + l2 * by)
        return m, e

    el1, ha1 = limb(sh1, p["a1u"], p["a1l"], UPPER_ARM, FOREARM)
    el2, ha2 = limb(sh2, p["a2u"], p["a2l"], UPPER_ARM, FOREARM)
    kn1, ft1 = limb(hp1, p["l1u"], p["l1l"], THIGH, SHIN)
    kn2, ft2 = limb(hp2, p["l2u"], p["l2l"], THIGH, SHIN)
    pts = [head, neck, sh1, el1, ha1, sh2, el2, ha2, hp1, kn1, ft1, hp2, kn2, ft2, (hx, hy), (sx, sy)]
    ys = [q[1] for q in pts[1:]] + [head[1] + HEAD_R]
    if ground:
        dy = -max(ys) - p["lift"]
    else:
        miny = min([q[1] for q in pts[1:]] + [head[1] - HEAD_R])
        dy = -0.45 - (min(miny, max(ys)) + max(ys)) / 2 + (0 if True else 0)
        dy = -0.45 - (miny + max(ys)) / 2
    return [(q[0] + p["x"], q[1] + dy) for q in pts]


# --------------------------------------------------------------------------
# Animation definitions
# view: SIDE | FRONT | TOP   ground: whether the lowest joint sits on the floor
# keys: list of (t in 0..1, pose dict)
# prop: NONE | BOX | WALL
# --------------------------------------------------------------------------
A = {}


def anim(name, period, keys, view="SIDE", ground=True, prop="NONE", ease="SMOOTH"):
    A[name] = dict(period=period, keys=keys, view=view, ground=ground, prop=prop, ease=ease)


# Shared poses
PLANK_UP = P(t=113, h=-10, a1u=0, a1l=0, a2u=2, a2l=2, l1u=-67, l1l=-67, l2u=-67, l2l=-67)
PLANK_DOWN = P(t=95, h=-8, a1u=-110, a1l=20, a2u=-108, a2l=22, l1u=-85, l1l=-85, l2u=-85, l2l=-85)
SQUAT = P(t=145, h=20, a1u=90, a1l=90, a2u=88, a2l=88, l1u=82, l1l=-12, l2u=80, l2l=-14)
FRONT_STAND = P(sp=0.06, t=180, a1u=12, a1l=8, a2u=-12, a2l=-8, l1u=4, l1l=2, l2u=-4, l2l=-2)

# ---- Warm-up
anim("JUMPING_JACKS", 1000, [
    (0.0, FRONT_STAND),
    (0.5, P(sp=0.06, lift=0.0, a1u=165, a1l=170, a2u=-165, a2l=-170, l1u=20, l1l=18, l2u=-20, l2l=-18)),
    (1.0, FRONT_STAND),
], view="FRONT")

WGS_BASE = dict(t=128, h=-15, a2u=8, a2l=8, l1u=78, l1l=-6, l2u=-58, l2l=-72)
anim("WORLDS_GREATEST_STRETCH", 4000, [
    (0.0, P(**WGS_BASE, a1u=12, a1l=40)),
    (0.4, P(**dict(WGS_BASE, t=120, h=-60), a1u=185, a1l=185)),
    (0.6, P(**dict(WGS_BASE, t=120, h=-60), a1u=185, a1l=185)),
    (1.0, P(**WGS_BASE, a1u=12, a1l=40)),
])

FOLD = P(t=12, h=0, a1u=55, a1l=60, a2u=52, a2l=58, l1u=-2, l1l=-2, l2u=-2, l2l=-2)
PIKE = P(t=55, h=-10, a1u=25, a1l=25, a2u=25, a2l=25, l1u=-35, l1l=-35, l2u=-35, l2l=-35)
anim("INCHWORM", 6000, [
    (0.0, P()),
    (0.15, FOLD),
    (0.30, dict(PIKE, x=0.08)),
    (0.45, dict(PLANK_UP, x=0.16)),
    (0.55, dict(PLANK_UP, x=0.16)),
    (0.70, dict(PIKE, x=0.08)),
    (0.85, FOLD),
    (1.0, P()),
])

anim("SQUAT_ARM_CIRCLES", 2000, [
    (0.0, P(a1u=90, a1l=90, a2u=90, a2l=90)),
    (0.25, P(t=160, l1u=45, l1l=-12, l2u=44, l2l=-14, a1u=180, a1l=180, a2u=180, a2l=180)),
    (0.5, dict(SQUAT, a1u=270, a1l=270, a2u=270, a2l=270)),
    (0.75, P(t=160, l1u=45, l1l=-12, l2u=44, l2l=-14, a1u=360, a1l=360, a2u=360, a2l=360)),
    (1.0, P(a1u=450, a1l=450, a2u=450, a2l=450)),
], ease="LINEAR")

# ---- Block 1
anim("TEMPO_PUSH_UP", 4000, [(0.0, PLANK_UP), (0.75, PLANK_DOWN), (1.0, PLANK_UP)], ease="LINEAR")

LUNGE_A = P(t=176, a1u=-25, a1l=70, a2u=-25, a2l=70, l1u=68, l1l=-5, l2u=-12, l2l=-72)
LUNGE_B = P(t=176, a1u=-25, a1l=70, a2u=-25, a2l=70, l2u=68, l2l=-5, l1u=-12, l1l=-72)
HANDS_HIPS = P(a1u=-25, a1l=70, a2u=-25, a2l=70)
anim("REVERSE_LUNGE", 3000, [
    (0.0, HANDS_HIPS), (0.25, LUNGE_A), (0.5, HANDS_HIPS), (0.75, LUNGE_B), (1.0, HANDS_HIPS)])

TAP1 = dict(PLANK_UP, a1u=40, a1l=150)
TAP2 = dict(PLANK_UP, a2u=40, a2l=150)
anim("PLANK_SHOULDER_TAPS", 2000, [(0.0, PLANK_UP), (0.25, TAP1), (0.5, PLANK_UP), (0.75, TAP2), (1.0, PLANK_UP)])

BRIDGE = P(t=-70, h=-20, a1u=92, a1l=92, a2u=90, a2l=90, l1u=122, l1l=2, l2u=120, l2l=0)
anim("GLUTE_BRIDGE_MARCH", 2400, [
    (0.0, BRIDGE), (0.25, dict(BRIDGE, l1u=168, l1l=80)), (0.5, BRIDGE),
    (0.75, dict(BRIDGE, l2u=168, l2l=80)), (1.0, BRIDGE)])

MC_A = dict(PLANK_UP, l1u=55, l1l=-55, l2u=-67, l2l=-67)
MC_B = dict(PLANK_UP, l2u=55, l2l=-55, l1u=-67, l1l=-67)
anim("MOUNTAIN_CLIMBERS", 800, [(0.0, MC_A), (0.5, MC_B), (1.0, MC_A)])

# ---- Block 2
PIKE_UP = P(t=45, h=0, a1u=40, a1l=40, a2u=40, a2l=40, l1u=-20, l1l=-20, l2u=-20, l2l=-20)
PIKE_DN = P(t=36, h=10, a1u=-45, a1l=42, a2u=-45, a2l=42, l1u=-8, l1l=-8, l2u=-8, l2l=-8)
anim("PIKE_PUSH_UP", 3000, [(0.0, PIKE_UP), (0.5, PIKE_DN), (1.0, PIKE_UP)])

SPLIT_MID = P(t=178, a1u=-25, a1l=70, a2u=-25, a2l=70, l1u=45, l1l=-10, l2u=-18, l2l=-48)
anim("SPLIT_SQUAT_PULSES", 1000, [(0.0, SPLIT_MID), (0.5, LUNGE_A), (1.0, SPLIT_MID)])

SP_UP = P(t=-101.7, h=0, a1u=0, a1l=-90, a2u=180, a2l=180, l1u=78.3, l1l=78.3, l2u=80, l2l=80)
SP_DN = P(t=-118, h=10, a1u=0, a1l=-90, a2u=175, a2l=175, l1u=92, l1l=92, l2u=94, l2l=94)
anim("SIDE_PLANK_HIP_DIPS", 2000, [(0.0, SP_UP), (0.5, SP_DN), (1.0, SP_UP)])

SUP_A = P(t=96, h=-5, a1u=100, a1l=100, a2u=275, a2l=275, l1u=-96, l1l=-98, l2u=-92, l2l=-92)
SUP_B = P(t=96, h=-5, a2u=460, a2l=460, a1u=275, a1l=275, l2u=-96, l2l=-98, l1u=-92, l1l=-92)
anim("SUPERMAN_SWIMMERS", 2400, [(0.0, SUP_A), (0.5, SUP_B), (1.0, dict(SUP_A, a1u=460, a1l=460, a2u=635, a2l=635))], ease="LINEAR")

SK_R = P(sp=0.06, x=0.25, t=165, a1u=40, a1l=30, a2u=-60, a2l=-70, l1u=18, l1l=-12, l2u=20, l2l=40)
SK_L = P(sp=0.06, x=-0.25, t=195, a1u=60, a1l=70, a2u=-40, a2l=-30, l1u=-20, l1l=-40, l2u=-18, l2l=12)
SK_AIR = P(sp=0.06, x=0.0, lift=0.10, t=180, a1u=20, a1l=20, a2u=-20, a2l=-20, l1u=10, l1l=-15, l2u=-10, l2l=15)
anim("SKATER_HOPS", 1600, [(0.0, SK_R), (0.25, SK_AIR), (0.5, SK_L), (0.75, SK_AIR), (1.0, SK_R)], view="FRONT")

# ---- Block 3
DEC_UP = P(t=97, h=-10, a1u=0, a1l=0, a2u=2, a2l=2, l1u=-97, l1l=-97, l2u=-97, l2l=-97)
DEC_DN = P(t=84, h=-8, a1u=-110, a1l=20, a2u=-108, a2l=22, l1u=-100, l1l=-100, l2u=-100, l2l=-100)
anim("DECLINE_PUSH_UP", 2400, [(0.0, DEC_UP), (0.5, DEC_DN), (1.0, DEC_UP)], prop="BOX")
anim("PUSH_UP", 2000, [(0.0, PLANK_UP), (0.5, PLANK_DOWN), (1.0, PLANK_UP)])

JS_SQ = dict(SQUAT, a1u=-40, a1l=-30, a2u=-42, a2l=-32)
anim("JUMP_SQUAT", 1600, [
    (0.0, P()), (0.35, JS_SQ), (0.6, P(lift=0.15, a1u=170, a1l=175, a2u=168, a2l=172, l1u=-5, l1l=-10, l2u=-8, l2l=-14)),
    (0.8, P()), (1.0, P())])
anim("AIR_SQUAT", 1300, [(0.0, P(a1u=85, a1l=85, a2u=85, a2l=85)), (0.5, SQUAT), (1.0, P(a1u=85, a1l=85, a2u=85, a2l=85))])

BEAR_A = P(t=85, h=-12, a1u=18, a1l=18, a2u=-8, a2l=-8, l1u=-5, l1l=-85, l2u=28, l2l=-70)
BEAR_B = P(t=85, h=-12, a2u=18, a2l=18, a1u=-8, a1l=-8, l2u=-5, l2l=-85, l1u=28, l1l=-70)
anim("BEAR_CRAWL", 3200, [
    (0.0, dict(BEAR_A, x=-0.15)), (0.25, dict(BEAR_B, x=0.0)), (0.5, dict(BEAR_A, x=0.15)),
    (0.75, dict(BEAR_B, x=0.0)), (1.0, dict(BEAR_A, x=-0.15))], ease="LINEAR")

BD_EXT = P(t=76, h=-10, a1u=92, a1l=92, a2u=0, a2l=0, l1u=0, l1l=-90, l2u=-92, l2l=-92)
BD_CR = P(t=70, h=15, a1u=-20, a1l=-80, a2u=0, a2l=0, l1u=0, l1l=-90, l2u=55, l2l=-40)
anim("BIRD_DOG_CRUNCH", 2400, [(0.0, BD_EXT), (0.5, BD_CR), (1.0, BD_EXT)])

BURP_SQ = P(t=118, h=10, a1u=10, a1l=10, a2u=10, a2l=10, l1u=95, l1l=-20, l2u=92, l2l=-22)
BURP_JUMP = P(lift=0.13, a1u=172, a1l=176, a2u=170, a2l=174, l1u=-4, l1l=-8, l2u=-6, l2l=-12)
anim("BURPEE", 3500, [
    (0.0, P()), (0.15, BURP_SQ), (0.3, PLANK_UP), (0.45, PLANK_UP), (0.6, BURP_SQ), (0.8, BURP_JUMP), (1.0, P())])
HALF_PLANK = dict(PLANK_UP, l1u=55, l1l=-50)
anim("STEP_BACK_BURPEE", 5000, [
    (0.0, P()), (0.18, BURP_SQ), (0.3, dict(BURP_SQ, l2u=-60, l2l=-62, t=105)), (0.4, PLANK_UP), (0.55, PLANK_UP),
    (0.65, HALF_PLANK), (0.75, BURP_SQ), (0.9, P(a1u=170, a1l=175, a2u=168, a2l=172)), (1.0, P())])

# ---- Block 4
anim("DIAMOND_PUSH_UP", 2600, [
    (0.0, dict(PLANK_UP, a1u=-3, a1l=-3)), (0.5, dict(PLANK_DOWN, a1u=-125, a1l=10, a2u=-123, a2l=12)),
    (1.0, dict(PLANK_UP, a1u=-3, a1l=-3))])

WS = P(t=180, h=0, a1u=60, a1l=60, a2u=58, a2l=58, l1u=90, l1l=0, l2u=88, l2l=-2)
anim("WALL_SIT", 3000, [(0.0, WS), (0.5, dict(WS, t=178, a1u=64, a1l=64)), (1.0, WS)], prop="WALL")

HOLLOW = P(t=-100, h=-15, a1u=-104, a1l=-106, a2u=-102, a2l=-104, l1u=100, l1l=98, l2u=102, l2l=100)
anim("HOLLOW_BODY_HOLD", 3000, [(0.0, HOLLOW), (0.5, dict(HOLLOW, t=-104, l1u=104, l1l=102, l2u=106, l2l=104)), (1.0, HOLLOW)])

YTW_Y = P(sp=0.06, t=180, a1u=150, a1l=152, a2u=-150, a2l=-152, l1u=4, l1l=4, l2u=-4, l2l=-4)
YTW_T = dict(YTW_Y, a1u=92, a1l=92, a2u=-92, a2l=-92)
YTW_W = dict(YTW_Y, a1u=60, a1l=145, a2u=-60, a2l=-145)
anim("PRONE_YTW", 4500, [(0.0, YTW_Y), (0.28, YTW_Y), (0.38, YTW_T), (0.62, YTW_T), (0.72, YTW_W), (0.92, YTW_W), (1.0, YTW_Y)],
     view="TOP", ground=False)

HK_A = P(lift=0.02, a1u=-45, a1l=40, a2u=60, a2l=130, l1u=92, l1l=-10, l2u=-2, l2l=-6)
HK_B = P(lift=0.02, a2u=-45, a2l=40, a1u=60, a1l=130, l2u=92, l2l=-10, l1u=-2, l1l=-6)
anim("HIGH_KNEES", 640, [(0.0, HK_A), (0.5, HK_B), (1.0, HK_A)])

# ---- Cooldown
CHILD = P(t=78, h=25, a1u=86, a1l=88, a2u=84, a2l=86, l1u=58, l1l=-90, l2u=56, l2l=-90)
anim("CHILDS_POSE_REACH", 5000, [
    (0.0, CHILD), (0.5, dict(CHILD, t=82, a1u=96, a1l=98, a2u=92, a2l=94)), (1.0, CHILD)])

FIG4 = P(t=-90, h=0, a1u=125, a1l=165, a2u=120, a2l=160, l1u=128, l1l=40, l2u=150, l2l=70)
anim("FIGURE_FOUR", 4000, [(0.0, FIG4), (0.5, dict(FIG4, l1u=140, l2u=165, l2l=80, a1u=140, a2u=135)), (1.0, FIG4)])

OB_BASE = dict(t=-90, h=0, sp=0.0, a2u=2, a2l=2, l1u=0, l1l=90, l2u=4, l2l=94)
anim("OPEN_BOOK", 5000, [
    (0.0, P(**OB_BASE, a1u=4, a1l=4)), (0.45, P(**OB_BASE, a1u=-178, a1l=-178)),
    (0.6, P(**OB_BASE, a1u=-178, a1l=-178)), (1.0, P(**OB_BASE, a1u=4, a1l=4))], view="TOP", ground=False)

SEATED = P(t=180, h=0, a1u=20, a1l=80, a2u=18, a2l=78, l1u=90, l1l=96, l2u=90, l2l=94)
anim("BOX_BREATHING", 16000, [(0.0, SEATED), (0.25, dict(SEATED, t=178)), (0.5, dict(SEATED, t=178)),
                              (0.75, SEATED), (1.0, SEATED)])

# --------------------------------------------------------------------------


def ease(e, u):
    if e == "LINEAR":
        return u
    return u * u * (3 - 2 * u)


def sample(a, frac):
    keys = a["keys"]
    for i in range(len(keys) - 1):
        t0, p0 = keys[i]
        t1, p1 = keys[i + 1]
        if t0 <= frac <= t1:
            u = 0 if t1 == t0 else (frac - t0) / (t1 - t0)
            u = ease(a["ease"], u)
            return {k: p0[k] + (p1[k] - p0[k]) * u for k in PARAMS}
    return dict(keys[-1][1])


def key_joint(a):
    """Joint (excluding head and centers) that travels the farthest over one loop."""
    best, bi = -1, 4
    prev = None
    dist = [0.0] * 16
    for i in range(121):
        pts = fk(sample(a, i / 120), a["ground"])
        if prev:
            for j in range(16):
                dist[j] += math.dist(pts[j], prev[j])
        prev = pts
    for j in [3, 4, 6, 7, 9, 10, 12, 13, 14]:
        if dist[j] > best:
            best, bi = dist[j], j
    return bi


def render_sheet(path):
    from PIL import Image, ImageDraw
    names = list(A.keys())
    cols, frames = 4, 5
    cw, ch = 150, 150
    W = cols * frames * cw // 2
    rows = math.ceil(len(names) / 2)
    img = Image.new("RGB", (2 * frames * cw, rows * (ch + 18)), (8, 8, 8))
    dr = ImageDraw.Draw(img)
    for n, name in enumerate(names):
        a = A[name]
        r, c = n // 2, n % 2
        ox0, oy0 = c * frames * cw, r * (ch + 18)
        dr.text((ox0 + 4, oy0 + 2), name, fill=(229, 57, 53))
        for f in range(frames):
            frac = f / (frames - 1) if frames > 1 else 0
            pts = fk(sample(a, frac), a["ground"])
            ox, oy = ox0 + f * cw + cw / 2, oy0 + 18 + ch * 0.85
            s = ch * 0.75
            X = lambda q: (ox + q[0] * s, oy + q[1] * s)
            dr.line([(ox0 + f * cw + 5, oy), (ox0 + f * cw + cw - 5, oy)], fill=(102, 20, 20))
            segs_far = [(5, 6), (6, 7), (11, 12), (12, 13)]
            segs = [(15, 14), (15, 1), (2, 3), (3, 4), (8, 9), (9, 10)]
            for s0, s1 in segs_far:
                dr.line([X(pts[s0]), X(pts[s1])], fill=(120, 120, 120), width=3)
            if a["view"] != "SIDE":
                dr.line([X(pts[2]), X(pts[5])], fill=(245, 245, 245), width=3)
                dr.line([X(pts[8]), X(pts[11])], fill=(245, 245, 245), width=3)
            for s0, s1 in segs:
                dr.line([X(pts[s0]), X(pts[s1])], fill=(245, 245, 245), width=3)
            hx, hy = X(pts[0])
            rr = HEAD_R * s
            dr.ellipse([hx - rr, hy - rr, hx + rr, hy + rr], outline=(245, 245, 245), width=2)
    img.save(path)


def fmt(v):
    s = ("%.2f" % v).rstrip("0").rstrip(".")
    if s == "-0":
        s = "0"
    return s + "f"


def emit_kotlin(path):
    out = []
    out.append("// GENERATED by tools/gen_poses.py. Do not edit by hand; edit the generator and re-run it.")
    out.append("package com.spartan30.anim")
    out.append("")
    out.append("@Suppress(\"LargeClass\", \"MagicNumber\")")
    out.append("object AnimationLibrary {")
    out.append("    private fun k(t: Float, vararg p: Float) = Keyframe(t, p)")
    out.append("")
    out.append("    val all: Map<AnimKind, AnimSpec> = mapOf(")
    for name, a in A.items():
        out.append(f"        AnimKind.{name} to AnimSpec(")
        out.append(f"            periodMs = {a['period']},")
        out.append(f"            view = FigureView.{a['view']},")
        out.append(f"            grounded = {'true' if a['ground'] else 'false'},")
        out.append(f"            prop = Prop.{a['prop']},")
        out.append(f"            easing = Easing.{a['ease']},")
        out.append(f"            keyJoint = {key_joint(a)},")
        out.append("            keys = listOf(")
        for t, p in a["keys"]:
            vals = ", ".join(fmt(p[k]) for k in PARAMS)
            out.append(f"                k({fmt(t)}, {vals}),")
        out.append("            ),")
        out.append("        ),")
    out.append("    )")
    out.append("}")
    out.append("")
    with open(path, "w") as f:
        f.write("\n".join(out))


def emit_js(path):
    """Same keyframes for the iPhone web app (web/app)."""
    def num(v):
        s = ("%.2f" % v).rstrip("0").rstrip(".")
        return "0" if s == "-0" else s

    out = ["// GENERATED by tools/gen_poses.py. Do not edit by hand; edit the generator and re-run it.",
           "// keys: [t, x, lift, spread, torso, head, arm1 upper/lower, arm2 u/l, leg1 u/l, leg2 u/l]",
           "export const ANIMATIONS = {"]
    for name, a in A.items():
        out.append(f"  {name}: {{")
        out.append(f"    periodMs: {a['period']}, view: '{a['view']}', grounded: {'true' if a['ground'] else 'false'}, "
                   f"prop: '{a['prop']}', easing: '{a['ease']}', keyJoint: {key_joint(a)},")
        out.append("    keys: [")
        for t, p in a["keys"]:
            out.append(f"      [{num(t)}, {', '.join(num(p[k]) for k in PARAMS)}],")
        out.append("    ],")
        out.append("  },")
    out.append("};")
    out.append("")
    with open(path, "w") as f:
        f.write("\n".join(out))


if __name__ == "__main__":
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    if "--sheet" in sys.argv:
        render_sheet(sys.argv[sys.argv.index("--sheet") + 1])
    emit_kotlin(os.path.join(root, "app/src/main/java/com/spartan30/anim/AnimationLibrary.kt"))
    emit_js(os.path.join(root, "web/app/js/animations.js"))
    print("AnimKind entries:", ", ".join(A.keys()))
