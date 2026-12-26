package com.koumba.heavan

import android.net.Uri
import java.text.Normalizer

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtist: String,
    val genre: String,
    val durationMs: Long,
    val track: Int,
    val year: Int,
    val dateAdded: Long,
    val uri: Uri
)

data class SongGroup(
    val id: String,
    val name: String,
    val artistName: String,
    val songs: List<Song>
) {
    val year: Int? get() = songs.map { it.year }.filter { it > 0 }.minOrNull()
}

data class Playlist(val id: String, val name: String, val songIds: List<Long>)

/** Clé de tri : sans accents, sans majuscules. */
fun String.sortKey(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .trim()

object Fmt {
    fun time(ms: Long): String {
        val t = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(t / 60, t % 60)
    }
}

enum class SongSort(val label: String) {
    TITLE("Titre"), ARTIST("Artiste"), ALBUM("Album"), DATE("Date d'ajout")
}

fun sortSongs(list: List<Song>, sort: SongSort, ascending: Boolean): List<Song> {
    val cmp: Comparator<Song> = when (sort) {
        SongSort.TITLE -> compareBy { it.title.sortKey() }
        SongSort.ARTIST -> compareBy<Song> { it.artist.sortKey() }.thenBy { it.title.sortKey() }
        SongSort.ALBUM -> compareBy<Song> { it.album.sortKey() }
            .thenBy { if (it.track > 0) it.track else Int.MAX_VALUE }
            .thenBy { it.title.sortKey() }
        SongSort.DATE -> compareBy { it.dateAdded }
    }
    return list.sortedWith(if (ascending) cmp else cmp.reversed())
}

sealed class Screen {
    object Home : Screen()
    object Songs : Screen()
    object Artists : Screen()
    object Albums : Screen()
    object Genres : Screen()
    object Playlists : Screen()
    object Recent : Screen()
    data class Artist(val id: String) : Screen()
    data class Album(val id: String) : Screen()
    data class Genre(val id: String) : Screen()
    data class PlaylistPage(val id: String) : Screen()
}
