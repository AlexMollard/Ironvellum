package com.ironvellum.app.data

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The one current Monday-Sunday week selected as a manual deload. */
interface DeloadWeekStore {
    val enabled: StateFlow<Boolean>
    fun isEnabled(today: LocalDate = LocalDate.now()): Boolean
    fun setEnabled(enabled: Boolean, today: LocalDate = LocalDate.now())
}

class PrefsDeloadWeekStore(context: Context) : DeloadWeekStore {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(storedWeek == weekOf(LocalDate.now()))
    override val enabled: StateFlow<Boolean> = state.asStateFlow()

    private val storedWeek: Long
        get() = prefs.getLong(KEY, Long.MIN_VALUE)

    override fun isEnabled(today: LocalDate): Boolean {
        val active = storedWeek == weekOf(today)
        if (state.value != active) state.value = active
        return active
    }

    override fun setEnabled(enabled: Boolean, today: LocalDate) {
        prefs.edit {
            if (enabled) putLong(KEY, weekOf(today)) else remove(KEY)
        }
        state.value = enabled
    }

    private fun weekOf(today: LocalDate): Long =
        today.minusDays((today.dayOfWeek.value - 1).toLong()).toEpochDay()

    private companion object {
        const val PREFS = "manual_deload_week"
        const val KEY = "monday_epoch_day"
    }
}
