package com.fitfolio.app.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitfolio.app.bca.BcaField
import com.fitfolio.app.bca.BcaStore
import com.fitfolio.app.gym.ExerciseInfo
import com.fitfolio.app.gym.GymStore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fitfolio.app.gym.PlanEngine
import com.fitfolio.app.gym.WorkoutText
import com.fitfolio.app.profile.ProfileStore
import com.fitfolio.app.ui.theme.Ember
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private class AnalyticsData(
    val completions: Map<LocalDate, Int>,
    val history: History,
    val stats: Map<LocalDate, Pair<Int, Int>>,
    val bca: List<com.fitfolio.app.bca.BcaReading>
)

@Composable
fun AnalyticsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val gym = remember { GymStore(context) }
    // Loaded when the tab opens, and again after a workout is deleted.
    var version by remember { mutableIntStateOf(0) }
    val data = remember(version) {
        AnalyticsData(gym.completions(), gym.history(), gym.allCompletionStats(), BcaStore(context).readings())
    }
    val engine = remember { PlanEngine.forProfile(ProfileStore(context).load()) }
    var openDay by remember { mutableStateOf<LocalDate?>(null) }
    var confirmDelete by remember { mutableStateOf<LocalDate?>(null) }
    val days = remember(data) { data.completions.keys.sortedDescending().take(30) }
    val streak = remember(data) { engine.streak(today, data.completions) }
    val longest = remember(data) { Analytics.longestStreak(data.completions, engine) }
    val avg = remember(data) { Analytics.overallCompletion(data.stats) }
    val muscleSets = remember(data) { Analytics.setsByMuscle(data.history, today) }
    val volume = remember(data) { Analytics.weeklyVolume(data.history, today, 8) }
    val completion = remember(data) { Analytics.weeklyCompletion(data.stats, today, 8) }
    val prs = remember(data) { Analytics.personalRecords(data.history).take(8) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "title") {
            Text("Analytics", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        item(key = "tiles") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tile("Workouts", data.completions.size.toString(), Modifier.weight(1f))
                    Tile("Avg completion", "${avg.toInt()}%", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tile("Current streak", "$streak d", Modifier.weight(1f))
                    Tile("Longest streak", "$longest d", Modifier.weight(1f))
                }
            }
        }
        item(key = "calendar") { CalendarCard(today, data.completions, data.stats, engine) }
        item(key = "muscles") { MuscleCard(muscleSets) }
        item(key = "completion") {
            BarCard("Weekly completion", "Average % of planned sets logged", completion, Color(0xFF00BFA5)) { "${it.toInt()}%" }
        }
        item(key = "volume") {
            BarCard("Weekly volume", "Total kg lifted (weight x reps)", volume, Ember) { v ->
                if (v >= 1000) String.format(java.util.Locale.US, "%.1ft", v / 1000) else "${v.toInt()}"
            }
        }
        item(key = "prs") { PrCard(prs) }
        item(key = "body") { BodyCard(data.bca) }
        item(key = "historyTitle") {
            Column {
                Text("Workout history", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (days.isEmpty()) "Finished workouts appear here." else "Last ${days.size} workouts. Tap one to see sets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(days, key = { "day-$it" }, contentType = { "day" }) { day ->
            val n = data.completions.getValue(day)
            val stats = data.stats[day]
            val sets = data.history[day]?.values?.sumOf { it.size } ?: 0
            Card(
                Modifier.fillMaxWidth().clickable { openDay = day },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(0.dp)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(day.format(historyDateFmt), fontWeight = FontWeight.SemiBold)
                        Text(
                            "${engine.sessionTypeFor(n - 1).title}  |  $sets sets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (stats != null && stats.second > 0) {
                        Text(
                            "${stats.first * 100 / stats.second}%",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    openDay?.let { day ->
        val sets = data.history[day] ?: emptyMap()
        val n = data.completions[day]
        val title = n?.let { engine.sessionTypeFor(it - 1).title }
        val stats = data.stats[day]
        AlertDialog(
            onDismissRequest = { openDay = null },
            title = { Text(day.format(historyDateFmt) + (title?.let { "\n$it" } ?: "")) },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sets.isEmpty()) Text("No sets were logged.")
                    sets.forEach { (name, list) ->
                        Column {
                            Text(name, fontWeight = FontWeight.SemiBold)
                            Text(
                                list.joinToString("   ") { s -> if (s.weightKg > 0) "${fmt(s.weightKg)} kg x ${s.reps}" else "${s.reps}" },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    WorkoutText.share(context, WorkoutText.summary(day, title, sets, stats?.first, stats?.second))
                }) { Text("Share") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        confirmDelete = day
                        openDay = null
                    }) { Text("Delete", color = Ember) }
                    TextButton(onClick = { openDay = null }) { Text("Close") }
                }
            }
        )
    }

    confirmDelete?.let { day ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this workout?") },
            text = { Text("The sets from ${day.format(historyDateFmt)} are removed and your streak and stats are recalculated. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    gym.deleteDay(day)
                    confirmDelete = null
                    version++
                }) { Text("Delete", color = Ember) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } }
        )
    }
}

