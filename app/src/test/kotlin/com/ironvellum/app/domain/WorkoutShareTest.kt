package com.ironvellum.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class WorkoutShareTest {

    // The card writes its date and thousands in the default locale: pin English so the expected text is the same on any machine.
    private val savedLocale = java.util.Locale.getDefault()

    @org.junit.Before
    fun english() = java.util.Locale.setDefault(java.util.Locale.ENGLISH)

    @org.junit.After
    fun restoreLocale() = java.util.Locale.setDefault(savedLocale)

    private val zone: ZoneId = ZoneId.of("UTC")
    private val started = 1_758_000_000_000L
    private val finished = started + 47 * 60_000L

    private val g = WorkoutShare.HIT
    private val y = WorkoutShare.UNDER
    private val b = WorkoutShare.SKIPPED
    private val p = WorkoutShare.PEAK

    /** A movement's peak, with the set positions that set it. */
    private fun peak(name: String, vararg setIndexes: Int) = SessionPeaks.Peak(
        exerciseName = name,
        count = setIndexes.size,
        setIndex = setIndexes.firstOrNull() ?: 0,
        figure = 5,
        weightKg = 80.0,
        isHold = false,
        kind = RepMax.Kind.MORE_REPS,
        was = RepMax.Mark(4, 80.0),
        xp = 15,
        setIndexes = setIndexes.toSet(),
    )

    private fun session(
        title: String = "",
        note: String = "",
        privateNote: String = "",
        xp: Int = 248,
        strength: Int = 1204,
        minutes: Long? = 47,
    ) = WorkoutSession(
        id = 1,
        label = "Push Day",
        startedAtMs = started,
        completedAtMs = minutes?.let { started + it * 60_000L },
        xpAwarded = xp,
        strengthScore = strength,
        title = title,
        note = note,
        privateNote = privateNote,
    )

    private fun exercise(
        id: Long,
        name: String,
        metric: ExerciseMetric = ExerciseMetric.REPS,
        weighted: Boolean = false,
    ) = Exercise(id = id, name = name, muscleGroup = MuscleGroup.PUSH, isWeighted = weighted, metric = metric)

    private fun set(
        exerciseId: Long,
        name: String,
        index: Int,
        reps: Int,
        weightKg: Double? = null,
        position: Int = 0,
        done: Boolean = true,
        durationSec: Int? = null,
        distanceM: Double? = null,
        grade: String? = null,
        modifiers: String = "",
        warmup: Boolean = false,
    ) = SessionSet(
        id = index.toLong() + exerciseId * 100,
        exerciseId = exerciseId,
        exerciseName = name,
        exercisePosition = position,
        setIndex = index,
        reps = reps,
        weightKg = weightKg,
        modifiers = modifiers,
        done = done,
        durationSec = durationSec,
        distanceM = distanceM,
        grade = grade,
        kind = if (warmup) SetKind.WARMUP else SetKind.WORKING,
    )

    private fun card(
        sets: List<SessionSet>,
        catalogue: List<Exercise>,
        session: WorkoutSession = session(),
        peaks: List<SessionPeaks.Peak> = emptyList(),
        targets: Map<Long, Int> = emptyMap(),
        notes: Map<Long, String> = emptyMap(),
        includeNotes: Boolean = false,
    ): String = WorkoutShare.format(
        session,
        sets,
        catalogue.associateBy { it.id },
        zone,
        peaks = peaks,
        targets = targets,
        exerciseNotes = notes,
        includeNotes = includeNotes,
    )

    @Test
    fun `per exercise units override global without changing stored kilograms`() {
        val bench = exercise(1, "Bench Press", weighted = true)
        val leg = exercise(2, "Leg Press", weighted = true)
        val sets = listOf(set(1, "Bench Press", 0, 5, 100.0), set(2, "Leg Press", 0, 5, 100.0, position = 1))
        val catalogue = listOf(bench, leg).associateBy { it.id }
        val mixed = WorkoutShare.format(session(), sets, catalogue, zone, unit = LoadUnit.LB,
            exerciseUnits = mapOf("bench press" to LoadUnit.KG, "leg press" to LoadUnit.LB))
        assertTrue(mixed, "100kg (220.5 lb)" in mixed)
        assertTrue(mixed, "220.5lb\n" in mixed)
        val legacy = WorkoutShare.format(session(), sets, catalogue, zone, unit = LoadUnit.LB)
        assertFalse(legacy, "100kg" in legacy)
        assertEquals(2, "220.5lb".toRegex().findAll(legacy).count())
        assertTrue(sets.all { it.weightKg == 100.0 })
        val inverse = WorkoutShare.format(session(), listOf(set(1, "Bench Press", 0, 5, 45.359237)), catalogue, zone,
            unit = LoadUnit.KG, exerciseUnits = mapOf("bench press" to LoadUnit.LB))
        assertTrue(inverse, "100lb (45.36 kg)" in inverse)
    }

    @Test
    fun `mixed unit assistance distinguishes zero from unknown`() {
        val machine = exercise(1, "Assisted Pull-up", weighted = true)
        fun share(weight: Double?) = WorkoutShare.format(session(), listOf(set(1, machine.name, 0, 5, weight)),
            mapOf(1L to machine), zone, unit = LoadUnit.KG, exerciseUnits = mapOf("assisted pull-up" to LoadUnit.LB))
        assertTrue(share(0.0), "0lb (0 kg) assistance" in share(0.0))
        assertFalse(share(null), "assistance" in share(null))
    }

    @Test
    fun `a variation is named on its line and the plain lift is not`() {
        val pushUp = exercise(1, "Push-up")
        val sets = List(3) { set(1, "Push-up", it, 12, modifiers = "deficit") } +
            List(3) { set(1, "Push-up", it, 20, position = 1) }
        val text = card(sets, listOf(pushUp))
        val lines = text.lines()
        assertTrue(text, "Push-up · deficit" in lines)
        assertTrue(text, "Push-up" in lines)
    }

    @Test
    fun `every token of a combination is named, sorted, and tempo is left out`() {
        val pushUp = exercise(1, "Push-up")
        val text = card(List(3) { set(1, "Push-up", it, 8, modifiers = "tempo, deficit, archer") }, listOf(pushUp))
        assertTrue(text, "Push-up · archer, deficit" in text.lines())
    }

    /** The approved preview, line for line. */
    @Test
    fun `the card is the approved grid`() {
        val bench = exercise(1, "Bench Press", weighted = true)
        val ohp = exercise(2, "Overhead Press", weighted = true)
        val dip = exercise(3, "Dip")
        val raise = exercise(4, "Lateral Raise", weighted = true)
        val plank = exercise(5, "Plank", ExerciseMetric.HOLD)
        val sets = List(5) { set(1, "Bench Press", it, 5, 80.0) } +
            List(4) { set(2, "Overhead Press", it, if (it == 3) 4 else if (it == 2) 7 else 6, 45.0, position = 1) } +
            List(3) { set(3, "Dip", it, 10, 10.0, position = 2) } +
            List(3) { set(4, "Lateral Raise", it, 15, 8.0, position = 3, done = it < 2) } +
            listOf(60, 45, 60).mapIndexed { i, s -> set(5, "Plank", i, 0, durationSec = s, position = 4) }
        val text = card(
            sets,
            listOf(bench, ohp, dip, raise, plank),
            session(title = "Push day", xp = 214, strength = 380, minutes = 52),
            peaks = listOf(peak("Bench Press", 4)),
            targets = mapOf(1L to 5, 2L to 6, 3L to 10, 4L to 15, 5L to 60),
        )
        assertEquals(
            "Ironvellum · Push day · 16 Sep\n" +
                "\n" +
                "Bench Press · 80kg\n" +
                "$g$g$g$g$p 5 × 5\n" +
                "\n" +
                "Overhead Press · 45kg\n" +
                "$g$g$g$y 6/6/7/4\n" +
                "\n" +
                "Dip · +10kg\n" +
                "$g$g$g 3 × 10\n" +
                "\n" +
                "Lateral Raise · 8kg\n" +
                "$g$g$b 15/15\n" +
                "\n" +
                "Plank\n" +
                "$g$y$g 60/45/60s\n" +
                "\n" +
                "52:00 · 17 sets · +214 XP · 380 STR",
            text,
        )
    }

    @Test
    fun `squares are green when hit, yellow when under, black when not done`() {
        val text = card(
            listOf(
                set(1, "Push-up", 0, 12),
                set(1, "Push-up", 1, 9),
                set(1, "Push-up", 2, 12, done = false),
                set(1, "Push-up", 3, 15),
            ),
            listOf(exercise(1, "Push-up")),
            targets = mapOf(1L to 12),
        )
        assertTrue(text, text.contains("Push-up\n$g$y$b$g 12/9/15"))
    }

    @Test
    fun `warm-up sets get no square`() {
        val text = card(
            listOf(
                set(1, "Bench Press", 0, 8, 40.0, done = false, warmup = true),
                set(1, "Bench Press", 1, 5, 80.0),
                set(1, "Bench Press", 2, 5, 80.0),
            ),
            listOf(exercise(1, "Bench Press", weighted = true)),
            targets = mapOf(1L to 5),
        )
        assertTrue(text, text.contains("Bench Press · 80kg\n$g$g 5/5"))
        assertFalse(text, text.contains(b))
    }

    @Test
    fun `a movement with only warm-ups has no line`() {
        val text = card(
            listOf(set(1, "Bench Press", 0, 8, 40.0, done = false, warmup = true), set(2, "Push-up", 0, 12, position = 1)),
            listOf(exercise(1, "Bench Press", weighted = true), exercise(2, "Push-up")),
        )
        assertFalse(text, text.contains("Bench"))
        assertTrue(text, text.contains("Push-up\n$g 12"))
    }

    @Test
    fun `with no target known a done set is green`() {
        val text = card(listOf(set(1, "Push-up", 0, 3), set(1, "Push-up", 1, 1)), listOf(exercise(1, "Push-up")))
        assertTrue(text, text.contains("Push-up\n$g$g 3/1"))
    }

    @Test
    fun `an unticked set is prescribed and not done`() {
        val text = card(
            listOf(set(1, "Push-up", 0, 12), set(1, "Push-up", 1, 12, done = false)),
            listOf(exercise(1, "Push-up")),
            targets = mapOf(1L to 12),
        )
        assertTrue(text, text.contains("Push-up\n$g$b 12"))
    }

    @Test
    fun `added load on bodyweight reads with a plus and a lifted weight reads plain`() {
        val dip = exercise(1, "Dip")
        val press = exercise(2, "Dumbbell Shoulder Press", weighted = true)
        val text = card(
            List(3) { set(1, "Dip", it, 8, 10.0) } + List(3) { set(2, "Dumbbell Shoulder Press", it, 5, 18.0, position = 1) },
            listOf(dip, press),
        )
        assertTrue(text, text.contains("Dip · +10kg\n$g$g$g 3 × 8"))
        assertTrue(text, text.contains("Dumbbell Shoulder Press · 18kg\n$g$g$g 3 × 5"))
        assertFalse(text, text.contains("+18"))
    }

    @Test
    fun `pure bodyweight prints no load and the top load wins`() {
        val bare = card(List(3) { set(1, "Push-up", it, 12) }, listOf(exercise(1, "Push-up")))
        assertTrue(bare, bare.contains("Push-up\n$g$g$g 3 × 12"))
        assertFalse(bare, bare.contains("kg"))

        val ramp = card(
            listOf(set(1, "Dip", 0, 6, 20.0), set(1, "Dip", 1, 6, 22.5), set(1, "Dip", 2, 6)),
            listOf(exercise(1, "Dip")),
        )
        assertTrue(ramp, ramp.contains("Dip · top +22.5kg\n$g$g$g 3 × 6"))
    }

    @Test
    fun `assisted share selects least known support and its effort`() {
        val machine = exercise(1, "Assisted Pull-up", weighted = true)
        fun share(vararg sets: SessionSet) = WorkoutShare.format(session(), sets.toList(), mapOf(1L to machine), zone, includeEffort = true)
        val varied = share(set(1, machine.name, 0, 5, 70.0).copy(rpe = 6),
            set(1, machine.name, 1, 5, 60.0).copy(rpe = 9),
            set(1, machine.name, 2, 5).copy(rpe = 10))
        assertTrue(varied, varied.contains("Assisted Pull-up · top 60kg assistance\n$g$g$g 3 × 5 · RPE 9"))
        val zero = share(set(1, machine.name, 0, 5).copy(rpe = 10), set(1, machine.name, 1, 5, 0.0).copy(rpe = 8))
        assertTrue(zero, zero.contains("Assisted Pull-up · 0kg assistance\n$g$g 5/5 · RPE 8"))
        val unknown = share(set(1, machine.name, 0, 5).copy(rpe = 7))
        assertTrue(unknown, unknown.contains("Assisted Pull-up\n$g 5"))
        assertFalse(unknown, unknown.contains("0kg assistance"))
        assertTrue(unknown, unknown.contains("RPE 7"))
    }

    /** The isolation step is 1.25 kg, so a real load can sit on a quarter kilo. */
    @Test
    fun `a quarter-kilo load is printed, not rounded`() {
        val text = card(
            List(3) { set(1, "Lateral Raise", it, 8, 8.75) },
            listOf(exercise(1, "Lateral Raise", weighted = true)),
        )
        assertTrue(text, text.contains("Lateral Raise · 8.75kg\n$g$g$g 3 × 8"))
    }

    @Test
    fun `a hold scores its seconds against the target seconds`() {
        val plank = exercise(1, "Plank", ExerciseMetric.HOLD)
        val text = card(
            listOf(
                set(1, "Plank", 0, 0, durationSec = 60),
                set(1, "Plank", 1, 0, durationSec = 45),
                set(1, "Plank", 2, 0, durationSec = 60, done = false),
            ),
            listOf(plank),
            targets = mapOf(1L to 60),
        )
        assertTrue(text, text.contains("Plank\n$g$y$b 60/45s"))
    }

    @Test
    fun `a weighted hold carries its added load`() {
        val text = card(
            listOf(set(1, "L-sit", 0, 0, 5.0, durationSec = 20), set(1, "L-sit", 1, 0, 5.0, durationSec = 20)),
            listOf(exercise(1, "L-sit", ExerciseMetric.HOLD)),
            targets = mapOf(1L to 20),
        )
        assertTrue(text, text.contains("L-sit · +5kg\n$g$g 20/20s"))
    }

    @Test
    fun `a run and a climb read as one compact figure`() {
        val run = exercise(1, "Run", ExerciseMetric.DISTANCE_TIME)
        val climb = exercise(2, "Climb", ExerciseMetric.ATTEMPTS_GRADE)
        val text = card(
            listOf(
                set(1, "Run", 0, 0, distanceM = 5200.0, durationSec = 1690),
                set(2, "Climb", 0, 6, grade = "V4", position = 1),
            ),
            listOf(run, climb),
        )
        assertTrue(text, text.contains("Run · 5.2km in 28:10 · 5:25/km"))
        assertTrue(text, text.contains("Climb · 6 attempts · V4"))
        assertFalse(text, text.contains(g))
        val miles = WorkoutShare.format(
            session(),
            listOf(set(1, "Run", 0, 0, distanceM = 5200.0, durationSec = 1690)),
            mapOf(1L to run),
            zone,
            unit = LoadUnit.LB,
        )
        assertTrue(miles, miles.contains("Run · 3.23mi in 28:10 · 8:43/mi"))

        val shortKm = card(listOf(set(1, "Run", 0, 0, distanceM = 400.0, durationSec = 120)), listOf(run))
        assertTrue(shortKm, shortKm.contains("Run · 0.4km in 2:00 · 5:00/km"))
        val shortMiles = WorkoutShare.format(
            session(),
            listOf(set(1, "Run", 0, 0, distanceM = 800.0, durationSec = 240)),
            mapOf(1L to run),
            zone,
            unit = LoadUnit.LB,
        )
        assertTrue(shortMiles, shortMiles.contains("Run · 0.5mi in 4:00 · 8:03/mi"))
    }


    @Test
    fun `a timed activity keeps exact seconds`() {
        val sprint = exercise(1, "Sprint", ExerciseMetric.DURATION)
        val swim = exercise(2, "Swim", ExerciseMetric.DURATION)
        val text = card(
            listOf(set(1, "Sprint", 0, 0, durationSec = 45), set(2, "Swim", 0, 0, durationSec = 1800, position = 1)),
            listOf(sprint, swim),
        )
        assertTrue(text, text.contains("Sprint · 0:45"))
        assertTrue(text, text.contains("Swim · 30:00"))
    }

    @Test
    fun `an activity nobody did has no line`() {
        val text = card(
            listOf(set(1, "Run", 0, 0, distanceM = 5000.0, durationSec = 1500, done = false), set(2, "Push-up", 0, 12, position = 1)),
            listOf(exercise(1, "Run", ExerciseMetric.DISTANCE_TIME), exercise(2, "Push-up")),
        )
        assertFalse(text, text.contains("Run"))
    }

    @Test
    fun `exercise notes appear under their movement only when asked for`() {
        val sets = listOf(set(1, "Push-up", 0, 12), set(2, "Dip", 0, 8, position = 1))
        val catalogue = listOf(exercise(1, "Push-up"), exercise(2, "Dip"))
        val notes = mapOf(1L to "  left wrist clicked\non the last rep  ")

        val on = card(sets, catalogue, notes = notes, includeNotes = true)
        assertTrue(on, on.contains("Push-up\n$g 12\n  ↳ \"left wrist clicked on the last rep\"\n\nDip"))
        assertEquals(1, on.lines().count { it.contains("↳") })

        val off = card(sets, catalogue, notes = notes, includeNotes = false)
        assertFalse(off, off.contains("↳"))
        assertFalse(off, off.contains("wrist"))
    }

    @Test
    fun `a long note is cut to eighty characters with an ellipsis`() {
        val long = "x".repeat(200)
        val text = card(
            listOf(set(1, "Push-up", 0, 12)),
            listOf(exercise(1, "Push-up")),
            notes = mapOf(1L to long),
            includeNotes = true,
        )
        val line = text.lines().first { it.contains("↳") }
        assertEquals("  ↳ \"" + "x".repeat(79) + "…\"", line)
    }

    @Test
    fun `a blank note adds no line`() {
        val text = card(
            listOf(set(1, "Push-up", 0, 12)),
            listOf(exercise(1, "Push-up")),
            notes = mapOf(1L to "   "),
            includeNotes = true,
        )
        assertFalse(text, text.contains("↳"))
    }

    @Test
    fun `a long name is printed in full`() {
        val text = card(
            listOf(20, 15, 10).mapIndexed { i, sec -> set(1, "Advanced Tuck Front Lever", i, 0, durationSec = sec) },
            listOf(exercise(1, "Advanced Tuck Front Lever", ExerciseMetric.HOLD)),
        )
        assertTrue(text, text.contains("\nAdvanced Tuck Front Lever\n$g$g$g 20/15/10s\n"))
        assertFalse(text, text.contains("…"))
    }

    @Test
    fun `nothing is padded to a column`() {
        val text = card(
            listOf(
                set(1, "Bench Press", 0, 5, 80.0),
                set(2, "Dip", 0, 8, position = 1),
                set(3, "Run", 0, 0, distanceM = 5000.0, durationSec = 1500, position = 2),
            ),
            listOf(exercise(1, "Bench Press", weighted = true), exercise(2, "Dip"), exercise(3, "Run", ExerciseMetric.DISTANCE_TIME)),
        )
        assertFalse(text, text.contains("  "))
        assertTrue(text, text.lines().none { it != it.trimEnd() })
    }

    @Test
    fun `a lift with no load has no separator on its name line`() {
        val text = card(listOf(set(1, "Push-up", 0, 12)), listOf(exercise(1, "Push-up")))
        assertEquals("Push-up", text.lines().first { it.startsWith("Push-up") })
    }

    @Test
    fun `effort follows the figures on the second line`() {
        val text = WorkoutShare.format(
            session(),
            listOf(set(1, "Bench Press", 0, 5, 80.0).copy(rpe = 8)),
            mapOf(1L to exercise(1, "Bench Press", weighted = true)),
            zone,
            includeEffort = true,
        )
        assertTrue(text, text.contains("Bench Press · 80kg\n$g 5 · RPE 8\n"))
    }

    @Test
    fun `pounds keep their unit on the name line`() {
        val text = WorkoutShare.format(
            session(),
            listOf(set(1, "Bench Press", 0, 5, 100.0)),
            mapOf(1L to exercise(1, "Bench Press", weighted = true)),
            zone,
            unit = LoadUnit.LB,
        )
        assertTrue(text, text.contains("Bench Press · 220.5lb\n$g 5"))
    }

    @Test
    fun `a pull day reads as two lines per lift`() {
        val sets = listOf(4, 3, 3, 2).mapIndexed { i, r -> set(1, "Pull-up", i, r, 17.7) } +
            listOf(20, 15, 10).mapIndexed { i, sec -> set(2, "Advanced Tuck Front Lever", i, 0, durationSec = sec, position = 1) } +
            listOf(9, 6, 4).mapIndexed { i, r -> set(3, "Chin-up", i, r, 7.7, position = 2) } +
            listOf(8, 6, 6).mapIndexed { i, r -> set(4, "Lateral Raise", i, r, 11.5, position = 3) } +
            List(3) { set(5, "Hanging Knee Raise", it, 10, position = 4) }
        val text = card(
            sets,
            listOf(
                exercise(1, "Pull-up"),
                exercise(2, "Advanced Tuck Front Lever", ExerciseMetric.HOLD),
                exercise(3, "Chin-up"),
                exercise(4, "Lateral Raise", weighted = true),
                exercise(5, "Hanging Knee Raise"),
            ),
            session(title = "Pull", xp = 353, strength = 602, minutes = 49),
            peaks = listOf(peak("Hanging Knee Raise", 0)),
            targets = mapOf(1L to 5, 2L to 10, 3L to 9, 4L to 10, 5L to 10),
        )
        assertEquals(
            "Ironvellum · Pull · 16 Sep\n" +
                "\n" +
                "Pull-up · +17.7kg\n" +
                "$y$y$y$y 4/3/3/2\n" +
                "\n" +
                "Advanced Tuck Front Lever\n" +
                "$g$g$g 20/15/10s\n" +
                "\n" +
                "Chin-up · +7.7kg\n" +
                "$g$y$y 9/6/4\n" +
                "\n" +
                "Lateral Raise · 11.5kg\n" +
                "$y$y$y 8/6/6\n" +
                "\n" +
                "Hanging Knee Raise\n" +
                "$p$g$g 3 × 10\n" +
                "\n" +
                "49:00 · 16 sets · +353 XP · 602 STR",
            text,
        )
    }

    @Test
    fun `a record is marked on its own movement only`() {
        val sets = listOf(set(1, "Push-up", 0, 12), set(2, "Dip", 0, 8, position = 1))
        val catalogue = listOf(exercise(1, "Push-up"), exercise(2, "Dip"))
        val text = card(sets, catalogue, peaks = listOf(peak("push-up", 0)))
        assertEquals(text, 1, text.split(p).size - 1)
        assertTrue(text, text.contains("Push-up\n$p 12"))
        assertFalse(card(sets, catalogue).contains(p))
    }

    @Test
    fun `the footer drops its zero parts`() {
        val sets = listOf(set(1, "Push-up", 0, 12))
        val catalogue = listOf(exercise(1, "Push-up"))
        assertTrue(card(sets, catalogue, session(xp = 0, strength = 0)).endsWith("\n\n47:00 · 1 set"))
        assertTrue(card(sets, catalogue, session(xp = 120, strength = 0)).endsWith("47:00 · 1 set · +120 XP"))
        assertTrue(card(sets, catalogue, session(xp = 0, strength = 910)).endsWith("47:00 · 1 set · 910 STR"))
        assertTrue(card(sets, catalogue, session(xp = 248, strength = 1204, minutes = null)).endsWith("1 set · +248 XP · 1,204 STR"))
        val bare = card(sets, catalogue, session(xp = 0, strength = 0, minutes = null))
        assertFalse(bare, bare.contains("min"))
        assertFalse(bare, bare.contains("XP"))
        assertEquals(bare.trimEnd(), bare)
    }

    @Test
    fun `a record set is a trophy even when it is under the target`() {
        val text = card(
            listOf(set(1, "Push-up", 0, 12), set(1, "Push-up", 1, 15), set(1, "Push-up", 2, 9), set(1, "Push-up", 3, 9)),
            listOf(exercise(1, "Push-up")),
            peaks = listOf(peak("Push-up", 2)),
            targets = mapOf(1L to 12),
        )
        assertTrue(text, text.contains("Push-up\n$g$g$p$y 12/15/9/9"))
    }

    @Test
    fun `a trophy needs a done set at that position`() {
        val text = card(
            listOf(set(1, "Push-up", 0, 12), set(1, "Push-up", 1, 12, done = false)),
            listOf(exercise(1, "Push-up")),
            peaks = listOf(peak("Push-up", 1)),
        )
        assertTrue(text, text.contains("Push-up\n$g$b 12"))
        assertFalse(text, text.contains(p))
    }

    @Test
    fun `beating the target by reps or seconds is still green`() {
        val reps = card(
            listOf(set(1, "Push-up", 0, 12), set(1, "Push-up", 1, 15)),
            listOf(exercise(1, "Push-up")),
            targets = mapOf(1L to 12),
        )
        assertTrue(reps, reps.contains("Push-up\n$g$g 12/15"))
        val hold = card(
            listOf(set(1, "Plank", 0, 0, durationSec = 60), set(1, "Plank", 1, 0, durationSec = 75)),
            listOf(exercise(1, "Plank", ExerciseMetric.HOLD)),
            targets = mapOf(1L to 60),
        )
        assertTrue(hold, hold.contains("Plank\n$g$g 60/75s"))
    }

    @Test
    fun `a varied load reads as the top one`() {
        val bench = exercise(1, "Bench Press", weighted = true)
        val text = card(
            listOf(set(1, "Bench Press", 0, 5, 80.0), set(1, "Bench Press", 1, 5, 82.5), set(1, "Bench Press", 2, 4, 85.0)),
            listOf(bench),
        )
        assertTrue(text, text.contains("Bench Press · top 85kg\n$g$g$g 5/5/4"))
    }

    @Test
    fun `uniform sets read as a product from three and as a list below`() {
        val text = card(
            List(3) { set(1, "Push-up", it, 10) } +
                List(2) { set(2, "Dip", it, 8, position = 1) } +
                listOf(set(3, "Row", 0, 12, position = 2)) +
                listOf(set(4, "Curl", 0, 10, position = 3), set(4, "Curl", 1, 9, position = 3), set(4, "Curl", 2, 10, position = 3)),
            listOf(exercise(1, "Push-up"), exercise(2, "Dip"), exercise(3, "Row"), exercise(4, "Curl")),
        )
        assertTrue(text, text.contains("Push-up\n$g$g$g 3 × 10"))
        assertTrue(text, text.contains("Dip\n$g$g 8/8"))
        assertTrue(text, text.contains("Row\n$g 12"))
        assertTrue(text, text.contains("Curl\n$g$g$g 10/9/10"))
    }

    @Test
    fun `a uniform hold reads as a product of seconds`() {
        val text = card(
            List(3) { set(1, "Plank", it, 0, durationSec = 60) },
            listOf(exercise(1, "Plank", ExerciseMetric.HOLD)),
        )
        assertTrue(text, text.contains("Plank\n$g$g$g 3 × 60s"))
    }

    @Test
    fun `no key line and no star ever ride along`() {
        val text = card(
            listOf(set(1, "Push-up", 0, 15), set(1, "Push-up", 1, 12)),
            listOf(exercise(1, "Push-up")),
            peaks = listOf(peak("Push-up", 1)),
            targets = mapOf(1L to 12),
        )
        assertTrue(text, text.contains("Push-up\n$g$p 15/12"))
        assertTrue(text, text.endsWith("47:00 · 2 sets · +248 XP · 1,204 STR"))
        assertFalse(text, text.contains("★") || text.contains("peak") || text.contains("rite"))
    }

    @Test
    fun `the footer counts done working sets only`() {
        val text = card(
            listOf(
                set(1, "Bench Press", 0, 8, 40.0, warmup = true),
                set(1, "Bench Press", 1, 5, 80.0),
                set(1, "Bench Press", 2, 5, 80.0),
                set(1, "Bench Press", 3, 5, 80.0, done = false),
            ),
            listOf(exercise(1, "Bench Press", weighted = true)),
        )
        assertTrue(text, text.endsWith("47:00 · 2 sets · +248 XP · 1,204 STR"))
    }

    /**
     * The private note is the one field the app promises never leaves the
     * device. A share card is the most direct way to break that promise.
     */
    @Test
    fun `the private note never reaches the card`() {
        val text = card(
            listOf(set(1, "Push-up", 0, 12)),
            listOf(exercise(1, "Push-up")),
            session(note = "felt strong", privateNote = "shoulder twinge, see physio"),
        )
        assertFalse(text, text.contains("physio"))
        assertTrue(text, text.endsWith("“felt strong”"))
    }

    @Test
    fun `a named trial is titled by its name, not its rite`() {
        val text = card(emptyList(), emptyList(), session(title = "Dungeon Raid"))
        assertTrue(text, text.startsWith("Ironvellum · Dungeon Raid · 16 Sep"))
        assertFalse(text, text.contains("Push Day"))
        assertTrue(card(emptyList(), emptyList()).startsWith("Ironvellum · Push Day · 16 Sep"))
    }


    @Test
    fun `totals count done sets and keep held seconds apart from reps`() {
        val plank = exercise(2, "Plank", ExerciseMetric.HOLD)
        val totals = WorkoutShare.totals(
            listOf(
                set(1, "Push-up", 0, 12),
                set(1, "Push-up", 1, 10, done = false),
                set(2, "Plank", 0, 0, durationSec = 40, position = 1),
            ),
            mapOf(1L to exercise(1, "Push-up"), 2L to plank),
        )
        assertEquals(WorkoutShare.Totals(sets = 2, reps = 12, heldSeconds = 40, movedKg = 0), totals)
    }

    /** A hold's seconds sit in the reps field of an old archive; they are time, not reps. */
    @Test
    fun `hold seconds are reported as time, not added to the rep total`() {
        val totals = WorkoutShare.totals(
            listOf(
                set(1, "Push-up", 0, 26),
                set(2, "Hollow Hold", 0, 45, position = 1),
                set(2, "Hollow Hold", 1, 30, position = 1),
            ),
            mapOf(1L to exercise(1, "Push-up"), 2L to exercise(2, "Hollow Hold")),
        )
        assertEquals(26, totals.reps)
        assertEquals(75, totals.heldSeconds)
    }

    /** Kilograms moved counts barbell and dumbbell work only, never added load on a bodyweight move. */
    @Test
    fun `kilograms moved sums loaded lifts and skips belts`() {
        val squat = Exercise(id = 2, name = "Back Squat", muscleGroup = MuscleGroup.LEGS, isWeighted = true)
        val totals = WorkoutShare.totals(
            listOf(
                set(2, "Back Squat", 0, 5, weightKg = 100.0),
                set(2, "Back Squat", 1, 5, weightKg = 100.0),
                set(1, "Pull-up", 0, 5, weightKg = 20.0, position = 1),
            ),
            mapOf(1L to exercise(1, "Pull-up"), 2L to squat),
        )
        assertEquals(1000, totals.movedKg)
    }

    @Test
    fun `negative external loads never subtract from moved kilograms`() {
        val bench = exercise(1, "Bench Press", weighted = true)
        val sets = listOf(set(1, "Bench Press", 0, 5, -20.0), set(1, "Bench Press", 1, 5, 100.0))
        assertEquals(500, WorkoutShare.totals(sets, mapOf(1L to bench)).movedKg)
        assertEquals(0, WorkoutShare.totals(sets.take(1), mapOf(1L to bench)).movedKg)
    }

    @Test
    fun `assistance is not external weight moved`() {
        val names = listOf("Bench Press", "Assisted Pull-up", "Assisted Chin-up", "Assisted Dip")
        val exercises = names.mapIndexed { index, name -> exercise(index.toLong() + 1, name, weighted = true) }
        val sets = exercises.mapIndexed { index, ex ->
            set(ex.id, ex.name, 0, 10, weightKg = if (index == 0) 100.0 else 70.0)
        }
        assertEquals(WorkoutShare.Totals(4, 40, 0, 1000), WorkoutShare.totals(sets, exercises.associateBy { it.id }))
    }

    /** Distance metres are not reps: they must not land in the rep total. */
    @Test
    fun `only counted movements contribute to the rep total`() {
        val totals = WorkoutShare.totals(
            listOf(
                set(1, "Push-up", 0, 12),
                set(2, "Running", 0, 0, distanceM = 5000.0, durationSec = 1450, position = 1),
            ),
            mapOf(1L to exercise(1, "Push-up"), 2L to exercise(2, "Running", ExerciseMetric.DISTANCE_TIME)),
        )
        assertEquals(12, totals.reps)
    }
    @Test
    fun `an explicit sealed duration wins over timestamp span`() {
        val workout = session(minutes = 47).copy(durationOverrideSec = 125)
        val text = card(listOf(set(1, "Push-up", 0, 12)), listOf(exercise(1, "Push-up")), session = workout)
        assertTrue(text.endsWith("2:05 · 1 set · +248 XP · 1,204 STR"))
    }
}
