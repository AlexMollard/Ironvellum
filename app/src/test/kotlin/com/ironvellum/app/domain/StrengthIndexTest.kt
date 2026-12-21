package com.ironvellum.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the v4 strength score to the figures docs/STRENGTH_SCORE_V4.md quotes, which tools/strength_score_v4_model.py
 * prints. A change to a table or constant that moves one of them must move the model and the plan with it.
 */
class StrengthIndexTest {

    private fun effort(name: String, reps: Int, addedKg: Double? = null, holdSeconds: Int? = null, modifiers: String = ""): StrengthIndex.Effort {
        val row = CatalogueFixture.exercise(name)
        return StrengthIndex.Effort(name, reps, holdSeconds, addedKg, row.muscleGroup, row.isWeighted, modifiers)
    }

    private fun session(vararg sets: StrengthIndex.Effort, bw: Double = 80.0, sex: Sex = Sex.MALE) =
        StrengthIndex.sessionScore(sets.toList(), bw, sex)!!

    private fun standing(effort: StrengthIndex.Effort, bw: Double = 80.0, sex: Sex = Sex.MALE) =
        StrengthIndex.standing(effort, bw, sex)

    // ------------------------------------------------------------ the curve

    @Test
    fun `level is continuous and lands exactly on each floor`() {
        for (table in Standards.Table.entries) for (sex in Sex.entries) {
            val floors = table.floors(sex)
            floors.forEachIndexed { i, floor ->
                if (floor == null) return@forEachIndexed
                val below = Standards.level(floor * 0.999999, floors)
                val above = Standards.level(floor * 1.000001, floors)
                assertEquals("$table $sex floor $i is continuous", below, above, 1e-3)
                assertEquals("$table $sex floor $i reads level ${i + 1}", i + 1.0, above, 1e-3)
            }
        }
    }

    @Test
    fun `a typo is capped one level past Elite`() {
        assertEquals(6.0, standing(effort("Bench Press", 1, addedKg = 1000.0)), 1e-9)
    }

    // ------------------------------------------------------------ calibration and parity

    /** 5 lifts × 3 sets × 8 reps, each lift loaded to sit exactly on the floor for [level]. */
    private fun gymSession(sex: Sex, bw: Double, level: Int): Int {
        val lifts = listOf(
            "Back Squat" to Standards.Table.SQUAT, "Bench Press" to Standards.Table.BENCH,
            "Deadlift" to Standards.Table.DEADLIFT, "Overhead Press" to Standards.Table.OVERHEAD_PRESS,
            "Barbell Row" to Standards.Table.BENT_OVER_ROW,
        )
        val sets = lifts.flatMap { (name, table) ->
            val load = table.floors(sex)[level - 1]!! * bw / (1 + 8 / 30.0)
            List(3) { effort(name, 8, addedKg = load) }
        }
        return StrengthIndex.sessionScore(sets, bw, sex)!!
    }

    @Test
    fun `the reference session reads 1000 at Intermediate and is linear in standing`() {
        assertEquals(listOf(333, 667, 1000, 1333, 1667), (1..5).map { gymSession(Sex.MALE, 80.0, it) })
    }

    @Test
    fun `the same standing scores the same for both sexes and at any bodyweight`() {
        for (level in 1..5) {
            val man = gymSession(Sex.MALE, 80.0, level)
            assertEquals("level $level", man, gymSession(Sex.FEMALE, 60.0, level))
            assertEquals("level $level", man, gymSession(Sex.MALE, 110.0, level))
        }
    }

    // ------------------------------------------------------------ the exploit cases

    @Test
    fun `an empty bar is no longer worth a hard set`() {
        assertEquals(56, session(*Array(3) { effort("Bench Press", 10, addedKg = 20.0) }))
    }

    @Test
    fun `an unloaded curl stands nowhere`() {
        assertEquals(0.0, standing(effort("Barbell Curl", 10)), 0.0)
        assertEquals(0.0, standing(effort("Bicep Curl", 10, addedKg = 0.0)), 0.0)
    }

    @Test
    fun `a wall push-up converts to push-ups by its body share`() {
        val wall = effort("Wall Push-up", 10)
        assertEquals(0.46, standing(wall), 0.005)
        assertEquals(13, session(wall))
    }

    @Test
    fun `push-ups pay for standing and taper their volume`() {
        assertEquals(207, session(*Array(3) { effort("Push-up", 20) }))
        assertEquals(4.14, standing(effort("Push-up", 65)), 0.005)
        assertEquals(138, session(effort("Push-up", 65)))
    }

    @Test
    fun `sets past the fifth of one movement pay a third`() {
        assertEquals(921, session(*Array(30) { effort("Push-up", 20) }))
    }

    // ------------------------------------------------------------ performance rules

    @Test
    fun `an unloaded pull-up takes the better of the load and rep tables`() {
        assertEquals(2.35, standing(effort("Pull-up", 8)), 0.005)
        assertEquals(3.90, standing(effort("Pull-up", 20)), 0.005)
        assertEquals(2.44, standing(effort("Pull-up", 1), bw = 60.0, sex = Sex.FEMALE), 0.005)
    }

    @Test
    fun `added load on a pull-up counts on the total load table`() {
        assertTrue(standing(effort("Weighted Pull-up", 5, addedKg = 20.0)) > standing(effort("Pull-up", 5)))
    }

