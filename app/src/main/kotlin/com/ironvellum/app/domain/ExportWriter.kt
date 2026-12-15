package com.ironvellum.app.domain

/**
 * Minimal hand-rolled JSON writer for the data export. Pure Kotlin so it is
 * unit-testable on the JVM with no Android or org.json dependency.
 */
object ExportWriter {

    // 5: adds idle/gacha/cosmetic state, profile height/sex/inkStyle and real
    // per-exercise metadata. 6: per-set warmup and supersetGroup. 7: per-trial
    // exercise notes. 8: lifetime essence, and the pacing state the Veil needs to
    // come back whole (draw counters, round level mark, purchases, grant version).
    // 9: per-set kind (drop, failure, rest-pause; a warm-up still writes warmup:true).
    // 10: custom exercises carry their flag, needs and muscle shares.
    // 11: a rite entry's supersetGroup and a set's rpe, each written only when there is one.
    // 12: a rite entry's set scheme (top set and back-offs, drops, custom), written only when it is not Straight; sets
    // may now be of kind top or backoff.
    // 13: a rite entry's warm-up flag, written only for a warm-up exercise.
    // 14: the lifter's progress photos as rows (kind, day, workout start, pose, file name, taken time): never the
    // pictures, never in the cloud copy. Absent in an older archive, which a restore reads as "keep this device's photos".
    // 16: preserves imported workout provenance so restoring a backup does not make repeat imports create copies.
    // 17: a rite's complete weekday set; older readers must reject rather than keep only the legacy first day.
    // 18: completed or live workouts can carry a manual deload marker.
    // 19: saved programs preserve mesocycle start, duration and planned deload weeks.
    // 20: mesocycles can carry per-week set, rep range and RIR prescriptions.
    const val FORMAT_VERSION = 20

    /**
     * Version of the `settings` section, written beside it as `settingsVersion`. Kept apart from
     * [FORMAT_VERSION] so a settings change never makes an old build refuse the training data: bump it when a
     * stored setting changes meaning. An archive without it (before this field) reads as 0.
     */
    const val SETTINGS_VERSION = 1

    /** Real catalogue attributes for one movement, matched by name on import. */
    data class ExerciseMeta(
        val name: String,
        val muscleGroup: String,
        val isWeighted: Boolean,
        val metric: String,
        val category: String,
        /** v10. True for a lifter-made movement; [gear] and [muscles] are its stored needs and shares. */
        val custom: Boolean = false,
        val gear: String = "",
        val muscles: String = "",
    )

    /** Names survive catalogue IDs changing between installs. */
    data class FavouriteSnapshot(val exerciseName: String, val addedAt: Long)

    data class IdleSnapshot(
        val essence: Long,
        val shadows: Int,
        val relicMultiplier: Double,
        val lastCollectedAtMs: Long,
        /** v8. Absent in older archives, where the reader falls back to [essence]. */
        val lifetimeEssence: Long = 0,
    )

    data class GachaSnapshot(
        val rolls: Int,
        val equippedFrame: String?,
        // v8. Absent in older archives, which read as 0.
        val figureStreak: Int = 0,
        val rollLevelMark: Int = 0,
        val relicPity: Int = 0,
        val drawsSpent: Int = 0,
        val offeringsMade: Int = 0,
        val veilGrantVersion: Int = 0,
    )

    data class CrestFrameSnapshot(
        val frameId: String,
        val ownedAtMs: Long,
        // How it was come by (CrestSource ids). Absent in an older archive, which reads as "legacy".
        val source: String = "legacy",
    )

    data class RelicSnapshot(
        val name: String,
        val multiplier: Double,
        val drawnAtMs: Long,
        // v8. Absent in a v7 archive (and in an early v8 one), whose relics the reader
        // places in a house by their old name and multiplier ([RelicHouses.place]).
        val relicId: String = "",
        val refinements: Int = 0,
    )
    data class ProgramSnapshot(
        val id: Long,
        val name: String,
        val active: Boolean,
        val presetIds: List<Long>,
        val mesocycleStartEpochDay: Long? = null,
        val mesocycleWeeks: Int = 0,
        val mesocycleDeloadWeeksMask: Long = 0,
        val weeklyPrescriptions: List<WeeklyPrescription> = emptyList(),
    )

