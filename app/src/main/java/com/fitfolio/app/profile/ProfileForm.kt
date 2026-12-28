package com.fitfolio.app.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * First-launch setup when [initial] is null, otherwise the editor in Settings.
 * [onCancel] is null during first launch, because the app needs a profile to continue.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileForm(
    initial: Profile?,
    onSave: (Profile) -> Unit,
    onCancel: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var age by remember { mutableStateOf(initial?.age?.toString() ?: "") }
    var height by remember { mutableStateOf(initial?.heightCm?.let { trim(it) } ?: "") }
    var days by remember { mutableIntStateOf(initial?.plan?.daysPerWeek ?: 4) }
    var goal by remember { mutableStateOf(initial?.plan?.goal ?: Goal.ATHLETIC) }
    var exp by remember { mutableStateOf(initial?.plan?.experience ?: Experience.INTERMEDIATE) }
    var weak by remember { mutableStateOf(initial?.plan?.weakArea ?: WeakArea.NONE) }

    val ageNum = age.toIntOrNull()
    val heightNum = height.replace(',', '.').toDoubleOrNull()
    val ageBad = age.isNotEmpty() && (ageNum == null || ageNum !in 12..100)
    val heightBad = height.isNotEmpty() && (heightNum == null || heightNum !in 100.0..230.0)
    val canSave = name.isNotBlank() && !ageBad && !heightBad

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            if (onCancel != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCancel) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                    Text("Profile and plan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 24.dp)) {
                    Box(
                        Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.FitnessCenter, null, tint = MaterialTheme.colorScheme.primary) }
                    Text("Welcome to Fitfolio", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "A few questions to build your year plan. You can change these later in Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 30) name = it },
                label = { Text("Your name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = age,
                    onValueChange = { if (it.length <= 3) age = it },
                    label = { Text("Age (optional)") },
                    singleLine = true,
                    isError = ageBad,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = height,
                    onValueChange = { if (it.length <= 5) height = it },
                    label = { Text("Height cm (optional)") },
                    singleLine = true,
                    isError = heightBad,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Section("Training days per week") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (3..6).forEach { d -> FilterChip(selected = days == d, onClick = { days = d }, label = { Text("$d days") }) }
                }
                Text(
                    when (days) {
                        3 -> "Full body, three times a week."
                        4 -> "Upper and lower body, twice each."
                        5 -> "Upper and lower twice each, plus one mixed day."
                        else -> "Strength, muscle, endurance and conditioning days."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Section("Goal") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Goal.entries.forEach { g -> FilterChip(selected = goal == g, onClick = { goal = g }, label = { Text(g.label) }) }
                }
                Text(goal.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Section("Experience") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Experience.entries.forEach { e -> FilterChip(selected = exp == e, onClick = { exp = e }, label = { Text(e.label) }) }
                }
            }
        }
        item {
            Section("Weak area to focus on") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeakArea.entries.forEach { w -> FilterChip(selected = weak == w, onClick = { weak = w }, label = { Text(w.label) }) }
                }
                Text(
                    "Adds one set to these exercises for the first 5 weeks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (initial != null && initial.plan.daysPerWeek != days) {
            item {
                Text(
                    "Changing days per week starts the new split from your next session. Logged workouts are kept.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        item {
            Button(
                enabled = canSave,
                onClick = {
                    onSave(Profile(name.trim(), ageNum, heightNum, PlanConfig(days, goal, exp, weak)))
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text(if (initial == null) "Build my plan" else "Save", fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        content()
    }
}

private fun trim(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
