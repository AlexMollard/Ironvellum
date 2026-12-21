package com.ironvellum.app.domain

/**
 * What each movement NEEDS, as an explicit per-movement table: a lowercase
 * catalogue name maps to a list of alternatives, and each alternative is a
 * set of [Gear] that must ALL be present. The coarse access levels this
 * replaces (BODYWEIGHT / HOME_WEIGHTS / FULL_GYM) mis-sold reality: a lifter
 * with a pull-up bar, parallettes and a 24 kg dumbbell still has no rings
 * and nowhere to do an inverted row.
 *
 * Rules, in the order [allows] applies them:
 * - Machines, cables, sleds, Smith and assisted machines (the existing
 *   [isMachine] rule: an "assisted" prefix or a loadFactor below
 *   [MovementDifficulty.FREE_WEIGHT_LOAD]) need a full gym - they are never
 *   toggles. The table therefore lists no machine rows; the rule covers them.
 * - Bar-hanging moves need a PULL_UP_BAR or RINGS, except where the
 *   implement is fixed (muscle-up: bar; ring muscle-up: rings).
 * - Inverted row / australian pull-up: RINGS, a BARBELL set low in a rack, or DIP_BARS (rowed lying under them).
 * - Door sheet row and towel row: a DOOR to anchor the sheet or towel (the towel row also takes a sturdy post,
 *   which no toggle names, so the door stands for it).
 * - Dip / parallel bar dip: DIP_BARS or RINGS. Bench dip needs nothing
 *   (a chair). Ab wheel rollout: AB_WHEEL. L-sit: parallettes, dip bars or
 *   the floor (holds are excluded from the generator anyway).
 * - Barbell lifts: BARBELL; bench variants need BARBELL + BENCH, but the
 *   hip thrust is fine with the bar alone (a couch works).
 * - Dumbbell moves: DUMBBELLS; the two-dumbbell presses and fly also need a
 *   BENCH and a PAIR (see [needsPair]). Preacher curl and chest-supported
 *   row were judged from the seed catalogue: preacher curl sits in its
 *   dumbbell free-weight band (loadFactor default 1.0), so DUMBBELLS;
 *   chest-supported row sits in the plate-loaded lever band (loadFactor
 *   0.70), so it is a machine and the full-gym rule covers it.
 * - Shared-implement lifts with isWeighted = true take the implement they
 *   are actually done with: romanian deadlift, single-leg romanian
 *   deadlift and bulgarian split squat DUMBBELLS or BARBELL.
 * - Unlisted NON-weighted movements are allowed with nothing. Unlisted
 *   WEIGHTED movements are NOT allowed - every weighted, generator-eligible
 *   catalogue movement must have an explicit row (a test enforces this), so
 *   nothing falls through silently.
 */
object GearRequirements {

