package com.fitfolio.app.gym

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.collectAsState
import androidx.core.content.ContextCompat
import com.fitfolio.app.timer.RestTimer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Share
import com.fitfolio.app.bca.BcaField
import com.fitfolio.app.bca.BcaStore
import com.fitfolio.app.health.WatchCard
import com.fitfolio.app.profile.ProfileStore
import com.fitfolio.app.health.rememberWatchController
import com.fitfolio.app.ui.theme.Ember
import com.fitfolio.app.ui.theme.Teal
import com.fitfolio.app.ui.theme.TealDark
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Stable
private class SetEntry {
    var weight by mutableStateOf("")
    var reps by mutableStateOf("")
    val isDone: Boolean get() = (reps.toIntOrNull() ?: 0) > 0
}

@Stable
private class ExerciseState(val planned: Exercise, private val store: GymStore) {
    var name by mutableStateOf(planned.name)
    var last by mutableStateOf(store.lastLift(planned.name))
    val sets: List<SetEntry> = List(planned.sets) { SetEntry() }
    val doneCount: Int get() = sets.count { it.isDone }
    val suggestion: Double? get() =
        if (planned.log == LogKind.WEIGHTED) ExerciseInfo.suggestedWeight(last, planned.reps) else null

    init {
        prefillWeights()
    }

    fun swap(newName: String) {
        name = newName
        last = store.lastLift(newName)
        sets.forEach { if (it.reps.isEmpty()) it.weight = "" }
        prefillWeights()
    }

    private fun prefillWeights() {
        val s = suggestion ?: return
        sets.forEach { if (it.weight.isEmpty()) it.weight = formatKg(s) }
    }
}

private fun encodeDraft(states: List<ExerciseState>): String {
    val arr = JSONArray()
    states.forEach { st ->
        val sets = JSONArray()
        st.sets.forEach { sets.put(JSONArray().put(it.weight).put(it.reps)) }
        arr.put(JSONObject().put("n", st.name).put("s", sets))
    }
    return arr.toString()
}

private fun restoreDraft(json: String?, states: List<ExerciseState>) {
    if (json == null) return
    runCatching {
        val arr = JSONArray(json)
        if (arr.length() != states.size) return
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val st = states[i]
            val n = o.getString("n")
            if (n != st.name) st.swap(n)
            val sets = o.getJSONArray("s")
            for (j in 0 until minOf(sets.length(), st.sets.size)) {
                val pair = sets.getJSONArray(j)
                st.sets[j].weight = pair.getString(0)
                st.sets[j].reps = pair.getString(1)
            }
        }
    }
}

private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault())

