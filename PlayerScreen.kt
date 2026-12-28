package com.pampatv.player.ui.screens

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.google.android.exoplayer2.ui.PlayerView as LegacyPlayerView
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.local.EpgProgramEntity
import com.pampatv.player.data.remote.BufferProfile
import com.pampatv.player.data.remote.DecoderPreference
import com.pampatv.player.data.remote.EnginePreference
import com.pampatv.player.data.remote.ExtensionCompatibilityManager
import androidx.compose.ui.graphics.Brush
import com.pampatv.player.player.ActiveEngine
import com.pampatv.player.player.UniversalPlayerEngine
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors
import kotlinx.coroutines.delay
import org.videolan.libvlc.util.VLCVideoLayout

private fun engineDisplayName(engine: ActiveEngine): String = when (engine) {
    ActiveEngine.MEDIA3 -> "Media3"
    ActiveEngine.EXOPLAYER_CLASSIC -> "ExoPlayer clásico"
    ActiveEngine.LIBVLC -> "LibVLC"
}

private fun nextEngineInCycle(current: ActiveEngine): ActiveEngine = when (current) {
    ActiveEngine.MEDIA3 -> ActiveEngine.EXOPLAYER_CLASSIC
    ActiveEngine.EXOPLAYER_CLASSIC -> ActiveEngine.LIBVLC
    ActiveEngine.LIBVLC -> ActiveEngine.MEDIA3
}