    fun write(
        profile: PlayerProfile,
        trainingMode: TrainingMode,
        presets: List<WorkoutPreset>,
        sessions: List<Pair<WorkoutSession, List<SessionSet>>>,
        stats: List<StatEntry>,
        titles: List<UnlockedTitle>,
        skills: List<SkillPractice>,
        healthDays: List<HealthDay>,
        measurements: List<MeasurementEntry> = emptyList(),
        // v5 sections; null/empty keeps the keys out so the writer stays the
        // single source of truth for what each formatVersion contains.
        exercises: List<ExerciseMeta> = emptyList(),
        heightCm: Double? = null,
        sex: String? = null,
        idle: IdleSnapshot? = null,
        gacha: GachaSnapshot? = null,
        crestFrames: List<CrestFrameSnapshot> = emptyList(),
        relics: List<RelicSnapshot> = emptyList(),
        exportedAtMs: Long,
        // false = cloud copy. The app promises (PRIVACY.md, and in the UI at
        // SessionScreen.kt:1081 for the note) that the private note, body
        // measurements, height, sex and Health Connect data never leave this
        // device, so the cloud copy carries none of them. The keys are
        // omitted entirely, not written empty, and `deviceDataOmitted` tells
        // the importer to KEEP the restoring device's own copies instead of
        // clearing them. Default true keeps the LOCAL archive complete and
        // byte-identical.
        includeDeviceOnly: Boolean = true,
        settings: Map<String, Map<String, String>>? = null,
        // null keeps the key out (an archive with no photos section); an empty list writes an empty section, which a
        // restore reads as "no photos". Never written in the cloud copy, whatever is passed.
        photos: List<PhotoSnapshot>? = null,
        preparationRoutines: List<PreparationRoutine> = emptyList(),
        sessionPreparations: List<SessionPreparation> = emptyList(),
        favourites: List<FavouriteSnapshot>? = null,
        programs: List<ProgramSnapshot> = emptyList(),
    ): String = buildString {
        append("{")
        append("\"formatVersion\":$FORMAT_VERSION,")
        append("\"exportedAtMs\":$exportedAtMs,")
        if (!includeDeviceOnly) append("\"deviceDataOmitted\":true,")
        append("\"profile\":")
        appendProfile(profile, heightCm, sex, includeDeviceOnly)
        append(",\"trainingMode\":")
        appendEscaped(trainingMode.name)
        append(",\"presets\":")
        appendPresets(presets)
        if (programs.isNotEmpty()) {
            append(",\"programs\":[")
            programs.forEachIndexed { i, program ->
                if (i > 0) append(',')
                append("{\"id\":${program.id},\"name\":"); appendEscaped(program.name)
                append(",\"active\":${program.active},\"presetIds\":[")
                program.presetIds.forEachIndexed { j, id -> if (j > 0) append(','); append(id) }
                append(']')
                program.mesocycleStartEpochDay?.let { append(",\"mesocycleStartEpochDay\":$it") }
                if (program.mesocycleWeeks != 0) append(",\"mesocycleWeeks\":${program.mesocycleWeeks}")
                if (program.mesocycleDeloadWeeksMask != 0L) append(",\"mesocycleDeloadWeeksMask\":${program.mesocycleDeloadWeeksMask}")
                if (program.weeklyPrescriptions.isNotEmpty()) {
                    append(",\"weeklyPrescriptions\":[")
                    program.weeklyPrescriptions.forEachIndexed { j, plan ->
                        if (j > 0) append(',')
                        append("{\"week\":${plan.week}")
                        plan.targetSets?.let { append(",\"targetSets\":$it") }
                        plan.repLow?.let { append(",\"repLow\":$it") }
                        plan.repHigh?.let { append(",\"repHigh\":$it") }
                        plan.rir?.let { append(",\"rir\":$it") }
                        append('}')
                    }
                    append(']')
                }
                append('}')
            }
            append(']')
        }
        append(",\"sessions\":")
        appendSessions(sessions, includeDeviceOnly)
        if (preparationRoutines.isNotEmpty()) {
            append(",\"preparationRoutines\":[")
            preparationRoutines.forEachIndexed { i, routine ->
                if (i > 0) append(',')
                append("{\"id\":${routine.id},\"kind\":"); appendEscaped(routine.kind.name)
                append(",\"name\":"); appendEscaped(routine.name)
                append(",\"steps\":${PreparationCodec.encodeSteps(routine.steps)}}")
            }
            append(']')
        }
        val sealedIds = sessions.filter { it.first.completedAtMs != null }.map { it.first.id }.toSet()
        val preparations = sessionPreparations.filter { it.sessionId in sealedIds }
        if (preparations.isNotEmpty()) {
            append(",\"sessionPreparations\":[")
            preparations.forEachIndexed { i, value ->
                if (i > 0) append(',')
                val progress = value.progress.recovered(value.snapshot, exportedAtMs).advance(value.snapshot, PreparationAction.PAUSE, exportedAtMs)
                append("{\"sessionId\":${value.sessionId},\"snapshot\":${PreparationCodec.encodeSnapshot(value.snapshot)},\"progress\":${PreparationCodec.encodeProgress(progress)}}")
            }
            append(']')
        }
        if (includeDeviceOnly) {
            append(",\"stats\":")
            appendStats(stats)
        }
        append(",\"titles\":")
        appendTitles(titles)
        append(",\"skills\":")
        appendSkills(skills)
        if (includeDeviceOnly) {
            append(",\"healthDays\":")
            appendHealthDays(healthDays)
            append(",\"measurements\":")
            appendMeasurements(measurements)
        }
        if (includeDeviceOnly && photos != null) {
            append(",\"photos\":")
            appendPhotos(photos)
        }
        append(",\"exercises\":")
        appendExercises(exercises)
        // Additive and optional: older readers ignore this key without refusing the training archive.
        if (favourites != null) {
            append(",\"favourites\":[")
            favourites.forEachIndexed { i, favourite ->
                if (i > 0) append(',')
                append("{\"exerciseName\":"); appendEscaped(favourite.exerciseName)
                append(",\"addedAt\":${favourite.addedAt}}")
            }
            append(']')
        }
        if (idle != null) {
            append(",\"idle\":")
            appendIdle(idle)
        }
        if (gacha != null) {
            append(",\"gacha\":")
            appendGacha(gacha)
            append(",\"crestFrames\":")
            appendCrestFrames(crestFrames)
            append(",\"relics\":")
            appendRelics(relics)
        }
        if (settings != null) {
            append(",\"settingsVersion\":$SETTINGS_VERSION")
            append(",\"settings\":{")
            settings.entries.forEachIndexed { fileIndex, (file, values) ->
                if (fileIndex > 0) append(",")
                appendEscaped(file)
                append(":{")
                values.entries.forEachIndexed { valueIndex, (key, value) ->
                    if (valueIndex > 0) append(",")
                    appendEscaped(key)
                    append(":")
                    appendEscaped(value)
                }
                append("}")
            }
            append("}")
        }
        append("}")
    }

