package com.ironvellum.app.domain

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The strength score, v4 (docs/STRENGTH_SCORE_V4.md): every completed set is measured against a strength standard
 * for the lifter's sex ([Standards]), and pays for its standing times its volume.
 *
 * ```
 * standing = level(performance, standard[sex][movement])          0..6
 * setPts   = K × min(taper(units), VOLUME_CAP) × standing
 * movePts  = best FULL_SETS sets in full + the rest × EXTRA_SET_RATE  per movement, per session
 * session  = round(Σ movePts)
 * ```
 *
 * Sex enters only through the standard, so the same standing pays the same for everyone. Bodyweight counts only
 * where the body is lifted ([BodyShare.addsToBody]), so an empty bar no longer pays like a push-up. Difficulty is the
 * standard, not a tier weight on top. Easing modifiers (assisted, incline) lower performance; harder ones raise
 * it for rep and hold work only, so a tempo or a pause cannot inflate an estimated 1RM.
 *
 * A static hold counts its seconds against a seconds standard, and its volume through the same conversion XP uses
 * ([MovementDifficulty.SECONDS_PER_REP_EQUIVALENT]).
 */
object StrengthIndex {

    /**
     * The formula version stamp for stored scores. Bump this whenever the scoring formula changes in a way that
     * restates history, so the migration layer can rescore every completed session from its stored sets exactly
     * once, and the server lets the new total replace the old one (`push_aggregates`' p_scoring_version).
     */
    const val SCORING_VERSION = 4

    /** Calibrated so the reference session (5 movements × 3 sets × 8 reps, all at Intermediate) scores 1,000. */
    const val K = 1000.0 / 360.0

    /** Volume units one set can pay for: the e1RM cap and the rep standards already credit high reps. */
    const val VOLUME_CAP = 12.0

    /** Sets of one movement in one session that pay in full; the rest pay [EXTRA_SET_RATE]. */
    const val FULL_SETS = 5
    const val EXTRA_SET_RATE = 1.0 / 3.0

    /**
     * One completed strength set: reps, or seconds when it is a hold.
     *
     * Carries the catalogue row's [muscleGroup] and [isWeighted], because the row the caller already holds is the
     * only honest source for whether the body is part of the load ([BodyShare.addsToBody]), and the set's
     * [modifiers], because an assisted pull-up is not a strict one.
     */
    data class Effort(
        val exerciseName: String,
        val reps: Int,
        val holdSeconds: Int?,
        val addedKg: Double?,
        val muscleGroup: MuscleGroup,
        val isWeighted: Boolean,
        val modifiers: String = "",
    )

    /** Where one set stands against its standard, 0..[Standards.LEVEL_CAP]; 0 when it cannot be measured. */
    fun standing(effort: Effort, bodyweightKg: Double, sex: Sex): Double {
        if (bodyweightKg <= 0.0) return 0.0
        val name = effort.exerciseName
        val hold = effort.holdSeconds != null
        val figure = (effort.holdSeconds ?: effort.reps).toDouble()
        if (figure <= 0.0) return 0.0
        val modifier = MovementDifficulty.modifierFactor(effort.modifiers)
        val easing = min(1.0, modifier)
        val assisted = BodyShare.isAssisted(name)
        val body = !assisted &&
            BodyShare.addsToBody(Exercise(name = name, muscleGroup = effort.muscleGroup, isWeighted = effort.isWeighted))
        val added = (effort.addedKg ?: 0.0).coerceAtLeast(0.0)
        val share = if (body) BodyShare.of(name, "", effort.muscleGroup) else 0.0
        // Added load on a bodyweight movement makes each rep (or second) worth more, by how much it adds to the body.
        val bodyFigure = if (body && added > 0.0) figure * (1.0 + added / (share * bodyweightKg)) else figure

        Standards.tableFor(name)?.let { table ->
            return when (table.kind) {
                Standards.Kind.REPS, Standards.Kind.SECONDS -> Standards.level(bodyFigure * modifier, table.floors(sex))
                Standards.Kind.LOAD -> loadStanding(effort, table, bodyweightKg, sex, assisted, body, share, added, easing)
            }
        }
        Standards.skill(name)?.let { skill ->
            return Standards.treeLevel(bodyFigure * modifier, Standards.treeStandard(skill, sex))
        }
        if (body) {
            Standards.repAnchor(name, hold)?.let { (table, anchor) ->
                val anchorShare = BodyShare.of(anchor, "", effort.muscleGroup)
                return Standards.level(bodyFigure * modifier * share / anchorShare, table.floors(sex))
            }
            return Standards.treeLevel(bodyFigure * modifier, defaultStandard(name, hold, effort.muscleGroup, sex))
        }
        if (assisted) return 0.0
        val perDumbbell = GearRequirements.loadIsEach(name)
        val table = (if (hold) null else Standards.patternTable(name, perDumbbell))
            ?: return Standards.treeLevel(figure * modifier, defaultStandard(name, hold, effort.muscleGroup, sex))
        if (added <= 0.0) return 0.0
        // A per-dumbbell figure against a total-load table counts both hands, and the other way round.
        val hands = when {
            table.perDumbbell == perDumbbell -> 1.0
            perDumbbell -> 2.0
            else -> 0.5
        }
        val reference = if (table.reference.isEmpty()) MovementDifficulty.FREE_WEIGHT_LOAD else MovementDifficulty.loadFactor(table.reference)
        val load = added * hands * MovementDifficulty.loadFactor(name) / reference
        return Standards.level(ProgramRules.e1rm(load, effort.reps) / bodyweightKg * easing, table.floors(sex))
    }

