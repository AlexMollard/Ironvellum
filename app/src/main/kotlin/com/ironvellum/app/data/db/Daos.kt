package com.ironvellum.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ironvellum.app.domain.ExerciseLogRow
import com.ironvellum.app.domain.ExerciseSetRow
import com.ironvellum.app.domain.LastLogged
import com.ironvellum.app.domain.LiftSetRow
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY muscleGroup, name")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun byId(id: Long): ExerciseEntity?

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun count(): Int

    @Insert
    suspend fun insertAll(exercises: List<ExerciseEntity>): List<Long>

    /** Case-insensitive name lookup — import resolves exercises by name, not id. */
    @Query("SELECT * FROM exercises WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun byName(name: String): ExerciseEntity?

    @Update
    suspend fun update(exercise: ExerciseEntity)

    /** Only a custom row is ever deleted, and only when [usage] is zero: every table below cascades from it. */
    @Query("DELETE FROM exercises WHERE id = :id AND custom = 1")
    suspend fun deleteCustom(id: Long): Int

    /** Sets logged against the exercise, done or not: what its metric is reinterpreted by. */
    @Query("SELECT COUNT(*) FROM set_logs WHERE exerciseId = :id")
    suspend fun loggedSets(id: Long): Int

    /**
     * Everything that would be taken with the exercise if it were deleted (the FKs cascade): logged sets, rite
     * entries and trial notes. Delete is only offered at zero, so history and rites are never orphaned.
     */
    @Query(
        "SELECT (SELECT COUNT(*) FROM set_logs WHERE exerciseId = :id) + " +
            "(SELECT COUNT(*) FROM preset_entries WHERE exerciseId = :id) + " +
            "(SELECT COUNT(*) FROM session_exercise_notes WHERE exerciseId = :id)",
    )
    suspend fun usage(id: Long): Int

    /** Marks the named rows weighted; returns how many were still unweighted. */
    @Query("UPDATE exercises SET isWeighted = 1 WHERE name COLLATE NOCASE IN (:names) AND isWeighted = 0")
    suspend fun markWeighted(names: List<String>): Int

    /** Switches the named REPS rows to HOLD, only while nothing is logged against them; returns how many changed. */
    @Query(
        "UPDATE exercises SET metric = 'HOLD' WHERE name COLLATE NOCASE IN (:names) AND metric = 'REPS' " +
            "AND NOT EXISTS (SELECT 1 FROM set_logs WHERE set_logs.exerciseId = exercises.id)",
    )
    suspend fun markHoldWhenUnlogged(names: List<String>): Int
}

@Dao
interface FavouriteExerciseDao {
    @Query("SELECT exerciseId FROM favourite_exercises")
    fun observeIds(): Flow<List<Long>>

    @Query("SELECT * FROM favourite_exercises")
    suspend fun all(): List<FavouriteExerciseEntity>

    @Query("DELETE FROM favourite_exercises")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(favourite: FavouriteExerciseEntity)

    @Query("DELETE FROM favourite_exercises WHERE exerciseId = :exerciseId")
    suspend fun remove(exerciseId: Long)
}

@Dao
interface TrainingProgramDao {
    @Query("SELECT * FROM training_programs ORDER BY name")
    fun observeAll(): Flow<List<TrainingProgramEntity>>

