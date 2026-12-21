#!/usr/bin/env python3
"""Checks the strength score v4 formula before it is ported to Kotlin.

    python3 tools/strength_score_v4_model.py

Asserts that the standing curve is continuous and lands on 1..5 at each floor, then prints the
calibration, the sex-parity sessions and the exploit cases quoted in docs/STRENGTH_SCORE_V4.md.
Floors are Strength Level's "Entire Community" tables (read 2026-12-22). Once StrengthIndex carries
v4 and its unit tests pin these figures, this script can be deleted.
"""
import math

FLOORS = {  # 1RM / bodyweight
    ("bench", "M"): [0.5, 1.0, 1.25, 1.5, 2.0], ("bench", "F"): [0.3, 0.5, 0.75, 1.1, 1.45],
    ("squat", "M"): [0.75, 1.25, 1.75, 2.25, 2.75], ("squat", "F"): [0.5, 0.75, 1.25, 1.75, 2.25],
    ("dead", "M"): [1.0, 1.5, 2.0, 2.5, 3.25], ("dead", "F"): [0.75, 1.0, 1.5, 2.0, 2.5],
    ("ohp", "M"): [0.35, 0.55, 0.8, 1.05, 1.35], ("ohp", "F"): [0.2, 0.35, 0.5, 0.7, 0.95],
    ("row", "M"): [0.5, 0.75, 1.0, 1.5, 1.75], ("row", "F"): [0.3, 0.45, 0.7, 0.95, 1.25],
    ("pull", "M"): [0.95, 1.2, 1.4, 1.7, 1.95], ("pull", "F"): [0.75, 0.95, 1.15, 1.4, 1.65],
    ("dip", "M"): [1.05, 1.3, 1.65, 2.0, 2.4], ("dip", "F"): [0.75, 1.0, 1.3, 1.6, 1.95],
    ("curl", "M"): [0.1, 0.15, 0.3, 0.4, 0.55], ("curl", "F"): [0.05, 0.1, 0.2, 0.3, 0.4],
}
REPS = {  # bodyweight rep standards; Strength Level's "< 1" is None
    ("pushup", "M"): [5, 19, 39, 62, 87], ("pushup", "F"): [None, 7, 18, 31, 47],
    ("pullreps", "M"): [None, 7, 13, 21, 30], ("pullreps", "F"): [None, None, 6, 12, 19],
    ("dipreps", "M"): [3, 10, 20, 31, 43], ("dipreps", "F"): [None, 1, 9, 18, 29],
    ("invrow", "M"): [None, 8, 19, 32, 46], ("invrow", "F"): [None, 6, 12, 21, 29],
    ("hspu", "M"): [None, 2, 10, 21, 33], ("hspu", "F"): [None, 1, 9, 17, 27],
    ("muscleup", "M"): [None, 1, 7, 11, 17], ("muscleup", "F"): [None, None, 4, 9, 13],
    ("bwsquat", "M"): [2, 23, 54, 92, 138], ("bwsquat", "F"): [None, 12, 38, 72, 114],
    ("pistol", "M"): [None, 4, 12, 23, 35], ("pistol", "F"): [None, 2, 9, 15, 24],
    ("lunge", "M"): [None, 13, 36, 63, 96], ("lunge", "F"): [None, 9, 27, 49, 75],
    ("glutebridge", "M"): [None, 13, 38, 70, 107], ("glutebridge", "F"): [None, 10, 32, 60, 91],
    ("situp", "M"): [5, 25, 54, 90, 133], ("situp", "F"): [None, 15, 41, 76, 117],
    ("crunch", "M"): [1, 22, 50, 85, 126], ("crunch", "F"): [None, 14, 41, 75, 116],
    ("hlr", "M"): [None, 8, 17, 28, 39], ("hlr", "F"): [None, 6, 14, 23, 33],
    ("plank_s", "M"): [11, 38, 75, 118, 166], ("plank_s", "F"): [13, 33, 62, 95, 131],
}
# Tree skills whose own table anchors their prerequisite chain: (table, tier, claim target).
ANCHORS = {
    "Australian Pull-up": ("invrow", 2, 12), "Pull-up": ("pullreps", 3, 8),
    "Push-up": ("pushup", 2, 20), "Parallel Bar Dip": ("dipreps", 3, 10),
    "Wall HSPU": ("hspu", 4, 5), "Muscle-up": ("muscleup", 3, 3),
    "Bodyweight Squat": ("bwsquat", 1, 25), "Pistol Squat": ("pistol", 3, 8),
    "Hanging Leg Raise": ("hlr", 2, 10),
}
LOAD_FOR = {"pullreps": "pull", "dipreps": "dip"}  # unloaded sets take the higher of load and rep tables
LEVEL_CAP = 6.0
VOLUME_CAP = 12
FULL_SETS = 5


def level(p, floors):
    """Continuous standing: linear to the first floor, log-interpolated between floors, capped."""
    real = [f for f in floors if f is not None]
    met = len(floors) - len(real)  # floors marked "< 1" are met by any rep
    if p <= 0:
        return 0.0
    if p < real[0]:
        return met + p / real[0]
    for i in range(len(real) - 1):
        if p < real[i + 1]:
            return met + 1 + i + math.log(p / real[i]) / math.log(real[i + 1] / real[i])
    growth = real[-1] / real[-2]
    return min(LEVEL_CAP, met + len(real) + math.log(p / real[-1]) / math.log(growth))


