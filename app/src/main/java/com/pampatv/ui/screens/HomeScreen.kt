package com.pampatv.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.pampatv_logo),
                    contentDescription = "Logo PaMpA-TV",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "PaMpA-TV",
                        color = PampaColors.TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Reproductor IPTV Universal · ${if (hardware.isTelevision) "Modo TV / DPAD" else "Modo Táctil"} · ${hardware.maxResolution}",
                        color = PampaColors.TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
            Text(
                text = "Media3 + LibVLC · ${hardware.totalRamMb} MB RAM",
                color = PampaColors.ElectricBlue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 240.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(tiles) { tile ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PampaColors.SurfaceElevated)
                        .tvFocusBorder(reduceAnimations = hardware.isLowRamDevice)
                        .clickable { onNavigate(tile.route) }
                        .padding(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = tile.title,
                                color = PampaColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tile.subtitle,
                                color = PampaColors.TextMuted,
                                fontSize = 12.sp,
                                maxLines = 2
                            )
                        }
                        Text(
                            text = tile.metric,
                            color = PampaColors.NeonGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
