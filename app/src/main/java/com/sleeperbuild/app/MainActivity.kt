package com.sleeperbuild.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = AppData(getSharedPreferences("sleeper_build_local", MODE_PRIVATE))
        val cloud = Cloud(this, data)
        setContent { SleeperBuildApp(data, cloud) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleeperBuildApp(data: AppData, cloud: Cloud) {
    var tab by remember { mutableStateOf(0) }
    val form = remember { WorkoutForm() }
    LaunchedEffect(Unit) { if (cloud.signedIn) cloud.sync() }
    LaunchedEffect(data.changeCounter) {
        if (cloud.signedIn && data.changeCounter > 0) {
            delay(5000)
            cloud.sync()
        }
    }
    val titles = listOf("Train", "Diet", "Progress", "Library", "Settings")
    val glyphs = listOf("🏋️", "🥗", "📈", "📚", "⚙️")

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF176B55),
            onPrimary = Color.White,
            secondaryContainer = Color(0xFFD7EFE6),
            onSecondaryContainer = Color(0xFF0B3D30),
            background = Color(0xFFF8FAF9),
            surface = Color(0xFFF8FAF9),
            surfaceContainerHighest = Color(0xFFE8EFEC)
        )
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Sleeper Build", style = MaterialTheme.typography.titleLarge) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            },
            bottomBar = {
                NavigationBar {
                    titles.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Text(glyphs[i]) }, label = { Text(t, maxLines = 1) }
                        )
                    }
                }
            }
        ) { padding ->
            val m = Modifier.padding(padding)
            when (tab) {
                0 -> TrainScreen(data, form, m)
                1 -> DietScreen(data, m)
                2 -> ProgressScreen(data, m)
                3 -> LibraryScreen(m)
                else -> SettingsScreen(data, cloud, m)
            }
        }
        cloud.conflictText?.let {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Which data should be kept?") },
                text = { Text("This phone and your cloud account both have changes. Keep the cloud version (replaces the data on this phone) or keep this phone's version (replaces the cloud copy). Tip: export a backup in Settings first if unsure.") },
                confirmButton = { TextButton(onClick = { cloud.resolveConflict(true) }) { Text("Use cloud") } },
                dismissButton = { TextButton(onClick = { cloud.resolveConflict(false) }) { Text("Use this phone") } }
            )
        }
    }
}
