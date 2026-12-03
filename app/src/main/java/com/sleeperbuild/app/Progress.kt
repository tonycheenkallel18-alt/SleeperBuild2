package com.sleeperbuild.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun LineChart(title: String, points: List<Pair<String, Double>>, unit: String) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    if (points.size < 2) {
        Text("Save at least two entries to see a chart.", style = MaterialTheme.typography.bodySmall)
        return
    }
    val color = MaterialTheme.colorScheme.primary
    val min = points.minOf { it.second }
    val max = points.maxOf { it.second }
    val range = if (max - min < 0.01) 1.0 else max - min
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val w = size.width
        val h = size.height
        val path = Path()
        points.forEachIndexed { i, p ->
            val x = w * i / (points.size - 1)
            val frac = ((p.second - min) / range).toFloat()
            val y = h - (frac * h * 0.8f + h * 0.1f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(color, 5.dp.toPx(), Offset(x, y))
        }
        drawPath(path, color, style = Stroke(width = 3.dp.toPx()))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(points.first().first, style = MaterialTheme.typography.bodySmall)
        Text(points.last().first, style = MaterialTheme.typography.bodySmall)
    }
    Text("Low ${fmt(min)} $unit · High ${fmt(max)} $unit · Latest ${fmt(points.last().second)} $unit",
        style = MaterialTheme.typography.bodySmall)
}

@Composable
fun ProgressScreen(data: AppData, modifier: Modifier) {
    val today = LocalDate.now().toString()
    val latest = data.measurements.lastOrNull()
    var weight by remember { mutableStateOf(latest?.weight?.let { fmt(it) } ?: "") }
    var waist by remember { mutableStateOf(latest?.waist?.let { fmt(it) } ?: "") }
    var status by remember { mutableStateOf("") }

    val since = LocalDate.now().minusDays(6).toString()
    val weekWorkouts = data.workouts.filter { it.date >= since }
    val weekFood = data.foods.filter { it.date >= since }
    val foodDays = weekFood.map { it.date }.distinct().size
    val volume = weekWorkouts.sumOf { w -> w.exercises.sumOf { it.volume() } }
    val weights = data.measurements.mapNotNull { m -> m.weight?.let { m.date to it } }
    val waists = data.measurements.mapNotNull { m -> m.waist?.let { m.date to it } }

    Column(modifier.fillMaxSize()) {
        ScreenColumn {
            Text("Progress", style = MaterialTheme.typography.headlineSmall)

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
                    Text("Workouts: ${weekWorkouts.size}")
                    if (volume > 0) Text("Weight lifted: ${fmt(volume)} kg (where weight, sets and reps were numbers)")
                    if (foodDays > 0) {
                        Text("Avg calories (${foodDays} logged days): ${weekFood.sumOf { it.calories } / foodDays} kcal")
                        Text("Avg protein: ${weekFood.sumOf { it.protein } / foodDays} g")
                    } else Text("No food logged in the last 7 days.")
                    if (weights.size >= 2) {
                        val change = weights.last().second - weights.first().second
                        Text("Weight change since first entry: ${if (change > 0) "+" else ""}${fmt(change)} kg")
                    }
                }
            }

            Text("Log measurements", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField(weight, { weight = it }, "Weight (kg)", Modifier.weight(1f))
                NumField(waist, { waist = it }, "Waist (in)", Modifier.weight(1f))
            }
            Button(onClick = {
                val wt = weight.toDoubleOrNull()
                val wa = waist.toDoubleOrNull()
                if (wt == null && wa == null) status = "Enter a weight or waist value."
                else { data.saveMeasurement(Measurement(today, wt, wa)); status = "Saved for $today." }
            }, modifier = Modifier.fillMaxWidth()) { Text("Save measurements") }
            if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary)
            Text("Tip: measure your waist at the same point, in similar conditions, every 2 weeks.", style = MaterialTheme.typography.bodySmall)

            LineChart("Weight", weights, "kg")
            LineChart("Waist", waists, "in")

            Text("History", style = MaterialTheme.typography.titleMedium)
            if (data.measurements.isEmpty()) Text("No measurements yet.")
            data.measurements.reversed().take(15).forEach { m ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${m.date} · ${m.weight?.let { fmt(it) + " kg" } ?: "–"} · ${m.waist?.let { fmt(it) + " in" } ?: "–"}",
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = { data.deleteMeasurement(m.date) }) { Text("✕") }
                }
            }
        }
    }
}
