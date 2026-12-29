package com.srinivaskannan.divyaprabhandham.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dawn notification's timing (KAN-105). */
class DawnReminderTest {
    private val minute = 60_000L
    private val sunrise = 1_800_000_000_000L
    private val target = sunrise - 30 * minute

    /** The latest an inexact alarm set at [now] for [at] can come. */
    private fun latest(now: Long, at: Long, hourAtMost: Boolean): Long {
        val hold = (at - now) * 3 / 4
        return at + if (hourAtMost) minOf(hold, 60 * minute) else hold
    }

    @Test
    fun neverLaterThanItsTimeHoweverTheSystemHoldsIt() {
        for (hourAtMost in listOf(true, false)) {
            // Woken as early as possible, or as late as possible, each time.
            for (late in listOf(true, false)) {
                var now = target - 23 * 60 * minute
                var wakes = 0
                while (DawnReminder.action(now, sunrise) == DawnReminder.Action.WAIT) {
                    val at = DawnReminder.nextWake(now, target, hourAtMost)
                    assertTrue(at > now)
                    val end = latest(now, at, hourAtMost)
                    assertTrue("late by ${end - target} ms", end <= target)
                    now = if (late) end else at
                    wakes++
                }
                assertEquals(DawnReminder.Action.SHOW, DawnReminder.action(now, sunrise))
                assertTrue("$wakes wakes", wakes <= 8)
            }
        }
    }

    @Test
    fun showsOnlyAroundItsTime() {
        assertEquals(DawnReminder.Action.WAIT, DawnReminder.action(target - 11 * minute, sunrise))
        assertEquals(DawnReminder.Action.SHOW, DawnReminder.action(target - 9 * minute, sunrise))
        assertEquals(DawnReminder.Action.SHOW, DawnReminder.action(sunrise + 60 * minute, sunrise))
        assertEquals(DawnReminder.Action.SKIP, DawnReminder.action(sunrise + 181 * minute, sunrise))
    }
}
