package com.ironvellum.app.data.cloud

import com.ironvellum.app.R
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.UiText
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.time.Instant
import com.ironvellum.app.domain.Lift
import com.ironvellum.app.domain.Circle
import com.ironvellum.app.domain.CircleMember

/*
 * Wire types for the Supabase REST API. Every @SerialName must match the
 * snake_case column in supabase/migrations/0001_baseline.sql exactly. Domain types
 * never cross the wire; these are the only shapes PostgREST sees.
 */

@Serializable
data class WebSnapshotRowDto(
    @SerialName("user_id") val userId: String,
    @SerialName("version") val version: Int,
    @SerialName("snapshot") val snapshot: kotlinx.serialization.json.JsonElement,
    @SerialName("content_hash") val contentHash: String,
    @SerialName("size_bytes") val sizeBytes: Int,
)

@Serializable
data class ProfileDto(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("visibility") val visibility: String = "friends",
    @SerialName("level") val level: Int = 1,
    @SerialName("total_xp") val totalXp: Long = 0,
    @SerialName("streak_days") val streakDays: Int = 0,
    @SerialName("titles_count") val titlesCount: Int = 0,
    @SerialName("lifetime_strength") val lifetimeStrength: Long = 0,
    // The worn title id (null when bare). Names resolve locally via
    // Titles.byId — never shipped over the wire.
    @SerialName("current_title_id") val currentTitleId: String? = null,
    // The worn crest id (null when bare); the catalogue lives in the app.
    @SerialName("current_crest_id") val currentCrestId: String? = null,
)

@Serializable
data class ShadowBoardDto(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("current_title_id") val currentTitleId: String? = null,
    @SerialName("level") val level: Int = 1,
    @SerialName("shadow_essence") val shadowEssence: Long = 0,
    @SerialName("shadow_count") val shadowCount: Int = 0,
    @SerialName("shadow_rate") val shadowRate: Double = 0.0,
    @SerialName("current_crest_id") val currentCrestId: String? = null,
)

/** One lifter's standing on the muster board. */
data class ShadowBoardRow(
    val userId: String,
    val displayName: String,
    val currentTitleId: String?,
    val level: Int,
    val essence: Long,
    val shadows: Int,
    val ratePerHour: Double,
    val crestId: String? = null,
)

/** Minimal projection when we only need the generated cloud id back. */
@Serializable
data class SessionIdDto(
    @SerialName("id") val id: String,
    @SerialName("local_id") val localId: Long,
)

@Serializable
data class SessionDto(
    // Null on first push: the cloud assigns a uuid. Never sent for the upsert
    // conflict key (user_id, local_id) anyway.
    @SerialName("id") val id: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("local_id") val localId: Long,
    @SerialName("label") val label: String,
    @SerialName("started_at") val startedAt: String,
    @SerialName("completed_at") val completedAt: String?,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("duration_override_sec") val durationOverrideSec: JsonElement? = null,
    @SerialName("xp_awarded") val xpAwarded: Int,
    @SerialName("strength_score") val strengthScore: Int,
    // Public, feed-facing texts. Empty strings hit the DB default; the
    // device-only private note has no column and is never sent.
    @SerialName("title") val title: String = "",
    @SerialName("note") val note: String = "",
    // SessionAudience.wire. The server check is the same three values.
    @SerialName("audience") val audience: String = "profile",
    // When the owner amended the sealed trial; null (the column's own
    // default) for one never amended. Never sent while null, so a hosted
    // project that predates the column keeps accepting every other push.
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("edited_at") val editedAt: String? = null,
    // The friend-safe card (schema 32). Absent (the default) on a backend below 32: an unknown column would fail
    // the whole upsert with PGRST204. On 32 it is the card object, or an explicit JsonNull to clear a stale one.
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("feed_card") val feedCard: JsonElement? = null,
)

/** Just enough of a pushed set row to find the ones an amendment removed. */
@Serializable
data class SessionSetKeyDto(
    @SerialName("id") val id: String,
    @SerialName("session_id") val sessionId: String,
    @SerialName("exercise_name") val exerciseName: String,
    @SerialName("set_index") val setIndex: Int,
)

@Serializable
data class SessionSetDto(
    @SerialName("session_id") val sessionId: String,
    @SerialName("exercise_name") val exerciseName: String,
    @SerialName("set_index") val setIndex: Int,
    @SerialName("reps") val reps: Int,
    @SerialName("weight_kg") val weightKg: Double?,
    @SerialName("modifiers") val modifiers: String,
    @SerialName("done") val done: Boolean,
    /**
     * Columns `session_sets` carries beyond the conflict key. Without
     * `duration_sec` a static hold pushes as `reps = 0` with its seconds
     * nowhere, and an activity pushes with no distance or time at all. All
     * are nullable server-side.
     */
    @SerialName("duration_sec") val durationSec: Int? = null,
    @SerialName("distance_m") val distanceM: Double? = null,
    @SerialName("grade") val grade: String? = null,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("metric") val metric: String? = null,
    // Order of the exercise within the workout. Nullable and defaulted so a
    // row written before schema 20 still decodes; the ally workout view sorts
    // nulls last.
    @SerialName("exercise_position") val exercisePosition: Int? = null,
)

