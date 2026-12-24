package com.pampatv.player.ui.screens

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.remote.BufferProfile
import com.pampatv.player.player.ActiveEngine
import com.pampatv.player.player.UniversalPlayerEngine
import com.pampatv.player.ui.theme.PampaColors
import org.videolan.libvlc.util.VLCVideoLayout

@Composable
fun PlayerScreen(
    channel: ChannelEntity,
    allChannels: List<ChannelEntity>,
    bufferProfile: BufferProfile,
    onSelectChannel: (ChannelEntity) -> Unit,
    onClose: () -> Unit,
    onRecordHistory: (ChannelEntity, String) -> Unit
) {
    val context = LocalContext.current
    val engine = remember { UniversalPlayerEngine(context) }
    val telemetry by engine.telemetry.collectAsState()
    var showDrawer by remember { mutableStateOf(false) }
    var showTechInfo by remember { mutableStateOf(true) }

    LaunchedEffect(channel.id) {
        engine.play(
            url = channel.streamUrl,
            buffer = bufferProfile,
            preferredEngine = ActiveEngine.MEDIA3,
            allowFailover = true,
            useHardwareDecode = true,
            userAgent = channel.userAgent
        )
        onRecordHistory(channel, "MEDIA3")
    }

    DisposableEffect(Unit) {
        onDispose { engine.release() }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (telemetry.activeEngine == ActiveEngine.MEDIA3 && engine.exoPlayer != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view -> view.player = engine.exoPlayer },
                modifier = Modifier.fillMaxSize()
            )
        } else if (telemetry.activeEngine == ActiveEngine.LIBVLC && engine.vlcPlayer != null) {
            AndroidView(
                factory = { ctx ->
                    VLCVideoLayout(ctx).apply {
                        engine.vlcPlayer?.attachViews(this, null, false, false)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Barra superior de información técnica
        if (showTechInfo) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xAA05070A))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .align(Alignment.TopStart),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(channel.name, color = PampaColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${telemetry.activeEngine.name} · ${channel.protocol} · ${channel.videoCodec}/${channel.audioCodec} · ${telemetry.resolution} · Búfer ${bufferProfile.minBufferMs}ms",
                        color = PampaColors.ElectricBlue,
                        fontSize = 12.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val next = if (telemetry.activeEngine == ActiveEngine.MEDIA3) ActiveEngine.LIBVLC else ActiveEngine.MEDIA3
                            engine.switchEngine(next)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated)
                    ) { Text("Cambiar motor", color = PampaColors.NeonGreen) }
                    Button(
                        onClick = { engine.reconnect() },
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated)
                    ) { Text("Reconectar", color = PampaColors.TextPrimary) }
                    Button(
                        onClick = { showDrawer = !showDrawer },
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated)
                    ) { Text("Canales", color = PampaColors.TextPrimary) }
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.Danger)
                    ) { Text("Salir", color = Color.White) }
                }
            }
        }

        // Panel lateral de canales para cambio rápido
        if (showDrawer) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(300.dp)
                    .background(Color(0xEE0B1017))
                    .align(Alignment.CenterEnd)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(allChannels, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (item.id == channel.id) PampaColors.BrandTeal.copy(alpha = 0.25f) else PampaColors.SurfaceElevated)
                            .clickable {
                                onSelectChannel(item)
                                showDrawer = false
                            }
                            .padding(12.dp)
                    ) {
                        Text(item.name, color = PampaColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("${item.groupTitle} · ${item.protocol}", color = PampaColors.TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }

        // Estado de error / búfer
        if (telemetry.errorMessage != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xDD0B1017))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(telemetry.errorMessage ?: "", color = PampaColors.Danger, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Button(onClick = { engine.switchEngine(ActiveEngine.LIBVLC, failover = true) }) {
                    Text("Probar con LibVLC")
                }
            }
        }
    }
}