    /** Alternatives per movement; each set must be fully owned. */
    private val requirements: Map<String, List<Set<Gear>>> = mapOf(
        // Bar-hanging: bar or rings.
        "pull-up" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "chin-up" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "archer pull-up" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "l-sit pull-up" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "one-arm pull-up" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "one-arm negative" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "weighted pull-up" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "scapular pull" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "negative pull-up" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "dead hang" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "active bar hang" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "one-arm hang" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "hanging leg raise" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "hanging knee raise" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "hanging oblique knee raise" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "toes-to-bar" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        // Fixed implements.
        "muscle-up" to listOf(setOf(Gear.PULL_UP_BAR)),
        "strict muscle-up" to listOf(setOf(Gear.PULL_UP_BAR)),
        // The standard ends in a handstand ON the bar.
        "inverted muscle-up" to listOf(setOf(Gear.PULL_UP_BAR)),
        // A bar or rings: the guide allows either, and it is routinely done on a bar.
        "skin the cat" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "ring muscle-up" to listOf(setOf(Gear.RINGS)),
        "ring row" to listOf(setOf(Gear.RINGS)),
        "ring dip" to listOf(setOf(Gear.RINGS)),
        "rto support hold" to listOf(setOf(Gear.RINGS)),
        "banded iron cross" to listOf(setOf(Gear.RINGS)),
        "iron cross" to listOf(setOf(Gear.RINGS)),
        "ring support hold" to listOf(setOf(Gear.RINGS)),
        "parallel bar support hold" to listOf(setOf(Gear.DIP_BARS), setOf(Gear.RINGS)),
        // Hung from a bar or rings: the front and back lever lines, the front row hold and the german hang.
        "front row hold" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "tuck front lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "advanced tuck front lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "one-leg front lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "straddle front lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "front lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "one-arm front lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "tuck back lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "advanced tuck back lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "straddle back lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "back lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "one-leg back lever" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "german hang" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        // Horizontal pulling under the bar: rings, a bar set low in a rack, or lying under dip bars on a neutral grip.
        "inverted row" to listOf(setOf(Gear.RINGS), setOf(Gear.BARBELL), setOf(Gear.DIP_BARS)),
        "australian pull-up" to listOf(setOf(Gear.RINGS), setOf(Gear.BARBELL), setOf(Gear.DIP_BARS)),
        // Rowed from a tuck front lever hold: the bar (or rings) carries the whole body.
        "tuck front lever row" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        "front lever row" to listOf(setOf(Gear.PULL_UP_BAR), setOf(Gear.RINGS)),
        // Dips: bars or rings. Bench dip needs nothing, so it is unlisted.
        "dip" to listOf(setOf(Gear.DIP_BARS), setOf(Gear.RINGS)),
        "parallel bar dip" to listOf(setOf(Gear.DIP_BARS), setOf(Gear.RINGS)),
        "weighted dip" to listOf(setOf(Gear.DIP_BARS), setOf(Gear.RINGS)),
        // Rowed on a sheet looped round a closed door: "nothing" away from home has no door to lean back from.
        "door sheet row" to listOf(setOf(Gear.DOOR)),
        // Core implements.
        "ab wheel rollout" to listOf(setOf(Gear.AB_WHEEL)),
        // A flat bench is the usual rig to grip behind the head.
        "dragon flag" to listOf(setOf(Gear.BENCH)),
        // Floor works too, hence the empty-set alternative.
        "l-sit" to listOf(setOf(Gear.PARALLETTES), setOf(Gear.DIP_BARS), emptySet()),
        "tuck l-sit" to listOf(setOf(Gear.PARALLETTES), setOf(Gear.DIP_BARS), emptySet()),
        // Barbell free weights.
        "back squat" to listOf(setOf(Gear.BARBELL)),
        "front squat" to listOf(setOf(Gear.BARBELL)),
        "deadlift" to listOf(setOf(Gear.BARBELL)),
        "sumo deadlift" to listOf(setOf(Gear.BARBELL)),
        "rack pull" to listOf(setOf(Gear.BARBELL)),
        "barbell row" to listOf(setOf(Gear.BARBELL)),
        "pendlay row" to listOf(setOf(Gear.BARBELL)),
        "t-bar row" to listOf(setOf(Gear.BARBELL)),
        "overhead press" to listOf(setOf(Gear.BARBELL)),
        "push press" to listOf(setOf(Gear.BARBELL)),
        "good morning" to listOf(setOf(Gear.BARBELL)),
        "barbell lunge" to listOf(setOf(Gear.BARBELL)),
        "barbell step-up" to listOf(setOf(Gear.BARBELL)),
        "barbell shrug" to listOf(setOf(Gear.BARBELL)),
        // The barbell progression lines' upper rungs, the same bar as their root.
        "pause squat" to listOf(setOf(Gear.BARBELL)),
        "heavy squat" to listOf(setOf(Gear.BARBELL)),
        "double-bodyweight squat" to listOf(setOf(Gear.BARBELL)),
        "triple-bodyweight squat" to listOf(setOf(Gear.BARBELL)),
        "volume overhead press" to listOf(setOf(Gear.BARBELL)),
        "bodyweight overhead press" to listOf(setOf(Gear.BARBELL)),
        "heavy overhead press" to listOf(setOf(Gear.BARBELL)),
        "half-again overhead press" to listOf(setOf(Gear.BARBELL)),
        "volume deadlift" to listOf(setOf(Gear.BARBELL)),
        "double-bodyweight deadlift" to listOf(setOf(Gear.BARBELL)),
        "heavy deadlift" to listOf(setOf(Gear.BARBELL)),
        "triple-bodyweight deadlift" to listOf(setOf(Gear.BARBELL)),
        "volume bench press" to listOf(setOf(Gear.BARBELL, Gear.BENCH)),
        "paused bench press" to listOf(setOf(Gear.BARBELL, Gear.BENCH)),
        "heavy bench press" to listOf(setOf(Gear.BARBELL, Gear.BENCH)),
        "double-bodyweight bench press" to listOf(setOf(Gear.BARBELL, Gear.BENCH)),
        // Bench variants: bar plus bench...
        "bench press" to listOf(setOf(Gear.BARBELL, Gear.BENCH)),
        "incline bench press" to listOf(setOf(Gear.BARBELL, Gear.BENCH)),
        "close-grip bench press" to listOf(setOf(Gear.BARBELL, Gear.BENCH)),
        // ...but a couch works for the hip thrust.
        "hip thrust" to listOf(setOf(Gear.BARBELL)),
        // Dumbbell free weights. Preacher curl is seeded in the dumbbell
        // free-weight band, so it stays a dumbbell move (see class doc).
        "dumbbell row" to listOf(setOf(Gear.DUMBBELLS)),
        "dumbbell shoulder press" to listOf(setOf(Gear.DUMBBELLS)),
        "arnold press" to listOf(setOf(Gear.DUMBBELLS)),
        "lateral raise" to listOf(setOf(Gear.DUMBBELLS)),
        "front raise" to listOf(setOf(Gear.DUMBBELLS)),
        "reverse fly" to listOf(setOf(Gear.DUMBBELLS)),
        "hammer curl" to listOf(setOf(Gear.DUMBBELLS)),
        "preacher curl" to listOf(setOf(Gear.DUMBBELLS)),
        "dumbbell external rotation" to listOf(setOf(Gear.DUMBBELLS)),
        "dumbbell shrug" to listOf(setOf(Gear.DUMBBELLS)),
        "goblet squat" to listOf(setOf(Gear.DUMBBELLS)),
        "walking lunge" to listOf(setOf(Gear.DUMBBELLS)),
        "dumbbell step-up" to listOf(setOf(Gear.DUMBBELLS)),
        "triceps kickback" to listOf(setOf(Gear.DUMBBELLS)),
        "dumbbell pullover" to listOf(setOf(Gear.DUMBBELLS)),
        "wrist curl" to listOf(setOf(Gear.DUMBBELLS)),
        "bicep curl" to listOf(setOf(Gear.DUMBBELLS), setOf(Gear.BARBELL)),
        "reverse curl" to listOf(setOf(Gear.DUMBBELLS), setOf(Gear.BARBELL)),
        // Shared-implement lifts: either implement as applicable.
        "romanian deadlift" to listOf(setOf(Gear.DUMBBELLS), setOf(Gear.BARBELL)),
        "single-leg romanian deadlift" to listOf(setOf(Gear.DUMBBELLS), setOf(Gear.BARBELL)),
        "bulgarian split squat" to listOf(setOf(Gear.DUMBBELLS), setOf(Gear.BARBELL)),
        // Two-dumbbell moves: dumbbells, a bench, and a PAIR.
        "dumbbell bench press" to listOf(setOf(Gear.DUMBBELLS, Gear.BENCH)),
        "incline dumbbell press" to listOf(setOf(Gear.DUMBBELLS, Gear.BENCH)),
        "dumbbell fly" to listOf(setOf(Gear.DUMBBELLS, Gear.BENCH)),
        // A split squat is loaded like its Bulgarian child: dumbbells or a bar.
        "split squat" to listOf(setOf(Gear.DUMBBELLS), setOf(Gear.BARBELL)),
    ) + ExerciseLibrary.rows.filter { it.gear.isNotEmpty() }.associate { it.name.lowercase() to it.gear }