@Serializable
data class SessionSetDetailDto(
    @SerialName("user_id") val userId: String,
    @SerialName("session_id") val sessionId: String,
    @SerialName("exercise_name") val exerciseName: String,
    @SerialName("set_index") val setIndex: Int,
    @SerialName("kind") val kind: String?,
    @SerialName("rpe") val rpe: Int?,
    @SerialName("superset_group") val supersetGroup: Int?,
)

@Serializable
data class ImportedSessionDto(
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("id") val id: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("local_id") val localId: Long,
    @SerialName("label") val label: String,
    @SerialName("title") val title: String,
    @SerialName("note") val note: String,
    @SerialName("started_at") val startedAt: String,
    @SerialName("completed_at") val completedAt: String?,
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("duration_override_sec") val durationOverrideSec: JsonElement? = null,
    @SerialName("edited_at") val editedAt: String?,
)

@Serializable
data class ImportedSetDto(
    @SerialName("session_id") val sessionId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("exercise_name") val exerciseName: String,
    @SerialName("exercise_position") val exercisePosition: Int?,
    @SerialName("set_index") val setIndex: Int,
    @SerialName("reps") val reps: Int,
    @SerialName("weight_kg") val weightKg: Double?,
    @SerialName("modifiers") val modifiers: String,
    @SerialName("done") val done: Boolean,
    @SerialName("duration_sec") val durationSec: Int?,
    @SerialName("distance_m") val distanceM: Double?,
    @SerialName("grade") val grade: String?,
    @SerialName("kind") val kind: String?,
    @SerialName("rpe") val rpe: Int?,
    @SerialName("superset_group") val supersetGroup: Int?,
)

/** `lift_marks` insert shape; only tier steps leave the phone, never bodyweight. */
@Serializable
data class LiftMarkDto(
    @SerialName("user_id") val userId: String,
    @SerialName("lift") val lift: String,
    @SerialName("step") val step: Int,
    @SerialName("recent_step") val recentStep: Int? = null,
    @SerialName("recent_at") val recentAt: String? = null,
)

@Serializable
data class RollingLiftMarkDto(
    val lift: String,
    val step: Int,
    @SerialName("recent_step") val recentStep: Int?,
    @SerialName("recent_at") val recentAt: String?,
    @SerialName("recent_steps") val recentSteps: List<Long>,
)

@Serializable
data class PushLiftMarksArgs(@SerialName("expected_user_id") val expectedUserId: String, @SerialName("marks") val marks: List<RollingLiftMarkDto>)

/** Decode-only shape of the `lift_board` view. `lift` stays a string so a lift this build lacks is skipped, not thrown. */
@Serializable
data class LiftBoardDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("current_title_id") val currentTitleId: String? = null,
    @SerialName("level") val level: Int = 1,
    @SerialName("lift") val lift: String,
    @SerialName("step") val step: Int,
    @SerialName("recent_step") val recentStep: Int? = null,
    @SerialName("current_crest_id") val currentCrestId: String? = null,
) {
    /** Null for a lift this build does not know. */
    internal fun toRow(): LiftBoardRow? = Lift.fromWire(lift)?.let {
        LiftBoardRow(userId, displayName, level, currentTitleId, it, step, recentStep, currentCrestId)
    }
}

/** Decode-only projection of the `sessions` row an ally workout view reads. */
@Serializable
data class AllyWorkoutSessionDto(
    @SerialName("id") val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("label") val label: String,
    @SerialName("title") val title: String = "",
    @SerialName("note") val note: String = "",
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("xp_awarded") val xpAwarded: Int = 0,
    @SerialName("strength_score") val strengthScore: Int = 0,
)

/** Decode-only projection of `session_sets` for the ally workout view. */
@Serializable
data class AllySetDto(
    @SerialName("exercise_name") val exerciseName: String,
    @SerialName("set_index") val setIndex: Int,
    @SerialName("reps") val reps: Int = 0,
    @SerialName("weight_kg") val weightKg: Double? = null,
    @SerialName("duration_sec") val durationSec: Int? = null,
    @SerialName("distance_m") val distanceM: Double? = null,
    @SerialName("grade") val grade: String? = null,
    @SerialName("modifiers") val modifiers: String = "",
    @SerialName("done") val done: Boolean = true,
    @SerialName("exercise_position") val exercisePosition: Int? = null,
)

data class LiftBoardRow(
    val userId: String,
    val displayName: String,
    val level: Int,
    val currentTitleId: String?,
    val lift: Lift,
    val step: Int,
    val recentStep: Int?,
    val crestId: String? = null,
)

