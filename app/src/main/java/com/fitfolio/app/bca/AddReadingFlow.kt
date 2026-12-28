package com.fitfolio.app.bca

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private fun parseValue(text: String): Double? = text.replace(',', '.').toDoubleOrNull()

private fun isBad(field: BcaField, text: String): Boolean {
    if (text.isEmpty()) return false
    val v = parseValue(text)
    return v == null || v < field.min || v > field.max
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddReadingFlow(
    store: BcaStore,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    val inputs = remember { mutableStateMapOf<BcaField, String>() }
    var pickDate by remember { mutableStateOf(false) }

    if (pickDate) {
        // The picker works in UTC midnight milliseconds.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(dateText).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        dateText = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "top") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                Text("Add body report", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        item(key = "note") {
            Text(
                "Enter the values from your InBody report. Muscle % is worked out from muscle mass and weight.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        item(key = "date") {
            OutlinedButton(
                onClick = { pickDate = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Icon(Icons.Filled.CalendarMonth, null)
                Text("  Report date: " + LocalDate.parse(dateText).format(DateTimeFormatter.ofPattern("d MMM yyyy")))
            }
        }
        items(formFields, key = { it.name }) { f ->
            val text = inputs[f] ?: ""
            val bad = isBad(f, text)
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 8) inputs[f] = it },
                label = { Text(f.label + if (f.unit.isNotEmpty()) " (${f.unit})" else "") },
                singleLine = true,
                isError = bad,
                supportingText = if (bad) {
                    { Text("Expected ${f.format(f.min)} to ${f.format(f.max)}") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item(key = "save") {
            val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
            val values = formFields.mapNotNull { f ->
                val v = parseValue(inputs[f] ?: "")
                if (v != null && !isBad(f, inputs[f] ?: "")) f to v else null
            }.toMap()
            val anyBad = formFields.any { isBad(it, inputs[it] ?: "") }
            Button(
                enabled = date != null && values.isNotEmpty() && !anyBad,
                onClick = {
                    store.save(BcaReading(date!!, withMusclePct(values)))
                    onSaved()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Save reading", fontWeight = FontWeight.SemiBold) }
        }
    }
}
