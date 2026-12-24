package com.pampatv.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.R
import com.pampatv.player.data.hardware.HardwareProfile
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors

data class HomeTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val metric: String
)

@Composable
fun HomeScreen(
    hardware: HardwareProfile,
    liveCount: Int,
    vodCount: Int,
    seriesCount: Int,
    favCount: Int,
    playlistCount: Int,
    onNavigate: (String) -> Unit
) {
    val tiles = listOf(
        HomeTile("live", "TV en vivo", "Canales IPTV, búsqueda rápida y favoritos", "$liveCount canales"),
        HomeTile("movies", "Películas", "Catálogo VOD HD, Full HD y 4K", "$vodCount títulos"),
        HomeTile("series", "Series", "Temporadas y episodios organizados", "$seriesCount episodios"),
        HomeTile("favorites", "Favoritos", "Acceso directo con control remoto", "$favCount guardados"),
        HomeTile("history", "Historial", "Reproducción reciente", "Últimos 50"),
        HomeTile("epg", "Guía EPG", "Programación XMLTV actual y próxima", "Auto-sync"),
        HomeTile("admin", "Administrar listas", "M3U, M3U8, TXT, ZIP, Xtream e IP:Puerto", "$playlistCount listas"),
        HomeTile("settings", "Configuración", "Búfer, Media3/LibVLC y hardware", hardware.primaryAbi)
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .systemBarsPadding()
    ) {
        val isCompact = maxWidth < 600.dp
        val horizontalPad = if (isCompact) 16.dp else 28.dp
        val verticalPad = if (isCompact) 14.dp else 22.dp
        val cardMinWidth = if (isCompact) 152.dp else 230.dp
        val cardHeight = if (isCompact) 118.dp else 128.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = verticalPad)
        ) {
            if (isCompact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.pampatv_logo),
                        contentDescription = "Logo PaMpA-TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, PampaColors.ElectricBlue.copy(alpha = 0.6f), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PaMpA-TV",
                            color = PampaColors.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (hardware.isTelevision) "Modo TV / DPAD" else "Modo Táctil"} · ${hardware.maxResolution}",
                            color = PampaColors.TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Media3 + LibVLC · ${hardware.totalRamMb} MB RAM",
                            color = PampaColors.ElectricBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.pampatv_logo),
                        contentDescription = "Logo PaMpA-TV",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, PampaColors.ElectricBlue.copy(alpha = 0.6f), CircleShape)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PaMpA-TV",
                            color = PampaColors.TextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Reproductor IPTV Universal · ${if (hardware.isTelevision) "Modo TV / DPAD" else "Modo Táctil"} · ${hardware.maxResolution}",
                            color = PampaColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = "Media3 + LibVLC · ${hardware.totalRamMb} MB RAM",
                        color = PampaColors.ElectricBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isCompact) 18.dp else 24.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = cardMinWidth),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 16.dp)
            ) {
                items(tiles) { tile ->
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight)
                            .clip(shape)
                            .background(PampaColors.SurfaceElevated)
                            .border(1.dp, PampaColors.BorderHairline, shape)
                            .tvFocusBorder(reduceAnimations = hardware.isLowRamDevice)
                            .clickable { onNavigate(tile.route) }
                            .padding(if (isCompact) 14.dp else 18.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = tile.title,
                                    color = PampaColors.TextPrimary,
                                    fontSize = if (isCompact) 15.sp else 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = tile.subtitle,
                                    color = PampaColors.TextMuted,
                                    fontSize = if (isCompact) 11.sp else 12.sp,
                                    lineHeight = if (isCompact) 14.sp else 16.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = tile.metric,
                                color = PampaColors.NeonGreen,
                                fontSize = if (isCompact) 11.sp else 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