data class AllyWorkout(
    val sessionId: String,
    val userId: String,
    val headline: String,
    val note: String,
    val completedAtMs: Long?,
    val startedAtMs: Long?,
    val xpAwarded: Int,
    val strengthScore: Int,
    val exercises: List<AllyExercise>,
)

/** In exercise_position order (null positions last, then name). */
data class AllyExercise(val name: String, val sets: List<AllySet>)

data class AllySet(
    val setIndex: Int,
    val reps: Int,
    val weightKg: Double?,
    val durationSec: Int?,
    val distanceM: Double?,
    val grade: String?,
    val modifiers: String,
    val done: Boolean,
)

@Serializable
data class EarnedTitleDto(
    @SerialName("user_id") val userId: String,
    @SerialName("title_id") val titleId: String,
    @SerialName("unlocked_at") val unlockedAt: String,
)

@Serializable
data class LeaderboardDto(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("level") val level: Int,
    @SerialName("total_xp") val totalXp: Long,
    @SerialName("streak_days") val streakDays: Int,
    @SerialName("titles_count") val titlesCount: Int,
    @SerialName("lifetime_strength") val lifetimeStrength: Long,
    @SerialName("sessions_last_7d") val sessionsLast7d: Int,
    // The worn title id (null when bare); resolved to a name locally.
    @SerialName("current_title_id") val currentTitleId: String? = null,
    @SerialName("current_crest_id") val currentCrestId: String? = null,
    // A pre-40 server has no column: every total on it is the v3 formula.
    @SerialName("scoring_version") val scoringVersion: Int = 3,
)

/** Separate wire shape: a missing recent award must fail decoding, not become a ranked zero. */
@Serializable
data class WorkoutXpLeaderboardDto(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("level") val level: Int,
    @SerialName("total_xp") val totalXp: Long,
    @SerialName("streak_days") val streakDays: Int,
    @SerialName("titles_count") val titlesCount: Int,
    @SerialName("lifetime_strength") val lifetimeStrength: Long,
    @SerialName("sessions_last_7d") val sessionsLast7d: Int,
    @SerialName("workout_xp_last_7d") val workoutXpLast7d: Long,
    @SerialName("current_title_id") val currentTitleId: String? = null,
    @SerialName("current_crest_id") val currentCrestId: String? = null,
)

@Serializable
data class FriendshipDto(
    @SerialName("requester_id") val requesterId: String,
    @SerialName("addressee_id") val addresseeId: String,
    @SerialName("accepted") val accepted: Boolean,
)

/**
 * Narrow profile lookup so a pending friend's hidden profile still decodes.
 * Carries the worn title and level too: the select is already `*`, so an ally's
 * crest can show its rarity without a second request.
 */
@Serializable
data class ProfileNameDto(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("level") val level: Int? = null,
    @SerialName("current_title_id") val currentTitleId: String? = null,
    @SerialName("current_crest_id") val currentCrestId: String? = null,
)

@Serializable
data class FriendSessionDto(
    // Defaulted: opens the trial thread from a folio row; a row without it stays plain.
    @SerialName("id") val id: String = "",
    @SerialName("label") val label: String,
    @SerialName("title") val title: String = "",
    @SerialName("note") val note: String = "",
    @SerialName("completed_at") val completedAt: String?,
    @SerialName("xp_awarded") val xpAwarded: Int,
    @SerialName("strength_score") val strengthScore: Int,
    // PostgREST embed: "*, session_sets(exercise_name,exercise_position,done)" — decode-only, never sent.
    // One row per set, so the set count and the lead movement both come from this one read.
    @SerialName("session_sets") val setRows: List<FriendSetRow> = emptyList(),
    // Defaulted: a backend without the column still decodes.
    @SerialName("edited_at") val editedAt: String? = null,
)

data class FeedEntry(
    val sessionId: String,
    val userId: String,
    val displayName: String,
    val level: Int,
    val title: String,
    val note: String,
    val label: String,
    val completedAtMs: Long?,
    val xpAwarded: Int,
    val strengthScore: Int,
    val setsDone: Int,
    val repsDone: Int,
    val attemptsDone: Int = 0,
    /** Seconds held across the session's static holds; 0 when it had none. */
    val heldSeconds: Int,
    val currentTitleId: String?,
    val likeCount: Int,
    val likedByMe: Boolean,
    /** Up to 3 movements in recorded exercise order; null for old archives. */
    val topMovements: String?,
    /**
     * Headline set like "8 x 80.0 kg" or "6 x BW". Null when the hunt had no
     * load-bearing set at all — a run or a climb, whose substance is the
     * distance or the grade below, not a set.
     */
    val bestSet: String?,
    /** Metres covered, null when the hunt covered none. */
    val distanceM: Double?,
    /** Latest non-blank grade, retained under its historical model property name. */
    val hardestGrade: String?,
    val movementCount: Int,
    /** Session duration in seconds, with the server's explicit override already applied. */
    val durationSec: Int?,
    val commentCount: Int = 0,
    /** Reaction kind -> count; kinds this build does not know are left out. [likeCount] is the total. */
    val reactions: Map<Reaction, Int> = emptyMap(),
    /** The caller's own reaction; null when none (or one this build does not know). */
    val myReaction: Reaction? = null,
    /** When the owner amended the workout; null when never amended. */
    val editedAtMs: Long? = null,
    /** The worn crest id, null when bare or from a backend without the column. */
    val crestId: String? = null,
)

