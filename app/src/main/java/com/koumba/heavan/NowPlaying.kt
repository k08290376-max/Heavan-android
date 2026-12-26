package com.koumba.heavan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen() {
    val app = LocalApp.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = app.player
    val song = p.current
    var showQueue by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    var confirmDelete by remember { mutableStateOf(false) }

    // Dégradé à partir de la couleur moyenne de la pochette, comme sur iPhone
    val tint by produceState<Int?>(null, song?.id) {
        value = song?.let { s -> ArtCache.load(ctx, s)?.let { ArtCache.average(it) } }
    }
    val base = tint?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val top = Color(
        red = base.red * 0.55f, green = base.green * 0.55f, blue = base.blue * 0.55f, alpha = 1f
    )
    val white = Color.White
    val soft = Color.White.copy(alpha = 0.65f)

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, Color(0xFF0A0A0C))))
    ) {
        CompositionLocalProvider(LocalContentColor provides white) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { app.nowPlayingOpen = false }) {
                        Icon(Icons.Default.KeyboardArrowDown, "Fermer", modifier = Modifier.size(34.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    if (song != null) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "Supprimer") }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Artwork(song, Modifier.fillMaxWidth().aspectRatio(1f), 22.dp)
                Spacer(Modifier.height(26.dp))

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(song?.title ?: "Aucune lecture", fontSize = 25.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(song?.artist ?: "", fontSize = 19.sp, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (song != null) {
                        val fav = app.library.isFavorite(song.id)
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
                                .clickable { app.library.toggleFavorite(song.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favori",
                                tint = if (fav) MaterialTheme.colorScheme.primary else white
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                val dur = p.duration.coerceAtLeast(1L).toFloat()
                Slider(
                    value = if (dragging) dragValue else (p.position.toFloat() / dur).coerceIn(0f, 1f),
                    onValueChange = { dragging = true; dragValue = it },
                    onValueChangeFinished = { p.seek((dragValue * dur).toLong()); dragging = false },
                    colors = SliderDefaults.colors(
                        thumbColor = white, activeTrackColor = white,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    )
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Fmt.time(if (dragging) (dragValue * dur).toLong() else p.position), fontSize = 12.sp, color = soft)
                    Text(Fmt.time(p.duration), fontSize = 12.sp, color = soft)
                }

                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { p.previous() }, modifier = Modifier.size(72.dp)) {
                        Icon(Icons.Default.SkipPrevious, "Précédent", modifier = Modifier.size(48.dp))
                    }
                    IconButton(onClick = { p.toggle() }, modifier = Modifier.size(84.dp)) {
                        Icon(if (p.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Lecture", modifier = Modifier.size(64.dp))
                    }
                    IconButton(onClick = { p.next() }, modifier = Modifier.size(72.dp)) {
                        Icon(Icons.Default.SkipNext, "Suivant", modifier = Modifier.size(48.dp))
                    }
                }

                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { p.toggleShuffle() }) {
                        Icon(Icons.Default.Shuffle, "Aléatoire", tint = if (p.shuffle) MaterialTheme.colorScheme.primary else soft)
                    }
                    IconButton(onClick = { p.cycleRepeat() }) {
                        Icon(
                            if (p.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat, "Répéter",
                            tint = if (p.repeatMode == Player.REPEAT_MODE_OFF) soft else MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showQueue = true }) { Icon(Icons.Default.QueueMusic, "File d'attente", tint = soft) }
                }
            }
        }
    }

    if (showQueue) {
        ModalBottomSheet(onDismissRequest = { showQueue = false }) { QueueContent() }
    }
    if (confirmDelete && song != null) {
        DeleteDialog(listOf(song)) { confirmDelete = false }
    }
}

// MARK: - File d'attente modifiable : glisser pour retirer, flèches pour déplacer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueContent() {
    val app = LocalApp.current
    val p = app.player
    var editing by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (p.currentIndex - 2).coerceAtLeast(0))

    Column(Modifier.fillMaxWidth().heightIn(max = 620.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("File d'attente", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (editing && p.queue.isNotEmpty()) {
                TextButton(onClick = { confirmClear = true }) { Text("Vider", color = MaterialTheme.colorScheme.error) }
            }
            TextButton(onClick = { editing = !editing }) { Text(if (editing) "OK" else "Modifier") }
        }
        if (p.queue.isEmpty()) {
            Text("La file est vide.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f, fill = false)) {
            itemsIndexed(p.queue, key = { i, s -> "$i#${s.id}" }) { i, s ->
                val current = i == p.currentIndex
                val dismiss = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                    when (v) {
                        SwipeToDismissBoxValue.EndToStart -> { p.removeAt(i); true }
                        SwipeToDismissBoxValue.StartToEnd -> { if (!current) p.moveToPlayNext(i); false }
                        else -> false
                    }
                })
                SwipeToDismissBox(
                    state = dismiss,
                    backgroundContent = {
                        val dir = dismiss.dismissDirection
                        Box(
                            Modifier.fillMaxSize()
                                .background(if (dir == SwipeToDismissBoxValue.EndToStart) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 24.dp),
                            contentAlignment = if (dir == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Icon(
                                if (dir == SwipeToDismissBoxValue.EndToStart) Icons.Default.Delete else Icons.Default.PlaylistPlay,
                                null, tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable { p.jump(i) }
                            .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Artwork(s, Modifier.size(44.dp), 8.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                s.title, fontSize = 15.sp,
                                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(s.artist, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (editing) {
                            IconButton(onClick = { p.move(i, i - 1) }, enabled = i > 0) { Icon(Icons.Default.ArrowUpward, "Monter") }
                            IconButton(onClick = { p.move(i, i + 1) }, enabled = i < p.queue.size - 1) { Icon(Icons.Default.ArrowDownward, "Descendre") }
                            IconButton(onClick = { p.removeAt(i) }) { Icon(Icons.Default.Close, "Retirer") }
                        } else if (current) {
                            Icon(Icons.Default.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 12.dp))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Vider la file d'attente ?") },
            text = { Text("La lecture s'arrête.") },
            confirmButton = {
                TextButton(onClick = { p.clear(); confirmClear = false; app.nowPlayingOpen = false }) {
                    Text("Vider", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Annuler") } }
        )
    }
}
