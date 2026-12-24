package com.pampatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.hardware.HardwareProfile
import com.pampatv.player.data.remote.BufferPreset
import com.pampatv.player.data.remote.ExtensionCompatibilityManager
import com.pampatv.player.ui.theme.PampaColors

@Composable
fun SettingsScreen(
    hardware: HardwareProfile,
    activePreset: BufferPreset,
    onSelectPreset: (BufferPreset) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Configuración y Hardware", color = PampaColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated)) {
                Text("Inicio", color = PampaColors.TextPrimary)
            }
        }

        Text("Perfil de búfer inteligente", color = PampaColors.NeonGreen, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                BufferPreset.FAST to "Rápido",
                BufferPreset.BALANCED to "Equilibrado",
                BufferPreset.STABLE to "Estable"
            ).forEach { (preset, label) ->
                Button(
                    onClick = { onSelectPreset(preset) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (activePreset == preset) PampaColors.NeonGreen else PampaColors.SurfaceElevated
                    )
                ) {
                    Text(label, color = if (activePreset == preset) PampaColors.DeepBlack else PampaColors.TextPrimary)
                }
            }
        }

        Text("Diagnóstico de hardware detectado", color = PampaColors.ElectricBlue, fontWeight = FontWeight.SemiBold)
        Text("Arquitectura principal: ${hardware.primaryAbi} (${hardware.supportedAbis.joinToString()})", color = PampaColors.TextPrimary, fontSize = 13.sp)
        Text("RAM total: ${hardware.totalRamMb} MB · Modo TV Box bajo consumo: ${if (hardware.isLowRamDevice) "Activo" else "No"}", color = PampaColors.TextMuted, fontSize = 13.sp)
        Text("Dispositivo TV/Leanback: ${if (hardware.isTelevision) "Sí" else "Móvil/Tablet"} · OpenGL ES ${hardware.openGlVersion}", color = PampaColors.TextMuted, fontSize = 13.sp)
        Text("Códecs por hardware: ${hardware.hardwareCodecs.joinToString(", ")}", color = PampaColors.TextMuted, fontSize = 13.sp)

        Text("Extensiones oficiales verificadas (SHA-256)", color = PampaColors.ElectricBlue, fontWeight = FontWeight.SemiBold)
        ExtensionCompatibilityManager.registry.forEach { ext ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PampaColors.SurfaceElevated)
                    .padding(12.dp)
            ) {
                Text("${ext.name} ${ext.version}", color = PampaColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                Text("${ext.mavenCoordinate} · ${ext.repository}", color = PampaColors.NeonGreen, fontSize = 11.sp)
                Text(ext.purpose, color = PampaColors.TextMuted, fontSize = 12.sp)
            }
        }
    }
}