def e1rm(load, reps):
    return load * (1 + min(reps, 12) / 30)


def taper(units):
    return units if units <= 10 else 10 + (units - 10) / 3


def set_points(units, standing, k):
    return k * min(taper(units), VOLUME_CAP) * standing


def movement_points(sets):
    """One movement in one session: the best FULL_SETS sets in full, the rest at a third."""
    best = sorted(sets, reverse=True)
    return sum(best[:FULL_SETS]) + sum(best[FULL_SETS:]) / 3


for key, fl in FLOORS.items():
    for i, f in enumerate(fl):
        below, above = level(f * 0.999999, fl), level(f * 1.000001, fl)
        assert abs(below - above) < 1e-3 and abs(below - (i + 1)) < 1e-3, (key, i, below, above)
for key, fl in REPS.items():
    for f in (f for f in fl if f is not None):
        assert abs(level(f * 0.999999, fl) - level(f * 1.000001, fl)) < 1e-3, key
print("level(): continuous, exactly 1..5 at each floor")


def reference(standing):
    """5 movements x 3 sets x 8 reps, every set at the given standing."""
    return 5 * 3 * min(taper(8), VOLUME_CAP) * standing


K = 1000 / reference(3)
print(f"K = {K:.3f} (Intermediate reference session = 1000)")
for s, name in enumerate(["Beginner", "Novice", "Intermediate", "Advanced", "Elite"], 1):
    print(f"  {name:12s} {reference(s) * K:6.0f}")


def gym(sex, bw, standing):
    total = 0
    for lift in ["squat", "bench", "dead", "ohp", "row"]:
        fl = FLOORS[(lift, sex)]
        load = fl[standing - 1] * bw / (1 + 8 / 30)
        total += movement_points([set_points(8, level(e1rm(load, 8) / bw, fl), K)] * 3)
    return round(total)


for s in range(1, 6):
    print(f"gym session at standing {s}: M 80 kg {gym('M', 80, s)}, F 60 kg {gym('F', 60, s)}")

bw = 80
bar = level(e1rm(20, 10) / bw, FLOORS[("bench", "M")])
print(f"empty-bar bench 3x10: standing {bar:.2f}, {3 * set_points(10, bar, K):.0f} points")
print(f"unloaded curl: standing {level(0, FLOORS[('curl', 'M')]):.2f}")
print(f"1000 kg bench typo: standing {level(e1rm(1000, 1) / bw, FLOORS[('bench', 'M')]):.2f}")
wall = level(10 * 0.15 / 0.65, REPS[("pushup", "M")])  # BodyShare: wall push-up 0.15, push-up 0.65
print(f"wall push-up x10: standing {wall:.2f}, {set_points(10, wall, K):.0f} points")
pu = level(20, REPS[("pushup", "M")])
print(f"push-up 3x20: standing {pu:.2f}, {3 * set_points(20, pu, K):.0f} points")
pu65 = level(65, REPS[("pushup", "M")])
print(f"push-up 1x65: standing {pu65:.2f}, {set_points(65, pu65, K):.0f} points")
print(f"30 sets of 20 push-ups: {movement_points([set_points(20, pu, K)] * 30):.0f} points "
      f"(without the set taper {30 * set_points(20, pu, K):.0f})")

for sex, w, reps_list in (("M", 80, [1, 5, 8, 13, 20, 30]), ("F", 60, [1, 3, 6, 12, 19])):
    for reps in reps_list:
        by_load = level(e1rm(w, reps) / w, FLOORS[("pull", sex)])
        by_reps = level(reps, REPS[("pullreps", sex)])
        print(f"pull-up x{reps:2d} {sex}: load table {by_load:.2f}, rep table {by_reps:.2f}")



def table_level(table, reps, sex, bw):
    by_reps = level(reps, REPS[(table, sex)])
    if table in LOAD_FOR:
        return max(by_reps, level(e1rm(bw, reps) / bw, FLOORS[(LOAD_FOR[table], sex)]))
    return by_reps


print("chain anchor offsets (level at claim target minus tier):")
for skill, (table, tier, target) in ANCHORS.items():
    m = table_level(table, target, "M", 80) - tier
    f = table_level(table, target, "F", 60) - tier
    print(f"  {skill:20s} M {m:+.2f}  F {f:+.2f}")

GROUPS = {
    "upper": ["pushup", "pullreps", "dipreps", "invrow", "hspu", "muscleup"],
    "legs": ["bwsquat", "pistol", "lunge", "glutebridge"],
    "core": ["situp", "crunch", "hlr", "plank_s"],
}
print("female/male ratio, Intermediate to Elite, for chains with no anchor:")
for group, tables in GROUPS.items():
    ratios = [REPS[(t, "F")][i] / REPS[(t, "M")][i] for t in tables for i in (2, 3, 4)]
    print(f"  {group:5s} {sum(ratios) / len(ratios):.2f}")
