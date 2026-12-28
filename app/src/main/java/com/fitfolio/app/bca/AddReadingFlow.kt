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
import java.time.LocalDate

private fun parseValue(text: String): Double? = text.replace(',', '.').toDoubleOrNull()

private fun isBad(field: BcaField, text: String): Boolean {
    if (text.isEmpty()) return false
    val v = parseValue(text)
    return v == null || v < field.min || v > field.max
}

@Composable
internal fun AddReadingFlow(
    store: BcaStore,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    val inputs = remember { mutableStateMapOf<BcaField, String>() }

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
            val dateOk = runCatching { LocalDate.parse(dateText) }.isSuccess
            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it },
                label = { Text("Report date (YYYY-MM-DD)") },
                singleLine = true,
                isError = !dateOk,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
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
