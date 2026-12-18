package com.ironvellum.app.data

import android.content.Context
import com.ironvellum.app.data.db.DraftReceipt
import com.ironvellum.app.data.db.DraftReceiptDao
import com.ironvellum.app.data.db.LocalConnectorDao
import com.ironvellum.app.data.db.LocalIdentity
import com.ironvellum.app.data.db.PortableWorkoutReceipt
import com.ironvellum.app.data.db.LocalObject
import com.ironvellum.app.data.db.LocalSnapshot
import com.ironvellum.app.data.db.LocalReceipt
import com.ironvellum.app.data.db.PreparationDao
import com.ironvellum.app.data.db.PreparationRoutineEntity
import com.ironvellum.app.data.db.PresetPreparationEntity
import com.ironvellum.app.data.db.SessionPreparationEntity
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.ironvellum.app.data.db.ExerciseDao
import com.ironvellum.app.data.db.FavouriteExerciseDao
import com.ironvellum.app.data.db.FavouriteExerciseEntity
import com.ironvellum.app.data.db.ExerciseEntity
import com.ironvellum.app.data.db.GachaDao
import com.ironvellum.app.data.db.GachaStateEntity
import com.ironvellum.app.data.db.HealthDayDao
import com.ironvellum.app.data.db.HealthDayEntity
import com.ironvellum.app.data.db.IdleDao
import com.ironvellum.app.data.db.IdleStateEntity
import com.ironvellum.app.data.db.MeasurementDao
import com.ironvellum.app.data.db.MeasurementEntity
import com.ironvellum.app.data.db.OwnedCrestFrameEntity
import com.ironvellum.app.data.db.PresetDao
import com.ironvellum.app.data.db.TrainingProgramDao
import com.ironvellum.app.data.db.TrainingProgramEntity
import com.ironvellum.app.data.db.MesocycleWeekPrescriptionDao
import com.ironvellum.app.data.db.MesocycleWeekPrescriptionEntity
import com.ironvellum.app.data.db.PresetEntity
import com.ironvellum.app.data.db.PresetEntryEntity
import com.ironvellum.app.data.db.ProfileDao
import com.ironvellum.app.data.db.ProfileEntity
import com.ironvellum.app.data.db.SessionDao
import com.ironvellum.app.data.db.SessionEntity
import com.ironvellum.app.data.db.SessionExerciseNoteEntity
import com.ironvellum.app.data.db.SetLogEntity
import com.ironvellum.app.data.db.SkillPracticeDao
import com.ironvellum.app.data.db.SkillPracticeEntity
import com.ironvellum.app.data.db.StatDao
import com.ironvellum.app.domain.RelicHouses
import com.ironvellum.app.domain.RelicRow
import com.ironvellum.app.domain.Relics
import com.ironvellum.app.domain.Xp
import com.ironvellum.app.data.db.StatEntity
import com.ironvellum.app.data.db.SyncStateDao
import com.ironvellum.app.data.db.SyncStateEntity
import com.ironvellum.app.data.db.TitleDao
import com.ironvellum.app.data.db.TitleUnlockEntity
import com.ironvellum.app.data.db.OwnedRelicEntity
import com.ironvellum.app.data.db.ProgressPhotoDao
import com.ironvellum.app.data.db.ProgressPhotoEntity

@Database(
    entities = [
        DraftReceipt::class,
        LocalIdentity::class,
        PortableWorkoutReceipt::class,
        LocalObject::class,
        LocalSnapshot::class,
        LocalReceipt::class,
        PreparationRoutineEntity::class,
        PresetPreparationEntity::class,
        SessionPreparationEntity::class,
        ExerciseEntity::class,
        TrainingProgramEntity::class,
        MesocycleWeekPrescriptionEntity::class,
        PresetEntity::class,
        PresetEntryEntity::class,
        SessionEntity::class,
        SetLogEntity::class,
        StatEntity::class,
        ProfileEntity::class,
        TitleUnlockEntity::class,
        SkillPracticeEntity::class,
        HealthDayEntity::class,
        MeasurementEntity::class,
        SyncStateEntity::class,
        IdleStateEntity::class,
        GachaStateEntity::class,
        OwnedCrestFrameEntity::class,
        OwnedRelicEntity::class,
        FavouriteExerciseEntity::class,
        SessionExerciseNoteEntity::class,
        ProgressPhotoEntity::class,
    ],
    version = IronvellumDatabase.VERSION,
    exportSchema = true,
)
abstract class IronvellumDatabase : RoomDatabase() {
    internal abstract fun draftReceiptDao(): DraftReceiptDao
    internal abstract fun localConnectorDao(): LocalConnectorDao
    abstract fun preparationDao(): PreparationDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun trainingProgramDao(): TrainingProgramDao
    abstract fun presetDao(): PresetDao
    abstract fun mesocycleWeekPrescriptionDao(): MesocycleWeekPrescriptionDao
    abstract fun sessionDao(): SessionDao
    abstract fun statDao(): StatDao
    abstract fun profileDao(): ProfileDao
    abstract fun titleDao(): TitleDao
    abstract fun skillPracticeDao(): SkillPracticeDao
    abstract fun healthDayDao(): HealthDayDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun idleDao(): IdleDao
    abstract fun gachaDao(): GachaDao
    abstract fun favouriteExerciseDao(): FavouriteExerciseDao
    abstract fun progressPhotoDao(): ProgressPhotoDao

