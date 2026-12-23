package com.pampatv.iptv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.iptv.R
import com.pampatv.iptv.data.AppDatabase
import com.pampatv.iptv.util.HardwareCompatibility
import com.pampatv.iptv.util.PanelAuthManager

private val VoidBlack = Color(0xFF05070B)
private val PanelObsidian = Color(0xFF101724)
private val NeonGreen = Color(0xFF00FF87)
private val ElectricBlue = Color(0xFF00D4FF)

@Composable
fun PaMpATvTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = NeonGreen,
        secondary = ElectricBlue,
        background = VoidBlack,
        surface = PanelObsidian,
        onPrimary = VoidBlack,
        onBackground = Color(0xFFF1F5F9),
        onSurface = Color(0xFFF1F5F9)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun PaMpATvHomeScreen(
    database: AppDatabase,
    deviceProfile: HardwareCompatibility.DeviceProfile,
    remoteAction: String?,
    onConsumeRemoteAction: () -> Unit
) {
    var selectedSection by remember { mutableStateOf("Inicio") }
    var panelUnlocked by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }

    val channels by database.iptvDao().observeChannels().collectAsState(initial = emptyList())
    val playlists by database.iptvDao().observePlaylists().collectAsState(initial = emptyList())

    val sections = listOf(
        "Inicio", "TV en vivo", "Películas", "Series", "Favoritos",
        "Historial", "Categorías", "Guía EPG", "Listas IPTV", "Configuración"
    )

    LaunchedEffect(remoteAction) {
        if (remoteAction != null) {
            onConsumeRemoteAction()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.pampatv_logo),
                contentDescription = "PaMpATv Logo",
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, ElectricBlue, CircleShape)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "PaMpATv",
                    color = NeonGreen,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ABI: ${deviceProfile.abi} · RAM: ${deviceProfile.totalRamMb} MB · ${deviceProfile.recommendedMode}",
                    color = ElectricBlue,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (selectedSection == "Listas IPTV" && !panelUnlocked) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = PanelObsidian,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Panel de listas bloqueado",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Contraseña") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (authError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(authError!!, color = Color(0xFFF87171), fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (PanelAuthManager.verifyPassword(passwordInput)) {
                                    panelUnlocked = true
                                    passwordInput = ""
                                    authError = null
                                } else {
                                    authError = "Contraseña incorrecta."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = VoidBlack)
                        ) {
                            Text("Desbloquear")
                        }
                        OutlinedButton(onClick = { selectedSection = "Inicio" }) {
                            Text("Volver", color = Color.White)
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(sections) { section ->
                    val status = when (section) {
                        "TV en vivo" -> "${channels.size} canales"
                        "Listas IPTV" -> if (panelUnlocked) "${playlists.size} listas (desbloqueado)" else "Protegido"
                        else -> if (channels.isEmpty()) "Sin listas" else "Listo"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PanelObsidian,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (section == selectedSection) NeonGreen.copy(alpha = 0.6f)
                                else Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedSection = section }
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(section, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(status, color = if (section == "Listas IPTV" && !panelUnlocked) ElectricBlue else NeonGreen)
                        }
                    }
                }
            }
        }
    }
}
