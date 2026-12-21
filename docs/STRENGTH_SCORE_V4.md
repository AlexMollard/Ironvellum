# Strength score v4 (plan)

Status: implemented 2026-12-22 (`Standards`, `StrengthIndex`, `SCORING_VERSION` 4; server schema 40). Replaces
the v3 formula. The figures come from [`tools/strength_score_v4_model.py`](../tools/strength_score_v4_model.py),
and `StrengthIndexTest` pins the app to them.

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
   VERTICAL_PULL: pull-up, HORIZONTAL_PULL: inverted row, LUNGE: lunge, CORE holds: plank), it scores on that table
   as equivalent reps or seconds:
   `reps × bodyShare(movement) / bodyShare(anchor)`. A wall push-up (share 0.15) needs about four reps for one
   push-up (0.65). Otherwise (a custom bodyweight movement, a pattern with no rep table) it takes its tier from
   `MovementDifficulty.tier` and scores as an unanchored tree movement (section 3), with a default target of
   10 reps or 30 s. Without the share conversion, 3 × 10 wall push-ups would outscore 3 × 5 real ones.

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
| Dumbbell row\* | 0.2 / 0.35 / 0.55 / 0.75 / 1.0 | 0.15 / 0.25 / 0.35 / 0.45 / 0.6 |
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
| Inverted row | <1 / 8 / 19 / 32 / 46 | <1 / 6 / 12 / 21 / 29 |
| Handstand push-up | <1 / 2 / 10 / 21 / 33 | <1 / 1 / 9 / 17 / 27 |
| Muscle-up | <1 / 1 / 7 / 11 / 17 | <1 / <1 / 4 / 9 / 13 |
| Bodyweight squat | 2 / 23 / 54 / 92 / 138 | <1 / 12 / 38 / 72 / 114 |
| Pistol squat | <1 / 4 / 12 / 23 / 35 | <1 / 2 / 9 / 15 / 24 |
| Lunge | <1 / 13 / 36 / 63 / 96 | <1 / 9 / 27 / 49 / 75 |
| Glute bridge | <1 / 13 / 38 / 70 / 107 | <1 / 10 / 32 / 60 / 91 |
| Sit-up | 5 / 25 / 54 / 90 / 133 | <1 / 15 / 41 / 76 / 117 |
| Crunch | 1 / 22 / 50 / 85 / 126 | <1 / 14 / 41 / 75 / 116 |
| Hanging leg raise | <1 / 8 / 17 / 28 / 39 | <1 / 6 / 14 / 23 / 33 |
| Plank (seconds) | 11 / 38 / 75 / 118 / 166 | 13 / 33 / 62 / 95 / 131 |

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
the tier's level, corrected by what the published tables say about the skill's chain:

```
atStandard = tier + offset(skill, sex)
standing   = clamp(atStandard + ln(p / target) / ln(STEP), 0, atStandard + 1)
```

- `STEP = 1.7`: the median ratio between neighbouring floors (Novice to Elite) across the 15 rep tables.
- **The ceiling at `atStandard + 1`** means doing a tier-II movement for 200 reps cannot reach Elite: past one
  level beyond its standard, the lifter belongs on the next rung. Easy movements drop to 0 quickly.
- **Anchors.** A tree skill with its own table scores on that table (section 1) and anchors its chain. Its offset
  is its table level at its own claim target, minus its tier, for each sex. The code computes it from the tables,
  so nobody types offsets in. With today's tables:

  | Anchor | Tier, target | Table | Male | Female |
  |---|---|---|---:|---:|
  | Australian Pull-up | II, 12 reps | Inverted row | +0.47 | +1.00 |
  | Pull-up | III, 8 reps | Pull-up (load or reps) | −0.65 | +0.49 |
  | Push-up | II, 20 reps | Push-up | +0.07 | +1.19 |
  | Parallel Bar Dip | III, 10 reps | Dip (load or reps) | −0.89 | +0.15 |
  | Wall HSPU | IV, 5 reps | Handstand push-up | −1.43 | −1.27 |
  | Muscle-up | III, 3 reps | Muscle-up | −0.44 | −0.25 |
  | Bodyweight Squat | I, 25 reps | Bodyweight squat | +1.10 | +1.64 |
  | Pistol Squat | III, 8 reps | Pistol squat | −0.37 | −0.08 |
  | Hanging Leg Raise | II, 10 reps | Hanging leg raise | +0.30 | +0.60 |

- **Chains, not lines.** A skill takes the offset of the nearest anchor in the prerequisite graph: its ancestors
  first (every prerequisite, so Ring Dip reaches Parallel Bar Dip), then its descendants (Bench Dip reaches
  Parallel Bar Dip), then any skill that shares a descendant with it (Freestanding Handstand and Wall HSPU are both
  prerequisites of Handstand Push-up, so Freestanding Handstand takes Wall HSPU's offset). The tree's "Push" line
  holds two chains, push-ups and dips. Their anchors disagree by a whole level (+0.07 against −0.89), so a
  line-wide average would misprice both; the chain rule gives each its own.
- **Unanchored chains** (levers, planche, the L-sit chain, Nordic curls, mobility) take the mean anchor offset
  of their group for men. For women their target is scaled by the group's female/male rep ratio, Intermediate to
  Elite, across that group's tables. For a tree skill the group comes from its line (Legs → legs; Core and
  Mobility → core; every other line, Rings and Handstand included → upper). A catalogue movement with no tree
  entry uses its `MuscleGroup` (PUSH and PULL → upper, LEGS → legs, the rest → core):

  | Group | Tables | Male offset | Female target ratio |
  |---|---|---:|---:|
  | Upper | push-up, pull-up, dip, inverted row, HSPU, muscle-up | −0.48 | 0.64 |
  | Legs | bodyweight squat, pistol, lunge, glute bridge | +0.36 | 0.77 |
  | Core and the rest | sit-up, crunch, hanging leg raise, plank | +0.30 | 0.83 |

