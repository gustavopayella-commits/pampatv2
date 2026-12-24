package com.pampatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors

@Composable
fun ChannelListScreen(
    title: String,
    channels: List<ChannelEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onRemoveDuplicates: () -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(channels, query) {
        if (query.isBlank()) channels
        else channels.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.groupTitle.contains(query, ignoreCase = true) ||
                it.country.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, color = PampaColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRemoveDuplicates,
                    colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated)
                ) {
                    Text("Quitar duplicados", color = PampaColors.ElectricBlue)
                }
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated)
                ) {
                    Text("Inicio", color = PampaColors.TextPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Buscar canal, categoría o país...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Sin canales disponibles. Carga una lista desde Administrar listas.",
                    color = PampaColors.TextMuted,
                    fontSize = 15.sp
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { ch ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(PampaColors.SurfaceElevated)
                            .tvFocusBorder()
                            .clickable { onPlayChannel(ch) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, color = PampaColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${ch.groupTitle} · ${ch.country} · ${ch.protocol} · ${ch.videoCodec}/${ch.audioCodec}",
                                color = PampaColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = { onToggleFavorite(ch) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (ch.isFavorite) PampaColors.NeonGreen else PampaColors.SurfaceDark
                            )
                        ) {
                            Text(
                                if (ch.isFavorite) "Favorito" else "+ Fav",
                                color = if (ch.isFavorite) PampaColors.DeepBlack else PampaColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