    private fun StringBuilder.appendProfile(
        profile: PlayerProfile,
        heightCm: Double?,
        sex: String?,
        includeDeviceOnly: Boolean,
    ) {
        append("{\"name\":")
        appendEscaped(profile.name)
        append(",\"totalXp\":")
        append(profile.totalXp)
        append(",\"currentTitleId\":")
        appendNullable(profile.currentTitleId) { appendEscaped(it) }
        // Height and sex feed every BMI/FFMI/calorie estimate — dropping them
        // silently degraded the owner's headline metrics on restore. They are
        // body data, so the cloud copy leaves them out and the importer keeps
        // the device's own values.
        if (includeDeviceOnly) {
            append(",\"heightCm\":")
            appendNullable(heightCm) { append(it) }
            append(",\"sex\":")
            appendNullable(sex) { appendEscaped(it) }
        }
        // Retired appearance flag, written as a constant so the archive format is unchanged.
        append(",\"inkStyle\":false}")
    }

    private fun StringBuilder.appendExercises(exercises: List<ExerciseMeta>) {
        append("[")
        exercises.forEachIndexed { i, e ->
            if (i > 0) append(",")
            append("{\"name\":").appendEscaped(e.name)
            append(",\"muscleGroup\":").appendEscaped(e.muscleGroup)
            append(",\"isWeighted\":").append(e.isWeighted)
            append(",\"metric\":").appendEscaped(e.metric)
            append(",\"category\":").appendEscaped(e.category)
            if (e.custom) {
                append(",\"custom\":true")
                append(",\"gear\":").appendEscaped(e.gear)
                append(",\"muscles\":").appendEscaped(e.muscles)
            }
            append("}")
        }
        append("]")
    }

