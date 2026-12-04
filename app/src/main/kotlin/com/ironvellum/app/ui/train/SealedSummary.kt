package com.ironvellum.app.ui.train

import com.ironvellum.app.domain.*

/** Read-only recovery: never recreate transient awards or re-price a sealed workout. */
data class SealedSummary(
    val session: WorkoutSession,
    val totals: WorkoutShare.Totals,
    val durationSeconds: Int,
) {
    // Compatibility for the victory resource until it accepts exact clock text.
    val durationMinutes: Long get() = ((durationSeconds + 59) / 60).toLong()

    companion object {
        fun from(session: WorkoutSession, sets: List<SessionSet>, exercises: List<Exercise>): SealedSummary? {
            val durationSeconds = session.elapsedSeconds() ?: return null
            return SealedSummary(
                session,
                WorkoutShare.totals(sets, exercises.associateBy { it.id }),
                durationSeconds,
            )
        }
    }
}
