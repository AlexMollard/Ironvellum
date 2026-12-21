# Strength score v4 (plan)

Status: plan, not implemented. Replaces the `StrengthIndex` formula (`SCORING_VERSION` 3).
Revised 2026-12-22 after an audit against the code. The figures come from
[`tools/strength_score_v4_model.py`](../tools/strength_score_v4_model.py), not from the app.

## Goals

1. The same standing earns the same points, whatever the sex, bodyweight or movement.
2. Calisthenics and gym work sit on one scale.
3. Cheap work cannot farm points: bodyweight padding on loaded lifts, easy variants scored as hard ones, junk volume.
4. Scores stay in the range lifters already see: an Intermediate session is about 1,000, as under v3.
5. Local only: the standards ship in the app, with no account or server. The hosted board is opt-in and must
   show the change honestly.

## Why v3 falls short

- Every non-assisted set is scored on `bodyweight + marked load`, so an empty-bar bench pays like a push-up and a
  10 kg curl pays only about 12% more than an unloaded one.
- `BodyShare` is ignored, so a wall push-up (about 15% of bodyweight) scores as a full push-up.
- A flat female multiplier (1.54 upper, 1.29 lower) is applied to the session total only. It ignores that the gap
  differs per lift, and leaves women about 10 to 18% ahead at equal standing.
- A tier weight (`sqrt(2^(tier-1))`) is applied on top of load, so difficulty is paid twice.
- Modifiers are ignored, so a band-assisted pull-up logged as a pull-up scores as a strict one.

## Algorithm

```
standing = level(performance, standard[sex][movement])            0..6
setPts   = K × min(taper(units), VOLUME_CAP) × standing
movePts  = best FULL_SETS setPts in full + the rest × 1/3          per movement, per session
session  = round(Σ movePts)
```

There is no sex multiplier anywhere. Sex enters only through the standard, so the same standing pays the same.

### 1. The standard for each movement

Every scored movement resolves to one standard, first match wins:

1. **A published table.** Strength Level's "Entire Community" standards, Beginner to Elite, male and female, read
   2026-12-22 (tables below). The six tiered `LiftBoards` lifts already use them; one `Standards` object holds
   all of them, and `LiftBoards` reads its floors from there so the board and the score cannot disagree.
2. **A skill-tree movement.** The tree already orders difficulty (tier I to V) and states a claim standard for each
   skill (`SkillDef.standard`, parsed to `target` reps or seconds). See section 3.
3. **A pattern fallback** for gym movements with no table: the reference table for its `MovementPattern` (and
   implement), see section 4.
4. **A bodyweight movement with no tree entry.** When its pattern has a rep table (HORIZONTAL_PUSH: push-up,
   VERTICAL_PULL: pull-up), it scores on that table as equivalent reps:
   `reps × bodyShare(movement) / bodyShare(anchor)`. A wall push-up (share 0.15) needs about four reps for one
   push-up (0.65). Otherwise (inverted row, plank, a custom bodyweight movement) it takes its tier from
   `MovementDifficulty.tier` and scores as in section 3, with a default target of 10 reps or 30 s. Without the
   share conversion, 3 × 10 wall push-ups would outscore 3 × 5 real ones.

Unknown movements already fall back to `DEFAULT_TIER`, so nobody can mint points by inventing a name.

#### Load tables (1RM / bodyweight)