    @Query("SELECT * FROM training_programs WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): TrainingProgramEntity?
    @Query("SELECT * FROM training_programs WHERE active = 1 LIMIT 1")
    suspend fun active(): TrainingProgramEntity?

    @Query("SELECT * FROM training_programs WHERE active = 1 LIMIT 1")
    fun activeSync(): TrainingProgramEntity?

    @Insert
    suspend fun insert(program: TrainingProgramEntity): Long

    @Update
    suspend fun update(program: TrainingProgramEntity)

    @Query("UPDATE training_programs SET active = 0")
    suspend fun clearActive()

    @Query("DELETE FROM training_programs")
    suspend fun clearAll()

    @Query("DELETE FROM training_programs WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface MesocycleWeekPrescriptionDao {
    @Query("SELECT * FROM mesocycle_week_prescriptions")
    fun observeAll(): Flow<List<MesocycleWeekPrescriptionEntity>>

    @Query("SELECT * FROM mesocycle_week_prescriptions WHERE programId = :programId AND week = :week LIMIT 1")
    suspend fun get(programId: Long, week: Int): MesocycleWeekPrescriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<MesocycleWeekPrescriptionEntity>)

    @Query("DELETE FROM mesocycle_week_prescriptions WHERE programId = :programId")
    suspend fun clearProgram(programId: Long)
}

@Dao
interface PresetDao {
    @Transaction
    @Query("SELECT p.* FROM presets p JOIN training_programs g ON g.id = p.programId WHERE g.active = 1 ORDER BY p.name")
    fun observePresets(): Flow<List<PresetWithEntries>>

    @Transaction
    @Query("SELECT * FROM presets ORDER BY name")
    fun observeAllPresets(): Flow<List<PresetWithEntries>>
    @Transaction
    @Query("SELECT * FROM presets WHERE id = :id")
    suspend fun presetWithEntries(id: Long): PresetWithEntries?

    @Query("SELECT name FROM presets WHERE id = :id")
    suspend fun presetName(id: Long): String?

    @Query("SELECT COUNT(*) FROM presets")
    suspend fun count(): Int
    @Query("SELECT COUNT(*) FROM presets WHERE importKey = :key")
    suspend fun countImportKey(key: String): Int


    @Insert
    suspend fun insertPreset(preset: PresetEntity): Long

    @Update
    suspend fun updatePreset(preset: PresetEntity)

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun deletePreset(id: Long)

    @Insert
    suspend fun insertEntries(entries: List<PresetEntryEntity>)

    @Update
    suspend fun updateEntry(entry: PresetEntryEntity)

    @Query("DELETE FROM preset_entries WHERE presetId = :presetId")
    suspend fun clearEntries(presetId: Long)

    @Query("DELETE FROM presets WHERE programId = :programId")
    suspend fun clearProgram(programId: Long)
    /** Import is a full restore: presets go, their entries follow by cascade. */
    @Query("DELETE FROM presets")
    suspend fun clearAll()
}

internal const val LAST_EXERCISE_NOTE_SQL = """
    SELECT n.note FROM session_exercise_notes n
    WHERE n.exerciseId = :exerciseId AND TRIM(n.note) != ''
      AND n.sessionId = (
        SELECT x.id FROM sessions x
        WHERE x.id != :excludeSessionId AND x.completedAtMs IS NOT NULL
          AND x.id IN (SELECT l.sessionId FROM set_logs l WHERE l.exerciseId = :exerciseId AND l.done = 1)
        ORDER BY x.startedAtMs DESC, x.id DESC LIMIT 1
      )
"""

@Dao
interface SessionDao {
    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Update
    suspend fun updateSession(session: SessionEntity)

    @Query("UPDATE sessions SET title = :title WHERE id = :id")
    suspend fun setTitle(id: Long, title: String)

