package com.sleeperbuild.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate

class WorkoutForm {
    var editingId by mutableStateOf<Long?>(null)
    var editingDate by mutableStateOf("")
    var type by mutableStateOf(WORKOUT_TYPES[0])
    val exercises = mutableStateListOf(ExerciseRow())
    var details by mutableStateOf("")
    var cardio by mutableStateOf("")
    var stretching by mutableStateOf("")
    var effort by mutableStateOf("Moderate")
    var notes by mutableStateOf("")

    fun reset() {
        editingId = null; editingDate = ""
        exercises.clear(); exercises.add(ExerciseRow())
        details = ""; cardio = ""; stretching = ""; notes = ""; effort = "Moderate"
    }

    fun load(w: Workout) {
        editingId = w.id; editingDate = w.date; type = w.type
        exercises.clear(); exercises.addAll(w.exercises.ifEmpty { listOf(ExerciseRow()) })
        details = w.details; cardio = w.cardio; stretching = w.stretching
        effort = w.effort.ifBlank { "Moderate" }; notes = w.notes
    }

    fun copyExercises(w: Workout) {
        exercises.clear(); exercises.addAll(w.exercises.ifEmpty { listOf(ExerciseRow()) })
    }

    fun canSave(): Boolean =
        exercises.any { it.name.isNotBlank() } || details.isNotBlank() ||
            cardio.isNotBlank() || stretching.isNotBlank()
}

@Composable
fun TrainScreen(data: AppData, form: WorkoutForm, modifier: Modifier) {
    var sub by remember { mutableStateOf(0) }
    Column(modifier.fillMaxSize()) {
        SubTabs(
            sub,
            listOf(if (form.editingId != null) "Editing" else "Log workout", "History (${data.workouts.size})")
        ) { sub = it }
        if (sub == 0) LogWorkout(data, form) else HistoryList(data, onEdit = { form.load(it); sub = 0 })
    }
}

