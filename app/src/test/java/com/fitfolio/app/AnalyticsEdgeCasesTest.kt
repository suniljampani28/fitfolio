package com.fitfolio.app

import com.fitfolio.app.analytics.Analytics
import com.fitfolio.app.gym.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnalyticsEdgeCasesTest {
    private val monday = LocalDate.of(2026, 12, 28)

    @Test
    fun emptyHistoryProducesNoPersonalRecords() {
        assertTrue(Analytics.personalRecords(emptyMap()).isEmpty())
    }

    @Test
    fun invalidSetsAreExcludedFromPersonalRecords() {
        val history = mapOf(
            monday to mapOf(
                "Squat" to listOf(
                    SetLog(-10.0, 5),
                    SetLog(50.0, 0),
                    SetLog(0.0, 10)
                )
            )
        )
        assertTrue(Analytics.personalRecords(history).isEmpty())
    }

    @Test
    fun overallCompletionIgnoresEntriesWithoutPlannedSets() {
        val stats = mapOf(
            monday to (8 to 10),
            monday.plusDays(1) to (0 to 0),
            monday.plusDays(2) to (3 to 5)
        )
        assertEquals(70.0, Analytics.overallCompletion(stats), 0.001)
    }

    @Test
    fun weeklyCompletionReturnsZeroWhenThereAreNoValidWorkouts() {
        val stats = mapOf(monday to (0 to 0), monday.plusDays(1) to (0 to 0))
        assertEquals(0.0, Analytics.weeklyCompletion(stats, monday, 1).single().value, 0.001)
    }

    @Test
    fun weeklyVolumeKeepsZeroForWeeksWithoutLogs() {
        val history = mapOf(monday to mapOf("Squat" to listOf(SetLog(100.0, 5))))
        val result = Analytics.weeklyVolume(history, monday, 3)
        assertEquals(3, result.size)
        assertEquals(0.0, result[0].value, 0.001)
        assertEquals(0.0, result[1].value, 0.001)
        assertEquals(500.0, result[2].value, 0.001)
    }
}
