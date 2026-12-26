package com.pampatv.player

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.remote.DeadChannelFilter
import com.pampatv.player.ui.components.CrumpledPaperSplash
import com.pampatv.player.ui.components.MandatoryUpdateDialog
import com.pampatv.player.ui.components.TvOutlinedTextField
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.screens.AdminPanelScreen
import com.pampatv.player.ui.screens.ChannelListScreen
import com.pampatv.player.ui.screens.EpgGuideScreen
import com.pampatv.player.ui.screens.PlayerScreen
import com.pampatv.player.ui.screens.SettingsScreen
import com.pampatv.player.ui.screens.loadAppSettings
import com.pampatv.player.ui.screens.saveAppSettings
import com.pampatv.player.ui.theme.PampaColors
import com.pampatv.player.ui.theme.PampaTvTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NavEntry(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val NAV_ENTRIES = listOf(
    NavEntry("live", "TV en vivo", Icons.Rounded.LiveTv),
    NavEntry("favorites", "Favoritos", Icons.Rounded.Favorite),
    NavEntry("history", "Historial", Icons.Rounded.History),
    NavEntry("admin", "Admin listas", Icons.Rounded.FolderOpen),
    NavEntry("settings", "Configuración", Icons.Rounded.Settings)
)

class MainActivity : ComponentActivity() {
    private var onChannelUp: (() -> Unit)? = null
    private var onChannelDown: (() -> Unit)? = null
    private var onToggleMenu: (() -> Unit)? = null
    private var onOpenCategories: (() -> Unit)? = null
    private var onOpenPlayerDrawer: (() -> Unit)? = null
    private var onClosePlayerDrawer: (() -> Unit)? = null
    private var isPlayerOpen: Boolean = false
    private var isPlayerDrawerOpen: Boolean = false
    private var isMandatoryUpdateActive: Boolean = false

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
                val initialSyncDone by app.initialSyncDone.collectAsState()
                val isSyncing by app.isSyncing.collectAsState()
                val syncStatusMessage by app.syncStatusMessage.collectAsState()
                val mandatoryUpdate by app.mandatoryUpdate.collectAsState()

                var minSplashElapsed by remember { mutableStateOf(false) }
                var safetyTimedOut by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(550L)
                    minSplashElapsed = true
                }
                LaunchedEffect(Unit) {
                    delay(2200L)
                    safetyTimedOut = true
                }
                val showSplash = !safetyTimedOut && (!minSplashElapsed || (!initialSyncDone && channels.isEmpty()))

                var route by remember { mutableStateOf("live") }
                var searchQuery by remember { mutableStateOf("") }
                var mobileDrawerOpen by remember { mutableStateOf(false) }
                var activeChannel by remember { mutableStateOf<ChannelEntity?>(null) }
                var playerDrawerOpen by remember { mutableStateOf(false) }
                var appSettings by remember {
                    mutableStateOf(loadAppSettings(this@MainActivity, hardware.isLowRamDevice))
                }
                val deadUrls by DeadChannelFilter.deadUrls.collectAsState()
                val isScanningDead by DeadChannelFilter.isScanning.collectAsState()
                val deadScanProgress by DeadChannelFilter.scanProgress.collectAsState()

                LaunchedEffect(Unit) {
                    DeadChannelFilter.ensureLoaded(this@MainActivity)
                }

                LaunchedEffect(channels, appSettings.autoFilterDeadChannels) {
                    if (appSettings.autoFilterDeadChannels && channels.isNotEmpty()) {
                        delay(3500L)
                        DeadChannelFilter.scanChannels(this@MainActivity, channels, forceRescan = false)
                    }
                }

                val filterActive = appSettings.autoFilterDeadChannels
                val visibleChannels = remember(channels, deadUrls, filterActive) {
                    if (!filterActive) channels
                    else channels.filter { DeadChannelFilter.normalizeUrl(it.streamUrl) !in deadUrls }
                }
                val visibleFavorites = remember(favorites, deadUrls, filterActive) {
                    if (!filterActive) favorites
                    else favorites.filter { DeadChannelFilter.normalizeUrl(it.streamUrl) !in deadUrls }
                }
                val omittedDeadCount = (channels.size - visibleChannels.size).coerceAtLeast(0)

                isPlayerOpen = activeChannel != null && mandatoryUpdate == null
                isPlayerDrawerOpen = playerDrawerOpen && mandatoryUpdate == null
                isMandatoryUpdateActive = mandatoryUpdate != null

                LaunchedEffect(mandatoryUpdate) {
                    if (mandatoryUpdate != null) {
                        playerDrawerOpen = false
                        activeChannel = null
                    }
                }

                val navigateTo: (String) -> Unit = { target ->
                    route = target
                    mobileDrawerOpen = false
                }

                // Enlazar teclas físicas CH+, CH-, PAGE y MENU del control remoto
                onChannelUp = {
                    val cur = activeChannel
                    if (cur != null && visibleChannels.isNotEmpty()) {
                        val idx = visibleChannels.indexOfFirst { it.id == cur.id }
                        activeChannel = visibleChannels[(idx + 1).mod(visibleChannels.size)]
                    }
                }
                onChannelDown = {
                    val cur = activeChannel
                    if (cur != null && visibleChannels.isNotEmpty()) {
                        val idx = visibleChannels.indexOfFirst { it.id == cur.id }
                        activeChannel = visibleChannels[(idx - 1 + visibleChannels.size).mod(visibleChannels.size)]
                    }
                }
                onToggleMenu = {
                    if (activeChannel == null) {
                        mobileDrawerOpen = !mobileDrawerOpen
                    }
                }
                onOpenCategories = {
                    if (activeChannel == null) {
                        navigateTo("live")
                    }
                }
                onOpenPlayerDrawer = {
                    if (activeChannel != null) {
                        playerDrawerOpen = true
                    }
                }
                onClosePlayerDrawer = {
                    if (activeChannel != null) {
                        playerDrawerOpen = false
                    }
                }

                BackHandler(enabled = mandatoryUpdate != null || activeChannel != null || mobileDrawerOpen || route != "live") {
                    when {
                        mandatoryUpdate != null -> finishAffinity()
                        activeChannel != null -> activeChannel = null
                        mobileDrawerOpen -> mobileDrawerOpen = false
                        route != "live" -> route = "live"
                    }
                }

                val pendingUpdate = mandatoryUpdate
                if (pendingUpdate != null) {
                    MandatoryUpdateDialog(
                        updateInfo = pendingUpdate,
                        onExitApp = { finishAffinity() },
                        onAlreadyUpToDate = { app.clearMandatoryUpdate() }
                    )
                } else {
                val current = activeChannel
                if (current != null) {
                    PlayerScreen(
                        channel = current,
                        allChannels = visibleChannels,
                        bufferProfile = appSettings.buffer,
                        onSelectChannel = { activeChannel = it },
                        onClose = {
                            playerDrawerOpen = false
                            activeChannel = null
                        },
                        onRecordHistory = { ch, eng ->
                            scope.launch { repository.recordHistory(ch, eng) }
                        },
                        onDrawerStateChange = { open -> playerDrawerOpen = open },
                        epgPrograms = epgPrograms,
                        preferredEngine = appSettings.enginePreference,
                        decoderPreference = appSettings.decoderPreference,
                        allowFailover = appSettings.autoFailover,
                        externalDrawerOpen = playerDrawerOpen,
                        onToggleFavorite = { ch ->
                            scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) }
                        },
                        onMarkChannelDead = { ch ->
                            if (appSettings.autoFilterDeadChannels) {
                                DeadChannelFilter.markDead(this@MainActivity, ch.streamUrl)
                            }
                        },
                        onMarkChannelAlive = { ch ->
                            DeadChannelFilter.markAlive(this@MainActivity, ch.streamUrl)
                        }
                    )
                } else {
                    val sectionLabel = NAV_ENTRIES.firstOrNull { it.route == route }?.label ?: "PaMpA-TV"
                    val playlistSummary = "${playlists.size} ${if (playlists.size == 1) "lista activa" else "listas activas"}"

                    Box(modifier = Modifier.fillMaxSize()) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(PampaColors.DeepBlack)
                            .systemBarsPadding()
                    ) {
                        val useSidebar = maxWidth >= 700.dp

                        val contentPane: @Composable () -> Unit = {
                            when (route) {
                                "live" -> ChannelListScreen(
                                    title = "TV en vivo",
                                    channels = visibleChannels,
                                    onPlayChannel = { activeChannel = it },
                                    onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                                    onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                                    onBack = { navigateTo("live") },
                                    externalQuery = if (useSidebar) searchQuery else null,
                                    showCategoryFilter = false,
                                    onOpenAdmin = { navigateTo("admin") },
                                    syncStatusMessage = syncStatusMessage,
                                    isSyncing = isSyncing,
                                    onRetrySync = { app.triggerPlaylistSync() },
                                    epgPrograms = epgPrograms,
                                    omittedDeadCount = omittedDeadCount,
                                    deadScanProgress = if (isScanningDead) deadScanProgress else null,
                                    playlists = playlists,
                                    showPlaylistScrollBar = true
                                )
                                "favorites" -> ChannelListScreen(
                                    title = "Favoritos",
                                    channels = visibleFavorites,
                                    onPlayChannel = { activeChannel = it },
                                    onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                                    onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                                    onBack = { navigateTo("live") },
                                    externalQuery = if (useSidebar) searchQuery else null,
                                    showCategoryFilter = false,
                                    onOpenAdmin = { navigateTo("live") },
                                    epgPrograms = epgPrograms,
                                    omittedDeadCount = (favorites.size - visibleFavorites.size).coerceAtLeast(0),
                                    deadScanProgress = if (isScanningDead) deadScanProgress else null
                                )
                                "history" -> {
                                    val historyIds = history.map { it.channelId }.toSet()
                                    ChannelListScreen(
                                        title = "Historial",
                                        channels = visibleChannels.filter { it.id in historyIds },
                                        onPlayChannel = { activeChannel = it },
                                        onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                                        onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                                        onBack = { navigateTo("live") },
                                        externalQuery = if (useSidebar) searchQuery else null,
                                        showCategoryFilter = false,
                                        onOpenAdmin = { navigateTo("live") },
                                        epgPrograms = epgPrograms
                                    )
                                }
                                "categories" -> ChannelListScreen(
                                    title = "Categorías",
                                    channels = visibleChannels,
                                    onPlayChannel = { activeChannel = it },
                                    onToggleFavorite = { ch -> scope.launch { repository.toggleFavorite(ch.id, !ch.isFavorite) } },
                                    onRemoveDuplicates = { scope.launch { repository.removeDuplicates() } },
                                    onBack = { navigateTo("live") },
                                    externalQuery = if (useSidebar) searchQuery else null,
                                    showCategoryFilter = true,
                                    onOpenAdmin = { navigateTo("admin") },
                                    epgPrograms = epgPrograms,
                                    omittedDeadCount = omittedDeadCount,
                                    deadScanProgress = if (isScanningDead) deadScanProgress else null,
                                    playlists = playlists
                                )
                                "epg" -> EpgGuideScreen(
                                    channels = visibleChannels,
                                    programs = epgPrograms,
                                    onPlayChannel = { activeChannel = it },
                                    onOpenAdmin = { navigateTo("admin") },
                                    onBack = { navigateTo("live") }
                                )
                                "admin" -> AdminPanelScreen(
                                    authManager = authManager,
                                    repository = repository,
                                    onBack = { navigateTo("live") }
                                )
                                "settings" -> SettingsScreen(
                                    hardware = hardware,
                                    settings = appSettings,
                                    onUpdateSettings = { next ->
                                        appSettings = next
                                        saveAppSettings(this@MainActivity, next)
                                    },
                                    onBack = { navigateTo("live") },
                                    deadCount = deadUrls.size,
                                    isScanningDead = isScanningDead,
                                    scanProgressLabel = deadScanProgress,
                                    onScanDeadNow = {
                                        scope.launch {
                                            DeadChannelFilter.scanChannels(this@MainActivity, channels, forceRescan = true)
                                        }
                                    },
                                    onRestoreDeadChannels = {
                                        DeadChannelFilter.clearAll(this@MainActivity)
                                    }
                                )
                            }
                        }

                        if (useSidebar) {
                            // TV Box / Smart TV / Tablet: Persistent left sidebar matching web demo
                            Row(modifier = Modifier.fillMaxSize()) {
                                SidebarPanel(
                                    activeRoute = route,
                                    footerSubtitle = playlistSummary,
                                    onSelect = navigateTo,
                                    modifier = Modifier
                                        .width(226.dp)
                                        .fillMaxHeight()
                                )
                                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    TopAppHeader(
                                        title = sectionLabel,
                                        showMenuButton = false,
                                        showSearch = true,
                                        searchQuery = searchQuery,
                                        onSearchChange = { searchQuery = it },
                                        onOpenMenu = {},
                                        onWatchTv = { navigateTo("live") }
                                    )
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        contentPane()
                                    }
                                }
                            }
                        } else {
                            // Portrait Phone: Top header + content + 4-tab bottom bar + slide-over drawer
                            Box(modifier = Modifier.fillMaxSize()) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    TopAppHeader(
                                        title = sectionLabel,
                                        showMenuButton = true,
                                        showSearch = false,
                                        searchQuery = searchQuery,
                                        onSearchChange = { searchQuery = it },
                                        onOpenMenu = { mobileDrawerOpen = true },
                                        onWatchTv = { navigateTo("live") }
                                    )
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        contentPane()
                                    }
                                    MobileBottomBar(
                                        activeRoute = route,
                                        onSelect = navigateTo
                                    )
                                }

                                if (mobileDrawerOpen) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0xBB000000))
                                                .clickable { mobileDrawerOpen = false }
                                        )
                                        SidebarPanel(
                                            activeRoute = route,
                                            footerSubtitle = playlistSummary,
                                            onSelect = navigateTo,
                                            onCloseDrawer = { mobileDrawerOpen = false },
                                            modifier = Modifier
                                                .width(260.dp)
                                                .fillMaxHeight()
                                                .align(Alignment.CenterStart)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(tween(520)) + scaleOut(tween(560), targetScale = 1.06f)
                    ) {
                        CrumpledPaperSplash(
                            statusText = if (initialSyncDone) "¡Todo listo!" else "Sincronizando listas y canales..."
                        )
                    }
                    }
                }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isMandatoryUpdateActive) {
            return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && isPlayerOpen) {
            if (!isPlayerDrawerOpen) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (onOpenPlayerDrawer != null) {
                            onOpenPlayerDrawer?.invoke()
                            return true
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_CHANNEL_UP,
                    KeyEvent.KEYCODE_PAGE_UP -> {
                        if (onChannelUp != null) {
                            onChannelUp?.invoke()
                            return true
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_CHANNEL_DOWN,
                    KeyEvent.KEYCODE_PAGE_DOWN -> {
                        if (onChannelDown != null) {
                            onChannelDown?.invoke()
                            return true
                        }
                    }
                }
            } else if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (onClosePlayerDrawer != null) {
                    onClosePlayerDrawer?.invoke()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (isMandatoryUpdateActive) {
            return super.onKeyDown(keyCode, event)
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_CHANNEL_UP,
            KeyEvent.KEYCODE_PAGE_UP -> {
                if (isPlayerOpen && onChannelUp != null) {
                    onChannelUp?.invoke()
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            KeyEvent.KEYCODE_CHANNEL_DOWN,
            KeyEvent.KEYCODE_PAGE_DOWN -> {
                if (isPlayerOpen && onChannelDown != null) {
                    onChannelDown?.invoke()
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            KeyEvent.KEYCODE_MENU -> {
                onToggleMenu?.invoke()
                true
            }
            KeyEvent.KEYCODE_GUIDE -> {
                onOpenCategories?.invoke()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}

@Composable
private fun SidebarPanel(
    activeRoute: String,
    footerSubtitle: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onCloseDrawer: (() -> Unit)? = null
) {
    Row(modifier = modifier.background(Color(0xFF070A0F))) {
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.pampatv_logo),
                        contentDescription = "Logo PaMpA-TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, PampaColors.ElectricBlue.copy(alpha = 0.55f), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "PaMpA-TV",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
                if (onCloseDrawer != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .tvFocusBorder(cornerRadiusDp = 8, highlightBackground = true)
                            .clickable { onCloseDrawer() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar menú",
                            tint = PampaColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0x10FFFFFF))
            )

            val initialFocusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                runCatching { initialFocusRequester.requestFocus() }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NAV_ENTRIES.forEach { entry ->
                    val active = activeRoute == entry.route
                    val itemShape = RoundedCornerShape(12.dp)
                    val bgModifier = if (active) {
                        Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        PampaColors.BrandTeal.copy(alpha = 0.28f),
                                        PampaColors.NeonGreen.copy(alpha = 0.10f)
                                    )
                                )
                            )
                            .border(1.dp, PampaColors.ElectricBlue.copy(alpha = 0.35f), itemShape)
                    } else {
                        Modifier
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .then(bgModifier)
                            .then(if (active) Modifier.focusRequester(initialFocusRequester) else Modifier)
                            .tvFocusBorder(cornerRadiusDp = 12, highlightBackground = true)
                            .clickable { onSelect(entry.route) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            tint = if (active) PampaColors.NeonGreen else PampaColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = entry.label,
                            color = if (active) Color.White else PampaColors.TextMuted,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0x10FFFFFF))
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Android TV · TV Box · Móvil", color = Color(0xFFCBD5E1), fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(footerSubtitle, color = Color(0xFF64748B), fontSize = 11.sp, maxLines = 1)
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(Color(0x12FFFFFF))
        )
    }
}

@Composable
private fun TopAppHeader(
    title: String,
    showMenuButton: Boolean,
    showSearch: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenMenu: () -> Unit,
    onWatchTv: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().background(Color(0xEB05070A))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showMenuButton) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .tvFocusBorder(cornerRadiusDp = 10, highlightBackground = true)
                            .clickable { onOpenMenu() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Abrir menú",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            if (showSearch) {
                TvOutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Buscar canales, películas o categorías...", color = Color(0xFF64748B), fontSize = 12.sp, maxLines = 1) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(16.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    cornerRadiusDp = 12,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PampaColors.ElectricBlue,
                        unfocusedBorderColor = PampaColors.BorderHairline,
                        focusedContainerColor = PampaColors.SurfaceDark,
                        unfocusedContainerColor = PampaColors.SurfaceDark,
                        focusedTextColor = PampaColors.TextPrimary,
                        unfocusedTextColor = PampaColors.TextPrimary,
                        cursorColor = PampaColors.NeonGreen
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp)
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(PampaColors.NeonGreen, PampaColors.ElectricBlue)))
                    .tvFocusBorder(cornerRadiusDp = 12)
                    .clickable { onWatchTv() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF041118),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Ver TV",
                    color = Color(0xFF041118),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0x12FFFFFF))
        )
    }
}

@Composable
private fun MobileBottomBar(
    activeRoute: String,
    onSelect: (String) -> Unit
) {
    val tabs = listOf(
        NavEntry("live", "TV", Icons.Rounded.LiveTv),
        NavEntry("admin", "Admin", Icons.Rounded.FolderOpen),
        NavEntry("settings", "Ajustes", Icons.Rounded.Settings)
    )
    Column(modifier = Modifier.fillMaxWidth().background(Color(0xF2070A0F))) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0x18FFFFFF))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val active = activeRoute == tab.route
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .tvFocusBorder(cornerRadiusDp = 8, highlightBackground = true)
                        .clickable { onSelect(tab.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (active) PampaColors.NeonGreen else PampaColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tab.label,
                        color = if (active) PampaColors.NeonGreen else PampaColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