@Composable
fun LogWorkout(data: AppData, form: WorkoutForm) {
    var showPicker by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    fun addExercise(name: String) {
        val i = form.exercises.indexOfFirst { it.name.isBlank() }
        if (i >= 0) form.exercises[i] = form.exercises[i].copy(name = name) else form.exercises.add(ExerciseRow(name))
    }

    fun lastTime(name: String): ExerciseRow? {
        if (name.isBlank()) return null
        return data.workouts.asSequence()
            .filter { it.id != form.editingId }
            .mapNotNull { w -> w.exercises.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } }
            .firstOrNull()
    }

    ScreenColumn {
        Text(if (form.editingId != null) "Edit workout" else "Today's training", style = MaterialTheme.typography.headlineSmall)
        Dropdown("Workout type", WORKOUT_TYPES, form.type) { form.type = it }
        OutlinedButton(onClick = {
            val last = data.workouts.firstOrNull { it.type == form.type && it.id != form.editingId && it.exercises.isNotEmpty() }
            if (last != null) { form.copyExercises(last); status = "Copied exercises from ${last.date}." }
            else status = "No earlier '${form.type}' workout with exercises yet."
        }, modifier = Modifier.fillMaxWidth()) { Text("Copy my last ${form.type} workout") }

        Text("Exercises", style = MaterialTheme.typography.titleMedium)
        form.exercises.forEachIndexed { i, row ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = row.name, onValueChange = { form.exercises[i] = row.copy(name = it) },
                            label = { Text("Exercise") }, singleLine = true, modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            if (form.exercises.size > 1) form.exercises.removeAt(i) else form.exercises[i] = ExerciseRow()
                        }) { Text("✕") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField(row.weight, { form.exercises[i] = row.copy(weight = it) }, "Weight kg", Modifier.weight(1f))
                        NumField(row.sets, { form.exercises[i] = row.copy(sets = it) }, "Sets", Modifier.weight(1f), decimal = false)
                        OutlinedTextField(
                            value = row.reps, onValueChange = { form.exercises[i] = row.copy(reps = it) },
                            label = { Text("Reps") }, singleLine = true, modifier = Modifier.weight(1f)
                        )
                    }
                    lastTime(row.name)?.let {
                        Text("Last time: ${it.summary()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { form.exercises.add(ExerciseRow()) }, modifier = Modifier.weight(1f)) { Text("+ Exercise") }
            OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.weight(1f)) { Text("+ From library") }
        }

        OutlinedTextField(
            value = form.details, onValueChange = { form.details = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Extra exercise notes (optional)") }, minLines = 2
        )
        OutlinedTextField(value = form.cardio, onValueChange = { form.cardio = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Cardio") }, placeholder = { Text("e.g. Treadmill 10 min + walk 5 min") })
        OutlinedTextField(value = form.stretching, onValueChange = { form.stretching = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Stretching") }, placeholder = { Text("e.g. 4 stretches, 10 minutes") })
        Text("Effort level", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EFFORTS.forEach { FilterChip(selected = form.effort == it, onClick = { form.effort = it }, label = { Text(it) }) }
        }
        OutlinedTextField(value = form.notes, onValueChange = { form.notes = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("Notes / soreness / energy") })

        Button(onClick = {
            val isEdit = form.editingId != null
            val w = Workout(
                id = form.editingId ?: System.currentTimeMillis(),
                date = if (isEdit) form.editingDate else LocalDate.now().toString(),
                type = form.type,
                exercises = form.exercises.filter { it.name.isNotBlank() }.map { it.copy(name = it.name.trim()) },
                details = form.details.trim(), cardio = form.cardio.trim(), stretching = form.stretching.trim(),
                effort = form.effort, notes = form.notes.trim()
            )
            if (isEdit) data.updateWorkout(w) else data.addWorkout(w)
            form.reset()
            status = if (isEdit) "Workout updated." else "Workout saved on this device."
        }, modifier = Modifier.fillMaxWidth(), enabled = form.canSave()) {
            Text(if (form.editingId != null) "Update workout" else "Save workout")
        }
        if (form.editingId != null) {
            TextButton(onClick = { form.reset(); status = "Edit cancelled." }, modifier = Modifier.fillMaxWidth()) { Text("Cancel edit") }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary)
    }

    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("Add from library") },
            confirmButton = { TextButton(onClick = { showPicker = false }) { Text("Close") } },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    LIBRARY.forEach { ex ->
                        TextButton(onClick = { addExercise(ex.name); showPicker = false }, modifier = Modifier.fillMaxWidth()) {
                            Text("${ex.name} · ${ex.group}", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun HistoryList(data: AppData, onEdit: (Workout) -> Unit) {
    var toDelete by remember { mutableStateOf<Workout?>(null) }
    if (data.workouts.isEmpty()) {
        Text("No workouts saved yet. Saved sessions will appear here.", modifier = Modifier.padding(16.dp))
    } else {
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(data.workouts) { w ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${w.date} · ${w.type}", style = MaterialTheme.typography.titleMedium)
                        w.exercises.forEach { Text(it.summary()) }
                        if (w.details.isNotBlank()) Text(w.details)
                        if (w.cardio.isNotBlank()) Text("Cardio: ${w.cardio}")
                        if (w.stretching.isNotBlank()) Text("Stretching: ${w.stretching}")
                        Text("Effort: ${w.effort}", style = MaterialTheme.typography.bodySmall)
                        if (w.notes.isNotBlank()) Text("Notes: ${w.notes}", style = MaterialTheme.typography.bodySmall)
                        Row {
                            TextButton(onClick = { onEdit(w) }) { Text("Edit") }
                            TextButton(onClick = { toDelete = w }) { Text("Delete") }
                        }
                    }
                }
            }
        }
    }
    toDelete?.let { w ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete workout?") },
            text = { Text("${w.date} · ${w.type} will be removed from this device.") },
            confirmButton = { TextButton(onClick = { data.deleteWorkout(w.id); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
        )
    }
}
