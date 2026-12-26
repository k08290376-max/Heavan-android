package com.koumba.heavan

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class Nav {
    val stack = mutableStateListOf<Screen>(Screen.Home)
    val top: Screen get() = stack.last()
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.size - 1) }
    fun reset() { stack.clear(); stack.add(Screen.Home) }
}

class AppState(val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("heavan", Context.MODE_PRIVATE)

    val library = Library(ctx)
    val player = PlayerController(ctx, library)
    val nav = Nav()
    private val scope = MainScope()

    fun rescan() { scope.launch { library.scan() } }

    var tab by mutableStateOf(0)                 // 0 = Bibliothèque, 1 = Réglages
    var nowPlayingOpen by mutableStateOf(false)
    var searchActive by mutableStateOf(false)    // recherche ouverte dans Titres : la barre du bas se cache
    var chromeHeight by mutableStateOf(0.dp)     // hauteur de la barre flottante (les listes gardent cette marge)

    // Réglages d'apparence
    var accent by mutableStateOf(prefs.getLong("accent", 0xFF5C6BF2))
        private set
    var theme by mutableStateOf(prefs.getString("theme", "system") ?: "system")
        private set

    fun changeAccent(argb: Long) { accent = argb; prefs.edit().putLong("accent", argb).apply() }
    fun changeTheme(t: String) { theme = t; prefs.edit().putString("theme", t).apply() }

    // Suppression de fichiers : Android demande une confirmation système (réglée par MainActivity)
    var deleteHandler: ((List<Song>) -> Unit)? = null
    var pendingDelete: List<Song> = emptyList()

    fun requestDelete(songs: List<Song>) {
        if (songs.isEmpty()) return
        pendingDelete = songs
        deleteHandler?.invoke(songs)
    }
}
