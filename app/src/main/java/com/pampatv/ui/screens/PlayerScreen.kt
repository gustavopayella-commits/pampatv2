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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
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
    onMarkChannelDead: ((ChannelEntity) -> Unit)? = null,
    onMarkChannelAlive: ((ChannelEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val engine = remember { UniversalPlayerEngine(context) }
    val telemetry by engine.telemetry.collectAsState()
    var showDrawer by remember { mutableStateOf(false) }
    var showTechInfo by remember { mutableStateOf(true) }
    var showZapOsd by remember { mutableStateOf(true) }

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
    }

    LaunchedEffect(controlsVisibleTick) {
        if (controlsVisibleTick > 0) {
            showTechInfo = !showTechInfo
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
            userAgent = channel.userAgent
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
            .clickable { showTechInfo = !showTechInfo }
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
        } else if (telemetry.activeEngine == ActiveEngine.LIBVLC && engine.vlcPlayer != null) {
            key(telemetry.sessionId) {
                val activeVlc = engine.vlcPlayer
                AndroidView(
                    factory = { ctx ->
                        VLCVideoLayout(ctx).apply {
                            runCatching { activeVlc?.attachViews(this, null, false, false) }
                        }
                    },
                    onRelease = {
                        runCatching { activeVlc?.detachViews() }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Barra superior responsive (móvil vertical y TV horizontal)
        if (showTechInfo) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC05070A))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column {
                    Text(
                        channel.name,
                        color = PampaColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val curProg = epgInfo.current
                    if (curProg != null) {
                        val timeRange = "${formatEpgTime(curProg.startMs)}–${formatEpgTime(curProg.endMs)}"
                        val nextSuffix = epgInfo.next?.let { " · Sigue: ${it.title}" }.orEmpty()
                        Text(
                            text = "Ahora: ${curProg.title} ($timeRange)$nextSuffix",
                            color = PampaColors.NeonGreen,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "${telemetry.activeEngine.name} · ${channel.protocol} · ${channel.videoCodec}/${channel.audioCodec} · ${telemetry.resolution} · ${bufferProfile.minBufferMs}ms",
                        color = PampaColors.ElectricBlue,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { switchRelative(1) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                    ) { Text("▲ CH+", color = PampaColors.NeonGreen, fontSize = 12.sp, maxLines = 1) }
                    Button(
                        onClick = { switchRelative(-1) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                    ) { Text("▼ CH-", color = PampaColors.NeonGreen, fontSize = 12.sp, maxLines = 1) }
                    Button(
                        onClick = {
                            val next = if (telemetry.activeEngine == ActiveEngine.MEDIA3) ActiveEngine.LIBVLC else ActiveEngine.MEDIA3
                            engine.switchEngine(next)
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                    ) { Text("Motor", color = PampaColors.ElectricBlue, fontSize = 12.sp, maxLines = 1) }
                    Button(
                        onClick = { engine.reconnect() },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                    ) { Text("Reconectar", color = PampaColors.TextPrimary, fontSize = 12.sp, maxLines = 1) }
                    Button(
                        onClick = { showDrawer = !showDrawer },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                    ) { Text("Canales", color = PampaColors.TextPrimary, fontSize = 12.sp, maxLines = 1) }
                    Button(
                        onClick = onClose,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.Danger),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                    ) { Text("Salir", color = Color.White, fontSize = 12.sp, maxLines = 1) }
                }
            }
        }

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
                        text = "▲ Arriba: Siguiente · ▼ Abajo: Anterior",
                        color = PampaColors.ElectricBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Panel lateral de canales para cambio rápido
        if (showDrawer) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(280.dp)
                    .background(Color(0xEE0B1017))
                    .systemBarsPadding()
                    .align(Alignment.CenterEnd)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(allChannels, key = { it.id }) { item ->
                    val itemEpg = remember(item.id, epgPrograms) { matchEpgForChannel(item, epgPrograms).current }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (item.id == channel.id) PampaColors.BrandTeal.copy(alpha = 0.25f) else PampaColors.SurfaceElevated)
                            .tvFocusBorder(cornerRadiusDp = 10, highlightBackground = true)
                            .clickable {
                                onSelectChannel(item)
                                showDrawer = false
                            }
                            .padding(12.dp)
                    ) {
                        Text(item.name, color = PampaColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (itemEpg != null) {
                            Text("Ahora: ${itemEpg.title}", color = PampaColors.NeonGreen, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Text("${item.groupTitle} · ${item.protocol}", color = PampaColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Estado de error / búfer
        if (telemetry.errorMessage != null) {
            val altEngine = if (telemetry.activeEngine == ActiveEngine.LIBVLC) ActiveEngine.MEDIA3 else ActiveEngine.LIBVLC
            val altLabel = if (altEngine == ActiveEngine.MEDIA3) "Probar con Media3" else "Probar con LibVLC"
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
