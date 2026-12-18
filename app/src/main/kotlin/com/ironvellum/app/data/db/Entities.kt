package com.ironvellum.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String,
    val isWeighted: Boolean,
    /** Stored as the enum name; "REPS" for every pre-activity row. */
    val metric: String = "REPS",
    /** "" for lifting; otherwise e.g. "Cardio", "Sport". */
    val category: String = "",
    /** True for a movement the lifter made; false for every catalogue row. */
    val custom: Boolean = false,
    /** A custom row's needs as [com.ironvellum.app.domain.CustomExercises.encodeNeeds]; "" for the catalogue. */
    val gear: String = "",
    /** A custom row's muscle shares as [com.ironvellum.app.domain.CustomExercises.encodeShares]; "" for the catalogue. */
    val muscles: String = "",
)

@Entity(tableName = "training_programs")
data class TrainingProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val active: Boolean = false,
    val mesocycleStartEpochDay: Long? = null,
    val mesocycleWeeks: Int = 0,
    val mesocycleDeloadWeeksMask: Long = 0,
)

@Entity(
    tableName = "mesocycle_week_prescriptions",
    foreignKeys = [ForeignKey(
        entity = TrainingProgramEntity::class,
        parentColumns = ["id"],
        childColumns = ["programId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("programId", unique = false)],
    primaryKeys = ["programId", "week"],
)
data class MesocycleWeekPrescriptionEntity(
    val programId: Long,
    val week: Int,
    val targetSets: Int?,
    val repLow: Int?,
    val repHigh: Int?,
    val rir: Int?,
    val loadPercent: Int? = null,
)

@Entity(
    tableName = "presets",
    foreignKeys = [
        ForeignKey(
            entity = TrainingProgramEntity::class,
            parentColumns = ["id"],
            childColumns = ["programId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["importKey"], unique = true), Index("programId")],
)
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val note: String,
    val scheduledDay: Int?,
    /** Seven-bit ISO weekday mask; [scheduledDay] remains the oldest day for legacy readers. */
    val scheduledDaysMask: Int = 0,
    val importKey: String? = null,
    val programId: Long = 1,
)

@Entity(
    tableName = "preset_entries",
    foreignKeys = [
        ForeignKey(
            entity = PresetEntity::class,
            parentColumns = ["id"],
            childColumns = ["presetId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("presetId")],
)
data class PresetEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val presetId: Long,
    val exerciseId: Long,
    val targetSets: Int,
    val targetReps: Int,
    val targetWeightKg: Double?,
    val modifiers: String,
    val position: Int,
    /** Shared by the entries done as one superset; null when not in one. Carried onto the sets of a trial begun from the rite. */
    val supersetGroup: Int? = null,
    /**
     * How the lift's sets are laid out ([com.ironvellum.app.domain.SetScheme.encode]); null is Straight, the entry's
     * own sets x reps, which every rite made before schemes existed still is.
     */
    val setScheme: String? = null,
    /**
     * A warm-up exercise: a whole movement done before the trial's first working set, never a working one. It is
     * ticked in the trial's warm-up step and never becomes a set row, so it earns nothing.
     */
    val warmup: Boolean = false,
)

@Entity(
    tableName = "sessions",
    indices = [Index("startedAtMs"), Index("completedAtMs")],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val presetId: Long?,
    val label: String,
    val startedAtMs: Long,
    val completedAtMs: Long?,
    /** This workout started with a manual workout or week deload. */
    val deload: Boolean = false,
    /** Explicit elapsed duration when the workout was logged after the fact; timestamps keep the real start/end. */
    val durationOverrideSec: Int? = null,
    val xpAwarded: Int,
    val strengthScore: Int = 0,
    /** User-authored session title; syncs to the feed. */
    val title: String = "",
    /** PUBLIC note, visible to other players in the feed. */
    val note: String = "",
    /** Device-only note. NEVER uploaded - there is no server column for it. */
    val privateNote: String = "",
    /**
     * True for sessions merged in from a Strong/Hevy CSV import. Imported
     * history earns XP and strength locally but is excluded from the cloud
     * feed push — it still reaches the cloud inside the full-archive backup.
     */
    val imported: Boolean = false,
    /**
     * SessionAudience.wire: 'profile', 'friends' or 'private'. Existing rows
     * get 'profile' from MIGRATION_29_30 — the behaviour every workout had
     * before the column existed.
     */
    val audience: String = "profile",
    /**
     * When the sealed trial was last amended; null for one never touched
     * after sealing. Added by MIGRATION_32_33 with no default, so every
     * existing row reads as unamended.
     */
    val editedAtMs: Long? = null,
    /**
     * What the trial paid when it was sealed, recorded by its first
     * amendment so the in-window raise is capped against the original and
     * repeated amendments cannot ratchet it. Null until first amended;
     * device-only, it never syncs.
     */
    val sealedXp: Int? = null,
)

@Entity(
    tableName = "set_logs",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SetLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val exercisePosition: Int = 0,
    val setIndex: Int,
    val reps: Int,
    val weightKg: Double?,
    val modifiers: String,
    val done: Boolean,
    /** Activity fields — all null for lifting sets. */
    val durationSec: Int? = null,
    val distanceM: Double? = null,
    val grade: String? = null,
    /**
     * [com.ironvellum.app.domain.SetKind] by enum name, like `metric`; an unknown name reads as
     * Working. A warm-up is stored unticked, so nothing that counts ticked sets counts it.
     */
    val kind: String = "WORKING",
    /** Shared by the sets of adjacent blocks done as one superset; null when not in one. */
    val supersetGroup: Int? = null,
    /** How hard the set was, RPE 5 to 10 ([com.ironvellum.app.domain.Effort]); null when never rated. RIR is 10 minus this. */
    val rpe: Int? = null,
    @ColumnInfo(defaultValue = "0") val warmupDone: Boolean = false,
    val targetRepLow: Int? = null,
    val targetRepHigh: Int? = null,
    val targetRir: Int? = null,
)

@Entity(tableName = "stats")
data class StatEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val takenAtMs: Long,
    val weightKg: Double,
    /** Height is now profile-owned; 0.0 sentinel on a row means "profile height not set yet". */
    val heightCm: Double,
    val bodyFatPct: Double?,
)
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Long = 1,
    val name: String,
    val totalXp: Long,
    val currentTitleId: String?,
    val lifetimeStrength: Long = 0,
    val trainingMode: String = "STRENGTH",
    /** Set once in Settings, stamped onto every new stat row. Null = never set. */
    val heightCm: Double? = null,
    /** Sex enum name; feeds the Navy body-fat estimator. */
    val sex: String = "MALE",
    /** Retired: the appearance toggle is gone and nothing reads this. Kept so Room's schema and old archives stay valid. */
    val inkStyle: Boolean = false,
    /**
     * Which strength-scoring formula last touched the stored sessions, as
     * [com.ironvellum.app.domain.StrengthIndex.SCORING_VERSION]. A marker only:
     * recomputing a score from stored sets is Kotlin work the SQL layer cannot
     * express, so the migration writes 0 here and `ensureSeeded` performs the
     * one-time restatement. 0 = pre-marker row (or fresh install).
     */
    val scoringVersion: Int = 0,
)

@Entity(tableName = "skill_practices")
data class SkillPracticeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val skillName: String,
    val practicedAtMs: Long,
    /** 1 = mastery claim, 0 = practice rep toward the standard. */
    val claimed: Boolean = false,
    /** What was actually achieved: seconds held, reps done, or metres. */
    val value: Int = 0,
    /** Added load, when the attempt was weighted. */
    val weightKg: Double? = null,
    /**
     * A claim row (claimed = 1) made by a harder claim rather than by the lifter: the prerequisite is passed, paid
     * its claim XP in [value], and stands as mastered until it is claimed for real or the claim implying it goes.
     */
    val passed: Boolean = false,
)

@Entity(tableName = "title_unlocks")
data class TitleUnlockEntity(
    @PrimaryKey val titleId: String,
    val unlockedAtMs: Long,
)

data class PresetWithEntries(
    @Embedded val preset: PresetEntity,
    @Relation(parentColumn = "id", entityColumn = "presetId")
    val entries: List<PresetEntryEntity>,
) {
    /** The entries that are worked: the ones a trial logs, scores and prescribes. */
    val working: List<PresetEntryEntity> get() = entries.filterNot { it.warmup }
}

data class SessionWithSets(
    @Embedded val session: SessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val sets: List<SetLogEntity>,
)

@Entity(tableName = "health_days")
data class HealthDayEntity(
    @PrimaryKey val epochDay: Long,
    val steps: Int,
    val distanceKm: Double,
    val activeKcal: Int,
    val sleepMinutes: Int,
    val restingHr: Int?,
)

/** Projection for the activity ledger: one done activity set with its exercise's metric/category. */
data class ActivitySetRow(
    val exerciseId: Long,
    val exerciseName: String,
    val metric: String,
    val category: String,
    val reps: Int,
    val weightKg: Double?,
    val durationSec: Int?,
    val distanceM: Double?,
    val grade: String?,
)


@Entity(tableName = "measurements")
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Stored as the enum name; mapped defensively on read. */
    val site: String,
    val valueCm: Double,
    val takenAtMs: Long,
)

/**
 * Push watermark: the fingerprint of each completed session as it was last
 * uploaded successfully. Persisted (not held in memory) because a process-local
 * watermark makes every cold start re-upload the whole training history.
 */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val sessionId: Long,
    val fingerprint: Int,
) {
    companion object {
        /**
         * A [fingerprint] that marks a TOMBSTONE: the trial was deleted on this
         * device and its cloud row still has to go on the next push. The
         * watermark table doubles as the tombstone list, so the delete and its
         * tombstone commit in one Room transaction and travel with the database.
         * Never inferred by diffing the server against the device: on a fresh
         * install that diff reads as "delete everything". Keep in step with the
         * literal in SyncStateDao's queries; pushFingerprint never returns it.
         * // shortcut: a dedicated table if a tombstone ever needs a timestamp.
         */
        const val TOMBSTONE = Int.MIN_VALUE
    }
}


/**
 * Idle game state, single row (id = 1, mirroring profile). The row is created
 * by MIGRATION_16_17; a null read means "first launch before any collect" and
 * callers treat it as the zeroed default.
 */
@Entity(tableName = "idle_state")
data class IdleStateEntity(
    @PrimaryKey val id: Long = 1,
    // Zeroed defaults: callers read `idleDao.get() ?: IdleStateEntity()` for the
    // pre-migration/first-launch case, which needs a no-arg construction.
    val essence: Long = 0,
    val shadows: Int = 0,
    val relicMultiplier: Double = 1.0,
    val lastCollectedAtMs: Long = 0,
    // Essence ever earned, never spent: [essence] falls when it buys an
    // inscription, and the board and the server's greatest() rule need a number
    // that only rises.
    val lifetimeEssence: Long = 0,
)

/**
 * Gacha bank: unspent level-up rolls, single row (id = 1, mirroring idle_state).
 * A null read means "no rolls banked yet" — callers treat it as zero.
 */
@Entity(tableName = "gacha_state")
data class GachaStateEntity(
    @PrimaryKey val id: Long = 1,
    val rolls: Int = 0,
    // Cosmetic override: id from Gacha.CREST_FRAMES worn on the lifter crest.
    // Carried on the entity (nullable) so every copy()/upsert of the single
    // row preserves it instead of wiping the equipped choice.
    val equippedFrame: String? = null,
    // Figure-only draws since the last relic or frame. Persisted because pity
    // has to survive the app being closed between rank-ups: held in memory it
    // would reset on every launch and never actually fire.
    val figureStreak: Int = 0,
    // Highest level that has ever paid its level-up inscription. Levels fall
    // when XP is refunded; without this a claim, unclaim, reclaim loop would
    // pay the same level again every lap.
    val rollLevelMark: Int = 0,
    // Draws since the last relic: at Gacha.RELIC_PITY - 1 the next is a relic.
    val relicPity: Int = 0,
    // Inscriptions ever spent, so the first draw can be told from a later one.
    val drawsSpent: Int = 0,
    // Extra inscriptions bought with essence; sets the price of the next.
    val offeringsMade: Int = 0,
    // The last one-time grant pass this lifter has had (Veil.GRANT_VERSION).
    val veilGrantVersion: Int = 0,
    // When the worn crest was last changed (an equip or an unequip), or null if it never was. The worn
    // crest can change once a local day; the first change is always allowed.
    val equippedChangedAtMs: Long? = null,
)

/**
 * One owned crest per row; id is the stable catalogue id from [com.ironvellum.app.domain.Crests]. [source] is how
 * it was come by ([com.ironvellum.app.domain.CrestSource]): the retro grant counts a crest as a spent inscription
 * only when a draw paid it. A row from before sources reads "legacy".
 */
@Entity(tableName = "owned_crest_frames")
data class OwnedCrestFrameEntity(
    @PrimaryKey val frameId: String,
    val ownedAtMs: Long,
    val source: String = "legacy",
)

/**
 * A relic a draw produced. The idle rate uses the STRONGEST multiplier, but a
 * relic still has a name and a moment it was drawn — discarding those left the
 * lifter with a bare ×1.24 and no way to see what earned it.
 */
/**
 * What the lifter wrote about one exercise in one trial. Device-only like the
 * private trial note: nothing in the cloud push reads it. A blank note is not
 * stored, so a row always has text.
 */
@Entity(
    tableName = "session_exercise_notes",
    primaryKeys = ["sessionId", "exerciseId"],
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("exerciseId")],
)
data class SessionExerciseNoteEntity(
    val sessionId: Long,
    val exerciseId: Long,
    val note: String,
)

@Entity(
    tableName = "owned_relics",
    // One row per relic: a duplicate refines the row instead of adding one.
    indices = [Index(value = ["relicId"], unique = true)],
)
data class OwnedRelicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val multiplier: Double,
    val drawnAtMs: Long,
    // Stable `house.form` id from RelicHouses.CATALOGUE; the name follows from it. Empty only for a
    // row written by a test that does not care; every real row has one.
    val relicId: String = "",
    // Duplicates this relic has absorbed (draws, or legacy relics folded into it by the migration).
    val refinements: Int = 0,
)

/**
 * A catalogue exercise the lifter starred in the picker. Preferences, not
 * training: the row is cleaned up with its exercise (cascade), and nothing
 * else reads it. exerciseId is the primary key, so it is its own index.
 */
@Entity(
    tableName = "favourite_exercises",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class FavouriteExerciseEntity(
    @PrimaryKey val exerciseId: Long,
    val addedAtMs: Long,
)

/**
 * A progress photo's row: the picture itself is a file in app-private storage ([fileName]), never in the database and
 * never in the cloud. A WORKOUT row is the one photo of [day] (the epoch day, in the zone it was taken) and names the
 * workout it was last set from; a POSE row is one pose of the week whose Monday is [day], with no workout. [pose] is ''
 * for a workout photo so the unique index (kind, day, pose) holds both rules: one workout photo a day, one of each pose a week.
 */
@Entity(
    tableName = "progress_photos",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index(value = ["kind", "day", "pose"], unique = true)],
)
data class ProgressPhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val day: Long,
    val sessionId: Long?,
    val pose: String,
    val fileName: String,
    val takenAtMs: Long,
)
