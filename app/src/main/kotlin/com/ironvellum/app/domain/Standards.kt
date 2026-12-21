package com.ironvellum.app.domain

import kotlin.math.ln

/**
 * The strength standards the v4 strength score measures every set against: where a performance stands, Beginner (1)
 * to Elite (5), for the lifter's sex. docs/STRENGTH_SCORE_V4.md is the design; this object is its tables and the
 * rule that picks one for a movement.
 *
 * Tables are Strength Level's "Entire Community" standards (strengthlevel.com/strength-standards/<lift>). The six
 * [LiftBoards] lifts were read 2026-09-30, the rest 2026-12-22. A `null` floor is the site's "< 1": met by any rep.
 * Load tables are 1RM over bodyweight in MARKED kilos (per dumbbell where [Table.perDumbbell]); rep tables are reps
 * in one set; [Table.PLANK] is seconds.
 *
 * Pure Kotlin, so it runs in plain JVM tests.
 */
object Standards {

    enum class Kind { LOAD, REPS, SECONDS }

    enum class Table(
        val kind: Kind,
        private val male: List<Double?>,
        private val female: List<Double?>,
        val perDumbbell: Boolean = false,
        /** The movement the table was measured on, for its implement's [MovementDifficulty.loadFactor]. */
        val reference: String = "",
    ) {
        SQUAT(Kind.LOAD, listOf(0.75, 1.25, 1.75, 2.25, 2.75), listOf(0.5, 0.75, 1.25, 1.75, 2.25), reference = "back squat"),
        BENCH(Kind.LOAD, listOf(0.5, 1.0, 1.25, 1.5, 2.0), listOf(0.3, 0.5, 0.75, 1.1, 1.45), reference = "bench press"),
        DEADLIFT(Kind.LOAD, listOf(1.0, 1.5, 2.0, 2.5, 3.25), listOf(0.75, 1.0, 1.5, 2.0, 2.5), reference = "deadlift"),
        OVERHEAD_PRESS(Kind.LOAD, listOf(0.35, 0.55, 0.8, 1.05, 1.35), listOf(0.2, 0.35, 0.5, 0.7, 0.95), reference = "overhead press"),
        /** Total moved load (bodyweight + added) over bodyweight. */
        PULL_UP(Kind.LOAD, listOf(0.95, 1.2, 1.4, 1.7, 1.95), listOf(0.75, 0.95, 1.15, 1.4, 1.65)),
        /** Total moved load (bodyweight + added) over bodyweight. */
        DIP(Kind.LOAD, listOf(1.05, 1.3, 1.65, 2.0, 2.4), listOf(0.75, 1.0, 1.3, 1.6, 1.95)),
        BENT_OVER_ROW(Kind.LOAD, listOf(0.5, 0.75, 1.0, 1.5, 1.75), listOf(0.3, 0.45, 0.7, 0.95, 1.25), reference = "barbell row"),
        LAT_PULLDOWN(Kind.LOAD, listOf(0.5, 0.75, 1.0, 1.5, 1.75), listOf(0.35, 0.5, 0.75, 0.95, 1.25), reference = "lat pulldown"),
        SEATED_CABLE_ROW(Kind.LOAD, listOf(0.5, 0.75, 1.0, 1.5, 1.75), listOf(0.35, 0.5, 0.75, 1.0, 1.3), reference = "seated cable row"),
        BARBELL_CURL(Kind.LOAD, listOf(0.25, 0.4, 0.6, 0.8, 1.05), listOf(0.1, 0.25, 0.4, 0.55, 0.75), reference = "barbell curl"),
        DUMBBELL_CURL(Kind.LOAD, listOf(0.1, 0.15, 0.3, 0.4, 0.55), listOf(0.05, 0.1, 0.2, 0.3, 0.4), perDumbbell = true),
        DUMBBELL_BENCH(Kind.LOAD, listOf(0.2, 0.35, 0.5, 0.7, 0.9), listOf(0.1, 0.2, 0.3, 0.45, 0.6), perDumbbell = true),
        DUMBBELL_SHOULDER_PRESS(Kind.LOAD, listOf(0.15, 0.25, 0.4, 0.55, 0.7), listOf(0.1, 0.15, 0.25, 0.35, 0.45), perDumbbell = true),
        LATERAL_RAISE(Kind.LOAD, listOf(0.05, 0.1, 0.2, 0.3, 0.45), listOf(0.05, 0.1, 0.15, 0.2, 0.3), perDumbbell = true),
        DUMBBELL_LUNGE(Kind.LOAD, listOf(0.1, 0.2, 0.4, 0.6, 0.8), listOf(0.1, 0.2, 0.3, 0.45, 0.65), perDumbbell = true),
        DUMBBELL_ROW(Kind.LOAD, listOf(0.2, 0.35, 0.55, 0.75, 1.0), listOf(0.15, 0.25, 0.35, 0.45, 0.6), perDumbbell = true),
        ROMANIAN_DEADLIFT(Kind.LOAD, listOf(0.75, 1.0, 1.5, 2.0, 2.75), listOf(0.5, 0.75, 1.0, 1.5, 2.0), reference = "romanian deadlift"),
        HIP_THRUST(Kind.LOAD, listOf(0.5, 1.25, 1.75, 2.75, 3.75), listOf(0.5, 1.0, 1.75, 2.5, 3.25), reference = "hip thrust"),
        LEG_PRESS(Kind.LOAD, listOf(1.25, 2.0, 2.75, 4.0, 5.25), listOf(0.75, 1.5, 2.25, 3.25, 4.5), reference = "leg press"),
        LEG_EXTENSION(Kind.LOAD, listOf(0.5, 1.0, 1.25, 1.75, 2.5), listOf(0.25, 0.5, 1.0, 1.25, 1.75), reference = "leg extension"),
        TRICEPS_PUSHDOWN(Kind.LOAD, listOf(0.25, 0.45, 0.7, 1.05, 1.4), listOf(0.15, 0.25, 0.45, 0.7, 0.95), reference = "triceps pushdown"),

        PUSH_UP_REPS(Kind.REPS, listOf(5.0, 19.0, 39.0, 62.0, 87.0), listOf(null, 7.0, 18.0, 31.0, 47.0)),
        PULL_UP_REPS(Kind.REPS, listOf(null, 7.0, 13.0, 21.0, 30.0), listOf(null, null, 6.0, 12.0, 19.0)),
        DIP_REPS(Kind.REPS, listOf(3.0, 10.0, 20.0, 31.0, 43.0), listOf(null, 1.0, 9.0, 18.0, 29.0)),
        INVERTED_ROW_REPS(Kind.REPS, listOf(null, 8.0, 19.0, 32.0, 46.0), listOf(null, 6.0, 12.0, 21.0, 29.0)),
        HSPU_REPS(Kind.REPS, listOf(null, 2.0, 10.0, 21.0, 33.0), listOf(null, 1.0, 9.0, 17.0, 27.0)),
        MUSCLE_UP_REPS(Kind.REPS, listOf(null, 1.0, 7.0, 11.0, 17.0), listOf(null, null, 4.0, 9.0, 13.0)),
        BODYWEIGHT_SQUAT_REPS(Kind.REPS, listOf(2.0, 23.0, 54.0, 92.0, 138.0), listOf(null, 12.0, 38.0, 72.0, 114.0)),
        PISTOL_REPS(Kind.REPS, listOf(null, 4.0, 12.0, 23.0, 35.0), listOf(null, 2.0, 9.0, 15.0, 24.0)),
        LUNGE_REPS(Kind.REPS, listOf(null, 13.0, 36.0, 63.0, 96.0), listOf(null, 9.0, 27.0, 49.0, 75.0)),
        GLUTE_BRIDGE_REPS(Kind.REPS, listOf(null, 13.0, 38.0, 70.0, 107.0), listOf(null, 10.0, 32.0, 60.0, 91.0)),
        SIT_UP_REPS(Kind.REPS, listOf(5.0, 25.0, 54.0, 90.0, 133.0), listOf(null, 15.0, 41.0, 76.0, 117.0)),
        CRUNCH_REPS(Kind.REPS, listOf(1.0, 22.0, 50.0, 85.0, 126.0), listOf(null, 14.0, 41.0, 75.0, 116.0)),
        HANGING_LEG_RAISE_REPS(Kind.REPS, listOf(null, 8.0, 17.0, 28.0, 39.0), listOf(null, 6.0, 14.0, 23.0, 33.0)),
        PLANK(Kind.SECONDS, listOf(11.0, 38.0, 75.0, 118.0, 166.0), listOf(13.0, 33.0, 62.0, 95.0, 131.0)),
        ;

        fun floors(sex: Sex): List<Double?> = if (sex == Sex.FEMALE) female else male
    }

