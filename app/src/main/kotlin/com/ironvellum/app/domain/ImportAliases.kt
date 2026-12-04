package com.ironvellum.app.domain

/**
 * Curated map from Strong/Hevy/FitNotes default exercise names to Ironvellum's
 * seed catalogue names.
 *
 * Matching order in [resolve]:
 *  1. exact / NOCASE match against the catalogue;
 *  2. recognized assisted machine names, then stripped equipment suffixes;
 *  3. this alias table;
 *  4. nothing. NO fuzzy auto-matching: a wrong silent match corrupts a
 *     lifter's strength history, so anything unresolved goes to review.
 */
object ImportAliases {

    /** Equipment suffixes Strong and Hevy append to default names (FitNotes names carry none). */
    private val EQUIPMENT_SUFFIX = Regex(
        "\\s*\\((?:Barbell|Dumbbell|Machine|Cable|Cable - Straight Bar|Smith Machine|" +
            "Bodyweight|Leverage Machine|Lever Machine|Assisted|Weighted|Band|Kettlebell)\\)\\s*$",
        RegexOption.IGNORE_CASE,
    )

    private val ASSISTED_SUFFIX = Regex(
        "^(pull[ -]up|chin[ -]up|dip)\\s*\\(assisted\\)$",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Alias -> catalogue name. Only entries a suffix strip CANNOT produce:
     * naming conventions that genuinely differ between the apps and the
     * catalogue. Keep it curated — additions here are statements that the two
     * names mean the same movement.
     */
    private val aliases: Map<String, String> = mapOf(
        // Strong / Hevy name (lowercased, suffix stripped) -> catalogue
        "bench press" to "Bench Press",
        "pull up" to "Pull-up",
        "pull up (weighted)" to "Pull-up",
        "chin up" to "Chin-up",
        "chin-up" to "Chin-up",
        "dip" to "Dip",
        "push up" to "Push-up",
        "push-up" to "Push-up",
        "overhead press" to "Overhead Press",
        "standing overhead press" to "Overhead Press",
        "shoulder press" to "Overhead Press",
        "barbell row" to "Barbell Row",
        "bent over row" to "Barbell Row",
        "dumbbell row" to "Dumbbell Row",
        "lat pull down" to "Lat Pulldown",
        "lat pulldown" to "Lat Pulldown",
        "face pull" to "Face Pull",
        "squat" to "Back Squat",
        "deadlift" to "Deadlift",
        "romanian deadlift" to "Romanian Deadlift",
        "single leg romanian deadlift" to "Single-Leg Romanian Deadlift",
        "front squat" to "Front Squat",
        "hip thrust" to "Hip Thrust",
        "bulgarian split squat" to "Bulgarian Split Squat",
        "lateral raise" to "Lateral Raise",
        "front raise" to "Front Raise",
        "reverse fly" to "Reverse Fly",
        "hammer curl" to "Hammer Curl",
        "preacher curl" to "Preacher Curl",
        "bicep curl" to "Bicep Curl",
        "wrist curl" to "Wrist Curl",
        "triceps pushdown" to "Triceps Pushdown",
        "seated cable row" to "Seated Cable Row",
        "cable curl" to "Cable Curl",
        "cable fly" to "Cable Fly",
        "cable pull through" to "Cable Pull-Through",
        "leg press" to "Leg Press",
        "hack squat" to "Hack Squat",
        "leg extension" to "Leg Extension",
        "seated leg curl" to "Seated Leg Curl",
        "lying leg curl" to "Lying Leg Curl",
        "pec deck" to "Pec Deck",
        "chest supported row" to "Chest-Supported Row",
        "incline bench press" to "Incline Bench Press",
        "incline dumbbell press" to "Incline Dumbbell Press",
        "dumbbell bench press" to "Dumbbell Bench Press",
        "dumbbell shoulder press" to "Dumbbell Shoulder Press",
        "close grip bench press" to "Close-Grip Bench Press",
        "push press" to "Push Press",
        "sumo deadlift" to "Sumo Deadlift",
        "good morning" to "Good Morning",
        "walking lunge" to "Walking Lunge",
        "goblet squat" to "Goblet Squat",
        "barbell shrug" to "Barbell Shrug",
        "dumbbell shrug" to "Dumbbell Shrug",
        "dumbbell fly" to "Dumbbell Fly",
        "dumbbell pullover" to "Dumbbell Pullover",
        "triceps kickback" to "Triceps Kickback",
        "arnold press" to "Arnold Press",
        "pistol squat" to "Pistol Squat",
        "glute bridge" to "Glute Bridge",
        "single leg glute bridge" to "Single-Leg Glute Bridge",
        "single leg calf raise" to "Single-Leg Calf Raise",
        "standing calf raise" to "Standing Calf Raise",
        "seated calf raise" to "Seated Calf Raise",
        "hip adduction" to "Hip Adduction",
        "hip abduction" to "Hip Abduction",
        "hanging leg raise" to "Hanging Leg Raise",
        "hanging knee raise" to "Hanging Knee Raise",
        "ab wheel rollout" to "Ab Wheel Rollout",
        "ab rollout" to "Ab Wheel Rollout",
        "plank" to "Plank",
        "side plank" to "Side Plank",
        "dragon flag" to "Dragon Flag",
        "lying leg raise" to "Lying Leg Raise",
        "lying leg raises" to "Lying Leg Raise",
        "leg raise" to "Lying Leg Raise",
        "dead bug" to "Dead Bug",
        "dead bugs" to "Dead Bug",
        "woodchop" to "Woodchop",
        "machine chest press" to "Machine Chest Press",
        "machine shoulder press" to "Machine Shoulder Press",
        "machine row" to "Machine Row",
        "treadmill run" to "Treadmill",
        "outdoor run" to "Running",
        "jogging" to "Running",
        "biking" to "Cycling",
        "stationary cycling" to "Indoor Cycling",
        "indoor bike" to "Indoor Cycling",
        "swim" to "Swimming",
        "soccer" to "Football (Soccer)",
        "ping pong" to "Table Tennis",
        "bjj" to "Brazilian Jiu-Jitsu",
        "jiu jitsu" to "Brazilian Jiu-Jitsu",
        "running" to "Running",
        "walking" to "Walking",
        "cycling" to "Cycling",
        "rowing" to "Rowing",
        "swimming" to "Swimming",
        "hiking" to "Hiking",
        "yoga" to "Yoga",
        "stretching" to "Stretching",
        "boxing" to "Boxing",
        "bouldering" to "Bouldering",
        "muscle up" to "Muscle-up",
        "ring dip" to "Ring Dip",
        "ring row" to "Ring Row",
        "ring muscle up" to "Ring Muscle-up",
        "handstand push up" to "Handstand Push-up",
        "l sit" to "L-sit",
        "dead hang" to "Dead Hang",
        "front lever" to "Front Lever",
        "back lever" to "Back Lever",
        "inverted row" to "Inverted Row",
        "army press" to "Overhead Press",
        // FitNotes defaults (the built-in list of FitNotes 25.1, decompiled in
        // github.com/stoyanov-x/fitnotes-research, class X.w). Only those with
        // a real counterpart in Seed.kt; the rest go to review.
        "seated dumbbell press" to "Dumbbell Shoulder Press",
        "lateral dumbbell raise" to "Lateral Raise",
        "front dumbbell raise" to "Front Raise",
        "rear delt dumbbell raise" to "Reverse Fly",
        "hammer strength shoulder press" to "Machine Shoulder Press",
        "arnold dumbbell press" to "Arnold Press",
        "cable face pull" to "Face Pull",
        "close grip barbell bench press" to "Close-Grip Bench Press",
        "rope push down" to "Triceps Pushdown",
        "v-bar push down" to "Triceps Pushdown",
        "parallel bar triceps dip" to "Dip",
        "cable overhead triceps extension" to "Overhead Cable Extension",
        "dumbbell curl" to "Bicep Curl",
        "dumbbell hammer curl" to "Hammer Curl",
        "ez-bar preacher curl" to "Preacher Curl",
        "dumbbell preacher curl" to "Preacher Curl",
        "flat barbell bench press" to "Bench Press",
        "flat dumbbell bench press" to "Dumbbell Bench Press",
        "incline barbell bench press" to "Incline Bench Press",
        "incline dumbbell bench press" to "Incline Dumbbell Press",
        "flat dumbbell fly" to "Dumbbell Fly",
        "cable crossover" to "Cable Fly",
        "seated machine fly" to "Pec Deck",
        "hammer strength row" to "Machine Row",
        "barbell squat" to "Back Squat",
        "barbell front squat" to "Front Squat",
        "leg extension machine" to "Leg Extension",
        "seated leg curl machine" to "Seated Leg Curl",
        "lying leg curl machine" to "Lying Leg Curl",
        "standing calf raise machine" to "Standing Calf Raise",
        "seated calf raise machine" to "Seated Calf Raise",
        "ab-wheel rollout" to "Ab Wheel Rollout",
        "rowing machine" to "Rowing",
        "running (outdoor)" to "Running",
        "running (treadmill)" to "Treadmill",
        "stationary bike" to "Indoor Cycling",
        "elliptical trainer" to "Elliptical",
    )
    /** True only for an inferred timed/distance activity that must be mapped by the lifter before import. */
    fun requiresActivityMapping(metric: ExerciseMetric): Boolean =
        metric == ExerciseMetric.DURATION || metric == ExerciseMetric.DISTANCE_TIME


    /** Strips a Strong/Hevy equipment suffix; `"Bench Press (Barbell)"` -> `"Bench Press"`. */
    fun stripEquipment(name: String): String = EQUIPMENT_SUFFIX.replace(name.trim(), "").trim()

    /**
     * The best curated resolution for a raw app name, or null when it must go
     * to review. Exact catalogue names take precedence, then recognized machine
     * assistance, then the stripped name and aliases.
     */
    fun resolve(rawName: String, catalogue: Collection<String>): String? {
        val raw = rawName.trim()
        if (raw.isEmpty()) return null
        catalogue.firstOrNull { it.equals(raw, ignoreCase = true) }?.let { return it }
        ASSISTED_SUFFIX.matchEntire(raw)?.let { match ->
            val target = when (match.groupValues[1].lowercase().replace(" ", "-")) {
                "pull-up" -> "Assisted Pull-up"
                "chin-up" -> "Assisted Chin-up"
                else -> "Assisted Dip"
            }
            return catalogue.firstOrNull { it.equals(target, ignoreCase = true) }
        }
        val stripped = stripEquipment(raw)
        catalogue.firstOrNull { it.equals(stripped, ignoreCase = true) }?.let { return it }
        return aliases[stripped.lowercase()]
    }
}
