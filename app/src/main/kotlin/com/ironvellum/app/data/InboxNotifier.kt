package com.ironvellum.app.data

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.ironvellum.app.MainActivity
import com.ironvellum.app.R
import com.ironvellum.app.data.cloud.Cloud
import com.ironvellum.app.data.cloud.Inbox
import com.ironvellum.app.data.cloud.CircleChange
import com.ironvellum.app.data.cloud.InboxItem
import com.ironvellum.app.data.cloud.InboxWorker
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.social.displayName

/**
 * Turns new ally activity into one Android notification.
 *
 * The inbox is derived on the server and only read while the app is open, so
 * without this a comment on a workout sat unseen until the lifter happened to
 * visit the Allies tab. Deliberately one replaced notification, never a stack:
 * a busy evening must not bury the shade under a dozen rows.
 */
object InboxNotifier {
    private const val PREFS = "inbox_notifier"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_MARK = "mark_ms"
    private const val KEY_MARK_USER = "mark_user"
    private const val KEY_MARK_BACKEND = "mark_backend"
    private const val KEY_ASKED = "asked_permission"
    private const val KEY_TRIBUTED = "tributed"

    /** Tributes remembered for [coalesce]: a month of a busy lifter's, far more than the inbox's 100 rows. */
    internal const val TRIBUTE_MEMORY = 300
    private var generation = 0L

    @Synchronized
    fun generation(): Long = generation

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Default on: the lifter opted into allies by signing in, and the OS permission is the real gate. */
    fun enabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    /**
     * The poll exists only for this setting, so it follows it: off cancels the
     * worker outright rather than leaving it to wake and return. The setting is
     * only reachable signed in, so on needs no account check here.
     */
    @Synchronized
    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit { putBoolean(KEY_ENABLED, value) }
        if (value) {
            if (Cloud.config.value != null) InboxWorker.schedule(context)
        } else {
            cancel(context)
            InboxWorker.cancel(context)
        }
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * True when a notification would actually be shown: preference on,
     * permission granted, notifications on for the app and the Allies channel
     * not blocked on its own.
     */
    fun canNotify(context: Context): Boolean =
        enabled(context) && Notifications.access(context, Notifications.CHANNEL_ALLIES).canPost

    /**
     * True exactly once per install, and only when asking could change the
     * outcome. Recording the ask before the dialog shows means a denial (or a
     * dismissed dialog) is never followed by a second nag.
     */
    fun takeFirstAsk(context: Context): Boolean {
        if (prefs(context).getBoolean(KEY_ASKED, false)) return false
        prefs(context).edit { putBoolean(KEY_ASKED, true) }
        return enabled(context) && !hasPermission(context)
    }