    private fun StringBuilder.appendIdle(idle: IdleSnapshot) {
        append("{\"essence\":").append(idle.essence)
        append(",\"shadows\":").append(idle.shadows)
        append(",\"relicMultiplier\":").append(idle.relicMultiplier)
        append(",\"lastCollectedAtMs\":").append(idle.lastCollectedAtMs)
        append(",\"lifetimeEssence\":").append(idle.lifetimeEssence)
        append("}")
    }

    private fun StringBuilder.appendGacha(gacha: GachaSnapshot) {
        append("{\"rolls\":").append(gacha.rolls)
        append(",\"equippedFrame\":")
        appendNullable(gacha.equippedFrame) { appendEscaped(it) }
        append(",\"figureStreak\":").append(gacha.figureStreak)
        append(",\"rollLevelMark\":").append(gacha.rollLevelMark)
        append(",\"relicPity\":").append(gacha.relicPity)
        append(",\"drawsSpent\":").append(gacha.drawsSpent)
        append(",\"offeringsMade\":").append(gacha.offeringsMade)
        append(",\"veilGrantVersion\":").append(gacha.veilGrantVersion)
        append("}")
    }

    private fun StringBuilder.appendCrestFrames(frames: List<CrestFrameSnapshot>) {
        append("[")
        frames.forEachIndexed { i, f ->
            if (i > 0) append(",")
            append("{\"frameId\":").appendEscaped(f.frameId)
            append(",\"ownedAtMs\":").append(f.ownedAtMs)
            append(",\"source\":").appendEscaped(f.source)
            append("}")
        }
        append("]")
    }

    private fun StringBuilder.appendRelics(relics: List<RelicSnapshot>) {
        append("[")
        relics.forEachIndexed { i, r ->
            if (i > 0) append(",")
            append("{\"name\":").appendEscaped(r.name)
            append(",\"multiplier\":").append(r.multiplier)
            append(",\"drawnAtMs\":").append(r.drawnAtMs)
            append(",\"relicId\":").appendEscaped(r.relicId)
            append(",\"refinements\":").append(r.refinements)
            append("}")
        }
        append("]")
    }

    private fun StringBuilder.appendPresets(presets: List<WorkoutPreset>) {
        append("[")
        presets.forEachIndexed { pi, preset ->
            if (pi > 0) append(",")
            append("{\"id\":").append(preset.id)
            append(",\"name\":").appendEscaped(preset.name)
            append(",\"note\":").appendEscaped(preset.note)
            append(",\"scheduledDay\":").appendNullable(preset.weekdays.minOrNull()) { append(it) }
            append(",\"scheduledDays\":[")
            preset.weekdays.sorted().forEachIndexed { i, day -> if (i > 0) append(','); append(day) }
            append(']')
            preset.importKey?.let { append(",\"importKey\":"); appendEscaped(it) }
            if (preset.preparation.isNotEmpty()) {
                append(",\"preparation\":[")
                preset.preparation.entries.forEachIndexed { i, (kind, choice) ->
                    if (i > 0) append(',')
                    append("{\"kind\":"); appendEscaped(kind.name)
                    append(",\"mode\":"); appendEscaped(choice.mode.name)
                    append(",\"routineId\":${choice.routineId}}")
                }
                append(']')
            }
            append(",\"entries\":[")
            preset.entries.forEachIndexed { ei, entry ->
                if (ei > 0) append(",")
                append("{\"exerciseId\":").append(entry.exerciseId)
                append(",\"exerciseName\":").appendEscaped(entry.exerciseName)
                append(",\"targetSets\":").append(entry.targetSets)
                append(",\"targetReps\":").append(entry.targetReps)
                append(",\"targetWeightKg\":")
                appendNullable(entry.targetWeightKg) { append(it) }
                append(",\"modifiers\":").appendEscaped(entry.modifiers)
                append(",\"position\":").append(entry.position)
                // v11, only for an entry in a superset: every other entry stays byte-identical to v9.
                entry.supersetGroup?.let { append(",\"supersetGroup\":").append(it) }
                // v12, only for a lift that is not Straight: every other entry stays byte-identical to v11.
                entry.scheme.normalised().encode()?.let { append(",\"setScheme\":").appendEscaped(it) }
                // v13, only for a warm-up exercise: every other entry stays byte-identical to v12.
                if (entry.warmup) append(",\"warmup\":true")
                append("}")
            }
            append("]}")
        }
        append("]")
    }

