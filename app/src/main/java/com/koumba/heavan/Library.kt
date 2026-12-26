package com.koumba.heavan

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class Library(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("heavan", Context.MODE_PRIVATE)

    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var scanning by mutableStateOf(false)
        private set
    var favorites by mutableStateOf(loadFavorites())
        private set
    var playlists by mutableStateOf(loadPlaylists())
        private set

    val byId: Map<Long, Song> by derivedStateOf { songs.associateBy { it.id } }
    val artists: List<SongGroup> by derivedStateOf { artistGroups(songs) }
    val albums: List<SongGroup> by derivedStateOf { albumGroups(songs) }
    val genres: List<SongGroup> by derivedStateOf { genreGroups(songs) }
    val recentAlbums: List<SongGroup> by derivedStateOf {
        albums.sortedByDescending { g -> g.songs.maxOfOrNull { it.dateAdded } ?: 0L }.take(12)
    }

    fun songs(ids: List<Long>): List<Song> = ids.mapNotNull { byId[it] }

    // MARK: Analyse de la bibliothèque (MediaStore)

    suspend fun scan() {
        scanning = true
        val found = withContext(Dispatchers.IO) { query() }
        songs = found
        scanning = false
    }

    private fun query(): List<Song> {
        val out = ArrayList<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED
        )
        if (Build.VERSION.SDK_INT >= 30) {
            projection.add(MediaStore.Audio.Media.ALBUM_ARTIST)
            projection.add(MediaStore.Audio.Media.GENRE)
        }
        var cursor: android.database.Cursor? = null
        try {
            cursor = ctx.contentResolver.query(
                collection, projection.toTypedArray(),
                "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null
            )
        } catch (e: Exception) {
            cursor = null
        }
        if (cursor == null) return out

        cursor.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val iYear = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val iAdded = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iAA = if (Build.VERSION.SDK_INT >= 30) c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST) else -1
            val iGenre = if (Build.VERSION.SDK_INT >= 30) c.getColumnIndex(MediaStore.Audio.Media.GENRE) else -1

            fun clean(s: String?): String {
                val t = (s ?: "").trim()
                return if (t == "<unknown>") "" else t
            }

            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val rawTrack = c.getInt(iTrack)
                out.add(
                    Song(
                        id = id,
                        title = clean(c.getString(iTitle)).ifEmpty { "Sans titre" },
                        artist = clean(c.getString(iArtist)).ifEmpty { "Artiste inconnu" },
                        album = clean(c.getString(iAlbum)),
                        albumId = c.getLong(iAlbumId),
                        albumArtist = if (iAA >= 0) clean(c.getString(iAA)) else "",
                        genre = if (iGenre >= 0) clean(c.getString(iGenre)) else "",
                        durationMs = c.getLong(iDur),
                        track = if (rawTrack >= 1000) rawTrack % 1000 else rawTrack,   // 1005 = disque 1, piste 5
                        year = c.getInt(iYear),
                        dateAdded = c.getLong(iAdded),
                        uri = ContentUris.withAppendedId(collection, id)
                    )
                )
            }
        }
        return out
    }

    // MARK: Groupes

    companion object {
        fun artistGroups(src: List<Song>): List<SongGroup> {
            val map = LinkedHashMap<String, MutableList<Song>>()
            for (s in src) map.getOrPut(s.artist.sortKey()) { mutableListOf() }.add(s)
            return map.map { (key, v) -> SongGroup("artist:$key", v.first().artist, "", v) }
                .sortedBy { it.name.sortKey() }
        }

        fun albumGroups(src: List<Song>): List<SongGroup> {
            val map = LinkedHashMap<String, MutableList<Song>>()
            for (s in src) {
                val name = s.album.ifBlank { "Album inconnu" }
                val key = name.sortKey() + "|" + s.albumArtist.sortKey()
                map.getOrPut(key) { mutableListOf() }.add(s)
            }
            return map.map { (key, v) ->
                val name = v.first().album.ifBlank { "Album inconnu" }
                var artist = v.firstOrNull { it.albumArtist.isNotBlank() }?.albumArtist ?: ""
                if (artist.isEmpty()) {
                    val distinct = v.map { it.artist.sortKey() }.filter { it.isNotEmpty() }.toSet()
                    artist = if (distinct.size > 1) "Artistes variés" else v.first().artist
                }
                SongGroup("album:$key", name, artist, v)
            }.sortedBy { it.name.sortKey() }
        }

        fun genreGroups(src: List<Song>): List<SongGroup> {
            val map = LinkedHashMap<String, MutableList<Song>>()
            for (s in src) map.getOrPut(s.genre.sortKey()) { mutableListOf() }.add(s)
            return map.map { (key, v) ->
                SongGroup("genre:$key", v.first().genre.ifBlank { "Sans genre" }, "", v)
            }.sortedBy { it.name.sortKey() }
        }
    }

    // MARK: Favoris

    fun isFavorite(id: Long) = id in favorites

    fun toggleFavorite(id: Long) {
        favorites = if (id in favorites) favorites - id else favorites + id
        prefs.edit().putString("favorites", JSONArray(favorites.toList()).toString()).apply()
    }

    private fun loadFavorites(): Set<Long> {
        val raw = prefs.getString("favorites", null) ?: return emptySet()
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getLong(it) }.toSet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    // MARK: Playlists

    private fun savePlaylists() {
        val arr = JSONArray()
        for (p in playlists) {
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("songs", JSONArray(p.songIds))
            )
        }
        prefs.edit().putString("playlists", arr.toString()).apply()
    }

    private fun loadPlaylists(): List<Playlist> {
        val raw = prefs.getString("playlists", null) ?: return emptyList()
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                val ids = o.getJSONArray("songs")
                Playlist(o.getString("id"), o.getString("name"), (0 until ids.length()).map { k -> ids.getLong(k) })
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun createPlaylist(name: String, ids: List<Long> = emptyList()): String {
        val id = UUID.randomUUID().toString()
        playlists = playlists + Playlist(id, name.trim().ifEmpty { "Playlist" }, ids.distinct())
        savePlaylists()
        return id
    }

    fun addToPlaylist(playlistId: String, ids: List<Long>) {
        playlists = playlists.map { p ->
            if (p.id == playlistId) p.copy(songIds = (p.songIds + ids.filter { it !in p.songIds }).distinct()) else p
        }
        savePlaylists()
    }

    fun removeFromPlaylist(playlistId: String, songId: Long) {
        playlists = playlists.map { p ->
            if (p.id == playlistId) p.copy(songIds = p.songIds.filter { it != songId }) else p
        }
        savePlaylists()
    }

    fun deletePlaylist(playlistId: String) {
        playlists = playlists.filter { it.id != playlistId }
        savePlaylists()
    }
}