    @Query("UPDATE sessions SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String)

    // Private note stays in Room only - no cloud path touches this column.
    @Query("UPDATE sessions SET privateNote = :privateNote WHERE id = :id")
    suspend fun setPrivateNote(id: Long, privateNote: String)

    @Query("UPDATE sessions SET audience = :audience WHERE id = :id")
    suspend fun setAudience(id: Long, audience: String)
    @Query("UPDATE sessions SET durationOverrideSec = :durationSec WHERE id = :id")
    suspend fun setDurationOverride(id: Long, durationSec: Int?)


    @Query("SELECT * FROM session_exercise_notes WHERE sessionId = :sessionId")
    fun observeExerciseNotes(sessionId: Long): Flow<List<SessionExerciseNoteEntity>>

    @Query("SELECT * FROM session_exercise_notes")
    suspend fun allExerciseNotes(): List<SessionExerciseNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putExerciseNote(note: SessionExerciseNoteEntity)

    @Query("DELETE FROM session_exercise_notes WHERE sessionId = :sessionId AND exerciseId = :exerciseId")
    suspend fun deleteExerciseNote(sessionId: Long, exerciseId: Long)

    /** The note from the latest completed workout containing this exercise, never an older annotated one. */
    @Query(LAST_EXERCISE_NOTE_SQL)
    suspend fun lastExerciseNote(exerciseId: Long, excludeSessionId: Long): String?

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun byId(id: Long): SessionEntity?

    /** Completed sessions of one preset since an instant; the quest-bonus once-per-day guard. */
    @Query(
        "SELECT COUNT(*) FROM sessions " +
            "WHERE presetId = :presetId AND completedAtMs IS NOT NULL AND completedAtMs >= :sinceEpochMs",
    )
    suspend fun countCompletedSince(presetId: Long, sinceEpochMs: Long): Int


    @Insert
    suspend fun insertSets(sets: List<SetLogEntity>): List<Long>

    @Update
    suspend fun updateSet(set: SetLogEntity)

    @Query("SELECT * FROM set_logs WHERE id = :id")
    suspend fun setById(id: Long): SetLogEntity?

    @Query("DELETE FROM set_logs WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("UPDATE set_logs SET modifiers = :modifiers WHERE sessionId = :sessionId AND exerciseId = :exerciseId AND exercisePosition = :position")
    suspend fun setModifiers(sessionId: Long, exerciseId: Long, position: Int, modifiers: String)

    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId ORDER BY exercisePosition, setIndex")
    suspend fun setsFor(sessionId: Long): List<SetLogEntity>

    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId ORDER BY exercisePosition, setIndex")
    fun observeSets(sessionId: Long): Flow<List<SetLogEntity>>

    /**
     * Reorder support. The swap runs via a sentinel position because
     * `exercisePosition` is not unique per row — every set of one movement
     * shares it — so a straight A->B, B->A pair would collide mid-swap and
     * merge two movements into one block.
     */
    @Query("UPDATE set_logs SET exercisePosition = :to WHERE sessionId = :sessionId AND exercisePosition = :from")
    suspend fun moveExercisePosition(sessionId: Long, from: Int, to: Int)

    /** The live session, if one was started and never completed or abandoned. */
    @Query("SELECT * FROM sessions WHERE completedAtMs IS NULL ORDER BY startedAtMs DESC LIMIT 1")
    suspend fun liveSession(): SessionEntity?

    @Query("SELECT * FROM sessions WHERE completedAtMs IS NULL ORDER BY startedAtMs DESC LIMIT 1")
    fun observeLiveSession(): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observeSession(id: Long): Flow<SessionEntity?>

    @Query("DELETE FROM sessions WHERE id = :id AND completedAtMs IS NULL")
    suspend fun deleteAbandoned(id: Long)

    /** A completed workout, removed from the chronicle by its owner. */
    @Query("DELETE FROM sessions WHERE id = :id AND completedAtMs IS NOT NULL")
    suspend fun deleteCompleted(id: Long)
    /** set_logs has no FK cascade - the delete removes them explicitly. */
    @Query("DELETE FROM set_logs WHERE sessionId = :id")
    suspend fun deleteSetsFor(id: Long)

    /**
     * Every done set of the movement in a completed workout, newest first. Not cut here: the depth is per variation,
     * so the cut is made after the variation filter ([com.ironvellum.app.data.SetHistory.blocks]).
     */
    @Query(
        "SELECT s.* FROM set_logs s JOIN sessions x ON s.sessionId = x.id " +
            "WHERE s.exerciseId = :exerciseId AND s.done = 1 AND x.completedAtMs IS NOT NULL AND x.deload = 0 " +
            "ORDER BY x.startedAtMs DESC, s.id DESC",
    )
    suspend fun doneSetsNewestFirst(exerciseId: Long): List<SetLogEntity>

    /**
     * The movements this lifter actually trains, most recently used first.
     *
     * With 200+ catalogue rows, a picker sorted alphabetically buries the
     * fifteen movements someone repeats every week under progressions they
     * will never log. Completed sessions only: an abandoned session is not
     * evidence that anything was trained.
     */
    @Query(
        "SELECT s.exerciseId FROM set_logs s JOIN sessions x ON s.sessionId = x.id " +
            "WHERE s.done = 1 AND x.completedAtMs IS NOT NULL " +
            "GROUP BY s.exerciseId ORDER BY MAX(x.startedAtMs) DESC LIMIT :limit",
    )
    fun observeRecentExerciseIds(limit: Int): Flow<List<Long>>

    /**
     * Every done set of each exercise's most recent completed workout, in
     * ONE query: the inner join finds the latest start time of each exercise and
     * stored modifier string once (a grouped scan), the outer join keeps that
     * workout's sets. The top set per exercise and variation is picked in Kotlin
     * ([LastLogged.topSets]), which is where a modifier string becomes a variation.
     */
    @Query(
        "SELECT s.exerciseId AS exerciseId, s.reps AS reps, s.weightKg AS weightKg, " +
            "s.durationSec AS durationSec, s.distanceM AS distanceM, s.grade AS grade, " +
            "x.startedAtMs AS atMs, s.rpe AS rpe, s.modifiers AS modifiers " +
            "FROM set_logs s JOIN sessions x ON s.sessionId = x.id " +
            "JOIN (SELECT s2.exerciseId AS eid, s2.modifiers AS mods, MAX(x2.startedAtMs) AS latest " +
            "FROM set_logs s2 JOIN sessions x2 ON s2.sessionId = x2.id " +
            "WHERE s2.done = 1 AND x2.completedAtMs IS NOT NULL GROUP BY s2.exerciseId, s2.modifiers) l " +
            "ON l.eid = s.exerciseId AND l.mods = s.modifiers AND l.latest = x.startedAtMs " +
            "WHERE s.done = 1 AND x.completedAtMs IS NOT NULL",
    )
    fun observeLatestWorkoutSets(): Flow<List<LastLogged>>

    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SessionEntity>>

    @Query(
        "SELECT * FROM sessions WHERE completedAtMs IS NOT NULL " +
            "AND (:friendView = 0 OR (imported = 0 AND audience IN ('profile', 'friends'))) " +
            "ORDER BY completedAtMs DESC, id DESC LIMIT 5",
    )
    fun observeSocialProfileSessions(friendView: Boolean): Flow<List<SessionEntity>>

    @Transaction
    @Query("SELECT * FROM sessions WHERE completedAtMs IS NOT NULL ORDER BY startedAtMs DESC")
    fun observeCompletedWithSets(): Flow<List<SessionWithSets>>

    @Transaction
    @Query("SELECT * FROM sessions ORDER BY startedAtMs DESC")
    fun observeAllWithSets(): Flow<List<SessionWithSets>>

    /** One completed session with its sets; null while it is live or gone. */
    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id AND completedAtMs IS NOT NULL")
    fun observeCompletedWithSetsById(id: Long): Flow<SessionWithSets?>

    /** Every completed session without its sets, newest first: for callers that read dates and rites, not sets. */
    @Query("SELECT * FROM sessions WHERE completedAtMs IS NOT NULL ORDER BY startedAtMs DESC")
    suspend fun completedSessions(): List<SessionEntity>

    /** When the earliest completed session began; null before the first. */
    @Query("SELECT MIN(startedAtMs) FROM sessions WHERE completedAtMs IS NOT NULL")
    suspend fun firstCompletedStartMs(): Long?

    /** The lifetime strength: the banked score of every completed session, summed. */
    @Query("SELECT COALESCE(SUM(strengthScore), 0) FROM sessions WHERE completedAtMs IS NOT NULL")
    suspend fun lifetimeStrength(): Long

    /** The loaded done sets of completed sessions, by movement name: what the strength profile is built from. */
    @Query(
        "SELECT e.name AS exerciseName, s.weightKg AS weightKg, s.reps AS reps, s.modifiers AS modifiers " +
            "FROM set_logs s JOIN sessions x ON s.sessionId = x.id JOIN exercises e ON e.id = s.exerciseId " +
            "WHERE s.done = 1 AND s.weightKg > 0 AND x.completedAtMs IS NOT NULL AND x.deload = 0",
    )
    suspend fun completedLoadedSets(): List<LiftSetRow>

    /**
     * Completed sessions banked with no strength score that nevertheless hold
     * strength work. A session of nothing but climbing or cardio scores zero
     * honestly and must NOT be counted here, or the repair would reload the
     * whole history on every launch forever looking for work it cannot do.
     */
    @Query(
        """
        SELECT COUNT(*) FROM sessions s
        WHERE s.completedAtMs IS NOT NULL AND s.strengthScore = 0
          AND EXISTS (
            SELECT 1 FROM set_logs l
            JOIN exercises e ON e.id = l.exerciseId
            WHERE l.sessionId = s.id AND l.done = 1 AND e.metric IN ('REPS', 'HOLD')
          )
        """,
    )
    suspend fun unscoredStrengthSessionCount(): Int

    @Query("SELECT COUNT(*) FROM sessions WHERE completedAtMs IS NOT NULL")
    suspend fun completedCount(): Int

    @Query(
        "SELECT COUNT(*) FROM set_logs s JOIN sessions x ON s.sessionId = x.id " +
            "WHERE s.done = 1 AND x.completedAtMs IS NOT NULL",
    )
    suspend fun completedSetCount(): Int

    /** Import is a full restore: sessions go, their set_logs follow by cascade. */
    @Query("DELETE FROM sessions")
    suspend fun clearAll()

    /** A cloud archive replaces the completed ledger but never omits local in-progress work. */
    @Query("DELETE FROM sessions WHERE completedAtMs IS NOT NULL")
    suspend fun clearCompleted()

    /**
     * The CSV-import idempotence key: (startedAtMs, normalised label). A
     * re-imported file must add nothing, so every candidate session asks this
     * before it is allowed in.
     */
    @Query(
        "SELECT COUNT(*) FROM sessions WHERE startedAtMs = :startedAtMs " +
            "AND LOWER(TRIM(label)) = :label",
    )
    suspend fun countImportKey(startedAtMs: Long, label: String): Int

    /** Every logged set for one movement, joined with its session timestamp, newest first. */
    @Query(
        "SELECT s.sessionId AS sessionId, x.startedAtMs AS atMs, x.deload AS deload, s.setIndex AS setIndex, " +
            "s.reps AS reps, s.weightKg AS weightKg, s.modifiers AS modifiers, s.done AS done, " +
            "s.durationSec AS durationSec, s.kind AS kind " +
            "FROM set_logs s JOIN sessions x ON s.sessionId = x.id " +
            "WHERE s.exerciseId = :exerciseId ORDER BY x.startedAtMs DESC, s.setIndex ASC",
    )
    fun observeExerciseSets(exerciseId: Long): Flow<List<ExerciseSetRow>>

    /**
     * The History tab's source: every DONE set of one movement in a COMPLETED trial, newest trial first. Uses the
     * exerciseId index on set_logs, then one primary-key probe per trial; warm-ups are stored unticked so done=1 drops them.
     */
    @Query(
        "SELECT s.sessionId AS sessionId, x.startedAtMs AS startedAtMs, x.label AS label, x.title AS title, x.deload AS deload, " +
            "s.exercisePosition AS exercisePosition, s.setIndex AS setIndex, s.reps AS reps, s.weightKg AS weightKg, " +
            "s.modifiers AS modifiers, s.durationSec AS durationSec, s.distanceM AS distanceM, s.grade AS grade, s.kind AS kind " +
            "FROM set_logs s JOIN sessions x ON s.sessionId = x.id " +
            "WHERE s.exerciseId = :exerciseId AND s.done = 1 AND x.completedAtMs IS NOT NULL " +
            "ORDER BY x.startedAtMs DESC, s.sessionId DESC, s.exercisePosition ASC, s.setIndex ASC",
    )
    fun observeExerciseLog(exerciseId: Long): Flow<List<ExerciseLogRow>>

    /** Done activity (non-REPS) sets from completed sessions, newest first — the title ledger's source. */
    @Query(
        "SELECT s.exerciseId AS exerciseId, e.name AS exerciseName, e.metric AS metric, " +
            "e.category AS category, s.reps AS reps, s.weightKg AS weightKg, " +
            "s.durationSec AS durationSec, s.distanceM AS distanceM, s.grade AS grade " +
            "FROM set_logs s JOIN exercises e ON s.exerciseId = e.id " +
            "JOIN sessions x ON s.sessionId = x.id " +
            "WHERE s.done = 1 AND x.completedAtMs IS NOT NULL AND e.metric NOT IN ('REPS', 'HOLD') " +
            "ORDER BY x.startedAtMs DESC",
    )
    suspend fun completedActivitySets(): List<ActivitySetRow>
}

@Dao
interface StatDao {
    @Query("SELECT * FROM stats ORDER BY takenAtMs DESC")
    fun observeAll(): Flow<List<StatEntity>>

    @Insert
    suspend fun insert(stat: StatEntity)

    /** Corrects a reading's weight in place, restamping the height it is scored against. */
    @Query("UPDATE stats SET weightKg = :weightKg, heightCm = :heightCm WHERE id = :id")
    suspend fun updateWeight(id: Long, weightKg: Double, heightCm: Double)

    @Query("DELETE FROM stats WHERE id = :id")
    suspend fun delete(id: Long)

    /** Import is a full restore: stats are replaced wholesale. */
    @Query("DELETE FROM stats")
    suspend fun clearAll()
}

@Dao
interface ProfileDao {
    @Query("UPDATE profile SET lifetimeStrength = :strength WHERE id = 1")
    suspend fun setLifetimeStrength(strength: Long)
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Query("UPDATE profile SET totalXp = totalXp + :xp WHERE id = 1")
    suspend fun addXp(xp: Long)

    @Query("UPDATE profile SET name = :name WHERE id = 1")
    suspend fun setName(name: String)

    @Query("UPDATE profile SET trainingMode = :mode WHERE id = 1")
    suspend fun setTrainingMode(mode: String)

    @Query("UPDATE profile SET currentTitleId = :titleId WHERE id = 1")
    suspend fun setCurrentTitle(titleId: String?)

    @Query("UPDATE profile SET heightCm = :heightCm WHERE id = 1")
    suspend fun setHeight(heightCm: Double?)

    @Query("UPDATE profile SET sex = :sex WHERE id = 1")
    suspend fun setSex(sex: String)

}

@Dao
interface SkillPracticeDao {
    @Query("SELECT * FROM skill_practices ORDER BY practicedAtMs DESC")
    fun observeAll(): Flow<List<SkillPracticeEntity>>

    @Query("SELECT * FROM skill_practices WHERE skillName = :name AND claimed = 1 LIMIT 1")
    suspend fun claim(name: String): SkillPracticeEntity?

    @Query("DELETE FROM skill_practices WHERE skillName = :name AND claimed = 1")
    suspend fun deleteClaims(name: String)

    /** A passed skill claimed for real, or a claim that is still implied by another one standing down to passed. */
    @Query("UPDATE skill_practices SET passed = :passed WHERE skillName = :name AND claimed = 1")
    suspend fun setPassed(name: String, passed: Boolean)

    @Insert
    suspend fun insert(practice: SkillPracticeEntity)

    /** Import is a full restore: practice history is replaced wholesale. */
    @Query("DELETE FROM skill_practices")
    suspend fun clearAll()
}

@Dao
interface TitleDao {
    @Query("SELECT * FROM title_unlocks")
    fun observeAll(): Flow<List<TitleUnlockEntity>>

    @Query("SELECT titleId FROM title_unlocks")
    suspend fun heldIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(unlocks: List<TitleUnlockEntity>)

    /** Import is a full restore: the unlock ledger is replaced wholesale. */
    @Query("DELETE FROM title_unlocks")
    suspend fun clearAll()
}

@Dao
interface HealthDayDao {
    @Query("SELECT * FROM health_days ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<HealthDayEntity>>

    @Query("SELECT * FROM health_days WHERE epochDay BETWEEN :first AND :last")
    suspend fun between(first: Long, last: Long): List<HealthDayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(days: List<HealthDayEntity>)

    /** Clears rows a previous build wrote with no signal in them. */
    @Query(
        "DELETE FROM health_days WHERE steps = 0 AND distanceKm = 0 " +
            "AND activeKcal = 0 AND sleepMinutes = 0 AND restingHr IS NULL",
    )
    suspend fun purgeEmpty()

    @Query("SELECT COUNT(*) FROM health_days")
    suspend fun count(): Int

    /** Import is a full restore: health days are replaced wholesale. */
    @Query("DELETE FROM health_days")
    suspend fun clearAll()
}


@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements ORDER BY takenAtMs DESC")
    fun observeAll(): Flow<List<MeasurementEntity>>

    @Insert
    suspend fun insert(entry: MeasurementEntity)

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun delete(id: Long)

    /** Import is a full restore: measurements are replaced wholesale. */
    @Query("DELETE FROM measurements")
    suspend fun clearAll()

}

@Dao
interface SyncStateDao {
    @Query("SELECT * FROM sync_state")
    suspend fun all(): List<SyncStateEntity>

    /** Recorded only after a push succeeds, so a failure re-pushes. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<SyncStateEntity>)

    /**
     * Drops watermarks for sessions that no longer exist locally. Tombstones
     * (fingerprint -2147483648, SyncStateEntity.TOMBSTONE) are exactly such
     * sessions and are NOT watermarks: they stay until the cloud row is gone.
     */
    @Query("DELETE FROM sync_state WHERE sessionId NOT IN (:keep) AND fingerprint != -2147483648")
    suspend fun pruneExcept(keep: List<Long>)

    /** The deleted session's watermark goes with it, so nothing references a ghost. */
    @Query("DELETE FROM sync_state WHERE sessionId = :sessionId")
    suspend fun deleteFor(sessionId: Long)

    /** Local ids of trials deleted here whose cloud row has not been deleted yet. */
    @Query("SELECT sessionId FROM sync_state WHERE fingerprint = -2147483648")
    suspend fun tombstoned(): List<Long>

    /** Forgets tombstones once the cloud rows are confirmed gone. */
    @Query("DELETE FROM sync_state WHERE sessionId IN (:ids) AND fingerprint = -2147483648")
    suspend fun clearTombstones(ids: List<Long>)

    /**
     * Forgets every watermark, so the next push re-uploads the whole history.
     * The only recovery from the cloud losing rows: a fingerprint match means
     * "already up there", and after a server-side wipe that claim is false.
     */
    @Query("DELETE FROM sync_state")
    suspend fun clearAll()
}

@Dao
interface IdleDao {
    @Query("SELECT * FROM idle_state WHERE id = 1")
    fun observe(): Flow<IdleStateEntity?>

    @Query("SELECT * FROM idle_state WHERE id = 1")
    suspend fun get(): IdleStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: IdleStateEntity)

    // Archive restore replaces the idle state wholesale.
    @Query("DELETE FROM idle_state")
    suspend fun clearAll()
}

@Dao
interface GachaDao {
    // Returns the ROW, mirroring IdleDao: Repository maps it to a count.
    // Declaring Flow<Int?> against `SELECT *` fails the whole @Database.
    @Query("SELECT * FROM gacha_state WHERE id = 1")
    fun observeRolls(): Flow<GachaStateEntity?>