    @Synchronized
    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(Notifications.ID_ALLIES)
    }

    @Synchronized
    internal fun cancelThrough(context: Context, userId: String, backend: String, throughMs: Long) {
        val p = prefs(context)
        if (p.getString(KEY_MARK_USER, null) == userId &&
            p.getString(KEY_MARK_BACKEND, null) == backend &&
            p.getLong(KEY_MARK, Long.MAX_VALUE) <= throughMs
        ) cancel(context)
    }

    /**
     * Sign-out or account switch: the next lifter must start from a clean
     * baseline, not inherit this one's mark, and a signed-out phone has
     * nothing to poll for.
     */
    @Synchronized
    fun reset(context: Context) {
        generation++
        prefs(context).edit {
            remove(KEY_MARK)
            remove(KEY_MARK_USER)
            remove(KEY_TRIBUTED)
            remove(KEY_MARK_BACKEND)
        }
        cancel(context)
        InboxWorker.cancel(context)
    }

    /**
     * Posts at most one notification for items newer than both the stored
     * high-water mark and the server's seen-at. The first call for an account
     * only records the mark: notifying the whole existing backlog after
     * install or sign-in would be a flood of things the lifter already knows.
     */
    @Synchronized
    fun onInbox(context: Context, userId: String, inbox: Inbox, backend: String? = null, isCurrent: () -> Boolean) {
        if (!isCurrent()) return
        val p = prefs(context)
        val newest = inbox.items.maxOfOrNull { it.occurredAtMs }
        val storedBackend = p.getString(KEY_MARK_BACKEND, null)
        if (p.getString(KEY_MARK_USER, null) != userId ||
            (backend != null && storedBackend != null && storedBackend != backend)
        ) {
            p.edit {
                putString(KEY_MARK_USER, userId)
                if (backend != null) putString(KEY_MARK_BACKEND, backend)
                putLong(KEY_MARK, newest ?: 0L)
                remove(KEY_TRIBUTED)
            }
            return
        }
        if (backend != null && storedBackend == null) p.edit { putString(KEY_MARK_BACKEND, backend) }
        // Read on another device (or in the app): the server's seen-at has
        // passed everything, so the posted row is stale news. Taken from
        // seen-at, not the local mark, which advances as soon as we post.
        if (inbox.unread == 0) cancel(context)

        val floor = maxOf(p.getLong(KEY_MARK, 0L), inbox.seenAtMs ?: 0L)
        val newer = inbox.items.filter { it.occurredAtMs > floor }.sortedByDescending { it.occurredAtMs }
        if (newer.isEmpty()) return
        val tributed = p.getString(KEY_TRIBUTED, null).orEmpty().split('\n').filter { it.isNotEmpty() }
        val fresh = coalesce(newer, tributed.toSet())
        if (fresh.isEmpty() || !canNotify(context)) return

        val notification = build(context, fresh)
        // Checked inline where lint can see it: hasPermission() is the same
        // test, but lint only trusts a checkSelfPermission in this function.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!isCurrent() || !canNotify(context)) return
        NotificationManagerCompat.from(context).notify(Notifications.ID_ALLIES, notification)
        p.edit {
            putLong(KEY_MARK, maxOf(floor, newer.first().occurredAtMs))
            putString(KEY_TRIBUTED, rememberTributes(tributed, fresh).joinToString("\n"))
        }
    }

    /** Builds the card only; callers own delivery bookkeeping. Items are newest first. */
    internal fun build(context: Context, fresh: List<InboxItem>, contentIntent: PendingIntent? = null): android.app.Notification {
        require(fresh.isNotEmpty())
        val latest = line(fresh.first()).asString(context)
        val title = if (fresh.size == 1) {
            title(fresh.first())
        } else {
            UiText.themedPlural(R.plurals.notification_inbox_title_many, R.plurals.notification_inbox_title_many__t, fresh.size)
        }.asString(context)
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(Notifications.EXTRA_OPEN_TAB, Notifications.TAB_INBOX)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = contentIntent ?: PendingIntent.getActivity(
            context, Notifications.REQUEST_ALLIES, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // The lock screen shows who and what was said to anyone holding the
        // phone; it gets only that something arrived.
        val public = NotificationCompat.Builder(context, Notifications.CHANNEL_ALLIES)
            .setSmallIcon(R.drawable.ic_reminder)
            .setColor(Notifications.accent(context))
            .setContentTitle(UiText.themed(R.string.notification_inbox_title_one, R.string.notification_inbox_title_one__t).asString(context))
            .setContentText(
                if (fresh.size == 1) {
                    UiText.themed(R.string.notification_inbox_public_one, R.string.notification_inbox_public_one__t)
                } else {
                    UiText.themed(R.string.notification_inbox_public_many, R.string.notification_inbox_public_many__t)
                }.asString(context),
            )
            .build()
        return NotificationCompat.Builder(context, Notifications.CHANNEL_ALLIES)
            .setSmallIcon(R.drawable.ic_reminder)
            .setColor(Notifications.accent(context))
            .setContentTitle(title)
            .setContentText(latest)
            .setStyle(NotificationCompat.BigTextStyle().bigText(latest))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    /**
     * A tribute notifies once per ally per trial. Taking one back and paying
     * it again stamps a fresh row on the server, which without this read as
     * new every time: a lifter toggling Flame on and off could ring someone's
     * phone at will. [tributed] holds "trial:ally" keys already announced.
     */
    internal fun coalesce(items: List<InboxItem>, tributed: Set<String>): List<InboxItem> =
        items.filterNot { tributeKey(it)?.let { key -> key in tributed } == true }

    /** [tributed] plus the tributes in [fresh], newest last, capped at [TRIBUTE_MEMORY]. */
    internal fun rememberTributes(tributed: List<String>, fresh: List<InboxItem>): List<String> =
        (tributed + fresh.mapNotNull(::tributeKey))
            .distinct()
            .takeLast(TRIBUTE_MEMORY)

    /** One key per ally per workout, or per comment: the same toggle-and-repay rule covers both. */
    private fun tributeKey(item: InboxItem): String? = when (item) {
        is InboxItem.NewReaction -> "${item.sessionId}:${item.actorId}"
        is InboxItem.NewCommentReaction -> "c:${item.commentId}:${item.actorId}"
        else -> null
    }

    private fun title(item: InboxItem): UiText = when (item) {
        is InboxItem.FriendRequest -> UiText.themed(R.string.notification_inbox_title_request, R.string.notification_inbox_title_request__t)
        is InboxItem.RequestAccepted -> UiText.themed(R.string.notification_inbox_title_accepted, R.string.notification_inbox_title_accepted__t)
        is InboxItem.NewComment -> UiText.themed(R.string.notification_inbox_title_comment, R.string.notification_inbox_title_comment__t)
        is InboxItem.NewReply -> UiText.res(R.string.notification_inbox_title_reply)
        is InboxItem.NewReaction, is InboxItem.NewCommentReaction ->
            UiText.themed(R.string.notification_inbox_title_reaction, R.string.notification_inbox_title_reaction__t)
        is InboxItem.NewCircleMember -> UiText.themed(R.string.notification_inbox_title_joined, R.string.notification_inbox_title_joined__t)
        is InboxItem.CircleGoalMet -> UiText.themed(R.string.notification_inbox_title_goal, R.string.notification_inbox_title_goal__t)
        is InboxItem.CircleNotice -> when (item.change) {
            CircleChange.LEFT -> UiText.themed(R.string.notification_inbox_title_left, R.string.notification_inbox_title_left__t)
            CircleChange.KEEPER -> UiText.themed(R.string.notification_inbox_title_keeper, R.string.notification_inbox_title_keeper__t)
            CircleChange.REMOVED -> UiText.themed(R.string.notification_inbox_title_removed, R.string.notification_inbox_title_removed__t)
        }
    }

    private fun line(item: InboxItem): UiText = when (item) {
        is InboxItem.NewComment ->
            UiText.themed(R.string.notification_inbox_line_comment, R.string.notification_inbox_line_comment__t, item.actorName, item.body)
        is InboxItem.NewReply ->
            if (item.sessionHeadline.isBlank()) {
                UiText.themed(
                    R.string.notification_inbox_line_reply_untitled, R.string.notification_inbox_line_reply_untitled__t,
                    item.actorName, item.body,
                )
            } else {
                UiText.res(R.string.notification_inbox_line_reply, item.actorName, item.sessionHeadline, item.body)
            }
        is InboxItem.NewReaction -> {
            val reaction = item.reaction.displayName()
            if (item.sessionHeadline.isBlank()) {
                UiText.themed(
                    R.string.notification_inbox_line_reaction_untitled, R.string.notification_inbox_line_reaction_untitled__t,
                    item.actorName, reaction,
                )
            } else {
                UiText.themed(
                    R.string.notification_inbox_line_reaction, R.string.notification_inbox_line_reaction__t,
                    item.actorName, reaction, item.sessionHeadline,
                )
            }
        }
        // Reads "Eli paid Flame kudos to <the comment>": the comment's own words stand in for the workout name.
        is InboxItem.NewCommentReaction -> UiText.themed(
            R.string.notification_inbox_line_reaction, R.string.notification_inbox_line_reaction__t,
            item.actorName, item.reaction.displayName(), item.commentBody,
        )
        is InboxItem.FriendRequest ->
            UiText.themed(R.string.notification_inbox_line_friend_request, R.string.notification_inbox_line_friend_request__t, item.actorName)
        is InboxItem.RequestAccepted -> UiText.res(R.string.notification_inbox_line_request_accepted, item.actorName)
        is InboxItem.NewCircleMember ->
            UiText.themed(
                R.string.notification_inbox_line_circle_joined, R.string.notification_inbox_line_circle_joined__t,
                item.actorName, item.circleName,
            )
        is InboxItem.CircleGoalMet ->
            UiText.themed(R.string.notification_inbox_line_circle_goal, R.string.notification_inbox_line_circle_goal__t, item.circleName)
        is InboxItem.CircleNotice -> when (item.change) {
            CircleChange.LEFT -> UiText.themed(
                R.string.notification_inbox_line_circle_left, R.string.notification_inbox_line_circle_left__t,
                item.actorName, item.circleName,
            )
            CircleChange.KEEPER -> UiText.themed(
                R.string.notification_inbox_line_circle_keeper, R.string.notification_inbox_line_circle_keeper__t, item.circleName,
            )
            CircleChange.REMOVED -> UiText.themed(
                R.string.notification_inbox_line_circle_removed, R.string.notification_inbox_line_circle_removed__t, item.circleName,
            )
        }
    }
}