    private fun loadStanding(
        effort: Effort,
        table: Standards.Table,
        bodyweightKg: Double,
        sex: Sex,
        assisted: Boolean,
        body: Boolean,
        share: Double,
        added: Double,
        easing: Double,
    ): Double {
        val twin = Standards.repTwin[table]
        val moved = when {
            assisted -> BodyShare.assistedLoadKg(effort.addedKg, bodyweightKg) ?: return 0.0
            twin != null || body -> (if (share > 0.0) share else 1.0) * bodyweightKg + added
            else -> added
        }
        if (moved <= 0.0 || effort.reps < 1) return 0.0
        val byLoad = Standards.level(ProgramRules.e1rm(moved, effort.reps) / bodyweightKg * easing, table.floors(sex))
        if (twin == null || assisted || added > 0.0) return byLoad
        return maxOf(byLoad, Standards.level(effort.reps * easing, twin.floors(sex)))
    }

    private fun defaultStandard(name: String, hold: Boolean, group: MuscleGroup, sex: Sex): Standards.TreeStandard =
        Standards.unanchored(
            MovementDifficulty.tier(name),
            if (hold) Standards.DEFAULT_TARGET_SECONDS else Standards.DEFAULT_TARGET_REPS,
            Standards.groupOf(group),
            sex,
        )

    /** The volume one set pays for: reps, or a hold's seconds as rep-equivalents, tapered and capped. */
    fun units(effort: Effort): Double {
        val raw = effort.holdSeconds?.let { MovementDifficulty.holdRepEquivalents(it) } ?: effort.reps.toDouble()
        return min(MovementDifficulty.taperedVolume(raw), VOLUME_CAP)
    }

    /** One set's points before the per-movement set taper: what records compare a set by. */
    fun setScore(effort: Effort, bodyweightKg: Double, sex: Sex): Double =
        K * units(effort) * standing(effort, bodyweightKg, sex)

    /** One movement's sets in one session: the best [FULL_SETS] in full, the rest at [EXTRA_SET_RATE]. */
    fun movementPoints(setPoints: List<Double>): Double {
        val best = setPoints.sortedDescending()
        return best.take(FULL_SETS).sum() + best.drop(FULL_SETS).sum() * EXTRA_SET_RATE
    }

    /** Total score for a session's done sets; null when bodyweight is unknown. */
    fun sessionScore(sets: List<Effort>, bodyweightKg: Double?, sex: Sex): Int? {
        if (bodyweightKg == null || bodyweightKg <= 0.0) return null
        return sets.groupBy { it.exerciseName.trim().lowercase() }.values.sumOf { movement ->
            movementPoints(movement.map { setScore(it, bodyweightKg, sex) })
        }.roundToInt()
    }
}
