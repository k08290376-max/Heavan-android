package com.koumba.heavan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

val LocalApp = staticCompositionLocalOf<AppState> { error("AppState manquant") }

// MARK: - Pochettes

object ArtCache {
    private val cache = LruCache<Long, Bitmap>(60)
    private val missing: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    fun peek(id: Long): Bitmap? = cache.get(id)

    /** Couleur moyenne d'une pochette (pour le dégradé du lecteur). */
    fun average(b: Bitmap): Int {
        val one = Bitmap.createScaledBitmap(b, 1, 1, true)
        val c = one.getPixel(0, 0)
        if (one !== b) one.recycle()
        return c
    }

    suspend fun load(ctx: Context, song: Song): Bitmap? = withContext(Dispatchers.IO) {
        val hit = cache.get(song.id)
        if (hit != null) return@withContext hit
        if (song.id in missing) return@withContext null
        var bmp: Bitmap? = null
        try {
            val r = MediaMetadataRetriever()
            r.setDataSource(ctx, song.uri)
            val data = r.embeddedPicture
            r.release()
            if (data != null) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 400) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                bmp = BitmapFactory.decodeByteArray(data, 0, data.size, opts)
            }
        } catch (e: Exception) {
            bmp = null
        }
        if (bmp != null) cache.put(song.id, bmp) else missing.add(song.id)
        bmp
    }
}

@Composable
fun Artwork(song: Song?, modifier: Modifier = Modifier, corner: Dp = 8.dp) {
    val ctx = LocalContext.current
    var bmp by remember(song?.id) { mutableStateOf(song?.let { ArtCache.peek(it.id) }) }
    LaunchedEffect(song?.id) {
        if (song != null && bmp == null) bmp = ArtCache.load(ctx, song)
    }
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Default.MusicNote, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxSize(0.4f)
            )
        }
    }
}

// MARK: - Verre (comme sur iPhone)

@Composable
fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape): Modifier =
    this
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape)

@Composable
fun ChromeSpacer() {
    Spacer(Modifier.height(LocalApp.current.chromeHeight + 16.dp))
}

// MARK: - Barre du haut des pages : bouton retour rond, actions en capsule, gros titre

@Composable
fun PageBar(
    title: String,
    onBack: (() -> Unit)?,
    inline: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    if (inline) {
        // Variante compacte : titre sur la même ligne (page artiste)
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Retour") }
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Text(
                title, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            actions()
        }
        return
    }
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(
                    Modifier.size(46.dp).glass(CircleShape).clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.ArrowBack, contentDescription = "Retour") }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.glass(CircleShape), verticalAlignment = Alignment.CenterVertically) { actions() }
        }
        if (title.isNotBlank()) {
            Text(
                title, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
            )
        }
    }
}