    private fun StringBuilder.appendSessions(
        sessions: List<Pair<WorkoutSession, List<SessionSet>>>,
        includeDeviceOnly: Boolean,
    ) {
        append("[")
        sessions.forEachIndexed { si, (session, sets) ->
            if (si > 0) append(",")
            append("{\"id\":").append(session.id)
            append(",\"presetId\":").appendNullable(session.presetId) { append(it) }
            append(",\"label\":").appendEscaped(session.label)
            append(",\"startedAtMs\":").append(session.startedAtMs)
            append(",\"completedAtMs\":").appendNullable(session.completedAtMs) { append(it) }
            if (session.durationOverrideSec != null) append(",\"durationOverrideSec\":").append(session.durationOverrideSec)
            if (session.deload) append(",\"deload\":true")
            append(",\"xpAwarded\":").append(session.xpAwarded)
            append(",\"strengthScore\":").append(session.strengthScore)
            append(",\"title\":").appendEscaped(session.title)
            append(",\"note\":").appendEscaped(session.note)
            // The private note belongs in the user's own archive — it is kept
            // out of the CLOUD, not out of their backup. Dropping it here meant
            // a restore silently destroyed it.
            if (includeDeviceOnly) {
                append(",\"privateNote\":").appendEscaped(session.privateNote)
            }
            // Only written when true so archives from before the CSV import
            // existed stay byte-identical for app-logged sessions.
            if (session.imported) {
                append(",\"imported\":true")
            }
            // Same rule: only a non-default audience is written, so a restore
            // keeps a workout the lifter made private private, and older
            // archives (no key) read back as PROFILE.
            if (session.audience != SessionAudience.PROFILE) {
                append(",\"audience\":").appendEscaped(session.audience.wire)
            }
            // Same rule: only an amended trial carries the stamp.
            session.editedAtMs?.let { append(",\"editedAtMs\":").append(it) }
            // Carried so a restore keeps the amendment cap where it was.
            session.sealedXp?.let { append(",\"sealedXp\":").append(it) }
            // Device-only like the private note: in the lifter's own archive,
            // never in the cloud copy. Written only when there are any.
            if (includeDeviceOnly && session.exerciseNotes.isNotEmpty()) {
                append(",\"exerciseNotes\":[")
                session.exerciseNotes.forEachIndexed { ni, n ->
                    if (ni > 0) append(",")
                    append("{\"exerciseName\":").appendEscaped(n.exerciseName)
                    append(",\"note\":").appendEscaped(n.note)
                    append("}")
                }
                append("]")
            }
            append(",\"sets\":[")
            sets.forEachIndexed { ti, set ->
                if (ti > 0) append(",")
                append("{\"id\":").append(set.id)
                append(",\"exerciseId\":").append(set.exerciseId)
                append(",\"exerciseName\":").appendEscaped(set.exerciseName)
                append(",\"exercisePosition\":").append(set.exercisePosition)
                append(",\"setIndex\":").append(set.setIndex)
                append(",\"reps\":").append(set.reps)
                append(",\"weightKg\":").appendNullable(set.weightKg) { append(it) }
                // Timed/distance/graded sets: dropping these erased every
                // non-lifting measurement on a restore.
                append(",\"durationSec\":").appendNullable(set.durationSec) { append(it) }
                append(",\"distanceM\":").appendNullable(set.distanceM) { append(it) }
                append(",\"grade\":").appendNullable(set.grade) { appendEscaped(it) }
                append(",\"modifiers\":").appendEscaped(set.modifiers)
                append(",\"done\":").append(set.done)
                // Only a warm-up, a drop/failure/rest-pause set or a superset
                // member carries these, so plain sets stay byte-identical to a
                // v5 archive. A warm-up keeps its v6 key, which older readers know.
                if (set.warmup) append(",\"warmup\":true")
                else if (set.kind != SetKind.WORKING) append(",\"kind\":\"").append(set.kind.wire).append("\"")
                if (set.warmup && set.warmupDone) append(",\"warmupDone\":true")
                set.supersetGroup?.let { append(",\"supersetGroup\":").append(it) }
                // v11, only for a rated set: an unrated set stays byte-identical to v9.
                set.rpe?.let { append(",\"rpe\":").append(it) }
                set.targetRepLow?.let { append(",\"targetRepLow\":").append(it) }
                set.targetRepHigh?.let { append(",\"targetRepHigh\":").append(it) }
                set.targetRir?.let { append(",\"targetRir\":").append(it) }
                append("}")
            }
            append("]}")
        }
        append("]")
    }