| Movement | Male B / N / I / A / E | Female B / N / I / A / E |
|---|---|---|
| Back squat | 0.75 / 1.25 / 1.75 / 2.25 / 2.75 | 0.5 / 0.75 / 1.25 / 1.75 / 2.25 |
| Bench press | 0.5 / 1.0 / 1.25 / 1.5 / 2.0 | 0.3 / 0.5 / 0.75 / 1.1 / 1.45 |
| Deadlift | 1.0 / 1.5 / 2.0 / 2.5 / 3.25 | 0.75 / 1.0 / 1.5 / 2.0 / 2.5 |
| Overhead press | 0.35 / 0.55 / 0.8 / 1.05 / 1.35 | 0.2 / 0.35 / 0.5 / 0.7 / 0.95 |
| Pull-up, total load | 0.95 / 1.2 / 1.4 / 1.7 / 1.95 | 0.75 / 0.95 / 1.15 / 1.4 / 1.65 |
| Dip, total load | 1.05 / 1.3 / 1.65 / 2.0 / 2.4 | 0.75 / 1.0 / 1.3 / 1.6 / 1.95 |
| Bent-over row | 0.5 / 0.75 / 1.0 / 1.5 / 1.75 | 0.3 / 0.45 / 0.7 / 0.95 / 1.25 |
| Lat pulldown | 0.5 / 0.75 / 1.0 / 1.5 / 1.75 | 0.35 / 0.5 / 0.75 / 0.95 / 1.25 |
| Seated cable row | 0.5 / 0.75 / 1.0 / 1.5 / 1.75 | 0.35 / 0.5 / 0.75 / 1.0 / 1.3 |
| Barbell curl | 0.25 / 0.4 / 0.6 / 0.8 / 1.05 | 0.1 / 0.25 / 0.4 / 0.55 / 0.75 |
| Dumbbell curl\* | 0.1 / 0.15 / 0.3 / 0.4 / 0.55 | 0.05 / 0.1 / 0.2 / 0.3 / 0.4 |
| Dumbbell bench press\* | 0.2 / 0.35 / 0.5 / 0.7 / 0.9 | 0.1 / 0.2 / 0.3 / 0.45 / 0.6 |
| Dumbbell shoulder press\* | 0.15 / 0.25 / 0.4 / 0.55 / 0.7 | 0.1 / 0.15 / 0.25 / 0.35 / 0.45 |
| Dumbbell lateral raise\* | 0.05 / 0.1 / 0.2 / 0.3 / 0.45 | 0.05 / 0.1 / 0.15 / 0.2 / 0.3 |
| Dumbbell lunge\* | 0.1 / 0.2 / 0.4 / 0.6 / 0.8 | 0.1 / 0.2 / 0.3 / 0.45 / 0.65 |
| Romanian deadlift | 0.75 / 1.0 / 1.5 / 2.0 / 2.75 | 0.5 / 0.75 / 1.0 / 1.5 / 2.0 |
| Hip thrust | 0.5 / 1.25 / 1.75 / 2.75 / 3.75 | 0.5 / 1.0 / 1.75 / 2.5 / 3.25 |
| Sled leg press | 1.25 / 2.0 / 2.75 / 4.0 / 5.25 | 0.75 / 1.5 / 2.25 / 3.25 / 4.5 |
| Leg extension | 0.5 / 1.0 / 1.25 / 1.75 / 2.5 | 0.25 / 0.5 / 1.0 / 1.25 / 1.75 |
| Tricep pushdown | 0.25 / 0.45 / 0.7 / 1.05 / 1.4 | 0.15 / 0.25 / 0.45 / 0.7 / 0.95 |

\* Per dumbbell, which is how the app logs the movements in `GearRequirements.eachHand`.

Sources: `strengthlevel.com/strength-standards/<lift>`. Squat to dip are the existing `LiftBoards` floors (read
2026-09-30). The others are new: the pages are in pounds but the ratios do not depend on the unit, and their data
cutoff is March 2026. Machine and cable tables are in **marked** kilos, so their own table never applies
`loadFactor` (see section 4).

#### Rep tables (bodyweight reps in one set)

| Movement | Male B / N / I / A / E | Female B / N / I / A / E |
|---|---|---|
| Push-up | 5 / 19 / 39 / 62 / 87 | <1 / 7 / 18 / 31 / 47 |
| Pull-up and chin-up | <1 / 7 / 13 / 21 / 30 | <1 / <1 / 6 / 12 / 19 |
| Dip | 3 / 10 / 20 / 31 / 43 | <1 / 1 / 9 / 18 / 29 |

A `<1` floor counts as met by any completed rep. Chin-ups share the pull-up table (Strength Level's chin-up table
is within one rep of it), as `LiftBoards` already maps them together.

### 2. Performance and standing

- **Load movements** (barbell, dumbbell, machine, cable, weighted or assisted pull-ups and dips):
  `performance = e1RM(moved) / bodyweight`, with `moved = bodyShare × bodyweight (only when the body is lifted) +
  marked load`, and `e1RM = moved × (1 + min(reps, 12) / 30)` (`ProgramRules.e1rm`). Assisted machines subtract the
  assistance from bodyweight, as today.
- **Pull-ups, chin-ups and dips with no added load** take the higher of the load table and the rep table. The two
  agree to within 0.3 of a level up to 12 reps. Past that, the load table stalls at the Epley cap, and the rep
  table keeps paying (a male 20-rep set is 3.0 by load and 3.9 by reps).
- **Rep movements** (push-ups and the tree): `performance = reps`. With added load,
  `reps × (1 + added / (bodyShare × bodyweight))`.
- **Holds** use seconds against a seconds target (section 3). Volume still converts at 5 s per rep-equivalent.
- **Modifiers** (`MovementDifficulty.modifierFactor`): rep movements multiply performance by the factor, so
  `assisted` (0.75), `incline` (0.85) and `archer` (1.35) all count. Load movements apply only factors below 1, so
  `paused` or `tempo` cannot inflate an e1RM. `StrengthIndex.Effort` gains the set's modifiers.

