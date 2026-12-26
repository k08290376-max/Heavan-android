package com.koumba.heavan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun songCount(n: Int) = "$n titre${if (n > 1) "s" else ""}"

// MARK: - Aiguillage

@Composable
fun ScreenHost() {
    val app = LocalApp.current
    when (val s = app.nav.top) {
        Screen.Home -> HomeScreen()
        Screen.Songs -> SongsScreen()
        Screen.Artists -> GroupListScreen(artists = true)
        Screen.Genres -> GroupListScreen(artists = false)
        Screen.Albums -> AlbumsScreen()
        Screen.Playlists -> PlaylistsScreen()
        Screen.Recent -> RecentScreen()
        is Screen.Artist -> app.library.artists.firstOrNull { it.id == s.id }?.let { ArtistScreen(it) } ?: MissingScreen()
        is Screen.Album -> app.library.albums.firstOrNull { it.id == s.id }?.let { GroupDetailScreen(it, true) } ?: MissingScreen()
        is Screen.Genre -> app.library.genres.firstOrNull { it.id == s.id }?.let { GroupDetailScreen(it, false) } ?: MissingScreen()
        is Screen.PlaylistPage -> PlaylistDetailScreen(s.id)
    }
}

@Composable
private fun MissingScreen() {
    val app = LocalApp.current
    Column(Modifier.fillMaxSize()) {
        PageBar("", onBack = { app.nav.pop() })
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Introuvable", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// MARK: - Accueil

@Composable
fun HomeScreen() {
    val app = LocalApp.current
    val lib = app.library

    @Composable
    fun Line(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, target: Screen) {
        Row(
            Modifier.fillMaxWidth().clickable { app.nav.push(target) }.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(18.dp))
            Text(label, fontSize = 22.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider(Modifier.padding(start = 66.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                "Bibliothèque", fontSize = 38.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.statusBarsPadding().padding(start = 20.dp, top = 16.dp, bottom = 12.dp)
            )
        }
        if (lib.songs.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (lib.scanning) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Lecture de ta bibliothèque…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Icon(Icons.Default.LibraryMusic, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text("Aucune musique", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Heavan lit les MP3 qui sont sur ton téléphone. Copie-les dans le dossier Musique, puis actualise.",
                            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { app.rescan() }) { Text("Actualiser") }
                    }
                }
            }
        } else {
            item { Line(Icons.Default.Favorite, "Favoris", Screen.PlaylistPage("fav")) }
            item { Line(Icons.Default.QueueMusic, "Playlists", Screen.Playlists) }
            item { Line(Icons.Default.Person, "Artistes", Screen.Artists) }
            item { Line(Icons.Default.Album, "Albums", Screen.Albums) }
            item { Line(Icons.Default.Category, "Genres", Screen.Genres) }
            item { Line(Icons.Default.MusicNote, "Titres", Screen.Songs) }
            item { Line(Icons.Default.Schedule, "Récemment ajoutés", Screen.Recent) }

            item {
                Text(
                    "Récents", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(start = 20.dp, top = 26.dp, bottom = 10.dp)
                )
            }
            items(lib.recentAlbums.chunked(2)) { pair ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    pair.forEach { a -> AlbumTile(a, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        item { ChromeSpacer() }
    }
}

@Composable
fun AlbumTile(a: SongGroup, modifier: Modifier = Modifier, subtitle: String? = null) {
    val app = LocalApp.current
    Column(modifier.clickable { app.nav.push(Screen.Album(a.id)) }) {
        Artwork(a.songs.firstOrNull(), Modifier.fillMaxWidth().aspectRatio(1f), 18.dp)
        Spacer(Modifier.height(6.dp))
        Text(a.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            subtitle ?: (if (a.artistName.isEmpty()) "Artiste inconnu" else a.artistName) + (a.year?.let { " · $it" } ?: ""),
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

// MARK: - Titres

@Composable
fun SongsScreen() {
    val app = LocalApp.current
    val lib = app.library
    var sort by remember { mutableStateOf(SongSort.TITLE) }
    var asc by remember { mutableStateOf(true) }
    val searching = app.searchActive
    var query by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    DisposableEffect(Unit) { onDispose { app.searchActive = false } }
    LaunchedEffect(searching) { if (searching) { try { focus.requestFocus() } catch (e: Exception) {} } else query = "" }

    val list = remember(lib.songs, sort, asc, query) {
        val q = query.sortKey()
        val base = if (q.isEmpty()) lib.songs else lib.songs.filter {
            it.title.sortKey().contains(q) || it.artist.sortKey().contains(q) || it.album.sortKey().contains(q)
        }
        sortSongs(base, sort, asc)
    }

    Column(Modifier.fillMaxSize()) {
        PageBar("Titres", onBack = { app.nav.pop() }) {
            IconButton(onClick = { app.searchActive = !app.searchActive }) {
                Icon(Icons.Default.Search, "Rechercher")
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.SwapVert, "Trier") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    SongSort.values().forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.label + if (s == sort) (if (asc) "  ↑" else "  ↓") else "") },
                            onClick = {
                                if (s == sort) asc = !asc else { sort = s; asc = (s != SongSort.DATE) }
                                menu = false
                            }
                        )
                    }
                }
            }
        }
        if (searching) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Rechercher un titre, un artiste…") },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .focusRequester(focus)
            )
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                songCount(list.size) + " · " + sort.label + if (asc) " ↑" else " ↓",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)
            )
            RoundButton(Icons.Default.Shuffle, "Aléatoire") { app.player.playShuffled(list) }
            Spacer(Modifier.width(10.dp))
            RoundButton(Icons.Default.PlayArrow, "Lecture") { app.player.play(list) }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(list, key = { it.id }) { s -> SongRow(s, list) }
            item { ChromeSpacer() }
        }
    }
}

