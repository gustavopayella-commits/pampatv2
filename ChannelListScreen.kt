package com.pampatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.local.EpgProgramEntity
import com.pampatv.player.data.local.PlaylistEntity
import com.pampatv.player.ui.components.TvOutlinedTextField
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class EpgMatchInfo(
    val current: EpgProgramEntity? = null,
    val next: EpgProgramEntity? = null,
    val progress: Float = 0f
)

internal fun matchEpgForChannel(
    channel: ChannelEntity,
    programs: List<EpgProgramEntity>,
    nowMs: Long = System.currentTimeMillis()
): EpgMatchInfo {
    if (programs.isEmpty()) return EpgMatchInfo()
    val idLower = channel.tvgId.orEmpty().lowercase()
    val nameLower = (channel.tvgName ?: channel.name).lowercase()
    val chIdLower = channel.id.lowercase()
    val matched = programs
        .filter { p ->
            val target = p.channelId.lowercase()
            (idLower.isNotBlank() && target == idLower) || target == chIdLower || target == nameLower
        }
        .sortedBy { it.startMs }
    val current = matched.firstOrNull { it.startMs <= nowMs && nowMs < it.endMs }
    val next = matched.firstOrNull { it.startMs > nowMs }
    val progress = if (current != null && current.endMs > current.startMs) {
        ((nowMs - current.startMs).toFloat() / (current.endMs - current.startMs).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    return EpgMatchInfo(current = current, next = next, progress = progress)
}

internal fun formatEpgTime(ms: Long): String {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return fmt.format(Date(ms))
}

@Composable
fun ChannelListScreen(
    title: String,
    channels: List<ChannelEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onRemoveDuplicates: () -> Unit,
    onBack: () -> Unit = {},
    externalQuery: String? = null,
    showCategoryFilter: Boolean = true,
    onOpenAdmin: (() -> Unit)? = null,
    syncStatusMessage: String? = null,
    isSyncing: Boolean = false,
    onRetrySync: (() -> Unit)? = null,
    epgPrograms: List<EpgProgramEntity> = emptyList(),
    omittedDeadCount: Int = 0,
    deadScanProgress: String? = null,
    playlists: List<PlaylistEntity> = emptyList(),
    showPlaylistScrollBar: Boolean = false
) {
    var localQuery by remember { mutableStateOf("") }
    val activeQuery = externalQuery ?: localQuery

    var selectedPlaylistId by remember(title) { mutableStateOf("ALL") }
    var expandedPlaylistIds by remember(title) { mutableStateOf(setOf<String>()) }
    var playlistMenuOpen by remember { mutableStateOf(false) }

    val visibleChannelsBase = remember(channels) {
        channels.filter { !it.isHidden }
    }

    val categoryPlaylists = remember(playlists, visibleChannelsBase) {
        val counts = visibleChannelsBase.groupingBy { it.playlistId }.eachCount()
        val enabled = playlists.filter { it.enabled }
        val known = enabled.map { pl ->
            pl.id to pl.name
        }.toMutableList()
        val knownIds = known.map { it.first }.toSet()
        counts.keys.forEach { plId ->
            if (plId !in knownIds) {
                val fallbackName = playlists.firstOrNull { it.id == plId }?.name ?: "Lista IPTV"
                known.add(plId to fallbackName)
            }
        }
        known.map { (id, name) -> Triple(id, name, counts[id] ?: 0) }
            .filter { it.third > 0 || known.size <= 1 }
    }

    val filtered = remember(visibleChannelsBase, activeQuery, selectedPlaylistId, showCategoryFilter, showPlaylistScrollBar) {
        var list = visibleChannelsBase
        if ((showCategoryFilter || showPlaylistScrollBar) && selectedPlaylistId != "ALL") {
            list = list.filter { it.playlistId == selectedPlaylistId }
        }
        if (activeQuery.isNotBlank()) {
            val q = activeQuery.trim()
            list = list.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.groupTitle.contains(q, ignoreCase = true) ||
                    it.country.contains(q, ignoreCase = true) ||
                    it.protocol.contains(q, ignoreCase = true)
            }
        }
        list.sortedBy { it.orderIndex }
    }

    val groupedByPlaylist = remember(showCategoryFilter, filtered, categoryPlaylists) {
        if (!showCategoryFilter) return@remember emptyList<Triple<String, String, List<ChannelEntity>>>()
        val grouped = filtered.groupBy { it.playlistId }
        val result = mutableListOf<Triple<String, String, List<ChannelEntity>>>()
        val used = mutableSetOf<String>()
        categoryPlaylists.forEach { (id, name, _) ->
            val items = grouped[id]
            if (!items.isNullOrEmpty()) {
                result.add(Triple(id, name, items))
                used.add(id)
            }
        }
        grouped.forEach { (id, items) ->
            if (id !in used && items.isNotEmpty()) {
                result.add(Triple(id, "Lista IPTV", items))
            }
        }
        result
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
    ) {
        val isCompact = maxWidth < 600.dp
        val cardMinWidth = when {
            maxWidth >= 980.dp -> 260.dp
            maxWidth >= 600.dp -> 220.dp
            else -> 280.dp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompact) 14.dp else 24.dp, vertical = if (isCompact) 12.dp else 18.dp)
        ) {
            // Section Heading + Controls
            if (isCompact) {
                Text(
                    text = title,
                    color = PampaColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val countSummary = buildString {
                    append("${filtered.size} elementos disponibles")
                    if (omittedDeadCount > 0) append(" · $omittedDeadCount caídos omitidos")
                    if (!deadScanProgress.isNullOrBlank()) append(" · $deadScanProgress")
                }
                Text(
                    text = countSummary,
                    color = PampaColors.TextMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactIconPill(
                        label = "Duplicados",
                        onClick = onRemoveDuplicates
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = title,
                            color = PampaColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val wideCountSummary = buildString {
                            append("${filtered.size} elementos disponibles")
                            if (omittedDeadCount > 0) append(" · $omittedDeadCount caídos omitidos")
                            if (!deadScanProgress.isNullOrBlank()) append(" · $deadScanProgress")
                        }
                        Text(
                            text = wideCountSummary,
                            color = PampaColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CompactIconPill(
                        label = "Limpiar duplicados",
                        onClick = onRemoveDuplicates
                    )
                }
            }

            // Full-width rounded playlist dropdown selector matching screenshot (TV en vivo & Categorías)
            if ((showPlaylistScrollBar || showCategoryFilter) && categoryPlaylists.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val selectedPlaylistLabel = if (selectedPlaylistId == "ALL") {
                    "Todos los canales (${visibleChannelsBase.size})"
                } else {
                    val match = categoryPlaylists.firstOrNull { it.first == selectedPlaylistId }
                    if (match != null) "${match.second} (${match.third})" else "Todos los canales (${visibleChannelsBase.size})"
                }
                PlaylistDropdownSelector(
                    selectedLabel = selectedPlaylistLabel,
                    expanded = playlistMenuOpen,
                    onOpen = { playlistMenuOpen = true },
                    onDismiss = { playlistMenuOpen = false },
                    totalCount = visibleChannelsBase.size,
                    selectedId = selectedPlaylistId,
                    playlists = categoryPlaylists,
                    onSelect = { plId ->
                        selectedPlaylistId = plId
                        if (showCategoryFilter && plId != "ALL" && plId !in expandedPlaylistIds) {
                            expandedPlaylistIds = expandedPlaylistIds + plId
                        }
                        playlistMenuOpen = false
                    }
                )
            }

            // Mobile search input (desktop/TV uses top bar search)
            if (externalQuery == null) {
                Spacer(modifier = Modifier.height(10.dp))
                TvOutlinedTextField(
                    value = localQuery,
                    onValueChange = { localQuery = it },
                    placeholder = { Text("Buscar canal o lista...", color = PampaColors.TextMuted, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = PampaColors.TextMuted, modifier = Modifier.size(18.dp))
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
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                val emptyShape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(emptyShape)
                        .background(PampaColors.SurfaceElevated)
                        .border(1.dp, PampaColors.BorderHairline, emptyShape)
                        .padding(horizontal = 24.dp, vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (!syncStatusMessage.isNullOrBlank()) syncStatusMessage else "No se encontraron canales con el filtro actual.",
                            color = PampaColors.TextMuted,
                            fontSize = 14.sp
                        )
                        if (isCompact) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (onRetrySync != null) {
                                    Button(
                                        onClick = onRetrySync,
                                        enabled = !isSyncing,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.ElectricBlue),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text(
                                            text = if (isSyncing) "Actualizando..." else "Actualizar lista",
                                            color = PampaColors.DeepBlack,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                if (onOpenAdmin != null) {
                                    Button(
                                        onClick = onOpenAdmin,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text("Cargar lista IPTV", color = PampaColors.DeepBlack, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (onRetrySync != null) {
                                    Button(
                                        onClick = onRetrySync,
                                        enabled = !isSyncing,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.ElectricBlue),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text(
                                            text = if (isSyncing) "Actualizando..." else "Actualizar lista",
                                            color = PampaColors.DeepBlack,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                if (onOpenAdmin != null) {
                                    Button(
                                        onClick = onOpenAdmin,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text("Cargar lista IPTV", color = PampaColors.DeepBlack, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = cardMinWidth),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 4.dp, top = 4.dp, end = 4.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showCategoryFilter) {
                        groupedByPlaylist.forEach { (plId, plName, plChannels) ->
                            val isExpanded = (plId in expandedPlaylistIds) ||
                                activeQuery.isNotBlank()
                            item(
                                key = "hdr_$plId",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                val headerShape = RoundedCornerShape(14.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .clip(headerShape)
                                        .background(Color(0xFF0B1017))
                                        .border(
                                            width = 1.dp,
                                            color = if (isExpanded) PampaColors.ElectricBlue.copy(alpha = 0.45f) else Color(0x1AFFFFFF),
                                            shape = headerShape
                                        )
                                        .tvFocusBorder(
                                            cornerRadiusDp = 14,
                                            focusedBorderColor = PampaColors.NeonGreen,
                                            highlightBackground = true
                                        )
                                        .clickable {
                                            expandedPlaylistIds = if (plId in expandedPlaylistIds) {
                                                expandedPlaylistIds - plId
                                            } else {
                                                expandedPlaylistIds + plId
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                                            contentDescription = if (isExpanded) "Plegar lista" else "Desplegar lista",
                                            tint = if (isExpanded) PampaColors.NeonGreen else PampaColors.TextMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.FolderOpen,
                                            contentDescription = null,
                                            tint = PampaColors.ElectricBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = plName,
                                            color = PampaColors.TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${plChannels.size} ${if (plChannels.size == 1) "canal" else "canales"}",
                                        color = PampaColors.TextMuted,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (isExpanded) {
                                items(plChannels, key = { it.id }) { ch ->
                                    val epgInfo = remember(ch.id, epgPrograms) { matchEpgForChannel(ch, epgPrograms) }
                                    DemoChannelCard(
                                        channel = ch,
                                        epgInfo = epgInfo,
                                        onPlay = { onPlayChannel(ch) },
                                        onToggleFavorite = { onToggleFavorite(ch) }
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { ch ->
                            val epgInfo = remember(ch.id, epgPrograms) { matchEpgForChannel(ch, epgPrograms) }
                            DemoChannelCard(
                                channel = ch,
                                epgInfo = epgInfo,
                                onPlay = { onPlayChannel(ch) },
                                onToggleFavorite = { onToggleFavorite(ch) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoChannelCard(
    channel: ChannelEntity,
    epgInfo: EpgMatchInfo,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val cardShape = RoundedCornerShape(16.dp)
    val coroutineScope = rememberCoroutineScope()
    var keyDownActive by remember(channel.id) { mutableStateOf(false) }
    var longPressTriggered by remember(channel.id) { mutableStateOf(false) }
    var holdJob by remember(channel.id) { mutableStateOf<Job?>(null) }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xDF0E141E), Color(0xDF090D14))
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                if (!focusState.isFocused) {
                    holdJob?.cancel()
                    holdJob = null
                    keyDownActive = false
                    longPressTriggered = false
                }
            }
            .onPreviewKeyEvent { keyEvent ->
                val isOkKey = keyEvent.key == Key.DirectionCenter ||
                    keyEvent.key == Key.Enter ||
                    keyEvent.key == Key.NumPadEnter
                if (!isOkKey) {
                    false
                } else when (keyEvent.type) {
                    KeyEventType.KeyDown -> {
                        if (!keyDownActive) {
                            keyDownActive = true
                            longPressTriggered = false
                            holdJob?.cancel()
                            holdJob = coroutineScope.launch {
                                delay(550L)
                                if (keyDownActive && !longPressTriggered) {
                                    longPressTriggered = true
                                    onToggleFavorite()
                                }
                            }
                        }
                        if (keyEvent.nativeKeyEvent.isLongPress && !longPressTriggered) {
                            longPressTriggered = true
                            holdJob?.cancel()
                            holdJob = null
                            onToggleFavorite()
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        holdJob?.cancel()
                        holdJob = null
                        val wasDown = keyDownActive
                        val alreadyFavorited = longPressTriggered
                        keyDownActive = false
                        longPressTriggered = false
                        if (wasDown && !alreadyFavorited) {
                            onPlay()
                        }
                        true
                    }
                    else -> false
                }
            }
            .tvFocusBorder(
                cornerRadiusDp = 16,
                focusedBorderColor = PampaColors.NeonGreen,
                highlightBackground = true,
                trackChildrenFocus = false
            )
            .focusable()
            .clip(cardShape)
            .background(bgBrush)
            .pointerInput(channel.id) {
                detectTapGestures(
                    onTap = { onPlay() },
                    onLongPress = { onToggleFavorite() }
                )
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelBadgeLogo(name = channel.name, logoUrl = channel.logoUrl)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    color = PampaColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${channel.groupTitle.ifBlank { "General" }} · ${channel.country.ifBlank { "Internacional" }}",
                    color = PampaColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${channel.protocol} · ${channel.videoCodec}/${channel.audioCodec}",
                    color = Color(0xFF64748B),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val currentProg = epgInfo.current
        if (currentProg != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Ahora: ${currentProg.title}",
                    color = PampaColors.NeonGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x22FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(epgInfo.progress.coerceIn(0.02f, 1f))
                            .height(3.dp)
                            .background(Brush.horizontalGradient(listOf(PampaColors.NeonGreen, PampaColors.ElectricBlue)))
                    )
                }
                if (epgInfo.next != null) {
                    Text(
                        text = "Sigue: ${epgInfo.next.title}",
                        color = PampaColors.TextMuted,
                        fontSize = 10.sp,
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
                .background(Color(0x12FFFFFF))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "OK: Abrir · Mantener OK: Favorito",
                color = Color(0xFF64748B),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (channel.isFavorite) PampaColors.NeonGreen.copy(alpha = 0.18f) else Color(0xFF070B11))
                    .border(
                        width = 1.dp,
                        color = if (channel.isFavorite) PampaColors.NeonGreen.copy(alpha = 0.45f) else Color(0x1AFFFFFF),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .pointerInput(channel.id) {
                        detectTapGestures(onTap = { onToggleFavorite() })
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (channel.isFavorite) "Quitar de favoritos" else "Agregar a favoritos",
                    tint = if (channel.isFavorite) PampaColors.NeonGreen else Color(0xFFCBD5E1),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ChannelBadgeLogo(name: String, logoUrl: String?) {
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "TV"
        }
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0E2A38), Color(0xFF091B24))
                )
            )
            .border(1.dp, PampaColors.ElectricBlue.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = PampaColors.ElectricBlue,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (!logoUrl.isNullOrBlank() && (logoUrl.startsWith("http://") || logoUrl.startsWith("https://"))) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
            )
        }
    }
}

@Composable
private fun PlaylistDropdownSelector(
    selectedLabel: String,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    totalCount: Int,
    selectedId: String,
    playlists: List<Triple<String, String, Int>>,
    onSelect: (String) -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val menuWidth = maxWidth
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0xFF070B11))
                .border(1.dp, if (expanded) PampaColors.ElectricBlue else Color(0x40FFFFFF), shape)
                .tvFocusBorder(
                    cornerRadiusDp = 16,
                    focusedBorderColor = PampaColors.ElectricBlue,
                    highlightBackground = true
                )
                .clickable { onOpen() }
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = selectedLabel,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 10.dp)
            )
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = "Seleccionar lista",
                tint = Color(0xFFCBD5E1),
                modifier = Modifier.size(22.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier
                .width(menuWidth)
                .background(Color(0xFF0E1520))
        ) {
            DropdownMenuItem(
                text = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Todos los canales ($totalCount)",
                            color = if (selectedId == "ALL") PampaColors.NeonGreen else Color.White,
                            fontSize = 14.sp,
                            fontWeight = if (selectedId == "ALL") FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selectedId == "ALL") {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = PampaColors.NeonGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                onClick = { onSelect("ALL") }
            )
            playlists.forEach { (plId, plName, count) ->
                val isSelected = selectedId == plId
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$plName ($count)",
                                color = if (isSelected) PampaColors.NeonGreen else Color.White,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = PampaColors.NeonGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    onClick = { onSelect(plId) }
                )
            }
        }
    }
}

@Composable
private fun CompactIconPill(
    label: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(PampaColors.SurfaceDark)
            .tvFocusBorder(cornerRadiusDp = 10)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.CleaningServices,
            contentDescription = null,
            tint = PampaColors.ElectricBlue,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = PampaColors.TextPrimary,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}