`level` is continuous, so progress inside a tier still pays:

- below the first floor: `performance / floor[0]`, linear from 0 to 1
- between floors `i` and `i+1`: `1 + i + ln(p / floor[i]) / ln(floor[i+1] / floor[i])`
- above the top floor: continue the last growth ratio, **capped at 6**, so a typo (a 1000 kg bench) pays at most
  one level beyond Elite

The model asserts that the curve is continuous and exactly 1 to 5 at the floors.

### 3. Skill-tree movements

The tree gives each skill a tier and a claim standard (`target` reps or seconds). Clearing the standard puts you at
the tier's level, corrected by what the published tables say about that line:

```
atStandard = tier + lineOffset[line][sex]
standing   = clamp(atStandard + ln(p / target) / ln(STEP), 0, atStandard + 1)
```

- `STEP = 1.6`: the median ratio between neighbouring floors in the three rep tables.
- **The ceiling at `atStandard + 1`** means doing a tier-II movement for 200 reps cannot reach Elite: past one
  level beyond its standard, the lifter belongs on the next rung. Easy movements drop to 0 quickly: one wall
  push-up against a 20-rep standard is 0.
- **`lineOffset`** is computed in code from the line's table-backed anchors: the anchor's table level at its own
  claim target, minus its tier, averaged over the line's anchors. Nobody types it in. With today's tables:
  - Pull line (anchor Pull-up, tier III, 8 reps): male −0.65, female +0.49.
  - Push line (anchors Push-up, tier II, 20 reps: +0.07, and Parallel Bar Dip, tier III, 10 reps: −0.89): male
    −0.41.
  - Lines with no anchor (Legs, Core, Handstand, Lever, Planche, Rings, Movement, Mobility): offset 0 for men.
    For women the target is scaled by `FEMALE_REP_RATIO = 0.54`, the mean female/male ratio of the three rep
    tables from Intermediate to Elite. That ratio comes from upper-body tables only, so it is the least certain
    number in this plan.
- The gym lines (Squat, Bench, Deadlift, Press) are load-priced (`MovementDifficulty.loadPricedTiers`) and score
  through their load tables, not here.

### 4. Pattern fallback for gym movements

A loaded movement with no table of its own uses its `MuscleMap` pattern's reference. A per-dumbbell movement
(`GearRequirements.eachHand`) uses the dumbbell reference where one exists:

| Pattern | Reference | Per-dumbbell reference |
|---|---|---|
| SQUAT | Back squat | Dumbbell lunge |
| HINGE | Romanian deadlift | Dumbbell lunge |
| LUNGE | Dumbbell lunge, compared to 2× floors for a barbell | Dumbbell lunge |
| HORIZONTAL_PUSH | Bench press | Dumbbell bench press |
| VERTICAL_PUSH | Overhead press | Dumbbell shoulder press |
| HORIZONTAL_PULL | Bent-over row | Bent-over row ÷ 2 |
| VERTICAL_PULL | Lat pulldown | Lat pulldown |
| ISOLATION | By muscle: biceps → curl, triceps → pushdown, shoulders → lateral raise, legs → leg extension | Same, per dumbbell |
| CORE | Section 3 rule (bodyweight) | — |

The implement converts through the existing transmission ratio:
`performance = marked × loadFactor(movement) / loadFactor(reference)`. A hack squat (sled, 0.70) is compared to the
back squat (free weight, 1.0), and a cable curl (stack, 0.85) to the dumbbell curl. Custom exercises already carry a
pattern and a machine flag (`CustomExercises.profileFor`, `loadFactor`), so they take the same route.

The fallback is a shortcut. Where a movement gets heavy use and the fallback misjudges it, add its own table.

### 5. Volume

- **Per set:** `taper(units)` (full value to 10, then a third), capped at `VOLUME_CAP = 12`. The e1RM cap and the
  rep tables already credit high reps, so extra volume must not count them twice.
- **Per movement, per session:** the best `FULL_SETS = 5` sets pay in full and the rest pay a third. Thirty sets of
  20 push-ups drop from 2,071 to 921 points: still real work, no longer a farm.

### 6. Constants

| Name | Value | Note |
|---|---|---|
| `K` | 2.778 | reference session (5 movements × 3 sets × 8 reps at Intermediate) = 1,000 |
| `VOLUME_CAP` | 12 | units per set |
| `FULL_SETS` | 5 | full-value sets per movement per session |
| `LEVEL_CAP` | 6 | one level beyond Elite |
| `STEP` | 1.6 | tree curve, levels per rep ratio |
| `FEMALE_REP_RATIO` | 0.54 | unanchored tree lines only |
| `SCORING_VERSION` | 4 | triggers one rescore of stored sessions |