    /** Movements that physically need TWO dumbbells; a single one rules them out. */
    private val pairOnly: Set<String> = setOf(
        "dumbbell bench press",
        "incline dumbbell press",
        "dumbbell fly",
        "decline dumbbell press",
        "two dumbbell skullcrusher",
    )

    /**
     * Movements done with a dumbbell in each hand, whose logged load is per dumbbell (issue #3). Only named
     * dumbbell lifts: "Romanian Deadlift" may be a barbell and nothing logs which, and one-dumbbell lifts
     * (goblet squat, one-arm row, pullover) carry the whole load in the one.
     */
    private val eachHand: Set<String> = pairOnly + setOf(
        "dumbbell shoulder press", "arnold press", "lateral raise", "front raise", "reverse fly",
        "hammer curl", "dumbbell shrug", "walking lunge", "dumbbell step-up",
        "dumbbell bent-over row", "standing dumbbell press", "bent-over rear delt raise",
        "dumbbell romanian deadlift", "incline dumbbell curl", "dumbbell upright row",
        "lying rear lateral raise", "dumbbell rear delt row", "incline dumbbell shoulder press",
        "head-supported rear delt raise", "decline dumbbell fly", "incline hammer-grip dumbbell press",
        "incline dumbbell fly", "incline dumbbell fly with twist", "dumbbell deadlift", "dumbbell lunge",
        "dumbbell squat", "dumbbell iron cross", "alternating hammer curl", "alternating dumbbell curl",
        "prone incline dumbbell curl", "seated dumbbell curl", "zottman curl", "dumbbell squat to curl",
    )

