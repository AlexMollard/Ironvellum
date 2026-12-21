package com.ironvellum.app.ui.program

import com.ironvellum.app.R
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.ListText
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.domain.WorkoutPreset

/**
 * What the Day sheet says under each choice. A free day says so, a held one names its rite, and "No day" says what
 * it costs: Weekly coverage counts only rites that have a day.
 */
internal fun daySheetNote(picked: Int?, saved: List<WorkoutPreset>): String {
    if (picked == null) return Words.text(UiText.themed(R.string.riteday_note_no_day, R.string.riteday_note_no_day__t))
    val holders = saved.filter { picked in it.weekdays }.map { it.name }
    return if (holders.isEmpty()) {
        Words.text(UiText.res(R.string.riteday_note_free, dayLabel(picked)))
    } else {
        Words.text(UiText.plural(R.plurals.riteday_note_taken, holders.size, ListText.and(holders), dayLabel(picked)))
    }
}