@Composable
fun PlayerScreen(
    channel: ChannelEntity,
    allChannels: List<ChannelEntity>,
    bufferProfile: BufferProfile,
    onSelectChannel: (ChannelEntity) -> Unit,
    onClose: () -> Unit,
    onRecordHistory: (ChannelEntity, String) -> Unit,
    onDrawerStateChange: (Boolean) -> Unit = {},
    controlsVisibleTick: Int = 0,
    epgPrograms: List<EpgProgramEntity> = emptyList(),
    preferredEngine: EnginePreference = EnginePreference.AUTO,
    decoderPreference: DecoderPreference = DecoderPreference.AUTO,
    allowFailover: Boolean = true,
    externalDrawerOpen: Boolean = false,
    onToggleFavorite: ((ChannelEntity) -> Unit)? = null,
    onMarkChannelDead: ((ChannelEntity) -> Unit)? = null,
    onMarkChannelAlive: ((ChannelEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val engine = remember { UniversalPlayerEngine(context) }
    val telemetry by engine.telemetry.collectAsState()
    var showDrawer by remember { mutableStateOf(externalDrawerOpen) }
    var showZapOsd by remember { mutableStateOf(true) }
    val drawerListState = rememberLazyListState()
    val activeItemFocus = remember { FocusRequester() }

    LaunchedEffect(externalDrawerOpen) {
        showDrawer = externalDrawerOpen
    }

    val epgInfo = remember(channel.id, epgPrograms) {
        matchEpgForChannel(channel, epgPrograms)
    }

    val currentIndex = remember(allChannels, channel.id) {
        allChannels.indexOfFirst { it.id == channel.id }.coerceAtLeast(0)
    }

    val switchRelative: (Int) -> Unit = { delta ->
        if (allChannels.size > 1) {
            val nextIdx = (currentIndex + delta + allChannels.size) % allChannels.size
            onSelectChannel(allChannels[nextIdx])
        }
    }

    LaunchedEffect(showDrawer) {
        onDrawerStateChange(showDrawer)
        if (showDrawer && allChannels.isNotEmpty()) {
            runCatching { drawerListState.scrollToItem(currentIndex) }
            delay(80L)
            runCatching { activeItemFocus.requestFocus() }
        }
    }

    LaunchedEffect(controlsVisibleTick) {
        if (controlsVisibleTick > 0) {
            showDrawer = !showDrawer
        }
    }

    LaunchedEffect(channel.id, telemetry.isDeadStream, telemetry.isPlaying) {
        when {
            telemetry.isDeadStream -> onMarkChannelDead?.invoke(channel)
            telemetry.isPlaying -> onMarkChannelAlive?.invoke(channel)
        }
    }

    LaunchedEffect(channel.id, preferredEngine, decoderPreference, allowFailover, bufferProfile) {
        showZapOsd = true
        val resolvedEngine = when (preferredEngine) {
            EnginePreference.MEDIA3 -> ActiveEngine.MEDIA3
            EnginePreference.EXOPLAYER_CLASSIC -> ActiveEngine.EXOPLAYER_CLASSIC
            EnginePreference.LIBVLC -> ActiveEngine.LIBVLC
            EnginePreference.AUTO -> {
                if (ExtensionCompatibilityManager.recommendEngineForFormat(channel.protocol, channel.audioCodec) == "LIBVLC") {
                    ActiveEngine.LIBVLC
                } else {
                    ActiveEngine.MEDIA3
                }
            }
        }
        val useHardware = decoderPreference != DecoderPreference.SOFTWARE
        engine.play(
            url = channel.streamUrl,
            buffer = bufferProfile,
            preferredEngine = resolvedEngine,
            allowFailover = allowFailover,
            useHardwareDecode = useHardware,
            userAgent = channel.userAgent,
            referrer = channel.referrer
        )
        onRecordHistory(channel, resolvedEngine.name)
        delay(3000L)
        showZapOsd = false
    }

    DisposableEffect(Unit) {
        onDispose {
            onDrawerStateChange(false)
            engine.release()
        }
    }

    BackHandler(enabled = showDrawer) {
        showDrawer = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { showDrawer = !showDrawer }
    ) {
        if (telemetry.activeEngine == ActiveEngine.MEDIA3 && engine.exoPlayer != null) {
            key(telemetry.sessionId) {
                val activeExo = engine.exoPlayer
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            player = activeExo
                        }
                    },
                    update = { view ->
                        if (view.player !== activeExo) {
                            view.player = activeExo
                        }
                    },
                    onRelease = { view ->
                        view.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else if (telemetry.activeEngine == ActiveEngine.EXOPLAYER_CLASSIC && engine.classicExoPlayer != null) {
            key(telemetry.sessionId) {
                val activeClassic = engine.classicExoPlayer
                AndroidView(
                    factory = { ctx ->
                        LegacyPlayerView(ctx).apply {
                            useController = false
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            player = activeClassic
                        }
                    },
                    update = { view ->
                        if (view.player !== activeClassic) {
                            view.player = activeClassic
                        }
                    },
                    onRelease = { view ->
                        view.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else if (telemetry.activeEngine == ActiveEngine.LIBVLC && engine.vlcPlayer != null) {
            key(telemetry.sessionId) {
                val activeVlc = engine.vlcPlayer
                val activeSession = telemetry.sessionId
                AndroidView(
                    factory = { ctx ->
                        VLCVideoLayout(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            engine.attachVlcLayout(this, activeVlc, activeSession)
                        }
                    },
                    update = { view ->
                        engine.attachVlcLayout(view, activeVlc, activeSession)
                    },
                    onRelease = {
                        engine.detachVlcLayout(activeVlc)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Pantalla de reproducción limpia sin barra superior fija (todo vive en el panel lateral con ▶)

        // Banner OSD flotante de zapping con flechas arriba/abajo
        AnimatedVisibility(
            visible = showZapOsd && !showDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            val osdShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .clip(osdShape)
                    .background(Color(0xE605080D))
                    .border(1.5.dp, PampaColors.NeonGreen.copy(alpha = 0.55f), osdShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(PampaColors.NeonGreen.copy(alpha = 0.16f))
                        .border(1.dp, PampaColors.NeonGreen.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${currentIndex + 1}",
                        color = PampaColors.NeonGreen,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "/${allChannels.size.coerceAtLeast(1)}",
                        color = PampaColors.TextMuted,
                        fontSize = 10.sp
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${channel.groupTitle.ifBlank { "General" }} · ${channel.protocol}",
                        color = PampaColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val zapProg = epgInfo.current
                    if (zapProg != null) {
                        Text(
                            text = "Ahora: ${zapProg.title} (${formatEpgTime(zapProg.startMs)}–${formatEpgTime(zapProg.endMs)})",
                            color = PampaColors.NeonGreen,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0x28FFFFFF))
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
                    Text(
                        text = "▲/▼ Cambiar canal · ▶ Lista de canales",
                        color = PampaColors.ElectricBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Panel lateral de canales (se abre al apretar la flecha derecha ▶)
        if (showDrawer) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(300.dp)
                    .background(Color(0xF0070B11))
                    .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                    .systemBarsPadding()
                    .align(Alignment.CenterEnd)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Canales (${allChannels.size})",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "◀ Izquierda o Atrás: ocultar · OK: elegir",
                        color = PampaColors.TextMuted,
                        fontSize = 10.5.sp,
                        maxLines = 1
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onToggleFavorite != null) {
                        Box(
                            modifier = Modifier
                                .tvFocusBorder(cornerRadiusDp = 10, focusedBorderColor = PampaColors.ElectricBlue, highlightBackground = true)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (channel.isFavorite) PampaColors.NeonGreen.copy(alpha = 0.18f) else PampaColors.SurfaceElevated)
                                .clickable { onToggleFavorite(channel) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (channel.isFavorite) "★ Fav" else "☆ Fav",
                                color = if (channel.isFavorite) PampaColors.NeonGreen else Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .tvFocusBorder(cornerRadiusDp = 10, focusedBorderColor = PampaColors.ElectricBlue, highlightBackground = true)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PampaColors.SurfaceElevated)
                            .clickable {
                                engine.switchEngine(nextEngineInCycle(telemetry.activeEngine))
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = engineDisplayName(telemetry.activeEngine),
                            color = PampaColors.ElectricBlue,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .tvFocusBorder(cornerRadiusDp = 10, highlightBackground = true)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PampaColors.SurfaceElevated)
                            .clickable { engine.reconnect() }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text("Recargar", color = PampaColors.TextPrimary, fontSize = 11.5.sp, maxLines = 1)
                    }
                    Box(
                        modifier = Modifier
                            .tvFocusBorder(cornerRadiusDp = 10, focusedBorderColor = PampaColors.Danger, highlightBackground = true)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PampaColors.Danger)
                            .clickable { onClose() }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text("Salir", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                LazyColumn(
                    state = drawerListState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(allChannels, key = { _, it -> it.id }) { idx, item ->
                        val isCurrent = item.id == channel.id
                        val itemEpg = remember(item.id, epgPrograms) { matchEpgForChannel(item, epgPrograms).current }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (isCurrent) Modifier.focusRequester(activeItemFocus) else Modifier)
                                .tvFocusBorder(cornerRadiusDp = 10, highlightBackground = true)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isCurrent) PampaColors.BrandTeal.copy(alpha = 0.25f) else PampaColors.SurfaceElevated)
                                .clickable {
                                    onSelectChannel(item)
                                    showDrawer = false
                                }
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "${idx + 1}. ${item.name}",
                                color = PampaColors.TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (itemEpg != null) {
                                Text("Ahora: ${itemEpg.title}", color = PampaColors.NeonGreen, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            } else {
                                Text("${item.groupTitle} · ${item.protocol}", color = PampaColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Aviso discreto solo cuando está reconectando tras un microcorte
        if (telemetry.isBuffering && telemetry.retryCount > 0 && telemetry.errorMessage == null) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCC05080D))
                    .border(1.dp, PampaColors.ElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Reconectando (${telemetry.retryCount})…",
                    color = PampaColors.ElectricBlue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Estado de error / búfer
        if (telemetry.errorMessage != null) {
            val altEngine = nextEngineInCycle(telemetry.activeEngine)
            val altLabel = "Probar con ${engineDisplayName(altEngine)}"
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xEE0B1017))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(telemetry.errorMessage ?: "", color = PampaColors.Danger, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { engine.switchEngine(altEngine, failover = true) },
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                    ) {
                        Text(altLabel, color = PampaColors.DeepBlack, fontSize = 12.sp, maxLines = 1)
                    }
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                    ) {
                        Text("Volver", color = PampaColors.TextPrimary, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