@Serializable
data class FeedEntryDto(
    @SerialName("session_id") val sessionId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("level") val level: Int,
    @SerialName("title") val title: String,
    @SerialName("note") val note: String,
    @SerialName("label") val label: String,
    @SerialName("completed_at") val completedAt: String?,
    @SerialName("xp_awarded") val xpAwarded: Int,
    @SerialName("strength_score") val strengthScore: Int,
    @SerialName("sets_done") val setsDone: Int,
    @SerialName("reps_done") val repsDone: Long,
    // Defaulted: a backend on an older schema has no such column,
    // and one missing field must not fail the whole page's decode.
    @SerialName("held_seconds") val heldSeconds: Long = 0,
    // The worn title id (null when bare).
    @SerialName("current_title_id") val currentTitleId: String? = null,
    // Server-computed like aggregates: one request per page, not per card.
    @SerialName("like_count") val likeCount: Int = 0,
    @SerialName("liked_by_me") val likedByMe: Boolean = false,
    // Session depth: what was trained. Nullable where the view can yield null.
    @SerialName("top_movements") val topMovements: String? = null,
    @SerialName("best_set") val bestSet: String? = null,
    @SerialName("duration_sec") val durationSec: Int? = null,
    @SerialName("distance_m") val distanceM: Double? = null,
    // Legacy wire and property names retained; semantics are latest grade.
    @SerialName("hardest_grade") val hardestGrade: String? = null,
    @SerialName("attempts_done") val attemptsDone: Long = 0,
    @SerialName("movement_count") val movementCount: Int = 0,
    // Later columns, all defaulted so a view from an older schema still decodes.
    @SerialName("comment_count") val commentCount: Int = 0,
    // jsonb kind -> count. Kept as a raw object and filtered in
    // reactionCounts(): a typed Map<Reaction, Int> would throw on the first
    // kind a newer server adds and blank the whole feed page.
    @SerialName("reactions") val reactions: JsonObject? = null,
    @SerialName("my_reaction") val myReaction: String? = null,
    @SerialName("edited_at") val editedAt: String? = null,
    @SerialName("current_crest_id") val currentCrestId: String? = null,
) {
    /** Known kinds with a positive count; anything else is skipped, never thrown. */
    internal fun reactionCounts(): Map<Reaction, Int> = buildMap {
        reactions?.forEach { (kind, count) ->
            val reaction = Reaction.fromWire(kind) ?: return@forEach
            val n = (count as? JsonPrimitive)?.intOrNull ?: return@forEach
            if (n > 0) put(reaction, n)
        }
    }

    internal fun toFeedEntry() = FeedEntry(
        sessionId = sessionId,
        userId = userId,
        displayName = displayName,
        level = level,
        title = title,
        note = note,
        label = label,
        completedAtMs = completedAt?.let { Instant.parse(it).toEpochMilli() },
        xpAwarded = xpAwarded,
        strengthScore = strengthScore,
        setsDone = setsDone,
        repsDone = repsDone.toInt(),
        attemptsDone = attemptsDone.toInt(),
        heldSeconds = heldSeconds.toInt(),
        currentTitleId = currentTitleId,
        likeCount = likeCount,
        likedByMe = likedByMe,
        topMovements = topMovements,
        bestSet = bestSet,
        distanceM = distanceM,
        hardestGrade = hardestGrade,
        movementCount = movementCount,
        durationSec = durationSec,
        commentCount = commentCount,
        reactions = reactionCounts(),
        myReaction = Reaction.fromWire(myReaction),
        editedAtMs = editedAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
        crestId = currentCrestId,
    )
}

/** The first finished movement, by position then name: the order the feed lists a workout's movements in. */
internal fun leadMovement(rows: List<FriendSetRow>): String? =
    rows.filter { it.done && it.exerciseName.isNotBlank() }
        .groupBy { it.exerciseName }
        .minWithOrNull(compareBy({ g -> g.value.minOf { it.exercisePosition ?: Int.MAX_VALUE } }, { it.key }))
        ?.key

/** The two columns of a set that a lifter's record needs: which movement, and where in the workout. */
@Serializable
data class FriendSetRow(
    @SerialName("exercise_name") val exerciseName: String = "",
    @SerialName("exercise_position") val exercisePosition: Int? = null,
    @SerialName("done") val done: Boolean = true,
)

data class LeaderboardRow(
    val userId: String,
    val displayName: String,
    val level: Int,
    val totalXp: Long,
    val streakDays: Int,
    val titlesCount: Int,
    val lifetimeStrength: Long,
    val sessionsLast7d: Int,
    val currentTitleId: String?,
    val crestId: String? = null,
    /** Null on the lifetime board; never replace [totalXp] with a different time window. */
    val workoutXpLast7d: Long? = null,
    /** The formula [lifetimeStrength] is on: totals on different formulas are never ranked together. */
    val scoringVersion: Int = 3,
)

