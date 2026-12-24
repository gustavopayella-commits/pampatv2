package com.pampatv.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.remote.XtreamCredentials
import com.pampatv.player.data.repository.IptvRepository
import com.pampatv.player.data.security.AdminAuthManager
import com.pampatv.player.ui.theme.PampaColors
import kotlinx.coroutines.launch

@Composable
fun AdminPanelScreen(
    authManager: AdminAuthManager,
    repository: IptvRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var unlocked by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }

    // Campos de importación
    var listName by remember { mutableStateOf("Mi Lista IPTV") }
    var m3uUrl by remember { mutableStateOf("") }
    var xtreamHost by remember { mutableStateOf("") }
    var xtreamPort by remember { mutableStateOf("8080") }
    var xtreamUser by remember { mutableStateOf("") }
    var xtreamPass by remember { mutableStateOf("") }
    var directUrl by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = repository.importFromUri(listName, uri, uri.lastPathSegment ?: "lista.m3u")
                statusMsg = res.fold(
                    onSuccess = { "Importados $it registros correctamente." },
                    onFailure = { "Error: ${it.localizedMessage}" }
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Panel de Administración", color = PampaColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = PampaColors.SurfaceElevated)) {
                Text("Volver", color = PampaColors.TextPrimary)
            }
        }

        if (!unlocked) {
            Text(
                "Ingresa la clave fija de administrador para gestionar listas IPTV.",
                color = PampaColors.TextMuted
            )
            OutlinedTextField(
                value = passwordInput,
                onValueChange = { passwordInput = it },
                label = { Text("Clave de administrador") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (authManager.verify(passwordInput)) {
                        unlocked = true
                        passwordInput = ""
                        statusMsg = "Acceso autorizado."
                    } else {
                        statusMsg = "Clave incorrecta."
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen)
            ) {
                Text("Desbloquear", color = PampaColors.DeepBlack)
            }
            if (statusMsg.isNotBlank()) Text(statusMsg, color = PampaColors.Danger)
            return@Column
        }

        OutlinedTextField(
            value = listName,
            onValueChange = { listName = it },
            label = { Text("Nombre de la lista") },
            modifier = Modifier.fillMaxWidth()
        )

        // A. Archivo M3U/M3U8/TXT/XMLTV/ZIP
        Button(
            onClick = { filePicker.launch(arrayOf("*/*")) },
            colors = ButtonDefaults.buttonColors(containerColor = PampaColors.ElectricBlue)
        ) {
            Text("Subir archivo M3U / M3U8 / TXT / XMLTV / ZIP", color = PampaColors.DeepBlack)
        }

        // B. URL
        OutlinedTextField(
            value = m3uUrl,
            onValueChange = { m3uUrl = it },
            label = { Text("URL HTTP/HTTPS (.m3u / .m3u8)") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            scope.launch {
                val res = repository.importFromUrl(listName, m3uUrl)
                statusMsg = res.fold(
                    onSuccess = { "Lista URL cargada: $it canales." },
                    onFailure = { "Error URL: ${it.localizedMessage}" }
                )
            }
        }) { Text("Cargar desde URL") }

        // C. Xtream Codes
        Spacer(modifier = Modifier.height(6.dp))
        Text("Xtream Codes", color = PampaColors.NeonGreen, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(value = xtreamHost, onValueChange = { xtreamHost = it }, label = { Text("Servidor") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = xtreamPort, onValueChange = { xtreamPort = it }, label = { Text("Puerto") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = xtreamUser, onValueChange = { xtreamUser = it }, label = { Text("Usuario") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = xtreamPass,
            onValueChange = { xtreamPass = it },
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            scope.launch {
                val res = repository.importFromXtream(listName, XtreamCredentials(xtreamHost, xtreamPort, xtreamUser, xtreamPass))
                statusMsg = res.fold(
                    onSuccess = { "Xtream Codes cargado: $it canales." },
                    onFailure = { "Error Xtream: ${it.localizedMessage}" }
                )
            }
        }) { Text("Conectar Xtream Codes") }

        // D. Conexión directa IP:Puerto
        Spacer(modifier = Modifier.height(6.dp))
        Text("Conexión directa (IP:PUERTO / HLS / DASH / RTSP)", color = PampaColors.NeonGreen, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = directUrl,
            onValueChange = { directUrl = it },
            label = { Text("http://192.168.1.10:8080/live.ts o rtsp://...") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            scope.launch {
                val res = repository.importDirectStream(listName, directUrl)
                statusMsg = res.fold(
                    onSuccess = { "Flujo directo agregado." },
                    onFailure = { "Error: ${it.localizedMessage}" }
                )
            }
        }) { Text("Agregar conexión directa") }

        if (statusMsg.isNotBlank()) {
            Text(statusMsg, color = PampaColors.ElectricBlue, fontSize = 14.sp)
        }
    }
}
