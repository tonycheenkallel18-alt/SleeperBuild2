package com.sleeperbuild.app

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun DietScreen(data: AppData, modifier: Modifier) {
    var sub by remember { mutableStateOf(0) }
    Column(modifier.fillMaxSize()) {
        SubTabs(sub, listOf("Today", "Meal plan", "Groceries")) { sub = it }
        when (sub) {
            0 -> NutritionToday(data)
            1 -> MealPlan(data)
            else -> Groceries(data)
        }
    }
}

@Composable
fun GoalBar(label: String, value: Int, goal: Int, unit: String) {
    val progress = if (goal <= 0) 0f else (value / goal.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$label: $value / $goal $unit", style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun NutritionToday(data: AppData) {
    val today = LocalDate.now().toString()
    val dayAbbr = DAYS[LocalDate.now().dayOfWeek.value - 1]
    val entries = data.foods.filter { it.date == today }
    val cal = entries.sumOf { it.calories }
    val pro = entries.sumOf { it.protein }
    var meal by remember { mutableStateOf("Breakfast") }
    var name by remember { mutableStateOf("") }
    var calText by remember { mutableStateOf("") }
    var proText by remember { mutableStateOf("") }
    var showGoals by remember { mutableStateOf(false) }
    val recents = data.foods.distinctBy { it.name.lowercase() }.take(6)

    ScreenColumn {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Today · $today", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { showGoals = true }) { Text("Edit goals") }
        }
        GoalBar("Calories", cal, data.calorieGoal, "kcal")
        GoalBar("Protein", pro, data.proteinGoal, "g")
        HorizontalDivider()

        Text("Add food", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MEAL_SLOTS.forEach { FilterChip(selected = meal == it, onClick = { meal = it }, label = { Text(it) }) }
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Food / meal") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField(calText, { calText = it }, "Calories", Modifier.weight(1f), decimal = false)
            NumField(proText, { proText = it }, "Protein g", Modifier.weight(1f), decimal = false)
        }
        TextButton(onClick = { data.plan["$dayAbbr|$meal"]?.let { name = it } }) { Text("Fill with today's planned $meal") }
        if (recents.isNotEmpty()) {
            Text("Recent foods (tap to reuse)", style = MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recents.forEach { f ->
                    AssistChip(onClick = { name = f.name; calText = f.calories.toString(); proText = f.protein.toString(); meal = f.meal },
                        label = { Text(f.name, maxLines = 1) })
                }
            }
        }
        Button(onClick = {
            data.addFood(FoodEntry(System.currentTimeMillis(), today, meal, name.trim(),
                calText.toDoubleOrNull()?.toInt() ?: 0, proText.toDoubleOrNull()?.toInt() ?: 0))
            name = ""; calText = ""; proText = ""
        }, modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank()) { Text("Add to $meal") }
        HorizontalDivider()

        if (entries.isEmpty()) Text("Nothing logged today yet.")
        MEAL_SLOTS.forEach { slot ->
            val items = entries.filter { it.meal == slot }
            if (items.isNotEmpty()) {
                Text("$slot · ${items.sumOf { it.calories }} kcal", style = MaterialTheme.typography.titleSmall)
                items.forEach { f ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name)
                            Text("${f.calories} kcal · ${f.protein} g protein", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { data.deleteFood(f.id) }) { Text("✕") }
                    }
                }
            }
        }
        Text("Calorie and protein goals are general defaults, not medical advice. Adjust them to suit you, or ask a dietitian or doctor.",
            style = MaterialTheme.typography.bodySmall)
    }

    if (showGoals) {
        var c by remember { mutableStateOf(data.calorieGoal.toString()) }
        var p by remember { mutableStateOf(data.proteinGoal.toString()) }
        AlertDialog(
            onDismissRequest = { showGoals = false },
            title = { Text("Daily goals") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField(c, { c = it }, "Calories (kcal)", Modifier.fillMaxWidth(), decimal = false)
                    NumField(p, { p = it }, "Protein (g)", Modifier.fillMaxWidth(), decimal = false)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    data.setGoals(c.toIntOrNull() ?: data.calorieGoal, p.toIntOrNull() ?: data.proteinGoal)
                    showGoals = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showGoals = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun MealPlan(data: AppData) {
    var day by remember { mutableStateOf(DAYS[LocalDate.now().dayOfWeek.value - 1]) }
    var confirmReset by remember { mutableStateOf(false) }
    ScreenColumn {
        Text("Weekly meal plan", style = MaterialTheme.typography.headlineSmall)
        Text("Edit any meal; changes save automatically. The starting meals are generic examples — change them to fit your needs.",
            style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DAYS.forEach { d -> FilterChip(selected = day == d, onClick = { day = d }, label = { Text(d) }) }
        }
        MEAL_SLOTS.forEach { slot ->
            OutlinedTextField(
                value = data.plan["$day|$slot"] ?: "",
                onValueChange = { data.setPlan("$day|$slot", it) },
                label = { Text(slot) }, modifier = Modifier.fillMaxWidth()
            )
        }
        OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) { Text("Reset to suggested plan") }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset meal plan?") },
            text = { Text("Your edits to the weekly plan will be replaced with the suggested plan.") },
            confirmButton = { TextButton(onClick = { data.resetPlan(); confirmReset = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun Groceries(data: AppData) {
    val context = LocalContext.current
    var item by remember { mutableStateOf("") }
    ScreenColumn {
        Text("Grocery list", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = item, onValueChange = { item = it }, label = { Text("Add item") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { data.addGrocery(item.trim()); item = "" }, enabled = item.isNotBlank()) { Text("Add") }
        }
        data.groceries.forEach { g ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = g.checked, onCheckedChange = { data.toggleGrocery(g.id) })
                Text(g.name, modifier = Modifier.weight(1f))
                TextButton(onClick = { data.deleteGrocery(g.id) }) { Text("✕") }
            }
        }
        if (data.groceries.isEmpty()) Text("Your list is empty.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { data.clearChecked() }, modifier = Modifier.weight(1f)) { Text("Clear checked") }
            OutlinedButton(onClick = {
                val text = data.groceries.filter { !it.checked }.joinToString("\n") { "• ${it.name}" }
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "Grocery list\n$text") }
                context.startActivity(Intent.createChooser(send, "Share grocery list"))
            }, modifier = Modifier.weight(1f), enabled = data.groceries.any { !it.checked }) { Text("Share list") }
        }
    }
}
