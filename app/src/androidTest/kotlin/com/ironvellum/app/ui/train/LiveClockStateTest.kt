package com.ironvellum.app.ui.train

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ironvellum.app.domain.RestTimer
import com.ironvellum.app.domain.SetClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveClockStateTest {
    @Test
    fun restTimerSurvivesSavedState() {
        val now = SystemClock.elapsedRealtime()
        val original = RestTimer.start(7, 90, now, 120)

        val restored = original.toBundle(17).restTimer(17)!!

        assertEquals(original.sessionId, restored.sessionId)
        assertEquals(original.endsAtMs, restored.endsAtMs)
        assertEquals(original.totalMs, restored.totalMs)
        assertEquals(original.maxSeconds, restored.maxSeconds)
    }

    @Test
    fun expiredRestIsNotRestored() {
        val now = SystemClock.elapsedRealtime()
        val expired = RestTimer(7, now - 1, 30_000, 120)

        assertNull(expired.toBundle(17).restTimer(17))
    }

    @Test
    fun timedSetClocksSurviveSavedState() {
        val startedAt = SystemClock.elapsedRealtime() - 12_345L
        val clocks = mapOf(
            10L to SetClock(targetSec = 30, startedAtMs = startedAt, goCued = true),
            11L to SetClock(targetSec = 45, stoppedSec = 23, targetCued = true),
        )

        val restored = clocks.toClockBundle(17).setClocks(17)

        assertEquals(clocks.keys, restored.keys)
        assertEquals(startedAt, restored.getValue(10L).startedAtMs)
        assertEquals(true, restored.getValue(10L).goCued)
        assertEquals(23, restored.getValue(11L).stoppedSec)
        assertEquals(true, restored.getValue(11L).targetCued)
    }
}