    companion object {
        /** Bump together with a new Migration in MIGRATIONS; single source for tests too. */
        const val VERSION = 59

        /**
         * When a sealed trial was amended, and what it paid when sealed (the
         * amendment cap's base). Nullable with no default: every existing
         * trial was never amended, and no row is read or rewritten.
         */
        /**
         * Level-up inscriptions are paid once per level ever reached. Existing
         * lifters start with their current level as already paid: every level
         * up to it paid (or was knowingly forgone) under the old rules.
         */
        /**
         * Warm-ups and supersets, kept from a Hevy import. Every existing set
         * is a plain working set outside any superset, which the defaults say.
         */
        /**
         * A note per exercise per trial. Purely additive: one new table, no
         * existing row read or rewritten. DDL matches
         * [SessionExerciseNoteEntity] (composite key, both foreign keys
         * cascading, the exerciseId index) or Room refuses to open.
         */
        /**
         * Veil pacing and the essence sink: relic pity, draws spent, extra
         * inscriptions bought and the one-time grant version on the gacha row,
         * and a monotonic lifetime essence on the idle row. Lifetime starts at
         * the essence held now (nothing has been spent yet). The grant version
         * starts at 0 so the retro pass runs once on the next launch.
         *
         * Relic houses ride the same version (37 is not released): owned_relics gains a stable
         * relicId and a refinement count, every stored relic is placed in a house by
         * [RelicHouses.place], and the relicId becomes unique. Nothing is lost: a relic that cannot
         * have a cell of its own folds into one as a counted refinement.
         */
        private val MIGRATION_36_37 = object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gacha_state ADD COLUMN relicPity INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE gacha_state ADD COLUMN drawsSpent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE gacha_state ADD COLUMN offeringsMade INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE gacha_state ADD COLUMN veilGrantVersion INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE idle_state ADD COLUMN lifetimeEssence INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE idle_state SET lifetimeEssence = essence")
                db.execSQL("ALTER TABLE owned_relics ADD COLUMN relicId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE owned_relics ADD COLUMN refinements INTEGER NOT NULL DEFAULT 0")
                val legacy = db.query("SELECT id, name, multiplier, drawnAtMs FROM owned_relics").use { c ->
                    buildList {
                        while (c.moveToNext()) add(RelicRow(c.getLong(0), null, c.getString(1), c.getDouble(2), c.getLong(3)))
                    }
                }
                val placed = RelicHouses.place(legacy)
                db.execSQL("DELETE FROM owned_relics")
                placed.forEach {
                    db.execSQL(
                        "INSERT INTO owned_relics (id, name, multiplier, drawnAtMs, relicId, refinements) VALUES (?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(it.key, RelicHouses.byId(it.relicId)!!.name, it.multiplier, it.drawnAtMs, it.relicId, it.refinements),
                    )
                }
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_owned_relics_relicId` ON `owned_relics` (`relicId`)")
                // The stored relic number stays the whole vault stacked, now over the placed relics. Placing
                // keeps every multiplier and never lowers the stack, so it only differs from the stored one
                // when more than 16 relics folded and the strongest was raised to hold the rate.
                if (placed.isNotEmpty()) {
                    db.execSQL(
                        "UPDATE idle_state SET relicMultiplier = ?",
                        arrayOf<Any?>(Relics.effectiveMultiplier(placed.map { it.multiplier })),
                    )
                }
            }
        }

        private val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `session_exercise_notes` (" +
                        "`sessionId` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `note` TEXT NOT NULL, " +
                        "PRIMARY KEY(`sessionId`, `exerciseId`), " +
                        "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_session_exercise_notes_exerciseId` " +
                        "ON `session_exercise_notes` (`exerciseId`)",
                )
            }
        }

        private val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE set_logs ADD COLUMN warmup INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN supersetGroup INTEGER")
            }
        }

        private val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gacha_state ADD COLUMN rollLevelMark INTEGER NOT NULL DEFAULT 0")
                val totalXp = db.query("SELECT totalXp FROM profile LIMIT 1").use { c ->
                    if (c.moveToFirst()) c.getLong(0) else 0L
                }
                db.execSQL(
                    "INSERT OR IGNORE INTO gacha_state (id, rolls, equippedFrame, figureStreak, rollLevelMark) " +
                        "VALUES (1, 0, NULL, 0, 0)",
                )
                db.execSQL("UPDATE gacha_state SET rollLevelMark = ${Xp.levelFor(totalXp)} WHERE id = 1")
            }
        }

        private val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN editedAtMs INTEGER")
                db.execSQL("ALTER TABLE sessions ADD COLUMN sealedXp INTEGER")
            }
        }

        /**
         * Renames the seeded default profile name from "Lifter" to
         * "Ironbound", the glossary's word for the user. Only the exact seed
         * is touched, so any name someone typed survives; someone who typed
         * "Lifter" on purpose is renamed too, which was accepted as the cost
         * of not leaving the retired word on every untouched install.
         */
        private val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE profile SET name = 'Ironbound' WHERE name = 'Lifter'")
            }
        }

        /**
         * Picker favourites. Purely additive: one new table, no existing
         * row read or rewritten. DDL matches [FavouriteExerciseEntity]
         * (NOT NULL columns, cascade to exercises) or Room refuses to open.
         */
        private val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `favourite_exercises` (" +
                        "`exerciseId` INTEGER NOT NULL, `addedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`exerciseId`), " +
                        "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
            }
        }

        /**
         * Per-workout cloud audience. 'profile' (follow the profile's
         * visibility) is what every existing workout already meant, so the
         * default changes nobody's sharing on upgrade.
         */
        private val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN audience TEXT NOT NULL DEFAULT 'profile'")
            }
        }

        /**
         * Marks sessions merged in from a Strong/Hevy CSV import. Existing
         * rows are all app-logged: default 0 keeps every one of them pushable.
         */
        private val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN imported INTEGER NOT NULL DEFAULT 0")
            }
        }

        // The strength formula changed (taper + difficulty weighting). A schema
        // bump alone restates nothing: stored sessions keep the numbers the
        // old formula paid. The migration only marks the rows; the actual
        // recomputation from stored sets is Kotlin work (StrengthIndex), so it
        // happens once in ensureSeeded, guarded by profile.scoringVersion.
        private val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profile ADD COLUMN scoringVersion INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Height and sex move onto the profile (set once in Settings) so the
        // stat log no longer asks for height on every reading. heightCm is
        // backfilled from the newest stat row that actually carries one; with
        // no stats the column simply stays NULL and Settings prompts for it.
        // Column types must match ProfileEntity exactly or Room refuses to
        // open the database (no destructive fallback by design).
        private val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profile ADD COLUMN heightCm REAL")
                db.execSQL("ALTER TABLE profile ADD COLUMN sex TEXT NOT NULL DEFAULT 'MALE'")
                db.execSQL(
                    "UPDATE profile SET heightCm = " +
                        "(SELECT heightCm FROM stats WHERE heightCm > 0 " +
                        "ORDER BY takenAtMs DESC, id DESC LIMIT 1)",
                )
            }
        }

        // Equipped crest frame: which catalogue frame the lifter wears on
        // their crest. Nullable column, default NULL = nothing worn. Column
        // type must match GachaStateEntity.equippedFrame (String?) exactly.
        private val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gacha_state ADD COLUMN equippedFrame TEXT")
            }
        }

        // Relic vault: every relic a draw produced. The rate still uses the
        // strongest multiplier; this table is what lets the lifter SEE them.
        private val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `owned_relics` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`multiplier` REAL NOT NULL, " +
                        "`drawnAtMs` INTEGER NOT NULL)",
                )
                // Backfill: a relic drawn before this table existed lives only
                // as idle_state.relicMultiplier. Without this the vault reads
                // empty while the army panel still shows the multiplier.
                db.execSQL(
                    "INSERT INTO `owned_relics` (`name`, `multiplier`, `drawnAtMs`) " +
                        "SELECT 'Nameless Relic', `relicMultiplier`, `lastCollectedAtMs` " +
                        "FROM `idle_state` WHERE `relicMultiplier` > 1.0",
                )
            }
        }

        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Gacha: banked rolls (single row, mirroring idle_state) and
                // owned crest frames. Column types must match the entities
                // exactly or Room refuses to open the database (no destructive
                // fallback by design).
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gacha_state` (" +
                        "`id` INTEGER PRIMARY KEY NOT NULL, " +
                        "`rolls` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `gacha_state` " +
                        "(`id`, `rolls`) VALUES (1, 0)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `owned_crest_frames` (" +
                        "`frameId` TEXT PRIMARY KEY NOT NULL, " +
                        "`ownedAtMs` INTEGER NOT NULL)",
                )
            }
        }

        // Version 11 is the shipped baseline. Every future schema change
        // REQUIRES an explicit Migration registered via addMigrations(...):
        // Room must be allowed to throw on an unknown schema rather than
        // silently delete a user's training history (fallbackToDestructiveMigration
        // was removed for exactly that reason — an upgrade wiped all data).
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Feed fields: title and public note sync; privateNote is device-only.
                db.execSQL("ALTER TABLE sessions ADD COLUMN title TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sessions ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sessions ADD COLUMN privateNote TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Activity dimension: defaults keep every existing row a plain lifting entry.
                db.execSQL("ALTER TABLE exercises ADD COLUMN metric TEXT NOT NULL DEFAULT 'REPS'")
                db.execSQL("ALTER TABLE exercises ADD COLUMN category TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN durationSec INTEGER")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN distanceM REAL")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN grade TEXT")
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Body measurements are device-only by design: the cloud schema
                // has no table for them, so there is no sync path to grow here.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `measurements` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`site` TEXT NOT NULL, " +
                        "`valueCm` REAL NOT NULL, " +
                        "`takenAtMs` INTEGER NOT NULL)",
                )
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Measurement goals removed: sizes are tracked without targets.
                db.execSQL("DROP TABLE IF EXISTS measurement_goals")
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Push watermark. Without it every cold start re-uploaded the
                // entire completed history on the first sync.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sync_state` (" +
                        "`sessionId` INTEGER PRIMARY KEY NOT NULL, " +
                        "`fingerprint` INTEGER NOT NULL)",
                )
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Idle game, single row. Column types must match IdleStateEntity
                // exactly or Room refuses to open the database (there is no
                // destructive fallback by design). Seed the row so the first
                // collect has a baseline; lastCollectedAtMs = 0 means the very
                // first collect pays a capped amount at the floor rate once.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `idle_state` (" +
                        "`id` INTEGER PRIMARY KEY NOT NULL, " +
                        "`essence` INTEGER NOT NULL, " +
                        "`shadows` INTEGER NOT NULL, " +
                        "`relicMultiplier` REAL NOT NULL, " +
                        "`lastCollectedAtMs` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `idle_state` " +
                        "(`id`, `essence`, `shadows`, `relicMultiplier`, `lastCollectedAtMs`) " +
                        "VALUES (1, 0, 0, 1.0, 0)",
                )
            }
        }

        /**
         * Single source of truth for the migration chain. Every future schema
         * change REQUIRES adding its Migration here AND bumping `version`.
         */
        /**
         * The hand-drawn ink treatment is a display preference, so it lives with
         * the other Settings values on the profile. Defaults to on: that is the
         * app's look, and the toggle exists to leave it, not to opt in.
         */
        private val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE profile ADD COLUMN inkStyle INTEGER NOT NULL DEFAULT 1",
                )
            }
        }
        /**
         * CLEAN is now the default appearance. Overwriting the stored value is
         * acceptable: the toggle is unreleased, so no user has expressed a
         * preference yet. The table is `profile` (singular).
         */
        private val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE profile SET inkStyle = 0")
            }
        }

        /**
         * Every catalogue movement that was a hold at schema 24, lowercased.
         * Frozen on purpose — see [MIGRATION_23_24].
         */
        private val HOLD_EXERCISE_NAMES: List<String> = listOf(
            "active bar hang", "weighted plank", "plank",
            "dead hang", "one-arm hang", "wall handstand", "crow pose",
            "freestanding handstand", "one-arm handstand",
            "front row hold", "tuck front lever", "advanced tuck front lever",
            "one-leg front lever", "straddle front lever", "front lever",
            "one-arm front lever",
            "tuck back lever", "advanced tuck back lever", "straddle back lever",
            "back lever",
            "frog stand", "tuck planche", "advanced tuck planche",
            "one-leg planche", "straddle planche", "full planche",
            "ring support hold", "iron cross", "human flag",
            "hollow hold", "l-sit", "v-sit", "manna",
            "deep squat hold", "pancake", "bridge", "front split", "german hang",
        )

        /**
         * Static holds become [ExerciseMetric.HOLD], and their logged figure
         * moves from `reps` to `durationSec` where it belongs.
         *
         * Before this, a hold was catalogued as REPS and its seconds were
         * typed into the reps box, so a 45-second hollow hold read as
         * forty-five repetitions to XP, the strength score, personal records,
         * rep-count titles, progressive overload and volume alike.
         *
         * The hold names are listed literally rather than derived from
         * [Seed]: a migration must keep doing in five years exactly what it
         * did today, and deriving the list would let a future catalogue edit
         * silently rewrite a different set of historical rows.
         *
         * Only rows that still look unmigrated are touched — `reps > 0` with
         * no `durationSec` — so re-running is a no-op and a set that somehow
         * already carries seconds is left alone.
         */
        private val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val names = HOLD_EXERCISE_NAMES.joinToString(",") { "'${it.replace("'", "''")}'" }
                db.execSQL(
                    "UPDATE exercises SET metric = 'HOLD' " +
                        "WHERE metric = 'REPS' AND LOWER(name) IN ($names)",
                )
                db.execSQL(
                    "UPDATE set_logs SET durationSec = reps, reps = 0 " +
                        "WHERE durationSec IS NULL AND reps > 0 AND exerciseId IN " +
                        "(SELECT id FROM exercises WHERE metric = 'HOLD')",
                )
                // The modifier was how a hold used to announce itself. Now the
                // metric says it, and leaving the chip on every set of every
                // hold is noise the lifter cannot remove.
                db.execSQL(
                    "UPDATE set_logs SET modifiers = '' " +
                        "WHERE LOWER(modifiers) = 'hold seconds' AND exerciseId IN " +
                        "(SELECT id FROM exercises WHERE metric = 'HOLD')",
                )
                db.execSQL(
                    "UPDATE preset_entries SET modifiers = '' " +
                        "WHERE LOWER(modifiers) = 'hold seconds' AND exerciseId IN " +
                        "(SELECT id FROM exercises WHERE metric = 'HOLD')",
                )
            }
        }

        /**
         * Restores INK as the appearance, reversing [MIGRATION_22_23].
         *
         * That migration made CLEAN the default on the same grounds this one
         * uses to undo it: the toggle is still unreleased, so no lifter has
         * expressed a preference and overwriting the stored value costs nobody
         * a choice they made. The reason for the reversal is that CLEAN is
         * indistinguishable from every other dark RPG fitness tracker, while
         * the brushed edges are the one thing in this UI that is only ours.
         */
        private val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE profile SET inkStyle = 1")
            }
        }

        /**
         * Renames the top crest frame's catalogue id from "monarch" to
         * "masterwork".
         *
         * That id is not cosmetic bookkeeping: it is stored per owned row and
         * again on `gacha_state` as the equipped frame, so leaving it behind
         * would keep the old name on disk forever and orphan the art the
         * moment the catalogue stopped answering to it. Both sites move
         * together, and [ExportReader] maps the legacy id on the way in so an
         * archive written before this release still restores its crest.
         */
        private val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE owned_crest_frames SET frameId = 'masterwork' WHERE frameId = 'monarch'")
                db.execSQL("UPDATE gacha_state SET equippedFrame = 'masterwork' WHERE equippedFrame = 'monarch'")
            }
        }

        /**
         * Adds the pity counter to the gacha row.
         *
         * Existing lifters start at 0, which is the generous reading: someone
         * who has already had a long grey run gets pity sooner rather than
         * carrying a debt they cannot see.
         */
        private val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gacha_state ADD COLUMN figureStreak INTEGER NOT NULL DEFAULT 0")
            }
        }


        /**
         * Crests learn where they came from, and the worn crest learns when it last changed.
         *
         * `source` is "legacy" for every row that exists: it could have been a draw or a milestone, and the
         * retro grant treats legacy as a draw, which can only ever under-pay it. Aurora, void and masterwork
         * were never milestones, so they are known draws. `equippedChangedAtMs` is null: the first change
         * after this release is always allowed.
         */
        private val MIGRATION_37_38 = object : Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE owned_crest_frames ADD COLUMN source TEXT NOT NULL DEFAULT 'legacy'")
                db.execSQL("UPDATE owned_crest_frames SET source = 'draw' WHERE frameId IN ('aurora', 'void', 'masterwork')")
                db.execSQL("ALTER TABLE gacha_state ADD COLUMN equippedChangedAtMs INTEGER")
            }
        }

        /**
         * Set kinds replace the per-set warm-up flag: Working, Warm-up, Drop, Failure and
         * Rest-pause, stored as the enum name in `kind`. SQLite before 3.35 (minSdk 29 ships
         * 3.28) cannot drop a column, so the table is rebuilt: every row is copied with its own
         * id, a ticked-or-not warm-up becomes WARMUP and everything else WORKING. DDL matches
         * [SetLogEntity] (the sessionId foreign key cascading, the sessionId index) or Room
         * refuses to open.
         */
        private val MIGRATION_38_39 = object : Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `set_logs_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`sessionId` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `exercisePosition` INTEGER NOT NULL, " +
                        "`setIndex` INTEGER NOT NULL, `reps` INTEGER NOT NULL, `weightKg` REAL, `modifiers` TEXT NOT NULL, " +
                        "`done` INTEGER NOT NULL, `durationSec` INTEGER, `distanceM` REAL, `grade` TEXT, " +
                        "`kind` TEXT NOT NULL, `supersetGroup` INTEGER, " +
                        "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL(
                    "INSERT INTO set_logs_new (id, sessionId, exerciseId, exercisePosition, setIndex, reps, weightKg, " +
                        "modifiers, done, durationSec, distanceM, grade, kind, supersetGroup) " +
                        "SELECT id, sessionId, exerciseId, exercisePosition, setIndex, reps, weightKg, modifiers, done, " +
                        "durationSec, distanceM, grade, CASE WHEN warmup = 1 THEN 'WARMUP' ELSE 'WORKING' END, supersetGroup " +
                        "FROM set_logs",
                )
                db.execSQL("DROP TABLE set_logs")
                db.execSQL("ALTER TABLE set_logs_new RENAME TO set_logs")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_set_logs_sessionId` ON `set_logs` (`sessionId`)")
            }
        }

        /**
         * Custom exercises: a flag, the gear a custom movement needs and its own muscle shares. Every existing row
         * is catalogue or an earlier import, so none is flagged (flagging would reprice history).
         */
        private val MIGRATION_39_40 = object : Migration(39, 40) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN custom INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercises ADD COLUMN gear TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE exercises ADD COLUMN muscles TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Supersets in rites and effort per set. A rite entry gains the superset group it belongs to, carried
         * onto the sets of a trial begun from the rite; a set gains its RPE (5 to 10, RIR is 10 minus it).
         * Both nullable with no default: every existing entry is in no superset, every existing set was never
         * rated, and no row is rewritten. Independent of every other column, so it applies on top of any v40.
         */
        private val MIGRATION_40_41 = object : Migration(40, 41) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE preset_entries ADD COLUMN supersetGroup INTEGER")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN rpe INTEGER")
            }
        }

        /**
         * Set schemes in rites: a rite entry gains the text that says how its lift's sets are laid out (top set and
         * back-offs, drops, custom). Nullable with no default: null is Straight, which every existing entry is, and no
         * row is rewritten. Independent of every other column, so it applies on top of any v41.
         */
        private val MIGRATION_41_42 = object : Migration(41, 42) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE preset_entries ADD COLUMN setScheme TEXT")
            }
        }

        /**
         * Warm-up exercises in rites: a rite entry gains a flag for a whole movement done as warm-up. Every existing
         * entry is worked, which the default says, and no row is rewritten. Independent of every other column.
         */
        private val MIGRATION_42_43 = object : Migration(42, 43) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE preset_entries ADD COLUMN warmup INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * History at scale: the three columns the history queries filter and sort on get an index. `sessions` had none
         * (every "completed" or "latest" read scanned the table) and `set_logs` only one on the session, while the
         * per-lift queries join on `exerciseId`. Indices only: no row is read or rewritten, and the names are the ones
         * Room derives, so the migrated schema is the one a fresh install gets.
         */
        private val MIGRATION_43_44 = object : Migration(43, 44) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_startedAtMs` ON `sessions` (`startedAtMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_completedAtMs` ON `sessions` (`completedAtMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_set_logs_exerciseId` ON `set_logs` (`exerciseId`)")
            }
        }

        /**
         * Passed skills: a claim row gains a flag for a prerequisite marked passed by a harder claim. Every existing
         * row was made by the lifter, which the default says, and no row is rewritten; the prerequisites owed to
         * claims already made are marked by the repository's reconcile, which pays their XP and banks any level.
         */
        private val MIGRATION_44_45 = object : Migration(44, 45) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE skill_practices ADD COLUMN passed INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Progress photos: a new table for the photo rows (the pictures are files in app-private storage). A new table
         * touches no existing row; the DDL matches [ProgressPhotoEntity] or Room refuses to open.
         */
        private val MIGRATION_45_46 = object : Migration(45, 46) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `progress_photos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`kind` TEXT NOT NULL, `day` INTEGER NOT NULL, `sessionId` INTEGER, `pose` TEXT NOT NULL, " +
                        "`fileName` TEXT NOT NULL, `takenAtMs` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_photos_sessionId` ON `progress_photos` (`sessionId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_progress_photos_kind_day_pose` ON `progress_photos` (`kind`, `day`, `pose`)")
            }
        }

        private val MIGRATION_46_47 = object : Migration(46, 47) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS preparation_routines (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, kind TEXT NOT NULL, name TEXT NOT NULL, stepsJson TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS preset_preparations (presetId INTEGER NOT NULL, kind TEXT NOT NULL, mode TEXT NOT NULL, routineId INTEGER, PRIMARY KEY(presetId, kind), FOREIGN KEY(presetId) REFERENCES presets(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE TABLE IF NOT EXISTS session_preparations (sessionId INTEGER NOT NULL, kind TEXT NOT NULL, snapshotJson TEXT NOT NULL, progressJson TEXT NOT NULL, PRIMARY KEY(sessionId, kind), FOREIGN KEY(sessionId) REFERENCES sessions(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
            }
        }

        private val MIGRATION_47_48 = object : Migration(47, 48) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE presets ADD COLUMN importKey TEXT")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_presets_importKey ON presets (importKey)")
            }
        }

        private val MIGRATION_48_49 = object : Migration(48, 49) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE set_logs ADD COLUMN warmupDone INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_49_50 = object : Migration(49, 50) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE mcp_draft_receipts (
                    backend TEXT NOT NULL, userId TEXT NOT NULL, draftId TEXT NOT NULL,
                    contentHash TEXT NOT NULL, localPresetId INTEGER NOT NULL, savedAtMs INTEGER NOT NULL,
                    ackPending INTEGER NOT NULL, PRIMARY KEY(backend, userId, draftId))""")
            }
        }

        private val MIGRATION_50_51 = object : Migration(50, 51) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE local_connector_identity (slot INTEGER NOT NULL PRIMARY KEY, datasetId TEXT NOT NULL)")
                db.execSQL("""CREATE TABLE local_connector_objects (kind TEXT NOT NULL, rowId INTEGER NOT NULL,
                    opaqueId TEXT NOT NULL, PRIMARY KEY(kind,rowId))""")
                db.execSQL("""CREATE TABLE local_connector_exports (datasetId TEXT NOT NULL, snapshotId TEXT NOT NULL,
                    contextSha256 TEXT NOT NULL, exportedAtMs INTEGER NOT NULL, PRIMARY KEY(datasetId,snapshotId))""")
                db.execSQL("""CREATE TABLE local_connector_receipts (datasetId TEXT NOT NULL, draftId TEXT NOT NULL,
                    proposalSha256 TEXT NOT NULL, snapshotId TEXT NOT NULL, localPresetId INTEGER NOT NULL,
                    savedAtMs INTEGER NOT NULL, PRIMARY KEY(datasetId,draftId))""")
            }
        }

        private val MIGRATION_51_52 = object : Migration(51, 52) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE portable_workout_receipts (datasetId TEXT NOT NULL, fingerprint TEXT NOT NULL,
                    localPresetId INTEGER NOT NULL, savedAtMs INTEGER NOT NULL, PRIMARY KEY(datasetId,fingerprint))""")
            }
        }

        private val MIGRATION_52_53 = object : Migration(52, 53) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN durationOverrideSec INTEGER")
            }
        }

        private val MIGRATION_53_54 = object : Migration(53, 54) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE presets ADD COLUMN scheduledDaysMask INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE presets SET scheduledDaysMask = CASE WHEN scheduledDay BETWEEN 1 AND 7 THEN 1 << (scheduledDay - 1) ELSE 0 END")
            }
        }

        private val MIGRATION_54_55 = object : Migration(54, 55) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN deload INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_55_56 = object : Migration(55, 56) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS training_programs (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `active` INTEGER NOT NULL)")
                db.execSQL("INSERT INTO training_programs (`id`, `name`, `active`) VALUES (1, 'My program', 1)")
                db.execSQL("CREATE TABLE IF NOT EXISTS presets_new (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `note` TEXT NOT NULL, `scheduledDay` INTEGER, `scheduledDaysMask` INTEGER NOT NULL, `importKey` TEXT, `programId` INTEGER NOT NULL DEFAULT 1, FOREIGN KEY(`programId`) REFERENCES `training_programs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("INSERT INTO presets_new (`id`, `name`, `note`, `scheduledDay`, `scheduledDaysMask`, `importKey`, `programId`) SELECT `id`, `name`, `note`, `scheduledDay`, `scheduledDaysMask`, `importKey`, 1 FROM presets")
                db.execSQL("CREATE TABLE IF NOT EXISTS preset_entries_stage (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `presetId` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `targetSets` INTEGER NOT NULL, `targetReps` INTEGER NOT NULL, `targetWeightKg` REAL, `modifiers` TEXT NOT NULL, `position` INTEGER NOT NULL, `supersetGroup` INTEGER, `setScheme` TEXT, `warmup` INTEGER NOT NULL)")
                db.execSQL("INSERT INTO preset_entries_stage SELECT * FROM preset_entries")
                db.execSQL("DROP TABLE preset_entries")
                db.execSQL("DROP TABLE presets")
                db.execSQL("ALTER TABLE presets_new RENAME TO presets")
                db.execSQL("CREATE TABLE IF NOT EXISTS preset_entries_new (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `presetId` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `targetSets` INTEGER NOT NULL, `targetReps` INTEGER NOT NULL, `targetWeightKg` REAL, `modifiers` TEXT NOT NULL, `position` INTEGER NOT NULL, `supersetGroup` INTEGER, `setScheme` TEXT, `warmup` INTEGER NOT NULL, FOREIGN KEY(`presetId`) REFERENCES `presets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("INSERT INTO preset_entries_new SELECT * FROM preset_entries_stage")
                db.execSQL("DROP TABLE preset_entries_stage")
                db.execSQL("ALTER TABLE preset_entries_new RENAME TO preset_entries")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_presets_importKey ON presets (`importKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_presets_programId ON presets (`programId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_preset_entries_presetId ON preset_entries (`presetId`)")
            }
        }

        private val MIGRATION_56_57 = object : Migration(56, 57) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE training_programs ADD COLUMN mesocycleStartEpochDay INTEGER")
                db.execSQL("ALTER TABLE training_programs ADD COLUMN mesocycleWeeks INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE training_programs ADD COLUMN mesocycleDeloadWeeksMask INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_57_58 = object : Migration(57, 58) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE IF NOT EXISTS mesocycle_week_prescriptions (
                    programId INTEGER NOT NULL, week INTEGER NOT NULL, targetSets INTEGER,
                    repLow INTEGER, repHigh INTEGER, rir INTEGER,
                    PRIMARY KEY(programId, week),
                    FOREIGN KEY(programId) REFERENCES training_programs(id) ON UPDATE NO ACTION ON DELETE CASCADE)""")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_mesocycle_week_prescriptions_programId ON mesocycle_week_prescriptions (programId)")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN targetRepLow INTEGER")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN targetRepHigh INTEGER")
                db.execSQL("ALTER TABLE set_logs ADD COLUMN targetRir INTEGER")
            }
        }

        // A deload week's load percent: null leaves existing weeks on the standard deload.
        private val MIGRATION_58_59 = object : Migration(58, 59) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mesocycle_week_prescriptions ADD COLUMN loadPercent INTEGER")
            }
        }

        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
            MIGRATION_23_24,
            MIGRATION_24_25,
            MIGRATION_25_26,
            MIGRATION_26_27,
            MIGRATION_27_28,
            MIGRATION_28_29,
            MIGRATION_29_30,
            MIGRATION_30_31,
            MIGRATION_31_32,
            MIGRATION_32_33,
            MIGRATION_33_34,
            MIGRATION_34_35,
            MIGRATION_35_36,
            MIGRATION_36_37,
            MIGRATION_37_38,
            MIGRATION_38_39,
            MIGRATION_39_40,
            MIGRATION_40_41,
            MIGRATION_41_42,
            MIGRATION_42_43,
            MIGRATION_43_44,
            MIGRATION_44_45,
            MIGRATION_45_46,
            MIGRATION_46_47,
            MIGRATION_47_48,
            MIGRATION_48_49,
            MIGRATION_49_50,
            MIGRATION_50_51,
            MIGRATION_51_52,
            MIGRATION_52_53,
            MIGRATION_53_54,
            MIGRATION_54_55,
            MIGRATION_55_56,
            MIGRATION_56_57,
            MIGRATION_57_58,
            MIGRATION_58_59,
        )

        const val NAME = "ironvellum.db"

        /**
         * [name] exists so instrumented tests can open an isolated file. They
         * used to delete and recreate the live database underneath the running
         * app, and the Application's already-open Room instance then served an
         * empty file — "no such table" from whichever screen queried first.
         */
        fun create(context: Context, name: String = NAME): IronvellumDatabase =
            Room.databaseBuilder(context, IronvellumDatabase::class.java, name)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