data class FriendRow(
    val userId: String,
    val displayName: String,
    val accepted: Boolean,
    val incoming: Boolean,
    /** Null when their profile is hidden from us (pending, friends-only). */
    val level: Int? = null,
    val currentTitleId: String? = null,
    val crestId: String? = null,
)

/** One lifter who reacted to a session, newest first. */
data class Liker(
    val userId: String,
    val displayName: String,
    val likedAtMs: Long,
    /** Null for a kind this build does not know. */
    val reaction: Reaction? = null,
)

@Serializable
data class SessionLikeDto(
    @SerialName("session_id") val sessionId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("kind") val kind: String,
)

/** Decode-only shape for the profiles embed on session_likes. */
@Serializable
data class LikerRowDto(
    @SerialName("user_id") val userId: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("kind") val kind: String? = null,
    @SerialName("profiles") val profile: LikerProfileDto? = null,
)

@Serializable
data class LikerProfileDto(
    @SerialName("display_name") val displayName: String,
)

/** One lifter's reaction to one comment, with the name the who-reacted list shows. */
data class CommentReactor(
    val commentId: String,
    val userId: String,
    val displayName: String,
    val reactedAtMs: Long,
    val reaction: Reaction,
)

@Serializable
data class CommentReactionDto(
    @SerialName("comment_id") val commentId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("kind") val kind: String,
)

/** Decode-only: a `comment_reactions` row with its profiles embed, filtered through the comment's workout. */
@Serializable
data class CommentReactionRowDto(
    @SerialName("comment_id") val commentId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("kind") val kind: String? = null,
    @SerialName("profiles") val profile: LikerProfileDto? = null,
)

/** `session_likes.kind`. One reaction per lifter per workout; [wire] is the column value. */
enum class Reaction(val wire: String) {
    SALUTE("salute"),
    IRON("iron"),
    FLAME("flame"),
    ;

    companion object {
        // Null, never a throw: a kind added by a later server must not crash
        // (or blank the feed of) a lifter still on this build.
        fun fromWire(value: String?): Reaction? = entries.firstOrNull { it.wire == value }
    }
}

/** `reports.reason`. */
enum class ReportReason(val wire: String) {
    SPAM("spam"),
    ABUSE("abuse"),
    CHEATING("cheating"),
    OTHER("other"),
}

/** One comment on a workout, as the thread shows it. */
data class Comment(
    val id: String,
    val sessionId: String,
    val userId: String,
    val authorName: String,
    val body: String,
    val createdAtMs: Long,
)

/** A `session_comments` row as read back; author_name and created_at are set by trigger. */
@Serializable
data class CommentDto(
    @SerialName("id") val id: String,
    @SerialName("session_id") val sessionId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("author_name") val authorName: String = "",
    @SerialName("body") val body: String,
    @SerialName("created_at") val createdAt: String,
) {
    internal fun toComment() = Comment(
        id = id,
        sessionId = sessionId,
        userId = userId,
        authorName = authorName.ifBlank { hiddenLifterName() },
        body = body,
        createdAtMs = Instant.parse(createdAt).toEpochMilli(),
    )
}

/** Insert shape: only what the client may state; the trigger fills the rest. */
@Serializable
data class CommentInsertDto(
    @SerialName("session_id") val sessionId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("body") val body: String,
)

/** Read-back of a comment delete: the ids that were actually removed. */
@Serializable
data class CommentIdDto(
    @SerialName("id") val id: String,
)

sealed interface InboxItem {
    val occurredAtMs: Long
    val actorId: String
    val actorName: String

    data class FriendRequest(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
        val createdAt: String = Instant.ofEpochMilli(occurredAtMs).toString(),
    ) : InboxItem

    data class RequestAccepted(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
    ) : InboxItem

    data class NewComment(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
        val sessionId: String,
        val sessionHeadline: String,
        val commentId: String,
        val body: String,
    ) : InboxItem

    /**
     * A remark on someone else's trial, in a thread the caller remarked in
     * first. The thread's owner is not the caller, so it opens without one.
     */
    data class NewReply(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
        val sessionId: String,
        val sessionHeadline: String,
        val commentId: String,
        val body: String,
    ) : InboxItem

    data class NewReaction(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
        val sessionId: String,
        val sessionHeadline: String,
        val reaction: Reaction,
    ) : InboxItem

    /** Someone reacted to the caller's comment; [commentBody] is what they reacted to. */
    data class NewCommentReaction(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
        val sessionId: String,
        val sessionHeadline: String,
        val commentId: String,
        val commentBody: String,
        val reaction: Reaction,
    ) : InboxItem

    /** A lifter joined the caller's circle; [circleName] carries the circle. */
    data class NewCircleMember(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
        val circleName: String,
    ) : InboxItem