@OptIn(ExperimentalLayoutApi::class, FlowPreview::class)
@Composable
fun GymScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { GymStore(context).also { it.deleteOldPhotos() } }
    val today = remember { LocalDate.now() }

    var completions by remember { mutableStateOf(store.completions()) }
    var skipped by remember { mutableStateOf(store.skippedDate() == today) }
    var answeredYes by remember { mutableStateOf(store.checkedInToday(today)) }
    var selectedLocation by remember { mutableStateOf(store.workoutLocation(today)) }

    val profile = remember { ProfileStore(context).load() }
    val engine = remember(profile) { PlanEngine.forProfile(profile) }
    val bodyWeight = remember { BcaStore(context).readings().lastOrNull()?.values?.get(BcaField.WEIGHT) }

    val status = remember(completions, skipped) { engine.statusFor(today, completions, skipped) }
    val sessionPlan = remember(status, selectedLocation) {
        if (selectedLocation == WorkoutLocation.HOME) HomeWorkoutAdapter.adapt(status.session) else status.session
    }
    val streak = remember(completions) { engine.streak(today, completions) }
    val block = status.session.block

    // Built once per session so typing does not re-read storage or rebuild the list.
    val exerciseStates = remember(status.sessionNumber, status.kind, selectedLocation) {
        val states = sessionPlan.exercises.map { ExerciseState(it, store) }
        if (status.kind == DayKind.TRAINING) restoreDraft(store.loadDraft(today), states)
        states
    }
    val totalSets = remember(exerciseStates) { exerciseStates.sumOf { it.planned.sets } }
    val doneSets by remember(exerciseStates) { derivedStateOf { exerciseStates.sumOf { it.doneCount } } }
    val savedStats = remember(completions) { store.completionStats(today) }
    val isDone = status.kind == DayKind.DONE
    val shownDone = if (isDone) savedStats?.first ?: totalSets else doneSets
    val shownTotal = if (isDone) savedStats?.second ?: totalSets else totalSets
    val fraction = when (status.kind) {
        DayKind.DONE, DayKind.TRAINING -> if (shownTotal == 0) 0f else shownDone.toFloat() / shownTotal
        else -> 0f
    }
    val sessionOpen = status.kind == DayKind.TRAINING && answeredYes && selectedLocation != null

    // Save inputs a moment after the user stops typing.
    LaunchedEffect(exerciseStates, sessionOpen) {
        if (sessionOpen) {
            snapshotFlow { encodeDraft(exerciseStates) }
                .drop(1)
                .debounce(600)
                .collect { store.saveDraft(today, it) }
        }
    }

    val watch = rememberWatchController()

    // Asked here, not inside a list item, so scrolling does not re-register it.
    var pendingRest by remember { mutableIntStateOf(0) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        RestTimer.start(context, pendingRest)
    }
    val startRest: (Int) -> Unit = remember {
        { seconds ->
            val needsAsk = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needsAsk) {
                pendingRest = seconds
                askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                RestTimer.start(context, seconds)
            }
        }
    }

    val gap = Modifier.padding(bottom = 12.dp)

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item(key = "header", contentType = "header") { Box(gap) {
            HeaderCard(
                dateText = today.format(dateFormat),
                weekText = "Week ${block.weekNumber} of ${PlanEngine.MAX_WEEKS}",
                blockText = "Block ${block.blockNumber}: ${block.focus.title}" +
                    if (block.isDeload) " (deload)" else "",
                streak = streak,
                name = profile?.name,
                bodyWeightKg = bodyWeight
            )
        } }

        item(key = "progress", contentType = "progress") {
            Box(gap) { ProgressCard(fraction = fraction, doneSets = shownDone, totalSets = shownTotal, kind = status.kind) }
        }

        item(key = "watch", contentType = "watch") { WatchCard(watch, gap) }

        item(key = "status", contentType = "status") {
            Card(
                gap.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(0.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (status.kind) {
                        DayKind.REST -> StatusRow(Icons.Filled.Bedtime, "Rest day", "Recovery keeps your streak alive. Next up: ${status.session.type.title}.")
                        DayKind.DONE -> {
                            StatusRow(Icons.Filled.EmojiEvents, "Done for today", "${status.session.type.title} completed. Great work.")
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        // Reopens today's session with the logged sets filled in.
                                        store.deleteDay(today)
                                        store.setWorkoutLocation(today, selectedLocation ?: WorkoutLocation.GYM)
                                        selectedLocation = selectedLocation ?: WorkoutLocation.GYM
                                        answeredYes = true
                                        completions = store.completions()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Edit, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val sets = store.history()[today] ?: emptyMap()
                                        val stats = store.completionStats(today)
                                        WorkoutText.share(
                                            context,
                                            WorkoutText.summary(today, sessionPlan.type.title, sets, stats?.first, stats?.second)
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Share, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                        }
                        DayKind.SKIPPED -> {
                            StatusRow(Icons.Filled.Replay, "Postponed", "${status.session.type.title} moves to tomorrow. The plan shifts by a day.")
                            OutlinedButton(onClick = {
                                store.setSkipped(null)
                                skipped = false
                            }) { Text("I went after all") }
                        }
                        DayKind.TRAINING -> {
                            StatusRow(sessionIcon(sessionPlan.type), "Today: ${sessionPlan.type.title}", null)
                            if (!answeredYes || selectedLocation == null) {
                                Text("Where are you training today?", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text("Choose your location. Home workouts use bodyweight only—no equipment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            store.setWorkoutLocation(today, WorkoutLocation.GYM)
                                            selectedLocation = WorkoutLocation.GYM
                                            answeredYes = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.FitnessCenter, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Gym")
                                    }
                                    Button(
                                        onClick = {
                                            store.setWorkoutLocation(today, WorkoutLocation.HOME)
                                            selectedLocation = WorkoutLocation.HOME
                                            answeredYes = true
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.DirectionsRun, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Home")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        store.setSkipped(today)
                                        skipped = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Close, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Not training today")
                                }
                            } else {
                                Text("Location today: " + if (selectedLocation == WorkoutLocation.HOME) "Home · Bodyweight only" else "Gym", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (status.kind == DayKind.TRAINING || status.kind == DayKind.DONE) {
                        Text("Target muscles", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            sessionPlan.type.muscles.forEach { MuscleChip(it) }
                        }
                    }
                }
            }
        }

        if (sessionOpen) {
            item(key = "rest", contentType = "rest") { Box(gap) { RestTimerCard(startRest) } }
            // Each set row is its own list item, so a tall exercise is built a row at a time while scrolling.
            exerciseStates.forEach { st ->
                val ex = st.planned
                item(key = "h-${ex.name}", contentType = "exHeader") { ExerciseHeader(st) }
                items(st.sets.size, key = { j -> "s-${ex.name}-$j" }, contentType = { "set" }) { j ->
                    val last = j == st.sets.size - 1
                    val shape = if (last) RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp) else RectangleShape
                    Box(
                        (if (last) gap else Modifier)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, shape)
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = if (last) 16.dp else 4.dp)
                    ) {
                        SetRow(index = j + 1, entry = st.sets[j], log = ex.log, unit = ex.unit)
                    }
                }
            }
            item(key = "finish", contentType = "finish") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (doneSets == 0) {
                        Text("Log reps for at least one set to finish.", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = doneSets > 0,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ember),
                        onClick = {
                            val logs = exerciseStates.associate { st ->
                                st.name to st.sets.filter { it.isDone }.map {
                                    SetLog(it.weight.toDoubleOrNull() ?: 0.0, it.reps.toInt())
                                }
                            }.filterValues { it.isNotEmpty() }
                            store.saveSets(today, logs)
                            store.saveCompletionStats(today, doneSets, totalSets)
                            store.completeSession(today, status.sessionNumber)
                            store.setSkipped(null)
                            // Keep today's inputs so "Edit" can reopen the session with them filled in.
                            store.saveDraft(today, encodeDraft(exerciseStates))
                            completions = store.completions()
                        }
                    ) {
                        Icon(Icons.Filled.CheckCircle, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Finish workout", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

    }
}

private fun sessionIcon(type: SessionType): ImageVector = when (type) {
    SessionType.ENDURANCE -> Icons.Filled.DirectionsRun
    SessionType.CONDITIONING -> Icons.Filled.LocalFireDepartment
    else -> Icons.Filled.FitnessCenter
}

@Composable
private fun HeaderCard(dateText: String, weekText: String, blockText: String, streak: Int, name: String?, bodyWeightKg: Double?) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(TealDark, Teal)))
    ) {
        // Dumbbell artwork on the right edge.
        Canvas(Modifier.matchParentSize()) {
            val cx = size.width - 70.dp.toPx()
            val cy = size.height / 2
            val c = Color.White.copy(alpha = 0.16f)
            drawRoundRect(c, Offset(cx - 52.dp.toPx(), cy - 5.dp.toPx()), Size(104.dp.toPx(), 10.dp.toPx()), CornerRadius(5.dp.toPx()))
            for (side in listOf(-1f, 1f)) {
                drawRoundRect(c, Offset(cx + side * 40.dp.toPx() - 7.dp.toPx(), cy - 30.dp.toPx()), Size(14.dp.toPx(), 60.dp.toPx()), CornerRadius(6.dp.toPx()))
                drawRoundRect(c, Offset(cx + side * 56.dp.toPx() - 5.dp.toPx(), cy - 20.dp.toPx()), Size(10.dp.toPx(), 40.dp.toPx()), CornerRadius(5.dp.toPx()))
            }
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(dateText, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
            Text(if (name.isNullOrBlank()) "Workout" else "Hi, ${name.trim().substringBefore(' ')}", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("$weekText  |  $blockText", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.22f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.LocalFireDepartment, null, tint = Color(0xFFFFB74D), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "$streak day streak",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall
                )
                if (bodyWeightKg != null) {
                    Spacer(Modifier.width(14.dp))
                    Icon(Icons.Filled.MonitorWeight, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${formatKg(bodyWeightKg)} kg",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(fraction: Float, doneSets: Int, totalSets: Int, kind: DayKind) {
    val animated by animateFloatAsState(fraction, animationSpec = tween(400), label = "progress")
    val percent = (animated * 100).toInt()
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Today's progress", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "$percent%",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { animated },
                modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
            val caption = when (kind) {
                DayKind.DONE -> "Workout finished: $doneSets of $totalSets sets logged"
                DayKind.TRAINING -> "$doneSets of $totalSets sets logged"
                DayKind.REST -> "Rest day, nothing to log"
                DayKind.SKIPPED -> "Postponed to tomorrow"
            }
            Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusRow(icon: ImageVector, title: String, subtitle: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MuscleChip(label: String) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        style = MaterialTheme.typography.labelLarge
    )
}

@Composable
private fun RestTimerCard(onStart: (Int) -> Unit) {
    val context = LocalContext.current
    // The countdown lives in RestTimerService; this card only displays it.
    val timer by RestTimer.state.collectAsState()
    val running = timer != null
    val total = timer?.totalSeconds ?: 0
    var remaining by remember { mutableIntStateOf(0) }

    LaunchedEffect(timer) {
        val t = timer ?: return@LaunchedEffect
        while (true) {
            val left = ((t.endAtMillis - System.currentTimeMillis() + 999) / 1000).toInt().coerceAtLeast(0)
            remaining = left
            if (left == 0) break
            delay(250)
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Timer, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Rest timer", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (running) {
                    Text(
                        String.format(Locale.US, "%d:%02d", remaining / 60, remaining % 60),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (running) {
                LinearProgressIndicator(
                    progress = { if (total == 0) 0f else remaining.toFloat() / total },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = Ember,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                TextButton(onClick = { RestTimer.stop(context) }) { Text("Stop") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60 to "1:00", 90 to "1:30", 120 to "2:00", 180 to "3:00").forEach { (s, label) ->
                        OutlinedButton(
                            onClick = { onStart(s) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text(label) }
                    }
                }
            }
        }
    }
}


@Composable
private fun TargetMuscleMap(muscle: String?) {
    val active = MaterialTheme.colorScheme.primary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(Modifier.width(164.dp).height(126.dp)) {
            val secondary = Color(0xFFFFB45E)
            val base = Color(0xFF718096).copy(alpha = 0.58f)
            val outline = Color(0xFFB8C4D4).copy(alpha = 0.68f)
            val sx = size.width / 164f
            val sy = size.height / 126f
            fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
            fun rect(w: Float, h: Float) =
                androidx.compose.ui.geometry.Size(w * sx, h * sy)
            fun target(name: String) = muscle.equals(name, ignoreCase = true)
            fun fill(name: String, secondaryName: String? = null): Color =
                when {
                    target(name) -> active
                    secondaryName != null && target(secondaryName) -> secondary
                    else -> base
                }
            fun oval(name: String, x: Float, y: Float, w: Float, h: Float, color: Color = fill(name)) {
                drawOval(color, p(x, y), rect(w, h))
                drawOval(outline, p(x, y), rect(w, h), style = androidx.compose.ui.graphics.drawscope.Stroke(0.7f * sx))
            }
            fun limb(name: String, x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Color = fill(name)) {
                drawLine(color, p(x1, y1), p(x2, y2), width * sx, cap = StrokeCap.Round)
                drawLine(outline, p(x1, y1), p(x2, y2), 0.8f * sx, cap = StrokeCap.Round)
            }

            // FRONT: separate deltoids, pectorals, abdominal wall, quadriceps and calves.
            drawCircle(base, 6.2f * sx, p(40f, 10f))
            drawRoundRect(base, p(32f, 18f), rect(16f, 25f), CornerRadius(6f * sx))
            oval("Shoulders", 25f, 19f, 8f, 9f)
            oval("Shoulders", 47f, 19f, 8f, 9f)
            oval("Chest", 32f, 21f, 7.5f, 8f)
            oval("Chest", 40.5f, 21f, 7.5f, 8f)
            oval("Core", 34f, 30f, 5.5f, 11f)
            oval("Core", 40.5f, 30f, 5.5f, 11f)
            limb("Biceps", 27f, 25f, 22f, 42f, 5.5f)
            limb("Biceps", 53f, 25f, 58f, 42f, 5.5f)
            limb("Triceps", 28f, 25f, 23f, 42f, 2.8f)
            limb("Triceps", 52f, 25f, 57f, 42f, 2.8f)
            limb("Quads", 35f, 44f, 32f, 75f, 8f)
            limb("Quads", 45f, 44f, 48f, 75f, 8f)
            oval("Quads", 29f, 51f, 6f, 17f)
            oval("Quads", 45f, 51f, 6f, 17f)
            limb("Calves", 32f, 79f, 30f, 105f, 5.5f)
            limb("Calves", 48f, 79f, 50f, 105f, 5.5f)

            // BACK: lats, upper back, triceps, glutes, hamstrings and calves.
            drawCircle(base, 6.2f * sx, p(124f, 10f))
            drawRoundRect(base, p(116f, 18f), rect(16f, 25f), CornerRadius(6f * sx))
            oval("Back", 109f, 20f, 7f, 14f)
            oval("Back", 132f, 20f, 7f, 14f)
            oval("Back", 117f, 20f, 6.5f, 17f)
            oval("Back", 124.5f, 20f, 6.5f, 17f)
            limb("Triceps", 111f, 25f, 106f, 43f, 5.5f)
            limb("Triceps", 133f, 25f, 138f, 43f, 5.5f)
            oval("Glutes", 115f, 43f, 8f, 10f)
            oval("Glutes", 125f, 43f, 8f, 10f)
            limb("Hamstrings", 119f, 53f, 117f, 77f, 7.5f)
            limb("Hamstrings", 129f, 53f, 131f, 77f, 7.5f)
            oval("Hamstrings", 114f, 58f, 6f, 16f)
            oval("Hamstrings", 126f, 58f, 6f, 16f)
            limb("Calves", 117f, 81f, 115f, 105f, 5.5f)
            limb("Calves", 131f, 81f, 133f, 105f, 5.5f)

            // Neutral joints and feet keep the two silhouettes visually readable.
            listOf(30f to 108f, 50f to 108f, 115f to 108f, 133f to 108f).forEach { (x, y) ->
                drawCircle(outline, 2.2f * sx, p(x, y))
            }
            limb("none", 30f, 108f, 27f, 115f, 3f, base)
            limb("none", 50f, 108f, 53f, 115f, 3f, base)
            limb("none", 115f, 108f, 112f, 115f, 3f, base)
            limb("none", 133f, 108f, 136f, 115f, 3f, base)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("FRONT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("BACK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            muscle ?: "Full body",
            style = MaterialTheme.typography.labelMedium,
            color = active,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
@Composable
private fun ExerciseHeader(state: ExerciseState) {
    val ex = state.planned
    val allDone = state.doneCount == ex.sets
    val alternatives = remember(ex.name) {
        if (ex.log == LogKind.WEIGHTED || ex.log == LogKind.BODYWEIGHT) ExerciseInfo.alternativesOf(ex.name) else emptyList()
    }
    var menu by remember { mutableStateOf(false) }
    var showCues by remember { mutableStateOf(false) }
    val cues = remember(state.name) { ExerciseCues.forExercise(state.name) }

    Box(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Keep exercise details full-width. The illustration and actions sit below,
            // so narrow screens cannot squeeze the title into one character per line.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val icon = when (ex.log) {
                    LogKind.TIMED -> Icons.Filled.Timer
                    LogKind.CHECK -> Icons.Filled.DirectionsRun
                    else -> Icons.Filled.FitnessCenter
                }
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        state.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                    Text(
                        "${ex.sets} x ${ex.reps}" + if (ex.note.isNotEmpty()) "  |  ${ex.note}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                    state.last?.let {
                        Text(
                            "Last: ${formatKg(it.weightKg)} kg x ${it.reps}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.suggestion?.let {
                        Text(
                            "Try ${formatKg(it)} kg today",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (allDone || cues.isNotEmpty() || alternatives.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (allDone) {
                        Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    if (cues.isNotEmpty()) {
                        IconButton(onClick = { showCues = !showCues }) {
                            Icon(
                                Icons.Filled.Info,
                                contentDescription = "How to do it",
                                tint = if (showCues) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (alternatives.isNotEmpty()) {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap exercise")
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                (listOf(ex.name) + alternatives).filter { it != state.name }.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            state.swap(option)
                                            menu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            TargetMuscleMap(ExerciseInfo.muscleOf(state.name))

            if (showCues) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    cues.forEach {
                        Text("•  ${it}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetRow(index: Int, entry: SetEntry, log: LogKind, unit: String) {
    val done = entry.isDone
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            } else {
                Text("$index", style = MaterialTheme.typography.labelMedium)
            }
        }
        when (log) {
            LogKind.CHECK -> {
                Text("Interval $index", modifier = Modifier.weight(1f))
                Icon(
                    if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = "Mark interval done",
                    tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { entry.reps = if (done) "" else "1" }
                )
            }
            LogKind.WEIGHTED -> {
                NumberField(entry.weight, "kg", Modifier.weight(1f), KeyboardType.Decimal) { entry.weight = it }
                NumberField(entry.reps, "reps", Modifier.weight(1f), KeyboardType.Number) { entry.reps = it }
            }
            LogKind.BODYWEIGHT, LogKind.TIMED -> {
                NumberField(entry.reps, unit, Modifier.weight(1f), KeyboardType.Number) { entry.reps = it }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NumberField(value: String, label: String, modifier: Modifier, type: KeyboardType, onChange: (String) -> Unit) {
    // Lighter than OutlinedTextField: matters because a session screen has dozens of these.
    BasicTextField(
        value = value,
        onValueChange = { v -> if (v.length <= 6) onChange(v) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) { inner() }
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

private fun formatKg(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()