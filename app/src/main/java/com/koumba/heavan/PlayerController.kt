package com.koumba.heavan

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/** Pilote la lecture (le vrai lecteur vit dans PlaybackService). L'ordre aléatoire reste caché : la file affichée ne change jamais. */
class PlayerController(private val ctx: Context, private val library: Library) {
    private var controller: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())

    var isPlaying by mutableStateOf(false)
        private set
    var current by mutableStateOf<Song?>(null)
        private set
    var currentIndex by mutableStateOf(0)
        private set
    var queue by mutableStateOf<List<Song>>(emptyList())
        private set
    var position by mutableStateOf(0L)
        private set
    var duration by mutableStateOf(0L)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
        private set

    private var pending: (() -> Unit)? = null

    private val ticker = object : Runnable {
        override fun run() {
            controller?.let {
                position = it.currentPosition.coerceAtLeast(0L)
                if (it.duration > 0) duration = it.duration
            }
            handler.postDelayed(this, 500)
        }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh()
    }

    fun connect() {
        if (controller != null) return
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                refresh()
                pending?.invoke()
                pending = null
                handler.post(ticker)
            } catch (e: Exception) {
                // La connexion a échoué : on réessaiera à la prochaine action
            }
        }, ContextCompat.getMainExecutor(ctx))
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else {
            pending = { controller?.let(block) }
            connect()
        }
    }

    private fun refresh() {
        val c = controller ?: return
        isPlaying = c.isPlaying
        shuffle = c.shuffleModeEnabled
        repeatMode = c.repeatMode
        currentIndex = c.currentMediaItemIndex
        duration = if (c.duration > 0) c.duration else 0L
        position = c.currentPosition.coerceAtLeast(0L)
        val list = ArrayList<Song>(c.mediaItemCount)
        for (i in 0 until c.mediaItemCount) {
            library.byId[c.getMediaItemAt(i).mediaId.toLongOrNull() ?: -1L]?.let { list.add(it) }
        }
        queue = list
        current = c.currentMediaItem?.mediaId?.toLongOrNull()?.let { library.byId[it] }
    }

    private fun item(s: Song): MediaItem {
        val art = Uri.parse("content://media/external/audio/albumart/${s.albumId}")
        return MediaItem.Builder()
            .setMediaId(s.id.toString())
            .setUri(s.uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(s.uri).build())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(s.title)
                    .setArtist(s.artist)
                    .setAlbumTitle(s.album)
                    .setArtworkUri(art)
                    .build()
            )
            .build()
    }

    // MARK: Commandes

    fun play(songs: List<Song>, startAt: Int = 0, shuffled: Boolean = false) {
        if (songs.isEmpty()) return
        withController { c ->
            c.setMediaItems(songs.map { item(it) }, startAt.coerceIn(0, songs.size - 1), 0L)
            c.shuffleModeEnabled = shuffled
            c.prepare()
            c.play()
        }
    }

    fun playShuffled(songs: List<Song>) {
        if (songs.isEmpty()) return
        play(songs, (songs.indices).random(), true)
    }

    fun toggle() = withController { if (it.isPlaying) it.pause() else it.play() }
    fun next() = withController { it.seekToNextMediaItem() }
    fun previous() = withController {
        if (it.currentPosition > 3000 || !it.hasPreviousMediaItem()) it.seekTo(0) else it.seekToPreviousMediaItem()
    }
    fun seek(ms: Long) = withController { it.seekTo(ms) }

    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // MARK: File d'attente

    fun playNext(s: Song) {
        if (queue.isEmpty()) { play(listOf(s)); return }
        withController { it.addMediaItem(it.currentMediaItemIndex + 1, item(s)) }
    }

    fun addToQueue(s: Song) {
        if (queue.isEmpty()) { play(listOf(s)); return }
        withController { it.addMediaItem(item(s)) }
    }

    fun jump(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) {
            it.seekToDefaultPosition(index)
            it.play()
        }
    }

    fun removeAt(index: Int) = withController {
        if (index in 0 until it.mediaItemCount) it.removeMediaItem(index)
    }

    fun move(from: Int, to: Int) = withController {
        if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) it.moveMediaItem(from, to)
    }

    fun moveToPlayNext(index: Int) = withController {
        val cur = it.currentMediaItemIndex
        if (index != cur && index in 0 until it.mediaItemCount) {
            val target = if (index > cur) cur + 1 else cur
            it.moveMediaItem(index, target)
        }
    }

    fun removeSongs(ids: Set<Long>) = withController { c ->
        for (i in c.mediaItemCount - 1 downTo 0) {
            val id = c.getMediaItemAt(i).mediaId.toLongOrNull()
            if (id != null && id in ids) c.removeMediaItem(i)
        }
    }

    fun clear() = withController {
        it.stop()
        it.clearMediaItems()
    }
}
