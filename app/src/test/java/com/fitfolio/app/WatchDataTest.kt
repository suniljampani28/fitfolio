package com.fitfolio.app

import com.fitfolio.app.health.WatchData
import com.fitfolio.app.health.hasAnyData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchDataTest {
    @Test
    fun emptyMetricsAreDetectedAsEmpty() {
        assertFalse(WatchData(null, null, null, null, null, null, null).hasAnyData())
    }

    @Test
    fun maxHeartRateAloneCountsAsData() {
        assertTrue(WatchData(null, null, null, 181, null, null, null).hasAnyData())
    }

    @Test
    fun workoutDurationAloneCountsAsData() {
        assertTrue(WatchData(null, null, null, null, null, null, 42).hasAnyData())
    }

    @Test
    fun anyOtherMetricCountsAsData() {
        assertTrue(WatchData(100, null, null, null, null, null, null).hasAnyData())
        assertTrue(WatchData(null, 230.0, null, null, null, null, null).hasAnyData())
        assertTrue(WatchData(null, null, 72, null, null, null, null).hasAnyData())
        assertTrue(WatchData(null, null, null, null, 55, null, null).hasAnyData())
        assertTrue(WatchData(null, null, null, null, null, 420, null).hasAnyData())
    }
}
