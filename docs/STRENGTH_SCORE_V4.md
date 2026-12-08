# Strength score v4 (proposal)

Status: proposal, not implemented. Replaces the `StrengthIndex` formula (`SCORING_VERSION` 3).
Prototype: the figures below come from a Python model, not from the app.

## Goals

1. The same standing earns the same points, whatever the sex, bodyweight or movement type.
2. Calisthenics and gym work sit on one scale.
3. Cheap work cannot farm points: bodyweight padding on loaded lifts, easy variants scored as hard ones, junk volume.
4. Scores stay in the range lifters already see (a hard session is about 1,000).
5. Local only: the standards ship in the app, with no account or server.

## Why v3 falls short

- Every non-assisted set is scored on `bodyweight + marked load`, so an empty-bar bench pays like a push-up and a 10 kg curl pays only about 12% over an unloaded one.
- `BodyShare` is ignored, so a wall push-up (about 15% of bodyweight) scores as a full push-up.
- A flat female multiplier (1.54 upper, 1.29 lower) is applied to the session total only, and ignores that the gap differs per lift. It leaves women about 10-18% ahead at equal standing.
- A tier weight (`sqrt(2^(tier-1))`) is applied on top of load, so difficulty is paid twice.

## Algorithm

For each completed set:

```
standing  = level(performance, standard[sex][movement])
points    = K × min(taper(units), VOLUME_CAP) × standing
session   = round(Σ points × sexAllowance(sex))
```

### 1. Performance

- **Load movements** (barbell, dumbbell, machine, cable, weighted pull-up and dip):
  `performance = e1RM(moved) / bodyweight`, where
  `moved = bodyShare × bodyweight (only when the body is lifted) + marked load × loadFactor`.
  `e1RM = moved × (1 + min(reps, 12) / 30)` (Epley, capped at 12 reps as in `ProgramRules.e1rm`).
  - Pull-ups and dips lift the body, so `bodyShare` is 1.0 (`BodyShare` already defines the share for the other movements).
  - Bar, machine and isolation lifts use the marked load only (no bodyweight added).
  - Assisted machines subtract the assistance from bodyweight (unchanged).
- **Rep movements** (push-up, bodyweight squat, inverted row and similar, where no useful added load exists):
  `performance = reps`. With added load: `reps × (1 + added / (bodyShare × bodyweight))`.
- **Holds:** seconds through the existing 5 s per rep-equivalent, then scored as rep movements.

### 2. Standing (the standard)

`standard[sex][movement]` is five floors, Beginner to Elite (the existing `LiftBoards` floors for the six tiered lifts; extend by movement pattern for the rest).

`level` is continuous, so progress inside a tier still pays:

- below the first floor: `performance / floor[0]` (0 to 1, linear)
- between floors `i` and `i+1`: `1 + i + ln(p / floor[i]) / ln(floor[i+1] / floor[i])`
- above the top floor: continue the last growth ratio

Sex enters only here, through the standard. There is no multiplier on the points, so the same standing scores the same for everyone.

### 3. Volume

`taper(units)` is the existing taper (full value to 10, then one third). `VOLUME_CAP = 12` units per set: the e1RM cap and rep standards already credit high reps, so extra volume should not double-count them (a 65-rep push-up set earned a level of 5 and about 28 volume units in the first prototype).

### 4. Sex allowance

`sexAllowance(FEMALE) = 1.05`, `sexAllowance(MALE) = 1.0`.

A small, explicit, tunable adjustment for the lower absolute strength women have at equal training effort (the standards already compare relative to bodyweight). It is deliberately modest so it cannot swamp the standard-based fairness. It applies to the session total only, like `sexFactor` does today, so personal records and per-set figures stay raw.

### 5. Constants

| Name | Value | Note |
|---|---|---|
| `K` | 3.2 | calibrated so an Intermediate gym session is about 700 and Elite about 1,150 |
| `VOLUME_CAP` | 12 | per set |
| `FEMALE_ALLOWANCE` | 1.05 | tunable |
| `SCORING_VERSION` | 4 | triggers one rescore of stored sessions |

## Prototype results

Sessions built at the same standing (M 80 kg, F 60 kg), without the sex allowance:

| Session | Old M | Old F | New M | New F |
|---|---:|---:|---:|---:|
| Gym, Novice | 762 | 853 | 345 | 343 |
| Gym, Intermediate | 1002 | 1099 | 692 | 693 |
| Gym, Advanced | 1144 | 1301 | 922 | 923 |
| Gym, Elite | 1342 | 1503 | 1152 | 1153 |
| Calisthenics, Novice | 570 | 672 | 457 | 549 |
| Calisthenics, Intermediate | 789 | 900 | 803 | 847 |
| Calisthenics, Advanced | 984 | 1096 | 1073 | 1074 |
| Calisthenics, Elite | 1211 | 1356 | 1344 | 1342 |

With the 1.05 allowance, women's totals rise 5% on top of these.

Exploit checks (M 80 kg): empty-bar bench 3×10 drops from 225 to 64, an unloaded curl from 136 to 0, a wall push-up set from 170 to about 17; a push-up 3×20 rises from 240 to 278.

## Open items

- **Push-up rep standards are estimates** (M 5/15/30/45/65, F 2/8/18/30/45). They need a source before shipping.
- **Standards for movements beyond the six tiered lifts** (curls, rows, lunges, skill-tree rungs, holds) need a table or a pattern fallback. The prototype's curl floors are a guess.
- **Women's calisthenics at Novice** score about 20% above men's, because the female pull-up floor (0.75) sits below plain bodyweight.
- **Rescoring** restates history, so leaderboard totals shift once when `SCORING_VERSION` changes.
- **Tests** need to cover standing parity across sexes, the exploit checks, and migration.
