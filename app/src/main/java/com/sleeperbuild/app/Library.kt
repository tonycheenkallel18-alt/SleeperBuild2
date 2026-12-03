package com.sleeperbuild.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LibraryScreen(modifier: Modifier) {
    var group by remember { mutableStateOf("All") }
    var open by remember { mutableStateOf<String?>(null) }
    val groups = listOf("All") + LIBRARY.map { it.group }.distinct()
    Column(modifier.fillMaxSize()) {
        ScreenColumn {
            Text("Exercise library", style = MaterialTheme.typography.headlineSmall)
            Text("Tap an exercise for form cues. Start light, use controlled reps, and stop if something hurts.", style = MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.forEach { g -> FilterChip(selected = group == g, onClick = { group = g }, label = { Text(g) }) }
            }
            LIBRARY.filter { group == "All" || it.group == group }.forEach { ex ->
                Card(Modifier.fillMaxWidth().clickable { open = if (open == ex.name) null else ex.name }) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(ex.name, style = MaterialTheme.typography.titleMedium)
                        Text(ex.group, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        if (open == ex.name) Text(ex.how)
                    }
                }
            }
        }
    }
}
