package com.pampatv.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.remote.XtreamCredentials
import com.pampatv.player.data.repository.IptvRepository
import com.pampatv.player.data.security.AdminAuthManager
import com.pampatv.player.ui.components.TvOutlinedTextField
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors
import kotlinx.coroutines.launch

@Composable
fun AdminPanelScreen(
    authManager: AdminAuthManager,
    repository: IptvRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val loadedPlaylists by repository.playlists.collectAsState(initial = emptyList())
    var unlocked by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }

    // Campos de importación
    var listName by remember { mutableStateOf("Mi Lista IPTV") }
    var m3uUrl by remember { mutableStateOf("") }
    var xtreamHost by remember { mutableStateOf("") }
    var xtreamPort by remember { mutableStateOf("") }
    var xtreamUser by remember { mutableStateOf("") }
    var xtreamPass by remember { mutableStateOf("") }
    var directUrl by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                statusMsg = "Procesando archivo..."
                val res = repository.importFromUri(listName, uri, uri.lastPathSegment ?: "lista.m3u")
                statusMsg = res.fold(
                    onSuccess = { "Importados $it canales correctamente." },
                    onFailure = { "Error: ${it.localizedMessage}" }
                )
                isBusy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .systemBarsPadding()
            .imePadding()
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
                "Panel de Administración",
                color = PampaColors.TextPrimary,
                fontSize = 21.sp,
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

        if (!unlocked) {
            Text(
                "Ingresá la contraseña de administrador para gestionar listas IPTV.",
                color = PampaColors.TextMuted,
                fontSize = 13.sp
            )
            TvOutlinedTextField(
                value = passwordInput,
                onValueChange = { passwordInput = it },
                label = { Text("Contraseña de administrador") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (authManager.verify(passwordInput)) {
                            unlocked = true
                            passwordInput = ""
                            statusMsg = "Acceso autorizado."
                        } else {
                            statusMsg = "Contraseña incorrecta."
                        }
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (authManager.verify(passwordInput)) {
                        unlocked = true
                        passwordInput = ""
                        statusMsg = "Acceso autorizado."
                    } else {
                        statusMsg = "Contraseña incorrecta."
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                modifier = Modifier.fillMaxWidth().tvFocusBorder(cornerRadiusDp = 12)
            ) {
                Text("Desbloquear", color = PampaColors.DeepBlack, fontWeight = FontWeight.SemiBold)
            }
            if (statusMsg.isNotBlank()) Text(statusMsg, color = PampaColors.Danger, fontSize = 13.sp)
            return@Column
        }

        TvOutlinedTextField(
            value = listName,
            onValueChange = { listName = it },
            label = { Text("Nombre de la lista") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )

        // A. Archivo M3U/M3U8/TXT/XMLTV/ZIP
        Button(
            onClick = { filePicker.launch(arrayOf("*/*")) },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = PampaColors.ElectricBlue),
            modifier = Modifier.fillMaxWidth().tvFocusBorder(cornerRadiusDp = 12)
        ) {
            Text("Subir archivo M3U / M3U8 / TXT / XMLTV / ZIP", color = PampaColors.DeepBlack, fontSize = 13.sp)
        }

        // B. URL
        TvOutlinedTextField(
            value = m3uUrl,
            onValueChange = { m3uUrl = it },
            label = { Text("URL HTTP/HTTPS (.m3u / .m3u8)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                scope.launch {
                    isBusy = true
                    statusMsg = "Descargando lista..."
                    val res = repository.importFromUrl(listName, m3uUrl)
                    statusMsg = res.fold(
                        onSuccess = { "Lista URL cargada: $it canales." },
                        onFailure = { "Error URL: ${it.localizedMessage}" }
                    )
                    isBusy = false
                }
            },
            enabled = !isBusy && m3uUrl.isNotBlank(),
            modifier = Modifier.fillMaxWidth().tvFocusBorder(cornerRadiusDp = 12)
        ) { Text(if (isBusy) "Cargando..." else "Cargar desde URL") }

        // C. Xtream Codes
        Spacer(modifier = Modifier.height(6.dp))
        Text("Xtream Codes", color = PampaColors.NeonGreen, fontWeight = FontWeight.SemiBold)
        TvOutlinedTextField(
            value = xtreamHost,
            onValueChange = { xtreamHost = it },
            label = { Text("Servidor") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )
        TvOutlinedTextField(
            value = xtreamPort,
            onValueChange = { xtreamPort = it },
            label = { Text("Puerto (opcional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )
        TvOutlinedTextField(
            value = xtreamUser,
            onValueChange = { xtreamUser = it },
            label = { Text("Usuario") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )
        TvOutlinedTextField(
            value = xtreamPass,
            onValueChange = { xtreamPass = it },
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                scope.launch {
                    isBusy = true
                    statusMsg = "Conectando Xtream..."
                    val res = repository.importFromXtream(listName, XtreamCredentials(xtreamHost, xtreamPort, xtreamUser, xtreamPass))
                    statusMsg = res.fold(
                        onSuccess = { "Xtream Codes cargado: $it canales." },
                        onFailure = { "Error Xtream: ${it.localizedMessage}" }
                    )
                    isBusy = false
                }
            },
            enabled = !isBusy && xtreamHost.isNotBlank() && xtreamUser.isNotBlank() && xtreamPass.isNotBlank(),
            modifier = Modifier.fillMaxWidth().tvFocusBorder(cornerRadiusDp = 12)
        ) { Text(if (isBusy) "Conectando..." else "Conectar Xtream Codes") }

        // D. Conexión directa IP:Puerto
        Spacer(modifier = Modifier.height(6.dp))
        Text("Conexión directa (IP:PUERTO / HLS / DASH / RTSP)", color = PampaColors.NeonGreen, fontWeight = FontWeight.SemiBold)
        TvOutlinedTextField(
            value = directUrl,
            onValueChange = { directUrl = it },
            label = { Text("http://192.168.1.10:8080/live.ts o rtsp://...") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.moveFocus(FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                scope.launch {
                    isBusy = true
                    val res = repository.importDirectStream(listName, directUrl)
                    statusMsg = res.fold(
                        onSuccess = { "Flujo directo agregado." },
                        onFailure = { "Error: ${it.localizedMessage}" }
                    )
                    isBusy = false
                }
            },
            enabled = !isBusy && directUrl.isNotBlank(),
            modifier = Modifier.fillMaxWidth().tvFocusBorder(cornerRadiusDp = 12)
        ) { Text("Agregar conexión directa") }

        if (statusMsg.isNotBlank()) {
            Text(statusMsg, color = PampaColors.ElectricBlue, fontSize = 14.sp)
        }

        if (loadedPlaylists.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Listas cargadas (${loadedPlaylists.size})",
                color = PampaColors.NeonGreen,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
            loadedPlaylists.forEach { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PampaColors.SurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, color = PampaColors.TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${pl.channelCount} canales · ${pl.sourceType}", color = PampaColors.TextMuted, fontSize = 11.sp)
                    }
                    Button(
                        onClick = { scope.launch { repository.deletePlaylist(pl.id) } },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.Danger),
                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                    ) { Text("Eliminar", fontSize = 11.sp, maxLines = 1) }
                }
            }
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                modifier = Modifier.fillMaxWidth().tvFocusBorder(cornerRadiusDp = 12)
            ) {
                Text("Ver TV en vivo", color = PampaColors.DeepBlack, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