// MARK: - Récemment ajoutés

@Composable
fun RecentScreen() {
    val app = LocalApp.current
    val list = remember(app.library.songs) { sortSongs(app.library.songs, SongSort.DATE, false).take(100) }
    Column(Modifier.fillMaxSize()) {
        PageBar("Récemment ajoutés", onBack = { app.nav.pop() })
        LazyColumn(Modifier.fillMaxSize()) {
            items(list, key = { it.id }) { s -> SongRow(s, list) }
            item { ChromeSpacer() }
        }
    }
}

// MARK: - Artistes / genres

@Composable
fun GroupListScreen(artists: Boolean) {
    val app = LocalApp.current
    var byCount by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val base = if (artists) app.library.artists else app.library.genres
    val groups = if (byCount) base.sortedByDescending { it.songs.size } else base

    Column(Modifier.fillMaxSize()) {
        PageBar(if (artists) "Artistes" else "Genres", onBack = { app.nav.pop() }) {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.SwapVert, "Trier") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Par nom" + if (!byCount) "  ✓" else "") }, onClick = { byCount = false; menu = false })
                    DropdownMenuItem(text = { Text("Par nombre de titres" + if (byCount) "  ✓" else "") }, onClick = { byCount = true; menu = false })
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(groups, key = { it.id }) { g ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { app.nav.push(if (artists) Screen.Artist(g.id) else Screen.Genre(g.id)) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (artists) {
                        Artwork(g.songs.firstOrNull(), Modifier.size(48.dp), 24.dp)
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(g.name, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(songCount(g.songs.size), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { ChromeSpacer() }
        }
    }
}

// MARK: - Albums

@Composable
fun AlbumsScreen() {
    val app = LocalApp.current
    var sort by remember { mutableStateOf("name") }
    var menu by remember { mutableStateOf(false) }
    val albums = when (sort) {
        "artist" -> app.library.albums.sortedBy { it.artistName.sortKey() }
        "year" -> app.library.albums.sortedWith(compareByDescending<SongGroup> { it.year ?: 0 }.thenBy { it.name.sortKey() })
        else -> app.library.albums
    }
    Column(Modifier.fillMaxSize()) {
        PageBar("Albums", onBack = { app.nav.pop() }) {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.SwapVert, "Trier") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf("name" to "Nom", "artist" to "Artiste", "year" to "Date de sortie").forEach { (k, label) ->
                        DropdownMenuItem(text = { Text(label + if (sort == k) "  ✓" else "") }, onClick = { sort = k; menu = false })
                    }
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(albums.chunked(2)) { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    pair.forEach { a -> AlbumTile(a, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item { ChromeSpacer() }
        }
    }
}

// MARK: - Page d'un artiste (onglets Titres / Albums)

@Composable
fun ArtistScreen(group: SongGroup) {
    val app = LocalApp.current
    var tab by remember { mutableStateOf(0) }
    var releaseOrder by remember { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var picker by remember { mutableStateOf(false) }

    val songs = remember(group, query) {
        val q = query.sortKey()
        if (q.isEmpty()) group.songs else group.songs.filter { it.title.sortKey().contains(q) || it.album.sortKey().contains(q) }
    }
    val albums = remember(songs, releaseOrder) {
        val all = Library.albumGroups(songs)
        if (releaseOrder) {
            all.sortedWith(compareByDescending<SongGroup> { it.year ?: 0 }.thenBy { it.name.sortKey() })
        } else all
    }
    fun tracksOf(a: SongGroup) = a.songs.sortedWith(
        compareBy<Song> { if (it.track > 0) it.track else Int.MAX_VALUE }.thenBy { it.title.sortKey() }
    )
    val flat = remember(albums) { albums.flatMap { tracksOf(it) } }

    Column(Modifier.fillMaxSize()) {
        PageBar(group.name, onBack = { app.nav.pop() }, inline = true) {
            IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                Icon(Icons.Default.Search, "Rechercher")
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Plus") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Lire ensuite") }, onClick = {
                        menu = false
                        if (app.player.queue.isEmpty()) app.player.play(flat) else flat.reversed().forEach { app.player.playNext(it) }
                    })
                    DropdownMenuItem(text = { Text("Ajouter à la file") }, onClick = {
                        menu = false
                        if (app.player.queue.isEmpty()) app.player.play(flat) else flat.forEach { app.player.addToQueue(it) }
                    })
                    DropdownMenuItem(text = { Text("Ajouter à une playlist") }, onClick = { menu = false; picker = true })
                }
            }
        }
        if (searching) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Rechercher chez ${group.name}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Onglets en pastille
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            listOf("Titres (${songs.size})", "Albums (${albums.size})").forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).clip(CircleShape)
                        .background(if (tab == i) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f) else Color.Transparent)
                        .clickable { tab = i }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label, fontSize = 17.sp,
                        fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (tab == i) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (tab == 0) {
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.End) {
                        RoundButton(Icons.Default.Shuffle, "Aléatoire") { app.player.playShuffled(flat) }
                        Spacer(Modifier.width(12.dp))
                        RoundButton(Icons.Default.PlayArrow, "Lecture") { app.player.play(flat) }
                    }
                }
                albums.forEach { album ->
                    item(key = "h" + album.id) {
                        Row(
                            Modifier.fillMaxWidth().clickable { app.nav.push(Screen.Album(album.id)) }
                                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Artwork(album.songs.firstOrNull(), Modifier.size(84.dp), 14.dp)
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(album.name, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(album.year?.toString() ?: "Année inconnue", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    val tracks = tracksOf(album)
                    itemsIndexed(tracks, key = { _, s -> album.id + "#" + s.id }) { i, s ->
                        SongRow(s, flat, number = i + 1, showDuration = true, showArtist = false)
                    }
                }
                item { ChromeSpacer() }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Box {
                        Row(
                            Modifier.clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                                .clickable { sortMenu = true }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (releaseOrder) "Date de sortie" else "Nom", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Icon(Icons.Default.KeyboardArrowDown, null, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            DropdownMenuItem(text = { Text("Date de sortie" + if (releaseOrder) "  ✓" else "") }, onClick = { releaseOrder = true; sortMenu = false })
                            DropdownMenuItem(text = { Text("Nom" + if (!releaseOrder) "  ✓" else "") }, onClick = { releaseOrder = false; sortMenu = false })
                        }
                    }
                }
                items(albums.chunked(2)) { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        pair.forEach { a -> AlbumTile(a, Modifier.weight(1f), subtitle = a.year?.toString() ?: "Inconnu") }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                item { ChromeSpacer() }
            }
        }
    }
    if (picker) PlaylistPickerDialog(group.songs.map { it.id }) { picker = false }
}

// MARK: - Album / genre

@Composable
fun GroupDetailScreen(group: SongGroup, isAlbum: Boolean) {
    val app = LocalApp.current
    var picker by remember { mutableStateOf(false) }
    val songs = remember(group) {
        if (isAlbum) group.songs.sortedWith(compareBy<Song> { if (it.track > 0) it.track else Int.MAX_VALUE }.thenBy { it.title.sortKey() })
        else group.songs.sortedBy { it.title.sortKey() }
    }
    Column(Modifier.fillMaxSize()) {
        PageBar(if (isAlbum) "" else group.name, onBack = { app.nav.pop() }) {
            IconButton(onClick = { picker = true }) { Icon(Icons.Default.PlaylistAdd, "Ajouter à une playlist") }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isAlbum) {
                        Artwork(songs.firstOrNull(), Modifier.fillMaxWidth(0.72f).aspectRatio(1f), 18.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(group.name, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Text(
                            group.artistName.ifEmpty { "Artiste inconnu" }, fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center
                        )
                        Text(
                            "Album" + (group.year?.let { " · $it" } ?: ""), fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        RoundButton(Icons.Default.Shuffle, "Aléatoire") { app.player.playShuffled(songs) }
                        RoundButton(Icons.Default.PlayArrow, "Lecture") { app.player.play(songs) }
                    }
                }
            }
            itemsIndexed(songs, key = { _, s -> s.id }) { i, s ->
                SongRow(
                    s, songs,
                    showArt = !isAlbum,
                    number = if (isAlbum) i + 1 else null,
                    showDuration = isAlbum,
                    showArtist = !isAlbum || group.artistName == "Artistes variés"
                )
            }
            item {
                val mins = (songs.sumOf { it.durationMs } / 60000).toInt()
                Text(
                    "${songCount(songs.size)}, $mins minute${if (mins > 1) "s" else ""}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
                ChromeSpacer()
            }
        }
    }
    if (picker) PlaylistPickerDialog(songs.map { it.id }) { picker = false }
}

// MARK: - Playlists

@Composable
fun PlaylistsScreen() {
    val app = LocalApp.current
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Playlist?>(null) }

    Column(Modifier.fillMaxSize()) {
        PageBar("Playlists", onBack = { app.nav.pop() }) {
            IconButton(onClick = { creating = true }) { Icon(Icons.Default.Add, "Nouvelle playlist") }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                PlaylistLine("Favoris", app.library.favorites.size, Icons.Default.Favorite, onClick = { app.nav.push(Screen.PlaylistPage("fav")) })
            }
            items(app.library.playlists, key = { it.id }) { p ->
                PlaylistLine(
                    p.name, app.library.songs(p.songIds).size, Icons.Default.QueueMusic,
                    onClick = { app.nav.push(Screen.PlaylistPage(p.id)) },
                    onDelete = { toDelete = p }
                )
            }
            item { ChromeSpacer() }
        }
    }
    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("Nouvelle playlist") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, placeholder = { Text("Nom") }) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    app.library.createPlaylist(name); name = ""; creating = false
                }) { Text("Créer") }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("Annuler") } }
        )
    }
    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Supprimer « ${p.name} » ?") },
            text = { Text("Les titres restent dans ta bibliothèque.") },
            confirmButton = {
                TextButton(onClick = { app.library.deletePlaylist(p.id); toDelete = null }) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun PlaylistLine(
    name: String, count: Int, icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit, onDelete: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(songCount(count), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Supprimer", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
fun PlaylistDetailScreen(id: String) {
    val app = LocalApp.current
    val isFav = id == "fav"
    val playlist = app.library.playlists.firstOrNull { it.id == id }
    val songs = if (isFav) {
        app.library.songs.filter { it.id in app.library.favorites }.sortedBy { it.title.sortKey() }
    } else {
        playlist?.let { app.library.songs(it.songIds) } ?: emptyList()
    }
    Column(Modifier.fillMaxSize()) {
        PageBar(if (isFav) "Favoris" else playlist?.name ?: "", onBack = { app.nav.pop() })
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(songCount(songs.size), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            RoundButton(Icons.Default.Shuffle, "Aléatoire") { app.player.playShuffled(songs) }
            Spacer(Modifier.width(10.dp))
            RoundButton(Icons.Default.PlayArrow, "Lecture") { app.player.play(songs) }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (songs.isEmpty()) {
                item {
                    Text(
                        if (isFav) "Ajoute des titres avec le cœur ou le menu ⋮." else "Ajoute des titres avec le menu ⋮ ou en glissant un titre vers la gauche.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)
                    )
                }
            }
            items(songs, key = { it.id }) { s ->
                SongRow(
                    s, songs,
                    onRemoveFromPlaylist = if (isFav) ({ app.library.toggleFavorite(s.id) }) else ({ app.library.removeFromPlaylist(id, s.id) })
                )
            }
            item { ChromeSpacer() }
        }
    }
}