    /**
     * A change to the caller's circle roster: someone left, the keys passed to
     * the caller, or the caller was removed. [actorId] is who it concerns
     * ([CircleChange]); [circleName] carries the circle.
     */
    data class CircleNotice(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
        val circleName: String,
        val change: CircleChange,
    ) : InboxItem

    /**
     * The caller's circle reached its weekly goal; [actorId] sealed the trial
     * that crossed it, and [circleName] carries the circle.
     */
    data class CircleGoalMet(
        override val occurredAtMs: Long,
        override val actorId: String,
        override val actorName: String,
        val circleName: String,
    ) : InboxItem
}

/** What a [InboxItem.CircleNotice] says happened to the roster. */
enum class CircleChange { LEFT, KEEPER, REMOVED }

data class Inbox(val items: List<InboxItem>, val seenAtMs: Long?) {
    val unread: Int get() = items.count { seenAtMs == null || it.occurredAtMs > seenAtMs }
}

/** One row returned by `my_inbox()`. */
@Serializable
data class InboxRowDto(
    @SerialName("kind") val kind: String,
    @SerialName("occurred_at") val occurredAt: String,
    @SerialName("actor_id") val actorId: String,
    @SerialName("actor_name") val actorName: String? = null,
    @SerialName("session_id") val sessionId: String? = null,
    @SerialName("session_headline") val sessionHeadline: String? = null,
    @SerialName("comment_id") val commentId: String? = null,
    @SerialName("body") val body: String? = null,
    @SerialName("reaction") val reaction: String? = null,
) {
    /**
     * Null for a row this build cannot show: an unknown kind or reaction
     * from a newer server, or a comment/reaction missing its workout. One
     * such row is dropped; it must not fail the whole inbox.
     */
    internal fun toInboxItem(): InboxItem? {
        val at = try {
            Instant.parse(occurredAt).toEpochMilli()
        } catch (_: java.time.DateTimeException) {
            return null
        } catch (_: ArithmeticException) {
            return null
        }
        val name = actorName?.takeIf { it.isNotBlank() } ?: hiddenLifterName()
        return when (kind) {
            "request" -> InboxItem.FriendRequest(at, actorId, name, occurredAt)
            "accepted" -> InboxItem.RequestAccepted(at, actorId, name)
            "comment" -> InboxItem.NewComment(
                occurredAtMs = at,
                actorId = actorId,
                actorName = name,
                sessionId = sessionId ?: return null,
                sessionHeadline = sessionHeadline.orEmpty(),
                commentId = commentId ?: return null,
                body = body.orEmpty(),
            )
            "reply" -> InboxItem.NewReply(
                occurredAtMs = at,
                actorId = actorId,
                actorName = name,
                sessionId = sessionId ?: return null,
                sessionHeadline = sessionHeadline.orEmpty(),
                commentId = commentId ?: return null,
                body = body.orEmpty(),
            )
            "reaction" -> InboxItem.NewReaction(
                occurredAtMs = at,
                actorId = actorId,
                actorName = name,
                sessionId = sessionId ?: return null,
                sessionHeadline = sessionHeadline.orEmpty(),
                reaction = Reaction.fromWire(reaction) ?: return null,
            )
            "comment_reaction" -> InboxItem.NewCommentReaction(
                occurredAtMs = at,
                actorId = actorId,
                actorName = name,
                sessionId = sessionId ?: return null,
                sessionHeadline = sessionHeadline.orEmpty(),
                commentId = commentId ?: return null,
                commentBody = body.orEmpty(),
                reaction = Reaction.fromWire(reaction) ?: return null,
            )
            // The wire kinds keep their original spelling: builds already installed
            // parse "band_join" and "band_goal", so the server still sends those.
            // The circle_* spellings are accepted too, so a later server can
            // rename them without stranding this build.
            "band_join", "circle_join" -> InboxItem.NewCircleMember(
                occurredAtMs = at,
                actorId = actorId,
                actorName = name,
                circleName = body.orEmpty(),
            )
            "band_goal", "circle_goal" -> InboxItem.CircleGoalMet(
                occurredAtMs = at,
                actorId = actorId,
                actorName = name,
                circleName = body.orEmpty(),
            )
            "circle_left" -> circleNotice(at, name, CircleChange.LEFT)
            "circle_keeper" -> circleNotice(at, name, CircleChange.KEEPER)
            "circle_removed" -> circleNotice(at, name, CircleChange.REMOVED)
            else -> null
        }
    }

    private fun circleNotice(at: Long, name: String, change: CircleChange) = InboxItem.CircleNotice(
        occurredAtMs = at,
        actorId = actorId,
        actorName = name,
        circleName = body.orEmpty(),
        change = change,
    )
}

/** `inbox_seen`: when the lifter last opened the inbox (server time). */
@Serializable
data class InboxSeenDto(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("seen_at") val seenAt: String,
)

data class BlockedLifter(val userId: String, val displayName: String)

