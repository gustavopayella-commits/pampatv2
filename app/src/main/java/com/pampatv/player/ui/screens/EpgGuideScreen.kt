package com.pampatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.local.EpgProgramEntity
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors

@Composable
fun EpgGuideScreen(
    channels: List<ChannelEntity>,
    programs: List<EpgProgramEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onOpenAdmin: () -> Unit,
    onBack: () -> Unit
) {
    val visibleChannels = remember(channels) { channels.filter { !it.isHidden } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .systemBarsPadding()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Guía de programación EPG",
                    color = PampaColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${visibleChannels.size} canales · ${programs.size} programas cargados",
                    color = PampaColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenAdmin,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                    modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                ) {
                    Text("XMLTV", color = PampaColors.ElectricBlue, fontSize = 12.sp, maxLines = 1)
                }
                Button(
                    onClick = onBack,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                    modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                ) {
                    Text("Volver", color = PampaColors.TextPrimary, fontSize = 12.sp, maxLines = 1)
                }
            }
        }

        if (visibleChannels.isEmpty() && programs.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PampaColors.SurfaceElevated)
                    .border(1.dp, PampaColors.BorderHairline, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = PampaColors.ElectricBlue,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    "Sin datos EPG ni canales cargados todavía.",
                    color = PampaColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "Cargá una lista IPTV o un archivo XMLTV desde Admin listas.",
                    color = PampaColors.TextMuted,
                    fontSize = 12.sp
                )
                Button(
                    onClick = onOpenAdmin,
                    colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                    modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
                ) {
                    Text("Cargar lista IPTV", color = PampaColors.DeepBlack, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        } else if (visibleChannels.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(visibleChannels, key = { it.id }) { ch ->
                    val info = remember(ch.id, programs) { matchEpgForChannel(ch, programs) }
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(PampaColors.SurfaceElevated)
                            .tvFocusBorder(cornerRadiusDp = 14, highlightBackground = true)
                            .clickable { onPlayChannel(ch) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    ch.name,
                                    color = PampaColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    ch.groupTitle.ifBlank { "General" },
                                    color = PampaColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PampaColors.NeonGreen.copy(alpha = 0.16f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Ver ${ch.name}",
                                    tint = PampaColors.NeonGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ver", color = PampaColors.NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        val currentProg = info.current
                        if (currentProg != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF070B11))
                                    .border(1.dp, Color(0x10FFFFFF), RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "Ahora · ${formatEpgTime(currentProg.startMs)} - ${formatEpgTime(currentProg.endMs)}",
                                        color = PampaColors.NeonGreen,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "${(info.progress * 100).toInt()}%",
                                        color = PampaColors.NeonGreen,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    currentProg.title,
                                    color = PampaColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (currentProg.description.isNotBlank()) {
                                    Text(
                                        currentProg.description,
                                        color = PampaColors.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color(0x1FFFFFFF))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(info.progress.coerceIn(0f, 1f))
                                            .height(4.dp)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(PampaColors.ElectricBlue, PampaColors.NeonGreen)
                                                )
                                            )
                                    )
                                }
                            }
                        } else {
                            Text(
                                "Sin programación actual vinculada.",
                                color = PampaColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }

                        val nextProg = info.next
                        if (nextProg != null) {
                            Text(
                                "Próximo · ${formatEpgTime(nextProg.startMs)} - ${formatEpgTime(nextProg.endMs)}: ${nextProg.title}",
                                color = PampaColors.ElectricBlue,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(programs, key = { it.id }) { p ->
                    val shape = RoundedCornerShape(12.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(PampaColors.SurfaceElevated)
                            .border(1.dp, PampaColors.BorderHairline, shape)
                            .padding(14.dp)
                    ) {
                        Text(
                            "${formatEpgTime(p.startMs)} - ${formatEpgTime(p.endMs)} · ${p.channelId}",
                            color = PampaColors.ElectricBlue,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            p.title,
                            color = PampaColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (p.description.isNotBlank()) {
                            Text(
                                p.description,
                                color = PampaColors.TextMuted,
                                fontSize = 12.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
