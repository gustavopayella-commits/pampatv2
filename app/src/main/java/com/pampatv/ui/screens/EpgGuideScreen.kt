package com.pampatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.local.EpgProgramEntity
import com.pampatv.player.ui.theme.PampaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EpgGuideScreen(
    programs: List<EpgProgramEntity>,
    onBack: () -> Unit
) {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Guía de Programación EPG", color = PampaColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated)) {
                Text("Inicio", color = PampaColors.TextPrimary)
            }
        }

        if (programs.isEmpty()) {
            Text("Sin datos EPG cargados. Sube un archivo XMLTV o conecta Xtream Codes.", color = PampaColors.TextMuted)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(programs, key = { it.id }) { p ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PampaColors.SurfaceElevated)
                            .padding(14.dp)
                    ) {
                        Text(
                            "${fmt.format(Date(p.startMs))} - ${fmt.format(Date(p.endMs))} · ${p.channelId}",
                            color = PampaColors.ElectricBlue,
                            fontSize = 12.sp
                        )
                        Text(p.title, color = PampaColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        if (p.description.isNotBlank()) {
                            Text(p.description, color = PampaColors.TextMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
