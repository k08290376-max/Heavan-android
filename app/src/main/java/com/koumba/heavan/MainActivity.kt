package com.koumba.heavan

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class HeavanApp : Application() {
    lateinit var state: AppState
    override fun onCreate() {
        super.onCreate()
        state = AppState(this)
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var state: AppState

    private val deleteLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == RESULT_OK) {
            val gone = state.pendingDelete
            state.player.removeSongs(gone.map { it.id }.toSet())
            state.pendingDelete = emptyList()
            state.rescan()
        }
    }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        state = (application as HeavanApp).state
        state.player.connect()
        state.deleteHandler = { songs ->
            if (Build.VERSION.SDK_INT >= 30) {
                val pi = MediaStore.createDeleteRequest(contentResolver, songs.map { it.uri })
                deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            } else {
                Toast.makeText(this, "Suppression non disponible sur cette version d'Android", Toast.LENGTH_LONG).show()
            }
        }
        setContent { HeavanRoot(state) }
    }
}

private fun audioPermission() =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
fun HeavanRoot(state: AppState) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, audioPermission()) == PackageManager.PERMISSION_GRANTED)
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (ok) state.rescan()
    }

    LaunchedEffect(Unit) {
        if (granted) state.rescan() else audioLauncher.launch(audioPermission())
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val dark = when (state.theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val accent = Color(state.accent)
    val scheme = if (dark) darkColorScheme(primary = accent, background = Color(0xFF0E0E10), surface = Color(0xFF0E0E10))
    else lightColorScheme(primary = accent, background = Color(0xFFFFFFFF), surface = Color(0xFFFFFFFF))

    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalApp provides state) {
            BackHandler(enabled = state.nowPlayingOpen) { state.nowPlayingOpen = false }
            BackHandler(enabled = !state.nowPlayingOpen && state.tab == 0 && state.nav.stack.size > 1) { state.nav.pop() }

            Box(Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        Column {
                            MiniPlayer()
                            NavigationBar {
                                NavigationBarItem(
                                    selected = state.tab == 0,
                                    onClick = { if (state.tab == 0) state.nav.reset(); state.tab = 0 },
                                    icon = { Icon(Icons.Default.LibraryMusic, null) },
                                    label = { Text("Bibliothèque") }
                                )
                                NavigationBarItem(
                                    selected = state.tab == 1,
                                    onClick = { state.tab = 1 },
                                    icon = { Icon(Icons.Default.Settings, null) },
                                    label = { Text("Réglages") }
                                )
                            }
                        }
                    }
                ) { inner ->
                    Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                        if (state.tab == 0) ScreenHost() else SettingsScreen()
                    }
                }

                AnimatedVisibility(
                    visible = state.nowPlayingOpen,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it }
                ) { NowPlayingScreen() }
            }
        }
    }
}