    private fun StringBuilder.appendStats(stats: List<StatEntry>) {
        append("[")
        stats.forEachIndexed { i, stat ->
            if (i > 0) append(",")
            append("{\"takenAtMs\":").append(stat.takenAtMs)
            append(",\"weightKg\":").append(stat.weightKg)
            append(",\"heightCm\":").append(stat.heightCm)
            append(",\"bodyFatPct\":").appendNullable(stat.bodyFatPct) { append(it) }
            append("}")
        }
        append("]")
    }

    private fun StringBuilder.appendTitles(titles: List<UnlockedTitle>) {
        append("[")
        titles.forEachIndexed { i, title ->
            if (i > 0) append(",")
            append("{\"titleId\":").appendEscaped(title.titleId)
            append(",\"unlockedAtMs\":").append(title.unlockedAtMs)
            append("}")
        }
        append("]")
    }

    private fun StringBuilder.appendSkills(skills: List<SkillPractice>) {
        append("[")
        skills.forEachIndexed { i, skill ->
            if (i > 0) append(",")
            append("{\"skillName\":").appendEscaped(skill.skillName)
            append(",\"practicedAtMs\":").append(skill.practicedAtMs)
            append(",\"claimed\":").append(skill.claimed)
            append(",\"value\":").append(skill.value)
            append(",\"weightKg\":").appendNullable(skill.weightKg) { append(it) }
            if (skill.passed) append(",\"passed\":true")
            append("}")
        }
        append("]")
    }

    private fun StringBuilder.appendHealthDays(healthDays: List<HealthDay>) {
        append("[")
        healthDays.forEachIndexed { i, day ->
            if (i > 0) append(",")
            append("{\"date\":").appendEscaped(day.date.toString())
            append(",\"steps\":").append(day.steps)
            append(",\"distanceKm\":").append(day.distanceKm)
            append(",\"activeKcal\":").append(day.activeKcal)
            append(",\"sleepMinutes\":").append(day.sleepMinutes)
            append(",\"restingHr\":").appendNullable(day.restingHr) { append(it) }
            append("}")
        }
        append("]")
    }

    private fun StringBuilder.appendPhotos(photos: List<PhotoSnapshot>) {
        append("[")
        photos.forEachIndexed { i, p ->
            if (i > 0) append(",")
            append("{\"kind\":").appendEscaped(p.kind.name)
            append(",\"day\":").append(p.day)
            p.sessionStartedAtMs?.let { append(",\"session\":").append(it) }
            p.pose?.let { append(",\"pose\":").appendEscaped(it.key) }
            append(",\"file\":").appendEscaped(p.fileName)
            append(",\"takenAtMs\":").append(p.takenAtMs)
            append("}")
        }
        append("]")
    }

    private fun StringBuilder.appendMeasurements(measurements: List<MeasurementEntry>) {
        append("[")
        measurements.forEachIndexed { i, m ->
            if (i > 0) append(",")
            append("{\"site\":").appendEscaped(m.site.name)
            append(",\"valueCm\":").append(m.valueCm)
            append(",\"takenAtMs\":").append(m.takenAtMs)
            append("}")
        }
        append("]")
    }

    private inline fun <T> StringBuilder.appendNullable(value: T?, block: StringBuilder.(T) -> Unit) {
        if (value == null) append("null") else block(value)
    }

    internal fun StringBuilder.appendEscaped(value: String) {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch < ' ') append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
        append('"')
    }
}