    @Query("SELECT * FROM gacha_state WHERE id = 1")
    suspend fun get(): GachaStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: GachaStateEntity)

    @Query("SELECT frameId FROM owned_crest_frames")
    fun observeOwnedFrames(): Flow<List<String>>

    @Query("SELECT frameId FROM owned_crest_frames")
    suspend fun ownedFrameIds(): List<String>

    // Equipped crest frame on the single row; null = nothing worn.
    @Query("SELECT equippedFrame FROM gacha_state WHERE id = 1")
    fun observeEquipped(): Flow<String?>

    /** The row id, or -1 when the crest was already held and nothing was inserted. */
    // When the worn crest last changed, or null: the once-a-day rule reads it.
    @Query("SELECT equippedChangedAtMs FROM gacha_state WHERE id = 1")
    fun observeEquipChangedAt(): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFrame(frame: OwnedCrestFrameEntity): Long

    // Crests a draw paid (or that predate sources and may have been): the retro grant's spent inscriptions.
    @Query("SELECT COUNT(*) FROM owned_crest_frames WHERE source IN ('draw', 'legacy')")
    suspend fun drawnFrameCount(): Int

    // Full rows for the archive: the id-only projection loses ownedAtMs.
    @Query("SELECT * FROM owned_crest_frames")
    suspend fun ownedFrames(): List<OwnedCrestFrameEntity>