The female allowance (1.05) from the first draft is **dropped**. The standards already compare each lifter with
lifters of the same sex, so a multiplier on top counts the difference twice and breaks goal 1.

## Model results

Points are linear in standing, so the reference session reads Beginner 333, Novice 667, Intermediate 1,000,
Advanced 1,333, Elite 1,667. Sessions built at the same standing (M 80 kg, F 60 kg) score the same, to the point,
at every level.

| Case (M 80 kg unless noted) | v3 | v4 |
|---|---:|---:|
| Empty-bar bench 3×10 | 225 | 56 |
| Unloaded curl | 136 | 0 |
| Wall push-up set of 10 | 170 | 13 |
| Push-up 3×20 | 240 | 207 |
| Push-up 1×65 | — | 138 (standing 4.1, volume capped) |
| 1000 kg bench typo | uncapped | standing 6 |
| 30 × 20 push-ups | — | 921 |

The v3 column is the first draft's prototype figures; the model does not recompute v3.

Compared with v3 (prototype figures), Novice and Beginner totals fall (762 → 667 at Novice), Intermediate holds,
and Advanced and Elite rise (1,342 → 1,667 at Elite).

## Migration and rollout

1. **Server first** (hosted SQL file and `supabase/migrations`, self-host notes). The lifetime total cannot be
   restated today: `push_aggregates` merges `lifetime_strength` with `greatest()`, so a rescore that lowers someone's
   total never reaches the board. Add `profiles.scoring_version` (default 3) and a `p_scoring_version` argument:
   - a higher version replaces `lifetime_strength` and stores the version;
   - the same version keeps the `greatest()` rule;
   - a lower version (an old build) leaves `lifetime_strength` alone.
   Expose `scoring_version` on the `leaderboard` view (appended last), and let the app rank only rows on its own
   version, marking the rest as "older scoring" until they update. Old clients keep working against the new
   function through the argument's default.
2. **Client.** Bump `SCORING_VERSION` to 4. The existing `repairStrengthScores` restates every completed session
   once. Rescored sessions re-push by themselves, because `strengthScore` is part of `CloudSync.pushFingerprint`.
   Send `p_scoring_version` only when `Cloud.schemaVersion` shows the new function exists.
3. **Titles.** Unlocks are stored (`TitleUnlockEntity`), so nobody loses a title. Thresholds stay where they are,
   because the calibration keeps an Intermediate session at about 1,000.
4. **XP is untouched.** It keeps the tier (`MovementDifficulty.intensity`). `strengthWeight` loses its only caller
   and is deleted.

## Decisions taken in this revision

- **Bodyweight stays required.** A session without a weigh-in stays unscored and is repaired by the existing
  weigh-in path. Rep-only sessions could score without it, but a second repair path is not worth that.
- **Unset sex scores on the male tables**, as `profileSex()` already defaults. The profile screen should say so.
- **Per-set scores and records** now depend on sex through the standard. They still compare a lifter only with
  their own past, so no ordering changes.
- **Women at the bottom of the pull-up table** score higher for one rep than men do (2.4 against 1.4), because
  Strength Level puts the female Novice floor below one rep. That is the source's definition of equal standing, and
  it replaces the first draft's unexplained +20% at Novice.

## Open items

- **Changing sex in the profile** does not rescore history today. Under v4 sex shapes every set, so a change should
  trigger the same rescore a version bump does. Check the profile save path.
- **`FEMALE_REP_RATIO` for legs, core and holds** has no lower-body or hold source. It needs one before the hosted
  board is advertised.
- **Push-line offsets disagree:** the push-up anchor says +0.07 and the dip anchor −0.89. The average is used, so
  expect about ±0.5 of a level on that line until the tree tiers are re-checked against the tables.
- **The one-arm dumbbell row** compares per hand with half the bent-over row. That is a guess; Strength Level has
  a dumbbell row table to read next.

## Tests

- Parity: sessions at the same standing score the same for both sexes and at several bodyweights.
- Each exploit case above, pinned as a figure.
- `level` continuity and the cap; the tree ceiling; modifiers (an assisted pull-up below a strict one).
- The set taper per movement per session.
- Migration: v3 data rescores once to v4, the version stamp moves, a missing weigh-in keeps the upgrade pending.
- Server assertions (`tools/gate.py --backend`): a higher version restates the total, a lower one is ignored, and
  the same version keeps `greatest()`.
