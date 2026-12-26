package com.koumba.heavan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val presets = listOf(
    "Indigo" to 0xFF5C6BF2L, "Rose" to 0xFFE8508AL, "Rouge" to 0xFFE5484DL, "Orange" to 0xFFF2994AL,
    "Vert" to 0xFF30A46CL, "Turquoise" to 0xFF14B8A6L, "Violet" to 0xFF8B5CF6L, "Graphite" to 0xFF6B7280L
)

@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                "Réglages", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.statusBarsPadding().padding(start = 20.dp, top = 16.dp, bottom = 12.dp)
            )
        }
        item { SectionTitle("Bibliothèque") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("${app.library.songs.size} titres dans Heavan.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { app.rescan() }, enabled = !app.library.scanning) {
                    Text(if (app.library.scanning) "Analyse en cours…" else "Actualiser la bibliothèque")
                }
                Text(
                    "Heavan lit les MP3 de ton téléphone. Copie-les dans le dossier Musique, puis actualise.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        item { SectionTitle("Couleur") }
        item {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                presets.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        row.forEach { (name, argb) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                                Box(
                                    Modifier.size(42.dp).clip(CircleShape).background(Color(argb))
                                        .then(if (app.accent == argb) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                        .clickable { app.changeAccent(argb) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (app.accent == argb) androidx.compose.material3.Icon(Icons.Default.Check, null, tint = Color.White)
                                }
                                Text(name, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }
        item { SectionTitle("Thème") }
        item {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("system" to "Auto", "light" to "Clair", "dark" to "Sombre").forEach { (k, label) ->
                    FilterChip(selected = app.theme == k, onClick = { app.changeTheme(k) }, label = { Text(label) })
                }
            }
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 8.dp)
    )
}