/** A `blocks` row as the BLOCKED list reads it. blocked_name is filled by trigger: a blocked profile becomes unreadable. */
@Serializable
data class BlockDto(
    @SerialName("blocked_id") val blockedId: String,
    @SerialName("blocked_name") val blockedName: String? = null,
)

/** A `mutes` row as read back; same shape as [BlockDto]. */
@Serializable
data class MuteDto(
    @SerialName("muted_id") val mutedId: String,
    @SerialName("muted_name") val mutedName: String? = null,
)

/*
 * Insert shapes: identity only. A read shape's null name default, sent by an
 * encoder that writes defaults, would land on the trigger-filled `not null`
 * name column.
 */
@Serializable
data class BlockInsertDto(
    @SerialName("blocker_id") val blockerId: String,
    @SerialName("blocked_id") val blockedId: String,
)

@Serializable
data class MuteInsertDto(
    @SerialName("muter_id") val muterId: String,
    @SerialName("muted_id") val mutedId: String,
)

/** Insert-only: no client can read `reports` back. */
@Serializable
data class ReportDto(
    @SerialName("reporter_id") val reporterId: String,
    @SerialName("target_user_id") val targetUserId: String,
    @SerialName("session_id") val sessionId: String? = null,
    @SerialName("comment_id") val commentId: String? = null,
    @SerialName("reason") val reason: String,
    @SerialName("note") val note: String,
)

data class FriendSession(
    /** The trial's id, for opening its thread; blank when the server sent none. */
    val id: String = "",
    val label: String,
    val title: String,
    val note: String,
    val completedAtMs: Long?,
    val xpAwarded: Int,
    val strengthScore: Int,
    val sets: Int,
    /** When the owner amended the workout; null when never amended. */
    val editedAtMs: Long? = null,
    /** The first movement done, for its drawing; null when the workout has no finished set. */
    val leadMovement: String? = null,
)

/** The name shown for a lifter whose profile is hidden from the caller, in the current mode and language. */
internal fun hiddenLifterName(): String = Words.text(UiText.themed(R.string.cloud_hidden_lifter, R.string.cloud_hidden_lifter__t))

data class SyncOutcome(
    val sessions: Int,
    val sets: Int,
    val titles: Int,
    val problems: List<UiText>,
)

/**
 * One row of `cloud_archives` — the lifter's whole save as JSON text, one row
 * per user, always the latest (upserted on user_id). The archive never carries
 * the private note; see CloudSync.restoreArchive.
 */
@Serializable
data class ArchiveDto(
    @SerialName("user_id") val userId: String,
    @SerialName("archive") val archive: String,
    @SerialName("size_bytes") val sizeBytes: Int,
    // Decode-only: the server default fills it; the client never sends it.
    @SerialName("updated_at") val updatedAt: String? = null,
)

/**
 * The backup-status read: two columns only, so the archive text is never
 * downloaded. Decoding that select as [ArchiveDto] threw on the missing
 * user_id/archive and the account screen showed a generic failure.
 */
@Serializable
data class ArchiveStatusDto(
    @SerialName("size_bytes") val sizeBytes: Int,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/*
 * RPC argument shapes. These exist so the parameter names are declared in ONE
 * place and can be checked against the function signatures in
 * supabase/migrations — a hand-built JsonObject puts the same strings at the
 * call site where nothing can verify them, and a renamed parameter fails only
 * at runtime, on a user's device, as a 404 from PostgREST.
 */

/** Arguments of `push_aggregates` (supabase/migrations/0001_baseline.sql). */
@Serializable
data class PushAggregatesArgs(
    @SerialName("p_total_xp") val totalXp: Long,
    @SerialName("p_lifetime_strength") val lifetimeStrength: Long,
    @SerialName("p_streak_days") val streakDays: Int,
    @SerialName("p_shadow_essence") val shadowEssence: Long,
    @SerialName("p_shadow_count") val shadowCount: Int,
    @SerialName("p_shadow_rate") val shadowRate: Double,
    /**
     * The formula [lifetimeStrength] is on. Only a schema 40 server takes it (a default, so the default Json
     * leaves it out when null): older ones would not find the function. A higher version replaces the total.
     */
    @SerialName("p_scoring_version") val scoringVersion: Int? = null,
)

/** Arguments of `find_hunter` (supabase/migrations/0001_baseline.sql). */
@Serializable
data class FindHunterArgs(
    @SerialName("name") val name: String,
)

/** Arguments of `create_circle` (supabase/migrations/0001_baseline.sql). */
@Serializable
data class CreateCircleArgs(
    @SerialName("p_name") val name: String,
)

/** Arguments of `join_circle` (supabase/migrations/0001_baseline.sql). */
@Serializable
data class JoinCircleArgs(
    @SerialName("p_code") val code: String,
)

/** Args of `set_circle_goal(int)`: days each member aims to train per week, 1..7. */
@Serializable
data class SetCircleGoalArgs(
    @SerialName("p_per_member") val perMember: Int,
)

/** Args of `set_circle_name(text)`: the Keeper renames the circle. */
@Serializable
data class SetCircleNameArgs(
    @SerialName("p_name") val name: String,
)

/** Args of `kick_circle_member(uuid)`: the Keeper removes a member. */
@Serializable
data class KickCircleMemberArgs(
    @SerialName("p_user") val userId: String,
)

/**
 * One member as `my_circle()` reports them. A member whose profile row is
 * missing still lists — the server already substituted the neutral
 * "Ironbound" + short-id handle, so no client-side fallback is needed.
 */
@Serializable
data class CircleMemberDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    // Null when the member's profile is hidden from the caller.
    @SerialName("level") val level: Int? = null,
    @SerialName("current_title_id") val currentTitleId: String? = null,
    @SerialName("current_crest_id") val currentCrestId: String? = null,
    // Days trained in the current Monday-start week (UTC anchor): distinct UTC
    // days with a trial that has a set, capped at the member's share, counted
    // server-side, the same for every viewer whatever the audience of the
    // trials behind it.
    @SerialName("days_this_week") val daysThisWeek: Int = 0,
    // Whether the member is on this week's roster; false for a lifter who
    // joined this week and counts from next Monday.
    @SerialName("counts") val counts: Boolean = true,
    @SerialName("last_workout_at") val lastWorkoutAt: String? = null,
)

