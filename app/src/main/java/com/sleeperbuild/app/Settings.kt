package com.sleeperbuild.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun SettingsScreen(data: AppData, cloud: Cloud, modifier: Modifier) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(Reminder.isEnabled(context)) }
    var hour by remember { mutableStateOf(Reminder.hour(context)) }
    var minute by remember { mutableStateOf(Reminder.minute(context)) }
    var msg by remember { mutableStateOf("") }
    var pendingImport by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { Reminder.enable(context, hour, minute); enabled = true; msg = "Daily reminder is on." }
        else { enabled = false; msg = "Notifications are blocked. Allow them in system settings to get reminders." }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            msg = try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(data.exportJson().toByteArray()) }
                "Backup saved."
            } catch (e: Exception) { "Backup failed: ${e.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (text != null) pendingImport = text else msg = "Could not read that file."
            } catch (e: Exception) { msg = "Import failed: ${e.message}" }
        }
    }

    Column(modifier.fillMaxSize()) {
        ScreenColumn {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)

            AccountSection(cloud)
            HorizontalDivider()

            Text("Daily reminder", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Remind me to log workout and meals")
                Switch(checked = enabled, onCheckedChange = { on ->
                    if (on) {
                        if (Build.VERSION.SDK_INT >= 33 &&
                            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else { Reminder.enable(context, hour, minute); enabled = true; msg = "Daily reminder is on." }
                    } else { Reminder.disable(context); enabled = false; msg = "Reminder is off." }
                })
            }
            OutlinedButton(onClick = {
                TimePickerDialog(context, { _, h, m ->
                    hour = h; minute = m
                    if (enabled) Reminder.enable(context, h, m)
                }, hour, minute, DateFormat.is24HourFormat(context)).show()
            }) { Text("Reminder time: " + String.format("%02d:%02d", hour, minute)) }

            HorizontalDivider()
            Text("Backup", style = MaterialTheme.typography.titleMedium)
            Text("Your data lives only on this phone. Export a backup file before changing phones or reinstalling.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = { exportLauncher.launch("sleeper-build-backup-${LocalDate.now()}.json") }, modifier = Modifier.fillMaxWidth()) { Text("Export backup") }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Restore from backup") }

            if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.primary)

            HorizontalDivider()
            Text("About", style = MaterialTheme.typography.titleMedium)
            Text("Sleeper Build 1.1.0 · ${data.workouts.size} workouts · ${data.foods.size} food entries · ${data.measurements.size} measurements", style = MaterialTheme.typography.bodySmall)
            Text("Works fully offline. Cloud sync is optional and only used if you sign in. No ads or analytics. This app is a personal tracker, not medical or nutrition advice.", style = MaterialTheme.typography.bodySmall)
        }
    }

    pendingImport?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Replace all data?") },
            text = { Text("Restoring replaces the workouts, meals, groceries and measurements currently on this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    msg = if (data.importJson(text)) "Backup restored." else "That file isn't a Sleeper Build backup."
                    pendingImport = null
                }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AccountSection(cloud: Cloud) {
    var em by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    Text("Cloud account", style = MaterialTheme.typography.titleMedium)
    if (!CloudConfig.enabled) {
        Text("Cloud sync isn't set up in this build. The app works fully offline.", style = MaterialTheme.typography.bodySmall)
        return
    }
    if (cloud.email != null) {
        Text("Signed in as ${cloud.email}")
        if (cloud.lastSynced.isNotBlank()) Text("Last sync: ${cloud.lastSynced}", style = MaterialTheme.typography.bodySmall)
        Text("Changes sync automatically a few seconds after you save them.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { cloud.sync() }, enabled = !cloud.busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (cloud.busy) "Working…" else "Sync now")
        }
        OutlinedButton(onClick = { cloud.signOut() }, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
        TextButton(onClick = { confirmDelete = true }) { Text("Delete my cloud account") }
    } else {
        Text("Sign in to back up your data and use it on more than one phone.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = em, onValueChange = { em = it }, label = { Text("Email") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pw, onValueChange = { pw = it }, label = { Text("Password (min. 6 characters)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { cloud.signIn(em, pw) }, enabled = !cloud.busy && em.isNotBlank() && pw.length >= 6, modifier = Modifier.weight(1f)) { Text("Sign in") }
            OutlinedButton(onClick = { cloud.signUp(em, pw) }, enabled = !cloud.busy && em.isNotBlank() && pw.length >= 6, modifier = Modifier.weight(1f)) { Text("Create account") }
        }
        TextButton(onClick = { cloud.resetPassword(em) }, enabled = !cloud.busy && em.isNotBlank()) { Text("Forgot password?") }
    }
    if (cloud.message.isNotBlank()) Text(cloud.message, color = MaterialTheme.colorScheme.primary)

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete cloud account?") },
            text = { Text("This permanently deletes your account and the copy stored in the cloud. Data on this phone is kept.") },
            confirmButton = { TextButton(onClick = { cloud.deleteAccount(); confirmDelete = false }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}
