package com.pampatv.player

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.remote.BufferPreset
import com.pampatv.player.data.remote.SmartConnectionManager
import com.pampatv.player.ui.screens.AdminPanelScreen
import com.pampatv.player.ui.screens.ChannelListScreen
import com.pampatv.player.ui.screens.EpgGuideScreen
import com.pampatv.player.ui.screens.HomeScreen
import com.pampatv.player.ui.screens.PlayerScreen
import com.pampatv.player.ui.screens.SettingsScreen
import com.pampatv.player.ui.theme.PampaTvTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var onChannelUp: (() -> Unit)? = null
    private var onChannelDown: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as PampaTvApplication
        val repository = app.repository
        val hardware = app.hardwareProfile
        val authManager = app.adminAuthManager

        setContent {
            PampaTvTheme {
                val scope = rememberCoroutineScope()
                val playlists by repository.playlists.collectAsState(initial = emptyList())
                val channels by repository.channels.collectAsState(initial = emptyList())
                val favorites by repository.favorites.collectAsState(initial = emptyList())
                val history by repository.history.collectAsState(initial = emptyList())
                val epgPrograms by repository.epgPrograms.collectAsState(initial = emptyList())

                var route by remember { mutableStateOf("home") }
                var activeChannel by remember { mutableStateOf<ChannelEntity?>(null) }
                var bufferPreset by remember {
                    mutableStateOf(
                        if (hardware.isLowRamDevice) BufferPreset.FAST else BufferPreset.BALANCED
                    )
                }

                // Enlazar teclas físicas CH+ y CH- del control remoto
                onChannelUp = {
                    val cur = activeChannel
                    if (cur != null && channels.isNotEmpty()) {
                        val idx = channels.indexOfFirst { it.id == cur.id }
                        activeChannel = channels[(idx + 1).mod(channels.size)]
                    }
                }
                onChannelDown = {
                    val cur = activeChannel
                    if (cur != null && channels.isNotEmpty()) {
                        val idx = channels.indexOfFirst { it.id == cur.id }
                        activeChannel = channels[(idx - 1 + channels.size).mod(channels.size)]
                    }
                }

                val current = activeChannel
                if (current != null) {
                    PlayerScreen(
                        channel = current,
                        allChannels = channels,
                        bufferProfile = SmartConnectionManager.presetProfile(bufferPreset, hardware.isLowRamDevice),
                        onSelectChannel = { activeChannel = it },
                        onClose = { activeChannel = null },
                        onRecordHistory = { ch, eng ->
                            scope.launch { repository.recordHistory(ch, eng) }
                        }
                    )
                } else {
                    when (route) {
                        "home" -> HomeScreen(
                            hardware = hardware,
                            liveCount = channels.count { it.contentKind == "LIVE" },
                            vodCount = channels.count { it.contentKind == "MOVIE" },
                            seriesCount = channels.count { it.contentKind == "SERIES" },
                            favCount = favorites.size,
                            playlistCount = playlists.size,
                            onNavigate = { route = it }
                        )
                        "live" -> ChannelListScreen(
                            title = "TV en vivo",
                            channels = channels.filter { it.contentKind == "LIVE" },
                            onPlayChannel = { activeChannel = it },
                            onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                            onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                            onBack = { route = "home" }
                        )
                        "movies" -> ChannelListScreen(
                            title = "Películas",
                            channels = channels.filter { it.contentKind == "MOVIE" },
                            onPlayChannel = { activeChannel = it },
                            onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                            onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                            onBack = { route = "home" }
                        )
                        "series" -> ChannelListScreen(
                            title = "Series",
                            channels = channels.filter { it.contentKind == "SERIES" },
                            onPlayChannel = { activeChannel = it },
                            onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                            onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                            onBack = { route = "home" }
                        )
                        "favorites" -> ChannelListScreen(
                            title = "Favoritos",
                            channels = favorites,
                            onPlayChannel = { activeChannel = it },
                            onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                            onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                            onBack = { route = "home" }
                        )
                        "history" -> {
                            val historyIds = history.map { it.channelId }.toSet()
                            ChannelListScreen(
                                title = "Historial",
                                channels = channels.filter { it.id in historyIds },
                                onPlayChannel = { activeChannel = it },
                                onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                                onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                                onBack = { route = "home" }
                            )
                        }
                        "epg" -> EpgGuideScreen(programs = epgPrograms, onBack = { route = "home" })
                        "admin" -> AdminPanelScreen(
                            authManager = authManager,
                            repository = repository,
                            onBack = { route = "home" }
                        )
                        "settings" -> SettingsScreen(
                            hardware = hardware,
                            activePreset = bufferPreset,
                            onSelectPreset = { bufferPreset = it },
                            onBack = { route = "home" }
                        )
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_CHANNEL_UP -> {
                onChannelUp?.invoke()
                true
            }
            KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                onChannelDown?.invoke()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}
