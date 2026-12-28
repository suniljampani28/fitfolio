package com.fitfolio.app

import com.fitfolio.app.gym.BlockFocus
import com.fitfolio.app.gym.DayKind
import com.fitfolio.app.gym.PlanEngine
import com.fitfolio.app.gym.SessionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanEngineTest {
    private val d0 = LocalDate.of(2026, 1, 5)

    @Test
    fun firstSessionIsLowerStrength() {
        val s = PlanEngine.statusFor(d0, emptyMap(), false)
        assertEquals(DayKind.TRAINING, s.kind)
        assertEquals(SessionType.LOWER_STRENGTH, s.session.type)
    }

    @Test
    fun missedDayPostponesSameSession() {
        val done = mapOf(d0 to 1)
        val skipped = PlanEngine.statusFor(d0.plusDays(1), done, true)
        assertEquals(DayKind.SKIPPED, skipped.kind)
        assertEquals(SessionType.UPPER_STRENGTH, skipped.session.type)
        // Two days later the same session is still next.
        val later = PlanEngine.statusFor(d0.plusDays(2), done, false)
        assertEquals(SessionType.UPPER_STRENGTH, later.session.type)
        assertEquals(DayKind.TRAINING, later.kind)
    }

    @Test
    fun restDayFollowsSixthSession() {
        val done = (1..6).associate { d0.plusDays((it - 1).toLong()) to it }
        val day7 = PlanEngine.statusFor(d0.plusDays(6), done, false)
        assertEquals(DayKind.REST, day7.kind)
        val day8 = PlanEngine.statusFor(d0.plusDays(7), done, false)
        assertEquals(DayKind.TRAINING, day8.kind)
        assertEquals(SessionType.LOWER_STRENGTH, day8.session.type)
    }

    @Test
    fun streakCountsRestDayButMissBreaksIt() {
        val done = (1..6).associate { d0.plusDays((it - 1).toLong()) to it }
        assertEquals(7, PlanEngine.streak(d0.plusDays(6), done))
        assertEquals(0, PlanEngine.streak(d0.plusDays(8), done))
    }

    @Test
    fun blocksCycleAndDeloadEveryFifthWeek() {
        assertEquals(BlockFocus.MUSCLE, PlanEngine.blockInfo(0).focus)
        assertTrue(PlanEngine.blockInfo(4 * 6).isDeload)
        assertEquals(BlockFocus.STRENGTH, PlanEngine.blockInfo(5 * 6).focus)
        assertEquals(52, PlanEngine.blockInfo(10_000).weekNumber)
    }

    @Test
    fun blockOneAddsLegVolume() {
        val lower = PlanEngine.sessionFor(0).exercises.first()
        val upper = PlanEngine.sessionFor(1).exercises.first()
        assertEquals(5, lower.sets) // 4 base + 1 boost
        assertEquals(4, upper.sets)
    }
}