    /** One level beyond Elite: a typo (a 1000 kg bench) cannot pay without bound. */
    const val LEVEL_CAP = 6.0

    /** Median ratio between neighbouring floors (Novice to Elite) across the rep tables: one level of a tree movement. */
    const val STEP = 1.7

    /** Default claim target for a bodyweight movement with no tree standard: 10 reps or 30 s. */
    const val DEFAULT_TARGET_REPS = 10.0
    const val DEFAULT_TARGET_SECONDS = 30.0

    /**
     * Continuous standing for [performance] against five [floors]: linear from 0 to the first real floor, log
     * interpolated between floors so every floor lands exactly on 1..5, the last growth ratio continued above Elite,
     * capped at [LEVEL_CAP]. A null floor ("< 1") counts as already met.
     */
    fun level(performance: Double, floors: List<Double?>): Double {
        if (performance <= 0.0) return 0.0
        val real = floors.filterNotNull()
        val met = floors.size - real.size
        if (performance < real[0]) return met + performance / real[0]
        for (i in 0 until real.lastIndex) {
            if (performance < real[i + 1]) return met + 1 + i + ln(performance / real[i]) / ln(real[i + 1] / real[i])
        }
        val growth = real[real.lastIndex] / real[real.lastIndex - 1]
        return (met + real.size + ln(performance / real.last()) / ln(growth)).coerceAtMost(LEVEL_CAP)
    }

