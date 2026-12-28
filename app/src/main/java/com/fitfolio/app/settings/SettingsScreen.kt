package com.fitfolio.app.settings

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitfolio.app.profile.ProfileForm
import com.fitfolio.app.profile.ProfileStore
import com.fitfolio.app.profile.WeakArea
import com.fitfolio.app.reminders.Reminders
import com.fitfolio.app.ui.theme.Ember
import java.time.LocalDate
import java.util.Locale

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }
    var enabled by remember { mutableStateOf(settings.remindersEnabled) }
    var hour by remember { mutableStateOf(settings.reminderHour) }
    var minute by remember { mutableStateOf(settings.reminderMinute) }
    var message by remember { mutableStateOf<String?>(null) }
    val profileStore = remember { ProfileStore(context) }
    var profile by remember { mutableStateOf(profileStore.load()) }
    var editingProfile by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }

    fun enable() {
        settings.remindersEnabled = true
        enabled = true
        Reminders.schedule(context)
    }

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) enable() else message = "Notifications are blocked. Allow them in the phone's app settings to get reminders."
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            message = runCatching { Backup.export(context, uri) }
                .fold({ "Backup saved." }, { "Backup failed: ${it.message}" })
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val result = runCatching { Backup.import(context, uri) }
            if (result.isSuccess) {
                Reminders.schedule(context)
                (context as? Activity)?.recreate()
            } else {
                message = "Restore failed: ${result.exceptionOrNull()?.message}"
            }
        }
    }

    if (editingProfile) {
        ProfileForm(
            initial = profile,
            onSave = {
                profileStore.save(it)
                profile = it
                editingProfile = false
                message = "Profile saved. Your plan is updated."
            },
            onCancel = { editingProfile = false },
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        item {
            val p = profile
            SettingsCard(
                "Profile and plan",
                if (p == null) "Not set up yet." else
                    "${p.name}  |  ${p.plan.daysPerWeek} days a week  |  ${p.plan.goal.label}  |  ${p.plan.experience.label}" +
                        if (p.plan.weakArea != WeakArea.NONE) "  |  Focus: ${p.plan.weakArea.label}" else ""
            ) {
                OutlinedButton(onClick = { editingProfile = true }, shape = RoundedCornerShape(12.dp)) { Text("Edit") }
            }
        }
        item {
            SettingsCard("Reminders", "A daily notification if you haven't trained, and when your 15-day body report is due.") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Daily reminder", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = enabled, onCheckedChange = { on ->
                        if (!on) {
                            settings.remindersEnabled = false
                            enabled = false
                            Reminders.schedule(context)
                        } else if (Reminders.canNotify(context)) {
                            enable()
                        } else {
                            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Time", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(context, { _, h, m ->
                                settings.reminderHour = h
                                settings.reminderMinute = m
                                hour = h
                                minute = m
                                Reminders.schedule(context)
                            }, hour, minute, true).show()
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(String.format(Locale.US, "%02d:%02d", hour, minute)) }
                }
            }
        }
        item {
            SettingsCard("Backup", "Save your workouts, body reports and settings to a file, or restore them on a new phone.") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { export.launch("fitfolio-backup-${LocalDate.now()}.json") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Save backup") }
                    OutlinedButton(
                        onClick = { confirmRestore = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Restore") }
                }
                Text(
                    "Restoring replaces the data currently on this phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Ember
                )
            }
        }
        item {
            SettingsCard("Watch data", "Garmin Connect writes to Health Connect after each sync. The Workout tab shows today's data once you allow access there.") {}
        }
        message?.let { m ->
            item { Text(m, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Replace this phone's data?") },
            text = {
                Text("Restoring a backup replaces your current workouts, body reports, profile and settings. Export a backup first if you may need the current data.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    import.launch(arrayOf("application/json", "text/plain", "*/*"))
                }) { Text("Choose backup") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}
