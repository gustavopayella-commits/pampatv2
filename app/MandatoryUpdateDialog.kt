package com.pampatv.player.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pampatv.player.R
import com.pampatv.player.data.remote.ApkDownloadResult
import com.pampatv.player.data.remote.AppUpdateInfo
import com.pampatv.player.data.remote.AppUpdateManager
import com.pampatv.player.ui.theme.PampaColors
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun MandatoryUpdateDialog(
    updateInfo: AppUpdateInfo,
    onExitApp: () -> Unit,
    onAlreadyUpToDate: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val updateBtnFocus = remember { FocusRequester() }

    var isDownloading by remember { mutableStateOf(false) }
    var progressPercent by remember { mutableStateOf<Int?>(null) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var awaitingPermission by remember { mutableStateOf(false) }

    // Non-dismissible: pressing Back exits the app instead of entering it
    BackHandler(enabled = true) {
        onExitApp()
    }

    LaunchedEffect(Unit) {
        runCatching { updateBtnFocus.requestFocus() }
    }

    // Resume installer or dismiss once install completes after user returns to the app
    DisposableEffect(lifecycleOwner, downloadedApk, awaitingPermission, updateInfo) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!AppUpdateManager.shouldPromptUpdate(context, updateInfo)) {
                    onAlreadyUpToDate()
                    return@LifecycleEventObserver
                }
                if (awaitingPermission) {
                    val apk = downloadedApk
                    if (apk != null && apk.exists() && AppUpdateManager.canInstallPackages(context)) {
                        awaitingPermission = false
                        statusText = "Abriendo instalador..."
                        AppUpdateManager.markPendingInstall(context, updateInfo)
                        val err = AppUpdateManager.launchInstaller(context, apk)
                        if (err != null) {
                            errorText = err
                            statusText = null
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val startInstallOrAskPermission: (File) -> Unit = { apkFile ->
        if (!AppUpdateManager.canInstallPackages(context)) {
            awaitingPermission = true
            statusText = "Activá \"Instalar aplicaciones desconocidas\" para PaMpA-TV y volvé atrás."
            errorText = null
            val opened = AppUpdateManager.openUnknownSourcesSettings(context)
            if (!opened) {
                errorText = "Habilitá la instalación de apps desconocidas en Ajustes del dispositivo."
            }
        } else {
            AppUpdateManager.markPendingInstall(context, updateInfo)
            statusText = "Abriendo instalador..."
            val err = AppUpdateManager.launchInstaller(context, apkFile)
            if (err != null) {
                errorText = err
                statusText = null
            }
        }
    }

    val startDownload: () -> Unit = {
        if (!isDownloading) {
            val cachedApk = downloadedApk
            if (cachedApk != null && cachedApk.exists()) {
                startInstallOrAskPermission(cachedApk)
            } else {
                isDownloading = true
                errorText = null
                progressPercent = 0
                statusText = "Conectando con Google Drive..."
                scope.launch {
                    when (
                        val outcome = AppUpdateManager.downloadApk(context, updateInfo) { pct, label ->
                            scope.launch(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                progressPercent = pct
                                statusText = label
                            }
                        }
                    ) {
                        is ApkDownloadResult.ReadyToInstall -> {
                            isDownloading = false
                            progressPercent = 100
                            downloadedApk = outcome.apkFile
                            val verLabel = outcome.remoteVersionName?.let { " v$it" }.orEmpty()
                            statusText = "Descarga completa$verLabel. Iniciando instalación..."
                            startInstallOrAskPermission(outcome.apkFile)
                        }
                        is ApkDownloadResult.AlreadyUpToDate -> {
                            isDownloading = false
                            AppUpdateManager.markUpdateNotNeeded(context, updateInfo)
                            onAlreadyUpToDate()
                        }
                        is ApkDownloadResult.Failed -> {
                            isDownloading = false
                            progressPercent = null
                            statusText = null
                            errorText = outcome.message
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF505070A))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF0A0F16))
                .border(1.5.dp, PampaColors.ElectricBlue.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                .padding(horizontal = 28.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Image(
                    painter = painterResource(id = R.drawable.pampatv_logo),
                    contentDescription = "Logo PaMpA-TV",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(2.dp, PampaColors.NeonGreen.copy(alpha = 0.7f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(PampaColors.ElectricBlue)
                        .border(2.dp, Color(0xFF0A0F16), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = Color(0xFF041118),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Actualización obligatoria disponible",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Se detectó una nueva versión (${updateInfo.fileName}) en la carpeta de listas. Para continuar usando PaMpA-TV es obligatorio actualizar la aplicación.",
                color = PampaColors.TextMuted,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Versión instalada: ${AppUpdateManager.installedVersionName(context)}",
                color = Color(0xFF64748B),
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center
            )

            if (isDownloading || statusText != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0F1722))
                        .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isDownloading) {
                        val pct = progressPercent
                        val neonLime = Color(0xFF39FF14)
                        if (pct != null) {
                            LinearProgressIndicator(
                                progress = { (pct / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, neonLime.copy(alpha = 0.7f), RoundedCornerShape(999.dp)),
                                color = neonLime,
                                trackColor = Color(0xFF031005)
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, neonLime.copy(alpha = 0.7f), RoundedCornerShape(999.dp)),
                                color = neonLime,
                                trackColor = Color(0xFF031005)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    statusText?.let { msg ->
                        Text(
                            text = msg,
                            color = PampaColors.NeonGreen,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            errorText?.let { err ->
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = err,
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x33EF4444))
                        .border(1.dp, Color(0x66EF4444), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141B24))
                        .border(1.dp, Color(0x2BFFFFFF), RoundedCornerShape(14.dp))
                        .tvFocusBorder(cornerRadiusDp = 14, highlightBackground = true)
                        .clickable { onExitApp() }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = Color(0xFFCBD5E1),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Salir",
                        color = Color(0xFFCBD5E1),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1.35f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isDownloading) {
                                Brush.horizontalGradient(listOf(Color(0xFF1F3B34), Color(0xFF1A313D)))
                            } else {
                                Brush.horizontalGradient(listOf(PampaColors.NeonGreen, PampaColors.ElectricBlue))
                            }
                        )
                        .focusRequester(updateBtnFocus)
                        .tvFocusBorder(cornerRadiusDp = 14)
                        .clickable(enabled = !isDownloading) { startDownload() }
                        .padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = if (isDownloading) Color(0xFFCBD5E1) else Color(0xFF041118),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isDownloading -> "Descargando..."
                            downloadedApk != null -> "Instalar ahora"
                            errorText != null -> "Reintentar"
                            else -> "Actualizar ahora"
                        },
                        color = if (isDownloading) Color(0xFFCBD5E1) else Color(0xFF041118),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