    /** Pull-ups and dips also have a rep table: an unloaded set takes the better of the two readings. */
    val repTwin: Map<Table, Table> = mapOf(Table.PULL_UP to Table.PULL_UP_REPS, Table.DIP to Table.DIP_REPS)

    /** Movements with a table of their own, by lowercase catalogue or skill-tree name. */
    private val BY_NAME: Map<String, Table> = buildMap {
        listOf("back squat", "front squat", "pause squat", "heavy squat", "double-bodyweight squat", "triple-bodyweight squat")
            .forEach { put(it, Table.SQUAT) }
        listOf(
            "bench press", "close-grip bench press", "volume bench press", "paused bench press", "heavy bench press",
            "double-bodyweight bench press",
        ).forEach { put(it, Table.BENCH) }
        listOf("deadlift", "sumo deadlift", "volume deadlift", "double-bodyweight deadlift", "heavy deadlift", "triple-bodyweight deadlift")
            .forEach { put(it, Table.DEADLIFT) }
        listOf("overhead press", "volume overhead press", "bodyweight overhead press", "heavy overhead press", "half-again overhead press")
            .forEach { put(it, Table.OVERHEAD_PRESS) }
        listOf("pull-up", "chin-up", "weighted pull-up", "weighted chin-up", "assisted pull-up", "assisted chin-up")
            .forEach { put(it, Table.PULL_UP) }
        listOf("dip", "parallel bar dip", "weighted dip", "assisted dip").forEach { put(it, Table.DIP) }
        listOf("barbell row", "pendlay row").forEach { put(it, Table.BENT_OVER_ROW) }
        put("lat pulldown", Table.LAT_PULLDOWN)
        put("seated cable row", Table.SEATED_CABLE_ROW)
        put("barbell curl", Table.BARBELL_CURL)
        put("dumbbell bench press", Table.DUMBBELL_BENCH)
        put("dumbbell shoulder press", Table.DUMBBELL_SHOULDER_PRESS)
        put("lateral raise", Table.LATERAL_RAISE)
        put("dumbbell lunge", Table.DUMBBELL_LUNGE)
        put("dumbbell row", Table.DUMBBELL_ROW)
        put("romanian deadlift", Table.ROMANIAN_DEADLIFT)
        put("hip thrust", Table.HIP_THRUST)
        put("leg press", Table.LEG_PRESS)
        put("leg extension", Table.LEG_EXTENSION)
        put("triceps pushdown", Table.TRICEPS_PUSHDOWN)
        listOf("push-up", "weighted push-up").forEach { put(it, Table.PUSH_UP_REPS) }
        listOf("inverted row", "australian pull-up").forEach { put(it, Table.INVERTED_ROW_REPS) }
        // Strength Level does not say wall or freestanding: the easier reading anchors the handstand chain.
        put("wall hspu", Table.HSPU_REPS)
        put("muscle-up", Table.MUSCLE_UP_REPS)
        put("bodyweight squat", Table.BODYWEIGHT_SQUAT_REPS)
        put("pistol squat", Table.PISTOL_REPS)
        put("lunge", Table.LUNGE_REPS)
        put("glute bridge", Table.GLUTE_BRIDGE_REPS)
        listOf("sit-up", "sit up").forEach { put(it, Table.SIT_UP_REPS) }
        put("crunch", Table.CRUNCH_REPS)
        put("hanging leg raise", Table.HANGING_LEG_RAISE_REPS)
        listOf("plank", "weighted plank").forEach { put(it, Table.PLANK) }
    }