- **The ceiling never passes `LEVEL_CAP`.** A tier-V skill whose chain sits above its tier (a woman's One-Arm
  Pull-up reads 5.49 at its standard) would otherwise reach 6.5.

  The first draft's single 0.54 came from three upper-body tables. For legs and core it set women's targets about
  30% too low, over-crediting them.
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
| HORIZONTAL_PULL | Bent-over row | Dumbbell row |
| VERTICAL_PULL | Lat pulldown | Lat pulldown |
| ISOLATION | By the dominant muscle, below | Same, per dumbbell where the table is |
| CORE | Section 3 rule (bodyweight) | — |

Isolation work reads the table of its dominant `MuscleMap` muscle: biceps, brachialis and forearms → barbell curl
(dumbbell curl per dumbbell); triceps → pushdown; delts, rotator cuff, neck, rhomboids and serratus → lateral raise;
chest → bench press (dumbbell bench per dumbbell); lats → lat pulldown; leg muscles → leg extension. **Traps read
the deadlift table**: a shrug moves deadlift loads, and on the lateral-raise table every set would sit at the cap.
Abs, obliques and lower back have no load table and take the section 3 rule.

**Hands.** When the movement's logged load and the table disagree about per dumbbell, the load converts: a
per-dumbbell figure counts both hands (×2) against a total-load table, and a total-load figure counts half (×0.5)
against a per-dumbbell table. That is what "compared to 2× floors" means for a barbell lunge.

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
| `STEP` | 1.7 | tree curve, levels per rep ratio |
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
   Send `p_scoring_version` only when `Cloud.schemaVersion` shows the new function exists (schema 40), and only
   once the local restatement has finished (`Repository.settledScoringVersion`): while a session waits for a
   weigh-in the lifetime total mixes two formulas and must not claim the new one. The strength board (phone and
   web viewer) ranks only the rows on the newest version present and says that older ones are left out
   (`acct_strength_older_scoring`); the other boards rank everyone.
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
- **Changing sex rescores history** (done ahead of v4, because v3's `sexFactor` had the same gap). When the sex
  really changes, `Repository.setSex` resets `profile.scoringVersion` to 0 and calls `repairStrengthScores()` in one
  transaction. Reusing the version path means a session that cannot be scored yet (no weigh-in) keeps the rescore
  pending, exactly as a formula bump does. Both callers (onboarding and profile settings) go through `setSex`.
- **Every sex ratio has a source.** The group ratios in section 3 come from 15 rep tables covering upper body, legs
  and core, plank seconds included.
- **Anchors follow prerequisite chains**, not tree lines (section 3).
- **One-arm dumbbell rows use the dumbbell row table**, which Strength Level states per dumbbell, the same way the
  app logs a one-dumbbell lift.

## Known limits

- **The tree's tiers are off by up to about 1.4 levels** against the tables (Wall HSPU −1.43, Bodyweight Squat
  +1.10). The score corrects for this through the offsets. XP and the skill tree still read the raw tiers, and
  re-tiering them is a separate change to the tree, not part of v4.
- **Strength Level's handstand push-up table** does not say whether it means wall-supported or freestanding. It
  anchors Wall HSPU, the easier reading. If it means freestanding, the handstand chain is scored about one level
  low.
- **Unanchored chains** (levers, planche, the L-sit chain) rely on their group's average offset. Each one becomes
  exact once its own table exists.
- **A sex change cannot lower the board total.** The rescore restates history on the phone, but it pushes the same
  `scoring_version`, and the server keeps `greatest()` within a version. A lower restated total stays local until
  the next formula bump. Fixing it needs a separate server rule (for example a per-profile restatement counter).
- **A loaded movement with no pattern table** (core work, or a name `MuscleMap` does not profile) scores on the
  section 3 rule by reps, whatever its load.

## Tests

- Parity: sessions at the same standing score the same for both sexes and at several bodyweights.
- Each exploit case above, pinned as a figure.
- `level` continuity and the cap; the tree ceiling; modifiers (an assisted pull-up below a strict one).
- The set taper per movement per session.
- Anchor offsets match the table above, and the chain rule resolves Ring Dip, Bench Dip and Freestanding Handstand
  to the anchors section 3 names; an unanchored skill takes its group's offset and ratio.
- Every tree skill and seeded catalogue movement resolves to a standard, without falling through to a default.
- Changing sex rescores history once, and a missing weigh-in keeps that rescore pending (already covered in
  `UnweighedSessionRescoreTest`).
- Migration: v3 data rescores once to v4, the version stamp moves, a missing weigh-in keeps the upgrade pending.
- Server assertions (`tools/gate.py --backend`): a higher version restates the total, a lower one is ignored, and
  the same version keeps `greatest()`.
