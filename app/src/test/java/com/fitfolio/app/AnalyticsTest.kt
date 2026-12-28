package com.fitfolio.app

import com.fitfolio.app.analytics.Analytics
import com.fitfolio.app.analytics.DayMark
import com.fitfolio.app.gym.ExerciseInfo
import com.fitfolio.app.gym.LastLift
import com.fitfolio.app.gym.PlanEngine
import com.fitfolio.app.gym.SetLog
import com.fitfolio.app.profile.Experience
import com.fitfolio.app.profile.Goal
import com.fitfolio.app.profile.PlanConfig
import com.fitfolio.app.profile.WeakArea
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AnalyticsTest {
    private val mon = LocalDate.of(2026, 1, 5) // a Monday
    private val athlete = PlanEngine(PlanConfig(6, Goal.ATHLETIC, Experience.INTERMEDIATE, WeakArea.LEGS))

    @Test
    fun countsSetsPerMuscleInTheWeek() {
        val history = mapOf(
            mon to mapOf("Back squat" to List(4) { SetLog(100.0, 5) }, "Barbell bench press" to List(3) { SetLog(60.0, 8) }),
            mon.minusDays(1) to mapOf("Back squat" to List(5) { SetLog(100.0, 5) }) // previous week
        )
        val r = Analytics.setsByMuscle(history, mon.plusDays(3))
        assertEquals(4, r["Quads"])
        assertEquals(3, r["Chest"])
    }

    @Test
    fun swappedExerciseCountsForSameMuscle() {
        assertEquals("Quads", ExerciseInfo.muscleOf("Hack squat"))
    }

    @Test
    fun volumeIsWeightTimesReps() {
        val history = mapOf(mon to mapOf("Back squat" to listOf(SetLog(100.0, 5), SetLog(80.0, 10))))
        assertEquals(1300.0, Analytics.weeklyVolume(history, mon, 2).last().value, 0.001)
    }

    @Test
    fun personalRecordUsesEstimatedOneRepMax() {
        val history = mapOf(
            mon to mapOf("Back squat" to listOf(SetLog(100.0, 5))),
            mon.plusDays(2) to mapOf("Back squat" to listOf(SetLog(110.0, 3)))
        )
        val pr = Analytics.personalRecords(history).single()
        assertEquals(110.0, pr.weightKg, 0.001) // 110 x 3 is about 121 vs 100 x 5 about 117
    }

    @Test
    fun longestStreakCountsRestDay() {
        val c = (1..6).associate { mon.plusDays((it - 1).toLong()) to it } + (mon.plusDays(8) to 7)
        assertEquals(7, Analytics.longestStreak(c, athlete)) // 6 sessions + rest day, then a miss
    }

    @Test
    fun missedAndFutureDaysAreMarked() {
        val c = mapOf(mon to 1)
        assertEquals(DayMark.TRAINED, Analytics.markFor(mon, mon.plusDays(3), c, athlete))
        assertEquals(DayMark.MISSED, Analytics.markFor(mon.plusDays(1), mon.plusDays(3), c, athlete))
        assertEquals(DayMark.NONE, Analytics.markFor(mon.plusDays(5), mon.plusDays(3), c, athlete))
    }

    @Test
    fun weightSuggestionRisesAtTopOfRange() {
        assertEquals(42.5, ExerciseInfo.suggestedWeight(LastLift(40.0, 10), "8-10")!!, 0.001)
        assertEquals(40.0, ExerciseInfo.suggestedWeight(LastLift(40.0, 8), "8-10")!!, 0.001)
        assertEquals(105.0, ExerciseInfo.suggestedWeight(LastLift(100.0, 5), "3-5")!!, 0.001)
    }
}