    fun tableFor(exerciseName: String): Table? = BY_NAME[key(exerciseName)]

    /** Where a table-less bodyweight movement finds equivalent reps, by pattern: its share against the anchor's. */
    private val REP_ANCHORS: Map<MovementPattern, Pair<Table, String>> = mapOf(
        MovementPattern.HORIZONTAL_PUSH to (Table.PUSH_UP_REPS to "push-up"),
        MovementPattern.VERTICAL_PULL to (Table.PULL_UP_REPS to "pull-up"),
        MovementPattern.HORIZONTAL_PULL to (Table.INVERTED_ROW_REPS to "inverted row"),
        MovementPattern.LUNGE to (Table.LUNGE_REPS to "lunge"),
    )

    /** A bodyweight movement's equivalent-rep anchor ([Table] and its movement's name), or null. */
    fun repAnchor(exerciseName: String, hold: Boolean): Pair<Table, String>? {
        val pattern = MuscleMap.profile(exerciseName)?.pattern ?: return null
        if (hold) return if (pattern == MovementPattern.CORE) Table.PLANK to "plank" else null
        return REP_ANCHORS[pattern]
    }

    /**
     * The table an externally loaded movement with no table of its own is compared with: its pattern's reference,
     * and for isolation work the reference of its dominant muscle. Null for core work and unprofiled movements,
     * which fall to the tier rule.
     *
     * shortcut: one reference per pattern; add a movement's own table when the fallback misjudges a popular lift.
     */
    fun patternTable(exerciseName: String, perDumbbell: Boolean): Table? {
        val profile = MuscleMap.profile(exerciseName) ?: return null
        return when (profile.pattern) {
            MovementPattern.SQUAT -> if (perDumbbell) Table.DUMBBELL_LUNGE else Table.SQUAT
            MovementPattern.HINGE -> if (perDumbbell) Table.DUMBBELL_LUNGE else Table.ROMANIAN_DEADLIFT
            MovementPattern.LUNGE -> Table.DUMBBELL_LUNGE
            MovementPattern.HORIZONTAL_PUSH -> if (perDumbbell) Table.DUMBBELL_BENCH else Table.BENCH
            MovementPattern.VERTICAL_PUSH -> if (perDumbbell) Table.DUMBBELL_SHOULDER_PRESS else Table.OVERHEAD_PRESS
            MovementPattern.HORIZONTAL_PULL -> if (perDumbbell) Table.DUMBBELL_ROW else Table.BENT_OVER_ROW
            MovementPattern.VERTICAL_PULL -> Table.LAT_PULLDOWN
            MovementPattern.ISOLATION -> isolationTable(profile.muscles, perDumbbell)
            MovementPattern.CORE -> null
        }
    }