    @Query("DELETE FROM owned_crest_frames")
    suspend fun clearFrames()

    @Query("DELETE FROM gacha_state")
    suspend fun clearRolls()

    // Relics, strongest first: the rate uses the best one, the vault shows all.
    @Query("SELECT * FROM owned_relics ORDER BY multiplier DESC, drawnAtMs DESC")
    fun observeRelics(): Flow<List<OwnedRelicEntity>>

    @Query("SELECT multiplier FROM owned_relics")
    suspend fun relicMultipliers(): List<Double>

    @Query("SELECT * FROM owned_relics ORDER BY id")
    suspend fun relics(): List<OwnedRelicEntity>

    @Update
    suspend fun updateRelic(relic: OwnedRelicEntity)

    @Insert
    suspend fun insertRelic(relic: OwnedRelicEntity)

    // Archive restore replaces the relic vault wholesale.
    @Query("DELETE FROM owned_relics")
    suspend fun clearRelics()
}

@Dao
interface ProgressPhotoDao {
    @Query("SELECT * FROM progress_photos ORDER BY day DESC, id DESC")
    fun observeAll(): Flow<List<ProgressPhotoEntity>>

    @Query("SELECT * FROM progress_photos ORDER BY day DESC, id DESC")
    suspend fun all(): List<ProgressPhotoEntity>

    @Query("SELECT * FROM progress_photos WHERE kind = :kind AND day = :day AND pose = :pose")
    suspend fun find(kind: String, day: Long, pose: String): ProgressPhotoEntity?

    @Query("SELECT * FROM progress_photos WHERE id = :id")
    suspend fun byId(id: Long): ProgressPhotoEntity?

    @Query("SELECT * FROM progress_photos WHERE sessionId = :sessionId")
    suspend fun forSession(sessionId: Long): List<ProgressPhotoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(row: ProgressPhotoEntity): Long

    @Query("DELETE FROM progress_photos WHERE id = :id")
    suspend fun delete(id: Long)

    /** Archive restore replaces the photo rows wholesale (the files are swept afterwards). */
    @Query("DELETE FROM progress_photos")
    suspend fun clearAll()
}
