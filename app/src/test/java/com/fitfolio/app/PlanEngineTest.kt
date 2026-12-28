package com.fitfolio.app

import com.fitfolio.app.gym.BlockFocus
import com.fitfolio.app.gym.DayKind
import com.fitfolio.app.gym.PlanEngine
import com.fitfolio.app.gym.SessionType
import com.fitfolio.app.profile.Experience
import com.fitfolio.app.profile.Goal
import com.fitfolio.app.profile.PlanConfig
import com.fitfolio.app.profile.WeakArea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanEngineTest {
    private val d0 = LocalDate.of(2026, 1, 5)

    /** The original plan: 6 days, athletic, intermediate, extra leg volume. */
    private val athlete = PlanEngine(PlanConfig(6, Goal.ATHLETIC, Experience.INTERMEDIATE, WeakArea.LEGS))

    private fun engine(days: Int, exp: Experience = Experience.INTERMEDIATE, weak: WeakArea = WeakArea.NONE, goal: Goal = Goal.ATHLETIC) =
        PlanEngine(PlanConfig(days, goal, exp, weak))

    /** Trains on every day the engine marks as a training day, for [count] sessions. */
    private fun trainEveryPlannedDay(e: PlanEngine, count: Int): Map<LocalDate, Int> {
        val c = linkedMapOf<LocalDate, Int>()
        var day = d0
        while (c.size < count) {
            if (!e.isRestDay(day, c)) c[day] = c.size + 1
            day = day.plusDays(1)
        }
        return c
    }

    @Test
    fun firstSessionIsLowerStrength() {
        val s = athlete.statusFor(d0, emptyMap(), false)
        assertEquals(DayKind.TRAINING, s.kind)
        assertEquals(SessionType.LOWER_STRENGTH, s.session.type)
    }

    @Test
    fun missedDayPostponesSameSession() {
        val done = mapOf(d0 to 1)
        val skipped = athlete.statusFor(d0.plusDays(1), done, true)
        assertEquals(DayKind.SKIPPED, skipped.kind)
        assertEquals(SessionType.UPPER_STRENGTH, skipped.session.type)
        val later = athlete.statusFor(d0.plusDays(2), done, false)
        assertEquals(SessionType.UPPER_STRENGTH, later.session.type)
        assertEquals(DayKind.TRAINING, later.kind)
    }

    @Test
    fun restDayFollowsSixthSession() {
        val done = (1..6).associate { d0.plusDays((it - 1).toLong()) to it }
        assertEquals(DayKind.REST, athlete.statusFor(d0.plusDays(6), done, false).kind)
        val day8 = athlete.statusFor(d0.plusDays(7), done, false)
        assertEquals(DayKind.TRAINING, day8.kind)
        assertEquals(SessionType.LOWER_STRENGTH, day8.session.type)
    }

    @Test
    fun streakCountsRestDayButMissBreaksIt() {
        val done = (1..6).associate { d0.plusDays((it - 1).toLong()) to it }
        assertEquals(7, athlete.streak(d0.plusDays(6), done))
        assertEquals(0, athlete.streak(d0.plusDays(8), done))
    }

    @Test
    fun blocksCycleAndDeloadEveryFifthWeek() {
        assertEquals(BlockFocus.MUSCLE, athlete.blockInfo(0).focus)
        assertTrue(athlete.blockInfo(4 * 6).isDeload)
        assertEquals(BlockFocus.STRENGTH, athlete.blockInfo(5 * 6).focus)
        assertEquals(52, athlete.blockInfo(10_000).weekNumber)
    }

    @Test
    fun weakLegsAddsLegVolumeInFirstBlock() {
        assertEquals(5, athlete.sessionFor(0).exercises.first().sets) // 4 base + 1 boost
        assertEquals(4, athlete.sessionFor(1).exercises.first().sets)
    }

    @Test
    fun weakUpperBoostsUpperNotLegs() {
        val e = engine(6, weak = WeakArea.UPPER)
        assertEquals(4, e.sessionFor(0).exercises.first().sets)
        assertEquals(5, e.sessionFor(1).exercises.first().sets)
    }

    @Test
    fun beginnerGetsOneSetLess() {
        assertEquals(3, engine(6, exp = Experience.BEGINNER).sessionFor(0).exercises.first().sets)
    }

    @Test
    fun threeDayWeekIsFullBodyAndFillsSevenDays() {
        val e = engine(3)
        assertEquals(SessionType.FULL_BODY_A, e.sessionTypeFor(0))
        assertEquals(SessionType.FULL_BODY_A, e.sessionTypeFor(3))
        val c = trainEveryPlannedDay(e, 6)
        // Two weeks of sessions on Mon, Wed, Fri.
        assertEquals(listOf(0L, 2L, 4L, 7L, 9L, 11L), c.keys.map { java.time.temporal.ChronoUnit.DAYS.between(d0, it) })
    }

    @Test
    fun fourDayWeekRestsTwoDaysAfterFourthSession() {
        val e = engine(4)
        val c = trainEveryPlannedDay(e, 5)
        assertEquals(listOf(0L, 1L, 3L, 4L, 7L), c.keys.map { java.time.temporal.ChronoUnit.DAYS.between(d0, it) })
        assertTrue(e.isRestDay(d0.plusDays(5), c))
        assertFalse(e.isRestDay(d0.plusDays(7), c.filterKeys { it < d0.plusDays(7) }))
    }

    @Test
    fun weekNumberFollowsDaysPerWeek() {
        assertEquals(2, engine(3).blockInfo(3).weekNumber)
        assertEquals(1, engine(6).blockInfo(3).weekNumber)
    }
}