// MARK: - Ligne de titre (avec glissement)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongRow(
    song: Song,
    list: List<Song>,
    showArt: Boolean = true,
    number: Int? = null,
    showDuration: Boolean = false,
    showArtist: Boolean = true,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val app = LocalApp.current
    val player = app.player
    val isCurrent = player.current?.id == song.id
    var showActions by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        // À gauche : playlist / lire ensuite. À droite : supprimer. Dans les deux cas la ligne revient en place.
        when (v) {
            SwipeToDismissBoxValue.EndToStart -> showActions = true
            SwipeToDismissBoxValue.StartToEnd -> confirmDelete = true
            else -> {}
        }
        false
    })

    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            val dir = state.dismissDirection
            val color = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.error
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.background
            }
            Box(
                Modifier.fillMaxSize().background(color).padding(horizontal = 24.dp),
                contentAlignment = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                when (dir) {
                    SwipeToDismissBoxValue.StartToEnd ->
                        Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.onError)
                    SwipeToDismissBoxValue.EndToStart ->
                        Icon(Icons.Default.PlaylistAdd, null, tint = MaterialTheme.colorScheme.onPrimary)
                    else -> {}
                }
            }
        }
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .clickable {
                    val i = list.indexOfFirst { it.id == song.id }
                    if (i >= 0) player.play(list, i)
                }
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (number != null) {
                Box(Modifier.width(34.dp)) {
                    if (isCurrent) {
                        Icon(Icons.Default.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    } else {
                        Text("$number", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                    }
                }
            } else if (showArt) {
                Artwork(song, Modifier.size(48.dp), 8.dp)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    song.title, fontSize = 16.sp,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (showArtist) {
                    Text(
                        song.artist, fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showDuration) {
                Text(
                    Fmt.time(song.durationMs), fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { showActions = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Plus", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showActions) {
        SongActionsDialog(song, onRemoveFromPlaylist, onAskDelete = { confirmDelete = true }) { showActions = false }
    }
    if (confirmDelete) {
        DeleteDialog(listOf(song)) { confirmDelete = false }
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(label, fontSize = 16.sp)
    }
}

@Composable
fun SongActionsDialog(
    song: Song,
    onRemoveFromPlaylist: (() -> Unit)?,
    onAskDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val app = LocalApp.current
    var picker by remember { mutableStateOf(false) }

    if (picker) {
        PlaylistPickerDialog(listOf(song.id)) { picker = false; onDismiss() }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        title = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                ActionRow(Icons.Default.PlaylistPlay, "Lire ensuite") { app.player.playNext(song); onDismiss() }
                ActionRow(Icons.Default.QueueMusic, "Ajouter à la file") { app.player.addToQueue(song); onDismiss() }
                ActionRow(Icons.Default.PlaylistAdd, "Ajouter à une playlist") { picker = true }
                val fav = app.library.isFavorite(song.id)
                ActionRow(
                    if (fav) Icons.Default.FavoriteBorder else Icons.Default.Favorite,
                    if (fav) "Retirer des favoris" else "Ajouter aux favoris"
                ) { app.library.toggleFavorite(song.id); onDismiss() }
                if (onRemoveFromPlaylist != null) {
                    ActionRow(Icons.Default.RemoveCircleOutline, "Retirer de la playlist") { onRemoveFromPlaylist(); onDismiss() }
                }
                ActionRow(Icons.Default.Delete, "Supprimer du téléphone") { onDismiss(); onAskDelete() }
            }
        }
    )
}

@Composable
fun DeleteDialog(songs: List<Song>, onDismiss: () -> Unit) {
    val app = LocalApp.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (songs.size == 1) "Supprimer « ${songs[0].title} » ?" else "Supprimer ${songs.size} titres ?") },
        text = { Text("Le fichier MP3 sera supprimé du téléphone. Android te demandera de confirmer.") },
        confirmButton = {
            TextButton(onClick = { onDismiss(); app.requestDelete(songs) }) {
                Text("Supprimer", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun PlaylistPickerDialog(songIds: List<Long>, onDismiss: () -> Unit) {
    val app = LocalApp.current
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
        title = { Text("Ajouter à…") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        placeholder = { Text("Nouvelle playlist") },
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = name.isNotBlank(),
                        onClick = { app.library.createPlaylist(name, songIds); onDismiss() }
                    ) { Text("Créer") }
                }
                Spacer(Modifier.height(8.dp))
                app.library.playlists.forEach { p ->
                    ActionRow(Icons.Default.QueueMusic, p.name) {
                        app.library.addToPlaylist(p.id, songIds)
                        onDismiss()
                    }
                }
            }
        }
    )
}

// MARK: - Boutons lecture / aléatoire

@Composable
fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label)
    }
}

// MARK: - Mini lecteur

@Composable
fun MiniPlayer() {
    val app = LocalApp.current
    val p = app.player
    val song = p.current
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (song == null) 0.6f else 1f)
            .glass(CircleShape)
            .clickable(enabled = song != null) { app.nowPlayingOpen = true }
            .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(song, Modifier.size(46.dp), 23.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song?.title ?: "Aucune lecture", fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (song != null) {
                Text(
                    song.artist, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = { p.toggle() }, enabled = song != null) {
            Icon(if (p.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Lecture / pause", modifier = Modifier.size(30.dp))
        }
        IconButton(onClick = { p.next() }, enabled = song != null) {
            Icon(Icons.Default.SkipNext, contentDescription = "Suivant", modifier = Modifier.size(28.dp))
        }
    }
}

// MARK: - Barre flottante du bas : mini lecteur + onglets en pastille + recherche

@Composable
fun BottomChrome() {
    val app = LocalApp.current
    val density = androidx.compose.ui.platform.LocalDensity.current

    @Composable
    fun Tab(index: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier) {
        val selected = app.tab == index
        Column(
            modifier
                .clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.background.copy(alpha = 0.7f) else androidx.compose.ui.graphics.Color.Transparent)
                .clickable {
                    if (index == 0 && app.tab == 0) app.nav.reset()
                    app.tab = index
                }
                .padding(vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon, null, modifier = Modifier.size(24.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
            .onSizeChanged { app.chromeHeight = with(density) { it.height.toDp() } },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MiniPlayer()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).glass(CircleShape).padding(5.dp)
            ) {
                Tab(0, Icons.Default.LibraryMusic, "Bibliothèque", Modifier.weight(1f))
                Tab(1, Icons.Default.Settings, "Réglages", Modifier.weight(1f))
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(64.dp).glass(CircleShape).clickable {
                    app.tab = 0
                    app.nav.reset()
                    app.nav.push(Screen.Songs)
                    app.searchActive = true
                },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Search, "Rechercher", modifier = Modifier.size(24.dp)) }
        }
    }
}
