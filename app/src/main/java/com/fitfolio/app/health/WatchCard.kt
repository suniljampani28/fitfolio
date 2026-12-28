package com.fitfolio.app.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.fitfolio.app.ui.theme.Ember
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class WatchData(
    val steps: Long?,
    val kcal: Double?,
    val avgHr: Long?,
    val maxHr: Long?,
    val restingHr: Long?,
    val sleepMin: Long?,
    val workoutMin: Long?
)

/** True when at least one Health Connect metric is present. */
internal fun WatchData.hasAnyData(): Boolean =
    steps != null || kcal != null || avgHr != null || maxHr != null ||
        restingHr != null || sleepMin != null || workoutMin != null

private val permissions = setOf(
    HealthPermission.getReadPermission(StepsRecord::class),
    HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
    HealthPermission.getReadPermission(HeartRateRecord::class),
    HealthPermission.getReadPermission(RestingHeartRateRecord::class),
    HealthPermission.getReadPermission(SleepSessionRecord::class),
    HealthPermission.getReadPermission(ExerciseSessionRecord::class)
)

private suspend fun loadToday(client: HealthConnectClient): WatchData {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val dayStart = today.atStartOfDay(zone).toInstant()
    val now = java.time.Instant.now()
    val day = client.aggregate(
        AggregateRequest(
            metrics = setOf(
                StepsRecord.COUNT_TOTAL,
                TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                HeartRateRecord.BPM_AVG,
                HeartRateRecord.BPM_MAX,
                RestingHeartRateRecord.BPM_AVG,
                ExerciseSessionRecord.EXERCISE_DURATION_TOTAL
            ),
            timeRangeFilter = TimeRangeFilter.between(dayStart, now)
        )
    )
    // Last night: from 18:00 yesterday to 14:00 today.
    val sleepStart = today.minusDays(1).atTime(LocalTime.of(18, 0)).atZone(zone).toInstant()
    val sleepEnd = today.atTime(LocalTime.of(14, 0)).atZone(zone).toInstant()
    val sleep = client.aggregate(
        AggregateRequest(
            metrics = setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
            timeRangeFilter = TimeRangeFilter.between(sleepStart, sleepEnd)
        )
    )
    return WatchData(
        steps = day[StepsRecord.COUNT_TOTAL],
        kcal = day[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories,
        avgHr = day[HeartRateRecord.BPM_AVG],
        maxHr = day[HeartRateRecord.BPM_MAX],
        restingHr = day[RestingHeartRateRecord.BPM_AVG],
        sleepMin = sleep[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes(),
        workoutMin = day[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL]?.toMinutes()
    )
}

internal sealed interface WatchState {
    data object Loading : WatchState
    data object Unavailable : WatchState
    data object NeedPermission : WatchState
    data class Ready(val data: WatchData, val updatedAt: LocalTime) : WatchState
    data class Failed(val message: String) : WatchState
}

/** Holds watch data at screen level, so scrolling the card out of view and back does not reload it. */
@Stable
class WatchController internal constructor() {
    internal var state by mutableStateOf<WatchState>(WatchState.Loading)
    internal var reload by mutableIntStateOf(0)
    internal var connect: () -> Unit = {}
    fun refresh() {
        reload++
    }
}

@Composable
fun rememberWatchController(): WatchController {
    val context = LocalContext.current
    val c = remember { WatchController() }
    val askPermission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        c.reload++
    }
    c.connect = { askPermission.launch(permissions) }

    LaunchedEffect(c.reload) {
        // Keep showing the previous values while refreshing, so the card does not change height.
        if (c.state !is WatchState.Ready) c.state = WatchState.Loading
        c.state = try {
            if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) {
                WatchState.Unavailable
            } else {
                val client = HealthConnectClient.getOrCreate(context)
                val granted = client.permissionController.getGrantedPermissions()
                if (!granted.containsAll(permissions)) WatchState.NeedPermission
                else WatchState.Ready(loadToday(client), LocalTime.now())
            }
        } catch (e: Exception) {
            WatchState.Failed(e.message ?: "Could not read watch data")
        }
    }
    return c
}

/** Shows today's Garmin data from Health Connect, after the user grants read access. */
@Composable
fun WatchCard(controller: WatchController, modifier: Modifier = Modifier) {
    val state = controller.state

    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Watch, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Watch today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            when (val s = state) {
                WatchState.Loading -> Text("Reading watch data...", style = MaterialTheme.typography.bodySmall)
                WatchState.Unavailable -> Text(
                    "Health Connect is not available on this phone. Install or update it from the Play Store.",
                    style = MaterialTheme.typography.bodySmall
                )
                WatchState.NeedPermission -> {
                    Text(
                        "Allow Fitfolio to read steps, heart rate, sleep, calories and workouts that Garmin Connect saves to Health Connect.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = { controller.connect() }, shape = RoundedCornerShape(14.dp)) {
                        Text("Connect watch data")
                    }
                }
                is WatchState.Failed -> {
                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = Ember)
                    OutlinedButton(onClick = { controller.refresh() }) { Text("Try again") }
                }
                is WatchState.Ready -> ReadyContent(s.data, s.updatedAt) { controller.refresh() }
            }
        }
    }
}

@Composable
private fun ReadyContent(d: WatchData, updatedAt: LocalTime, onRefresh: () -> Unit) {
    if (!d.hasAnyData()) {
        Text(
            "No data yet. Open Garmin Connect to sync your watch, then refresh.",
            style = MaterialTheme.typography.bodySmall
        )
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Steps", d.steps?.toString() ?: "-", Modifier.weight(1f))
            Stat("Calories", d.kcal?.let { "${it.toInt()}" } ?: "-", Modifier.weight(1f))
            Stat("Workout", d.workoutMin?.let { "$it min" } ?: "-", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Resting HR", d.restingHr?.let { "$it" } ?: "-", Modifier.weight(1f))
            Stat("Avg / max HR", if (d.avgHr != null) "${d.avgHr} / ${d.maxHr ?: "-"}" else "-", Modifier.weight(1f))
            Stat("Sleep", d.sleepMin?.let { "${it / 60}h ${it % 60}m" } ?: "-", Modifier.weight(1f))
        }
        val sleep = d.sleepMin
        if (sleep != null && sleep < 360) {
            Text(
                "Short sleep last night. Keep today's weights controlled and stop sets before failure.",
                style = MaterialTheme.typography.bodySmall,
                color = Ember
            )
        }
    }
    Text(
        "Updated at " + updatedAt.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(12.dp)) { Text("Refresh") }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}