    private fun isolationTable(muscles: Map<Muscle, Double>, perDumbbell: Boolean): Table? =
        when (muscles.maxByOrNull { it.value }?.key) {
            Muscle.BICEPS, Muscle.BRACHIALIS, Muscle.FOREARMS -> if (perDumbbell) Table.DUMBBELL_CURL else Table.BARBELL_CURL
            Muscle.TRICEPS -> Table.TRICEPS_PUSHDOWN
            // A shrug moves deadlift loads: on the lateral-raise table it would sit at the cap every set.
            Muscle.TRAPS -> Table.DEADLIFT
            Muscle.FRONT_DELTS, Muscle.SIDE_DELTS, Muscle.REAR_DELTS, Muscle.ROTATOR_CUFF, Muscle.NECK,
            Muscle.RHOMBOIDS, Muscle.SERRATUS -> Table.LATERAL_RAISE
            Muscle.UPPER_CHEST, Muscle.MID_CHEST, Muscle.LOWER_CHEST -> if (perDumbbell) Table.DUMBBELL_BENCH else Table.BENCH
            Muscle.LATS -> Table.LAT_PULLDOWN
            Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.ADDUCTORS, Muscle.ABDUCTORS, Muscle.CALVES,
            Muscle.TIBIALIS, Muscle.HIP_FLEXORS -> Table.LEG_EXTENSION
            else -> null
        }

    // ---------------------------------------------------------------- the skill tree

    /** Table-backed skills that anchor their prerequisite chains, with the table each reads. */
    private val ANCHORS: Map<String, Table> = mapOf(
        "Australian Pull-up" to Table.INVERTED_ROW_REPS,
        "Pull-up" to Table.PULL_UP,
        "Push-up" to Table.PUSH_UP_REPS,
        "Parallel Bar Dip" to Table.DIP,
        "Wall HSPU" to Table.HSPU_REPS,
        "Muscle-up" to Table.MUSCLE_UP_REPS,
        "Bodyweight Squat" to Table.BODYWEIGHT_SQUAT_REPS,
        "Pistol Squat" to Table.PISTOL_REPS,
        "Hanging Leg Raise" to Table.HANGING_LEG_RAISE_REPS,
    )

    /** Which group an unanchored chain borrows its offset and women's ratio from. */
    enum class Group { UPPER, LEGS, CORE }

    private val GROUP_TABLES: Map<Group, List<Table>> = mapOf(
        Group.UPPER to listOf(
            Table.PUSH_UP_REPS, Table.PULL_UP_REPS, Table.DIP_REPS, Table.INVERTED_ROW_REPS, Table.HSPU_REPS,
            Table.MUSCLE_UP_REPS,
        ),
        Group.LEGS to listOf(Table.BODYWEIGHT_SQUAT_REPS, Table.PISTOL_REPS, Table.LUNGE_REPS, Table.GLUTE_BRIDGE_REPS),
        Group.CORE to listOf(Table.SIT_UP_REPS, Table.CRUNCH_REPS, Table.HANGING_LEG_RAISE_REPS, Table.PLANK),
    )

    fun groupOf(line: String): Group = when (line) {
        "Legs" -> Group.LEGS
        "Core", "Mobility" -> Group.CORE
        else -> Group.UPPER
    }

    fun groupOf(muscleGroup: MuscleGroup): Group = when (muscleGroup) {
        MuscleGroup.PUSH, MuscleGroup.PULL -> Group.UPPER
        MuscleGroup.LEGS -> Group.LEGS
        else -> Group.CORE
    }

    /** A table's level at [figure] reps (or seconds) of the bare movement, the better reading for pull-ups and dips. */
    fun bareLevel(table: Table, figure: Double, sex: Sex): Double {
        if (table.kind != Kind.LOAD) return level(figure, table.floors(sex))
        val byLoad = level(ProgramRules.e1rm(1.0, figure.toInt()), table.floors(sex))
        return repTwin[table]?.let { maxOf(byLoad, level(figure, it.floors(sex))) } ?: byLoad
    }

    /** An anchor's level at its own claim target minus its tier. */
    private fun anchorOffset(skill: Skills.SkillDef, table: Table, sex: Sex): Double =
        bareLevel(table, skill.target.toDouble(), sex) - skill.tier

