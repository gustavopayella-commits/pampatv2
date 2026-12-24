package com.pampatv.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.hardware.HardwareProfile
import com.pampatv.player.data.remote.BufferPreset
import com.pampatv.player.data.remote.ExtensionCompatibilityManager
import com.pampatv.player.ui.components.tvFocusBorder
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
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Configuración y Hardware",
                color = PampaColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated),
                modifier = Modifier.tvFocusBorder(cornerRadiusDp = 12)
            ) {
                Text("Volver", color = PampaColors.TextPrimary, fontSize = 13.sp, maxLines = 1)
            }
        }

        Text("Perfil de búfer inteligente", color = PampaColors.NeonGreen, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                BufferPreset.FAST to "Rápido",
                BufferPreset.BALANCED to "Equilibrado",
                BufferPreset.STABLE to "Estable"
            ).forEach { (preset, label) ->
                Button(
                    onClick = { onSelectPreset(preset) },
                    modifier = Modifier.weight(1f).tvFocusBorder(cornerRadiusDp = 12),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (activePreset == preset) PampaColors.NeonGreen else PampaColors.SurfaceElevated
                    )
                ) {
                    Text(
                        label,
                        color = if (activePreset == preset) PampaColors.DeepBlack else PampaColors.TextPrimary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Text("Diagnóstico de hardware detectado", color = PampaColors.ElectricBlue, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        val diagShape = RoundedCornerShape(12.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(diagShape)
                .background(PampaColors.SurfaceElevated)
                .tvFocusBorder(cornerRadiusDp = 12, highlightBackground = true)
                .focusable()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Arquitectura: ${hardware.primaryAbi} (${hardware.supportedAbis.joinToString()})", color = PampaColors.TextPrimary, fontSize = 13.sp)
            Text("RAM total: ${hardware.totalRamMb} MB · Bajo consumo: ${if (hardware.isLowRamDevice) "Activo" else "No"}", color = PampaColors.TextMuted, fontSize = 12.sp)
            Text("Tipo: ${if (hardware.isTelevision) "TV / Leanback" else "Móvil / Tablet"} · OpenGL ES ${hardware.openGlVersion}", color = PampaColors.TextMuted, fontSize = 12.sp)
            Text("Códecs HW: ${hardware.hardwareCodecs.joinToString(", ")}", color = PampaColors.TextMuted, fontSize = 12.sp)
        }

        Text("Extensiones oficiales verificadas (SHA-256)", color = PampaColors.ElectricBlue, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        ExtensionCompatibilityManager.registry.forEach { ext ->
            val shape = RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(PampaColors.SurfaceElevated)
                    .tvFocusBorder(cornerRadiusDp = 12, highlightBackground = true)
                    .focusable()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("${ext.name} ${ext.version}", color = PampaColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("${ext.mavenCoordinate} · ${ext.repository}", color = PampaColors.NeonGreen, fontSize = 11.sp)
                Text(ext.purpose, color = PampaColors.TextMuted, fontSize = 12.sp)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