private val historyDateFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy")

@Composable
private fun AppCard(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    Card(
        modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun CalendarCard(today: LocalDate, completions: Map<LocalDate, Int>, stats: Map<LocalDate, Pair<Int, Int>>, engine: PlanEngine) {
    val start = remember(today) { Analytics.weekStart(today).minusWeeks(4) }
    AppCard("Last 5 weeks", "Training consistency by day") {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CalendarLegend(Color(0xFF00BFA5), "Trained")
            CalendarLegend(Color(0xFF5C7CFA).copy(alpha = 0.6f), "Rest")
            CalendarLegend(Ember.copy(alpha = 0.7f), "Missed")
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                }
            }
            for (w in 0 until 5) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (d in 0 until 7) {
                        val day = start.plusDays((w * 7 + d).toLong())
                        val mark = Analytics.markFor(day, today, completions, engine)
                        val pct = stats[day]?.let { if (it.second > 0) it.first * 100 / it.second else null }
                        val color = when (mark) {
                            DayMark.TRAINED -> Color(0xFF00BFA5).copy(alpha = if (pct != null && pct < 60) 0.5f else 1f)
                            DayMark.REST -> Color(0xFF5C7CFA).copy(alpha = 0.6f)
                            DayMark.MISSED -> Ember.copy(alpha = 0.7f)
                            DayMark.NONE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(color)
                                .then(if (day == today) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${day.dayOfMonth}", style = MaterialTheme.typography.labelSmall,
                                color = if (mark == DayMark.NONE) MaterialTheme.colorScheme.onSurfaceVariant else Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MuscleCard(sets: Map<String, Int>) {
    AppCard("Sets per muscle this week", "Logged sets against a weekly target") {
        if (sets.values.all { it == 0 }) {
            Text("Log a workout to see this.", style = MaterialTheme.typography.bodySmall)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((muscle, count) in sets) {
                val target = ExerciseInfo.weeklyTargets.getValue(muscle)
                Column {
                    Row(Modifier.fillMaxWidth()) {
                        Text(muscle, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("$count / $target", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    LinearProgressIndicator(
                        progress = { (count.toFloat() / target).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                        color = if (count >= target) MaterialTheme.colorScheme.primary else Ember,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun BarCard(title: String, subtitle: String, bars: List<WeekBar>, color: Color, format: (Double) -> String) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("d/M") }
    AppCard(title, subtitle) {
        val max = (bars.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(1.0)
        if (bars.all { it.value == 0.0 }) {
            Text("No data yet.", style = MaterialTheme.typography.bodySmall)
        } else {
            Row(Modifier.fillMaxWidth().height(24.dp)) {
                bars.forEach {
                    Text(
                        if (it.value > 0) format(it.value) else "",
                        Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall, maxLines = 1
                    )
                }
            }
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                val slot = size.width / bars.size
                val barW = slot * 0.55f
                bars.forEachIndexed { i, b ->
                    val h = (b.value / max).toFloat() * size.height
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h),
                        size = Size(barW, h.coerceAtLeast(if (b.value > 0) 4f else 0f)),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                bars.forEach {
                    Text(it.weekStart.format(dateFmt), Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PrCard(prs: List<PersonalRecord>) {
    AppCard("Personal records", "Best set per lift, by estimated one-rep max") {
        if (prs.isEmpty()) Text("Log weighted sets to see records.", style = MaterialTheme.typography.bodySmall)
        prs.forEach { pr ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(pr.exercise, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(pr.date.toString(), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${fmt(pr.weightKg)} kg x ${pr.reps}", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BodyCard(readings: List<com.fitfolio.app.bca.BcaReading>) {
    AppCard("Body trend", "Change since your first report") {
        if (readings.size < 2) {
            Text(
                if (readings.isEmpty()) "Add body reports to see your trend." else "Add one more report to see change.",
                style = MaterialTheme.typography.bodySmall
            )
            return@AppCard
        }
        val first = readings.first()
        val last = readings.last()
        Text("${first.date} to ${last.date}", style = MaterialTheme.typography.labelSmall)
        listOf(BcaField.WEIGHT, BcaField.PBF, BcaField.MUSCLE_PCT, BcaField.SMM).forEach { f ->
            val a = first.values[f]
            val b = last.values[f]
            if (a != null && b != null) {
                val d = b - a
                val good = if (f == BcaField.PBF) d < 0 else d > 0
                Row(Modifier.fillMaxWidth()) {
                    Text(f.label, Modifier.weight(1f))
                    Text("${f.format(a)} to ${f.format(b)}${f.unit}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        (if (d > 0) "+" else "") + f.format(d),
                        color = if (d == 0.0) MaterialTheme.colorScheme.onSurfaceVariant
                        else if (good) MaterialTheme.colorScheme.primary else Ember,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
