package com.fitfolio.app.bca

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.fitfolio.app.ui.theme.Ember
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val INTERVAL_DAYS = 15L
private val lowerIsBetter = setOf(BcaField.PBF, BcaField.BODY_FAT_KG, BcaField.VISCERAL, BcaField.WHR)

@Composable
fun BodyScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember { BcaStore(context) }
    var readings by remember { mutableStateOf(store.readings()) }
    var adding by remember { mutableStateOf(false) }

    if (adding) {
        AddReadingFlow(
            store = store,
            onClose = { adding = false },
            onSaved = {
                readings = store.readings()
                adding = false
            },
            modifier = modifier
        )
        return
    }

    var chartField by remember { mutableStateOf(BcaField.WEIGHT) }
    var deleteTarget by remember { mutableStateOf<LocalDate?>(null) }
    val today = remember { LocalDate.now() }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "due") { DueCard(readings.lastOrNull()?.date, today) { adding = true } }

        if (readings.isNotEmpty()) {
            item(key = "latest") { LatestCard(readings) }
            item(key = "chips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(chartFields, key = { it.name }) { f ->
                        FilterChip(
                            selected = f == chartField,
                            onClick = { chartField = f },
                            label = { Text(f.label) }
                        )
                    }
                }
            }
            item(key = "chart") { ChartCard(chartField, readings) }
            item(key = "historyTitle") {
                Text("History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(readings.asReversed(), key = { it.date.toString() }) { r ->
                HistoryRow(r) { deleteTarget = r.date }
            }
        }
    }

    deleteTarget?.let { date ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete reading?") },
            text = { Text("The report from $date will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    store.delete(date)
                    readings = store.readings()
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun DueCard(lastDate: LocalDate?, today: LocalDate, onAdd: () -> Unit) {
    val (title, sub, urgent) = if (lastDate == null) {
        Triple("No body reports yet", "Upload your InBody report to start tracking.", false)
    } else {
        val due = lastDate.plusDays(INTERVAL_DAYS)
        val days = ChronoUnit.DAYS.between(today, due)
        when {
            days > 1 -> Triple("Next report in $days days", "Due on $due. Last one: $lastDate.", false)
            days == 1L -> Triple("Next report tomorrow", "Last one: $lastDate.", false)
            days == 0L -> Triple("Report due today", "Take your InBody test and upload it.", true)
            else -> Triple("Report overdue by ${-days} days", "Last one: $lastDate.", true)
        }
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (urgent) Ember.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onAdd, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add report")
            }
        }
    }
}

@Composable
private fun LatestCard(readings: List<BcaReading>) {
    val latest = readings.last()
    val prev = readings.getOrNull(readings.size - 2)
    val keys = listOf(BcaField.WEIGHT, BcaField.PBF, BcaField.MUSCLE_PCT, BcaField.SMM)
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Latest: ${latest.date}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.forEach { f ->
                    val v = latest.values[f]
                    Column(Modifier.weight(1f)) {
                        Text(f.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (v == null) "-" else f.format(v) + if (f.unit.isNotEmpty()) " ${f.unit}" else "",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val pv = prev?.values?.get(f)
                        if (v != null && pv != null) {
                            val d = v - pv
                            val good = if (f in lowerIsBetter) d < 0 else d > 0
                            val color = when {
                                d == 0.0 -> MaterialTheme.colorScheme.onSurfaceVariant
                                good -> MaterialTheme.colorScheme.primary
                                else -> Ember
                            }
                            Text(
                                (if (d > 0) "+" else "") + f.format(d),
                                style = MaterialTheme.typography.labelSmall,
                                color = color
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartCard(field: BcaField, readings: List<BcaReading>) {
    val points = remember(field, readings) {
        readings.mapNotNull { r -> r.values[field]?.let { r.date to it } }
    }
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.surfaceVariant
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                field.label + if (field.unit.isNotEmpty()) " (${field.unit})" else "",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (points.size < 2) {
                Text(
                    if (points.isEmpty()) "No values for this yet." else "Add one more report to see a trend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                points.firstOrNull()?.let { Text(field.format(it.second), style = MaterialTheme.typography.headlineSmall) }
            } else {
                val lo = points.minOf { it.second }
                val hi = points.maxOf { it.second }
                val pad = (hi - lo).takeIf { it > 0 }?.times(0.15) ?: 1.0
                val yMin = lo - pad
                val yMax = hi + pad
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("High ${field.format(hi)}", style = MaterialTheme.typography.labelSmall)
                    Text("Low ${field.format(lo)}", style = MaterialTheme.typography.labelSmall)
                }
                Canvas(Modifier.fillMaxWidth().height(160.dp)) {
                    val w = size.width
                    val h = size.height
                    for (i in 0..3) {
                        val y = h * i / 3f
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                    }
                    val t0 = points.first().first.toEpochDay().toFloat()
                    val span = (points.last().first.toEpochDay() - points.first().first.toEpochDay()).coerceAtLeast(1).toFloat()
                    fun pos(d: LocalDate, v: Double): Offset {
                        val x = (d.toEpochDay() - t0) / span * (w - 16f) + 8f
                        val y = (h - ((v - yMin) / (yMax - yMin) * h)).toFloat()
                        return Offset(x, y)
                    }
                    val path = Path()
                    val fill = Path()
                    points.forEachIndexed { i, (d, v) ->
                        val p = pos(d, v)
                        if (i == 0) {
                            path.moveTo(p.x, p.y)
                            fill.moveTo(p.x, h)
                            fill.lineTo(p.x, p.y)
                        } else {
                            path.lineTo(p.x, p.y)
                            fill.lineTo(p.x, p.y)
                        }
                    }
                    fill.lineTo(pos(points.last().first, points.last().second).x, h)
                    fill.close()
                    drawPath(fill, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.3f), Color.Transparent)))
                    drawPath(path, lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
                    points.forEach { (d, v) -> drawCircle(lineColor, 8f, pos(d, v)) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(points.first().first.toString(), style = MaterialTheme.typography.labelSmall)
                    Text(points.last().first.toString(), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(r: BcaReading, onDelete: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.date.toString(), fontWeight = FontWeight.SemiBold)
                val bits = listOf(BcaField.WEIGHT, BcaField.PBF, BcaField.MUSCLE_PCT).mapNotNull { f ->
                    r.values[f]?.let { "${f.label}: ${f.format(it)}${f.unit}" }
                }
                Text(
                    bits.joinToString("  |  ").ifEmpty { "${r.values.size} values" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete reading") }
        }
    }
}