    private val offsets: Map<Sex, Map<String, Double>> by lazy {
        Sex.entries.associateWith { sex ->
            ANCHORS.mapNotNull { (name, table) -> Skills.forName(name)?.let { name to anchorOffset(it, table, sex) } }.toMap()
        }
    }

    /** The mean male anchor offset of a group: what an unanchored chain in it is assumed to be off by. */
    fun groupOffset(group: Group): Double {
        val inGroup = ANCHORS.keys.filter { name -> Skills.forName(name)?.let { groupOf(it.line) } == group }
        val values = inGroup.mapNotNull { offsets.getValue(Sex.MALE)[it] }
        return if (values.isEmpty()) 0.0 else values.average()
    }

    /** Women's target as a share of men's, Intermediate to Elite, across a group's tables. */
    fun femaleRatio(group: Group): Double = GROUP_TABLES.getValue(group).flatMap { table ->
        val m = table.floors(Sex.MALE)
        val f = table.floors(Sex.FEMALE)
        (2..4).mapNotNull { i -> f[i]?.let { fv -> m[i]?.let { fv / it } } }
    }.average()

    private val skillsByKey: Map<String, Skills.SkillDef> by lazy { Skills.ALL.associateBy { key(it.name) } }

    /** The skill-tree movement called [exerciseName], any case. */
    fun skill(exerciseName: String): Skills.SkillDef? = skillsByKey[key(exerciseName)]

    private val graph: Map<String, List<String>> by lazy { Skills.ALL.associate { it.name to it.prerequisites } }
    private val children: Map<String, List<String>> by lazy {
        Skills.ALL.flatMap { skill -> skill.prerequisites.map { it to skill.name } }.groupBy({ it.first }, { it.second })
    }

    /**
     * The nearest anchor in the prerequisite graph: ancestors first, then descendants, then any skill that shares a
     * descendant (Freestanding Handstand and Wall HSPU both lead to Handstand Push-up); null when none is reachable.
     */
    fun anchorFor(skillName: String): String? =
        nearest(skillName) { graph[it].orEmpty() }
            ?: nearest(skillName) { children[it].orEmpty() }
            ?: nearest(skillName) { graph[it].orEmpty() + children[it].orEmpty() }

    private fun nearest(start: String, next: (String) -> List<String>): String? {
        if (start in ANCHORS) return start
        val seen = mutableSetOf(start)
        var frontier = listOf(start)
        while (frontier.isNotEmpty()) {
            val step = frontier.flatMap(next).filter { seen.add(it) }
            step.firstOrNull { it in ANCHORS }?.let { return it }
            frontier = step
        }
        return null
    }

    /** Where clearing a tree movement's standard puts the lifter, and the figure that standard asks of them. */
    data class TreeStandard(val atStandard: Double, val target: Double)

    /** [skill]'s standard for [sex]: its tier, corrected by its chain's anchor, or by its group when it has none. */
    fun treeStandard(skill: Skills.SkillDef, sex: Sex): TreeStandard {
        val target = skill.target.toDouble().takeIf { it > 0.0 }
            ?: if (skill.metric == Skills.Metric.SECONDS) DEFAULT_TARGET_SECONDS else DEFAULT_TARGET_REPS
        val anchor = anchorFor(skill.name)
        if (anchor != null) return TreeStandard(skill.tier + offsets.getValue(sex).getValue(anchor), target)
        return unanchored(skill.tier, target, groupOf(skill.line), sex)
    }

    /** A movement with no chain to an anchor: its group's mean offset, and women's target scaled by the group ratio. */
    fun unanchored(tier: Int, target: Double, group: Group, sex: Sex): TreeStandard =
        TreeStandard(tier + groupOffset(group), if (sex == Sex.FEMALE) target * femaleRatio(group) else target)

    /** Standing on a tree-style standard: one [STEP] of performance per level, at most one level past the standard. */
    fun treeLevel(performance: Double, standard: TreeStandard): Double {
        if (performance <= 0.0) return 0.0
        val raw = standard.atStandard + ln(performance / standard.target) / ln(STEP)
        return raw.coerceIn(0.0, minOf(standard.atStandard + 1.0, LEVEL_CAP))
    }

    private fun key(name: String) = name.trim().lowercase()
}