    /**
     * One-step harder variant when the capped dumbbell cannot reach failure
     * inside 20 reps (Lopez 2021): same pattern, more bodyweight share.
     */
    internal val harderVariant: Map<String, String> = mapOf(
        "goblet squat" to "Bulgarian Split Squat",
        "walking lunge" to "Bulgarian Split Squat",
        "dumbbell step-up" to "Bulgarian Split Squat",
    )

    /** The catalogue's alternatives for [name], else the lifter's own custom movement's; null when neither states any. */
    private fun alternativesFor(name: String): List<Set<Gear>>? {
        val key = name.trim().lowercase()
        return requirements[key] ?: CustomExercises.gear(key)
    }

    /**
     * Whether the movement's catalogue row is machine, cable, sled, Smith or assisted. A movement
     * the table above states a need for is never one: the T-bar row carries a sled-band loadFactor
     * for its load arithmetic, but a landmine T-bar row is a barbell lift.
     */
    internal fun isMachine(name: String): Boolean =
        name.trim().lowercase().startsWith("assisted") ||
            (MovementDifficulty.loadFactor(name) < MovementDifficulty.FREE_WEIGHT_LOAD && !hasEntry(name))

    /** True when the movement is generator-eligible under this equipment. */
    fun allows(exerciseName: String, isWeighted: Boolean, equipment: Equipment): Boolean {
        val name = exerciseName.trim().lowercase()
        if (equipment.fullGym) return true
        if (isMachine(name)) return false
        if (needsPair(name) && !equipment.dumbbellPair) return false
        val alternatives = alternativesFor(name)
        if (alternatives == null) return !isWeighted
        return alternatives.any { alternative -> equipment.gear.containsAll(alternative) }
    }

    /**
     * Whether a browsing lifter with [equipment] can do the row, for the
     * exercise picker's "my gear" filter. It reuses [allows], differing in
     * two places where the generator is strict and browsing must not be:
     * activities (a non-blank [category]) are never gear-gated, and a
     * weighted, non-machine movement with no requirements row has UNKNOWN
     * needs, so it stays visible instead of being treated as impossible.
     */
    fun fits(exerciseName: String, isWeighted: Boolean, category: String, equipment: Equipment): Boolean {
        if (category.isNotBlank()) return true
        val name = exerciseName.trim().lowercase()
        if (isWeighted && !isMachine(name) && alternativesFor(name) == null) return true
        return allows(exerciseName, isWeighted, equipment)
    }

    /** True when the movement cannot be done with a single dumbbell. */
    fun needsPair(name: String): Boolean = name.trim().lowercase() in pairOnly

    /** True when the movement's load is logged per dumbbell, one held in each hand. */
    fun loadIsEach(name: String): Boolean = name.trim().lowercase() in eachHand

    /** The each-hand names, for the test that keeps them in step with the catalogue. */
    internal val eachHandNames: Set<String> get() = eachHand

    /** The alternative gear sets the movement needs (each set must be fully owned); empty when unlisted or nothing is needed. */
    fun needs(exerciseName: String): List<Set<Gear>> =
        alternativesFor(exerciseName).orEmpty().filter { it.isNotEmpty() }

    /** True when every way of doing the movement uses a barbell: the live trial's plate calculator is for these. */
    fun isBarbellLift(exerciseName: String): Boolean =
        needs(exerciseName).let { ways -> ways.isNotEmpty() && ways.all { Gear.BARBELL in it } }

    /** Whether the movement has an explicit row - the silent-fallthrough guard. */
    internal fun hasEntry(name: String): Boolean = name.trim().lowercase() in requirements
}