/** One row of `my_circle()`: the caller's circle and roster, oldest member first. */
@Serializable
data class CircleDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("code") val code: String,
    @SerialName("owner_id") val ownerId: String? = null,
    @SerialName("week") val week: String = "",
    @SerialName("per_member") val perMember: Int = Circle.DEFAULT_PER_MEMBER,
    @SerialName("pending_per_member") val pendingPerMember: Int? = null,
    @SerialName("goal") val goal: Int = 0,
    @SerialName("circle_total") val circleTotal: Int = 0,
    @SerialName("roster") val roster: Int = 0,
    @SerialName("weeks_met") val weeksMet: Int = 0,
    @SerialName("members") val members: List<CircleMemberDto> = emptyList(),
) {
    fun toCircle(): Circle = Circle(
        id = id,
        name = name,
        code = code,
        // Null only while a handover is in flight; the oldest member holds the keys then.
        ownerId = ownerId ?: members.firstOrNull()?.userId.orEmpty(),
        week = week,
        perMember = perMember,
        pendingPerMember = pendingPerMember,
        goal = goal,
        total = circleTotal,
        roster = roster,
        weeksMet = weeksMet,
        members = members.map {
            CircleMember(
                userId = it.userId,
                displayName = it.displayName,
                level = it.level,
                titleId = it.currentTitleId,
                daysThisWeek = it.daysThisWeek,
                counts = it.counts,
                lastWorkoutAtMs = it.lastWorkoutAt?.let { at -> Instant.parse(at).toEpochMilli() },
                crestId = it.currentCrestId,
            )
        },
    )
}

/**
 * One row of `circle_bonuses()`: a week the lifter was on the roster of a
 * circle that met its goal, as the server settled it. The client pays each
 * (lifter, week) once.
 */
@Serializable
data class CircleBonusDto(
    @SerialName("week") val week: String,
    @SerialName("days") val days: Int = 0,
    @SerialName("circle_name") val circleName: String? = null,
)

/** RPC names, declared once so the guard test and the call sites cannot drift. */
const val RPC_PUSH_AGGREGATES = "push_aggregates"
const val RPC_FIND_HUNTER = "find_hunter"
const val RPC_MY_INBOX = "my_inbox"
/** Schema 39; a server without it answers with an error, which the inbox ignores. */
const val RPC_MY_COMMENT_REACTIONS = "my_comment_reactions"
const val RPC_MARK_INBOX_SEEN = "mark_inbox_seen"
const val RPC_DISPLAY_NAME_AVAILABLE = "display_name_available"
const val RPC_CREATE_CIRCLE = "create_circle"
const val RPC_JOIN_CIRCLE = "join_circle"
const val RPC_LEAVE_CIRCLE = "leave_circle"
const val RPC_SET_CIRCLE_GOAL = "set_circle_goal"
const val RPC_MY_CIRCLE = "my_circle"
const val RPC_CIRCLE_BONUSES = "circle_bonuses"
const val RPC_SET_CIRCLE_NAME = "set_circle_name"
const val RPC_ROTATE_CIRCLE_CODE = "rotate_circle_code"
const val RPC_KICK_CIRCLE_MEMBER = "kick_circle_member"

/**
 * Encodes a typed RPC argument shape into the JsonObject the pinned
 * postgrest-kt `rpc` overload takes. The indirection is the point: parameter
 * names live in the @Serializable class above, where the schema guard can see
 * them, instead of as loose strings at the call site.
 */
internal inline fun <reified T> rpcArgs(args: T): JsonObject =
    Json.encodeToJsonElement(args).jsonObject