    @Test
    fun `easing modifiers lower a set and harder ones cannot inflate a load`() {
        val strict = standing(effort("Pull-up", 8))
        assertTrue(standing(effort("Pull-up", 8, modifiers = "assisted")) < strict)
        val bench = standing(effort("Bench Press", 5, addedKg = 80.0))
        assertEquals(bench, standing(effort("Bench Press", 5, addedKg = 80.0, modifiers = "paused")), 1e-9)
    }

    @Test
    fun `assistance lowers the score and unknown assistance scores nothing`() {
        val light = standing(effort("Assisted Pull-up", 5, addedKg = 60.0))
        val heavy = standing(effort("Assisted Pull-up", 5, addedKg = 40.0))
        assertTrue(heavy > light)
        assertEquals(0.0, standing(effort("Assisted Pull-up", 5, addedKg = 90.0)), 0.0)
        assertEquals(0.0, standing(effort("Assisted Pull-up", 5)), 0.0)
    }

    @Test
    fun `a hold scores its seconds and converts them to volume`() {
        val plank = effort("Plank", 0, holdSeconds = 75)
        assertEquals(3.0, standing(plank), 1e-6)
        // 75 s is 15 rep-equivalents, tapered past ten to 11.67.
        assertEquals(StrengthIndex.K * (10 + 5 / 3.0) * 3.0, StrengthIndex.setScore(plank, 80.0, Sex.MALE), 1e-6)
    }

    @Test
    fun `a machine lift with no table compares through its implement`() {
        // A per-dumbbell lift with no table of its own reads the dumbbell reference, so it scores at all.
        assertTrue(standing(effort("Hammer Curl", 8, addedKg = 14.0)) > 0.0)
        assertEquals(0.0, standing(effort("Hammer Curl", 8)), 0.0)
    }

    @Test
    fun `session score is null without a bodyweight reading`() {
        assertNull(StrengthIndex.sessionScore(listOf(effort("Pull-up", 10)), null, Sex.MALE))
        assertNull(StrengthIndex.sessionScore(listOf(effort("Pull-up", 10)), 0.0, Sex.MALE))
    }

    // ------------------------------------------------------------ the skill tree

    @Test
    fun `anchor offsets match the plan`() {
        val expected = mapOf(
            "Australian Pull-up" to (0.47 to 1.00), "Pull-up" to (-0.65 to 0.49), "Push-up" to (0.07 to 1.19),
            "Parallel Bar Dip" to (-0.89 to 0.15), "Wall HSPU" to (-1.43 to -1.27), "Muscle-up" to (-0.44 to -0.25),
            "Bodyweight Squat" to (1.10 to 1.64), "Pistol Squat" to (-0.37 to -0.08), "Hanging Leg Raise" to (0.30 to 0.60),
        )
        for ((name, offsets) in expected) {
            val skill = requireNotNull(Skills.forName(name)) { name }
            assertEquals("$name male", offsets.first, Standards.treeStandard(skill, Sex.MALE).atStandard - skill.tier, 0.005)
            assertEquals("$name female", offsets.second, Standards.treeStandard(skill, Sex.FEMALE).atStandard - skill.tier, 0.005)
        }
    }

    @Test
    fun `skills take the nearest anchor along their prerequisite chain`() {
        assertEquals("Parallel Bar Dip", Standards.anchorFor("Ring Dip"))
        assertEquals("Parallel Bar Dip", Standards.anchorFor("Bench Dip"))
        assertEquals("Wall HSPU", Standards.anchorFor("Freestanding Handstand"))
    }

    @Test
    fun `unanchored groups take the sourced mean offset and women's ratio`() {
        assertEquals(-0.48, Standards.groupOffset(Standards.Group.UPPER), 0.005)
        assertEquals(0.36, Standards.groupOffset(Standards.Group.LEGS), 0.005)
        assertEquals(0.30, Standards.groupOffset(Standards.Group.CORE), 0.005)
        assertEquals(0.64, Standards.femaleRatio(Standards.Group.UPPER), 0.005)
        assertEquals(0.77, Standards.femaleRatio(Standards.Group.LEGS), 0.005)
        assertEquals(0.83, Standards.femaleRatio(Standards.Group.CORE), 0.005)
    }

    @Test
    fun `a tree movement cannot climb more than one level past its standard`() {
        val skill = Skills.forName("Incline Push-up")!!
        val standard = Standards.treeStandard(skill, Sex.MALE)
        assertEquals(standard.atStandard + 1.0, Standards.treeLevel(10_000.0, standard), 1e-9)
        assertEquals(standard.atStandard, Standards.treeLevel(standard.target, standard), 1e-9)
        // Nor past the cap: a tier-V skill whose chain sits above its tier would otherwise reach 6.5.
        val hardest = Standards.treeStandard(Skills.forName("One-Arm Pull-up")!!, Sex.FEMALE)
        assertEquals(Standards.LEVEL_CAP, Standards.treeLevel(10_000.0, hardest), 1e-9)
    }

    @Test
    fun `every tree skill and catalogue movement scores a finite standing`() {
        val names = Skills.ALL.map { it.name } + com.ironvellum.app.data.Seed.exercises.map { it.name }
        for (name in names) {
            val row = CatalogueFixture.exercise(name)
            if (!row.metric.isStrength) continue
            val hold = row.metric == ExerciseMetric.HOLD
            val set = StrengthIndex.Effort(name, if (hold) 0 else 8, if (hold) 30 else null, 20.0, row.muscleGroup, row.isWeighted)
            for (sex in Sex.entries) {
                val s = StrengthIndex.standing(set, 80.0, sex)
                assertTrue("$name $sex: $s", s.isFinite() && s in 0.0..Standards.LEVEL_CAP)
            }
        }
    }
}
