Skip to main content

Nexus IPTV Player
Gemini
Gemini Helium
Ran for 2min 39s

Worked for 2min 39s
Listo: encontré CA.m3u (798 canales) dentro de la carpeta de Google Drive (1JE-VhX37lf_Nk8EkcjNLkLeHAMB2oPTJ) y dejé configurado el escaneo automático tanto en la app Web como en Android TV Box. Cualquier lista (.m3u, .m3u8, .txt) o guía EPG (.xml, .xmltv) que agregues más adelante a esa carpeta se cargará sola al actualizar.
También se reactivó la contraseña conver88 para entrar al panel de administrador en ambas versiones (en TV Box el teclado espera a que presiones OK sobre el campo para abrirse). Además, la app quedó probada con el servidor local y con la compilación Web sin errores.
Medidas de protección aplicadas:
La contraseña del panel no se guarda en texto plano: se valida con un hash con sal en el servidor (y en la app Android) usando una sesión temporal en memoria que se borra al cerrar o bloquear el panel.
Las rutas para cargar listas externas exigen sesión iniciada, tienen límite de solicitudes por minuto y tope de tamaño de descarga.
Se bloquean direcciones privadas o locales para que el cargador solo acceda a enlaces públicos de internet.
Archivos Android para subir a GitHub:
app/src/main/java/com/pampatv/player/data/security/AdminAuthManager.kt
app/src/main/java/com/pampatv/player/data/repository/IptvRepository.kt
app/src/main/java/com/pampatv/player/ui/screens/AdminPanelScreen.kt
app/src/main/java/com/pampatv/player/MainActivity.kt
ese menu se ve así nonse ve completo
Screenshot_20261225-164236.png
Screenshot_20261225-164236.png
Gemini Helium
Ran for 1min 45s

Worked for 1min 46s
Ya corregí el menú Configuración y Hardware en la app Android: se quitó el relleno duplicado de barras del sistema, se ajustó el espacio vertical para que la última tarjeta (AndroidX WorkManager 2.10.0) no quede cortada detrás de la barra inferior (manteniendo el desplazamiento vertical en pantallas más chicas) y se ajustaron los bordes de los botones Volver, Rápido, Equilibrado y Estable para que no aparezca el recuadro separado alrededor.
Archivo Android para subir a GitHub:
app/src/main/java/com/pampatv/player/ui/screens/SettingsScreen.kt
pero también falta esa parte
Screenshot_20261225-164747.png
Screenshot_20261225-164747.png
Gemini Helium
Ran for 1min 54s

Worked for 1min 54s
Listo: agregué en la app Android todo el bloque que faltaba del menú Configuración para que coincida con la versión Web: Motor de reproducción universal (Automático / Media3 / LibVLC), Decodificación (Auto / Hardware / Software), las 4 casillas (Failover automático, Calidad adaptativa, Modo TV Box de baja RAM y Reducir animaciones) y Conexión inteligente y búfer con botón Aplicar recomendado, perfiles Rápido / Equilibrado / Estable / Personalizado, controles deslizantes de Búfer mínimo y Búfer máximo (también ajustables con flechas izquierda/derecha del control remoto) y el resumen de valores.
Todos los ajustes se guardan en el dispositivo y se aplican realmente al reproductor al abrir canales.
Archivos Android para subir a GitHub:
app/src/main/java/com/pampatv/player/data/remote/SmartConnectionManager.kt
app/src/main/java/com/pampatv/player/ui/screens/SettingsScreen.kt
app/src/main/java/com/pampatv/player/ui/screens/PlayerScreen.kt
app/src/main/java/com/pampatv/player/MainActivity.kt
en el tv box la lista de canales aparecen en epg y nonen TV en vivo
Gemini Helium
Ran for 1min 12s

Worked for 1min 12s
Encontré el problema: en pantallas anchas como TV Box (>= 600 dp), el selector de orden (Orden original) en TV en vivo tenía ancho completo sin límite dentro del encabezado y empujaba la grilla de canales fuera de la pantalla (por eso sí se veían en Guía EPG, que no usa ese selector).
Ya lo corregí para que el encabezado ocupe solo el ancho necesario, quité el relleno duplicado de barras del sistema y dejé los bordes de foco más limpios para que la grilla de canales se muestre completa en TV en vivo (y también en Favoritos, Historial y Categorías).
Archivo Android para subir a GitHub:
app/src/main/java/com/pampatv/player/ui/screens/ChannelListScreen.kt
pasame el archivo para copia
Gemini Helium
Ran for 31s

Worked for 31s
Aquí tenés el archivo completo app/src/main/java/com/pampatv/player/ui/screens/ChannelListScreen.kt listo para copiar:
Kotlin
package com.pampatv.player.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.local.EpgProgramEntity
import com.pampatv.player.ui.components.TvOutlinedTextField
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class EpgMatchInfo(
    val current: EpgProgramEntity? = null,
    val next: EpgProgramEntity? = null,
    val progress: Float = 0f
)

internal fun matchEpgForChannel(
    channel: ChannelEntity,
    programs: List<EpgProgramEntity>,
    nowMs: Long = System.currentTimeMillis()
): EpgMatchInfo {
    if (programs.isEmpty()) return EpgMatchInfo()
    val idLower = channel.tvgId.orEmpty().lowercase()
    val nameLower = (channel.tvgName ?: channel.name).lowercase()
    val chIdLower = channel.id.lowercase()
    val matched = programs
        .filter { p ->
            val target = p.channelId.lowercase()
            (idLower.isNotBlank() && target == idLower) || target == chIdLower || target == nameLower
        }
        .sortedBy { it.startMs }
    val current = matched.firstOrNull { it.startMs <= nowMs && nowMs < it.endMs }
    val next = matched.firstOrNull { it.startMs > nowMs }
    val progress = if (current != null && current.endMs > current.startMs) {
        ((nowMs - current.startMs).toFloat() / (current.endMs - current.startMs).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    return EpgMatchInfo(current = current, next = next, progress = progress)
}

internal fun formatEpgTime(ms: Long): String {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return fmt.format(Date(ms))
}

@Composable
fun ChannelListScreen(
    title: String,
    channels: List<ChannelEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onRemoveDuplicates: () -> Unit,
    onBack: () -> Unit = {},
    externalQuery: String? = null,
    showCategoryFilter: Boolean = true,
    onOpenAdmin: (() -> Unit)? = null,
    syncStatusMessage: String? = null,
    isSyncing: Boolean = false,
    onRetrySync: (() -> Unit)? = null,
    epgPrograms: List<EpgProgramEntity> = emptyList()
) {
    var localQuery by remember { mutableStateOf("") }
    val activeQuery = externalQuery ?: localQuery

    var selectedGroup by remember(title) { mutableStateOf("Todas") }
    var sortMode by remember { mutableStateOf("default") }
    var groupMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val groups = remember(channels) {
        val list = linkedSetOf("Todas")
        channels.forEach { ch ->
            if (ch.groupTitle.isNotBlank()) list.add(ch.groupTitle)
        }
        list.toList()
    }

    val filtered = remember(channels, activeQuery, selectedGroup, sortMode) {
        var list = channels.filter { !it.isHidden }
        if (showCategoryFilter && selectedGroup != "Todas") {
            list = list.filter { it.groupTitle == selectedGroup }
        }
        if (activeQuery.isNotBlank()) {
            val q = activeQuery.trim()
            list = list.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.groupTitle.contains(q, ignoreCase = true) ||
                    it.country.contains(q, ignoreCase = true) ||
                    it.protocol.contains(q, ignoreCase = true)
            }
        }
        when (sortMode) {
            "name" -> list.sortedBy { it.name.lowercase() }
            "group" -> list.sortedBy { it.groupTitle.lowercase() }
            else -> list.sortedBy { it.orderIndex }
        }
    }

    val sortLabel = when (sortMode) {
        "name" -> "Orden: A–Z"
        "group" -> "Orden: Categoría"
        else -> "Orden original"
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
    ) {
        val isCompact = maxWidth < 600.dp
        val cardMinWidth = when {
            maxWidth >= 980.dp -> 260.dp
            maxWidth >= 600.dp -> 220.dp
            else -> 280.dp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompact) 14.dp else 24.dp, vertical = if (isCompact) 12.dp else 18.dp)
        ) {
            // Section Heading + Controls
            if (isCompact) {
                Text(
                    text = title,
                    color = PampaColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${filtered.size} elementos disponibles",
                    color = PampaColors.TextMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactSelectButton(
                        label = sortLabel,
                        onClick = { sortMenuOpen = true },
                        modifier = Modifier.weight(1f),
                        menuExpanded = sortMenuOpen,
                        onDismiss = { sortMenuOpen = false }
                    ) {
                        DropdownMenuItem(text = { Text("Orden original") }, onClick = { sortMode = "default"; sortMenuOpen = false })
                        DropdownMenuItem(text = { Text("Ordenar: A–Z") }, onClick = { sortMode = "name"; sortMenuOpen = false })
                        DropdownMenuItem(text = { Text("Ordenar: Categoría") }, onClick = { sortMode = "group"; sortMenuOpen = false })
                    }
                    CompactIconPill(
                        label = "Duplicados",
                        onClick = onRemoveDuplicates
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = title,
                            color = PampaColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filtered.size} elementos disponibles",
                            color = PampaColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactSelectButton(
                            label = sortLabel,
                            onClick = { sortMenuOpen = true },
                            fillWidth = false,
                            menuExpanded = sortMenuOpen,
                            onDismiss = { sortMenuOpen = false }
                        ) {
                            DropdownMenuItem(text = { Text("Orden original") }, onClick = { sortMode = "default"; sortMenuOpen = false })
                            DropdownMenuItem(text = { Text("Ordenar: A–Z") }, onClick = { sortMode = "name"; sortMenuOpen = false })
                            DropdownMenuItem(text = { Text("Ordenar: Categoría") }, onClick = { sortMode = "group"; sortMenuOpen = false })
                        }
                        CompactIconPill(
                            label = "Limpiar duplicados",
                            onClick = onRemoveDuplicates
                        )
                    }
                }
            }

            // Mobile search input (desktop/TV uses top bar search)
            if (externalQuery == null) {
                Spacer(modifier = Modifier.height(10.dp))
                TvOutlinedTextField(
                    value = localQuery,
                    onValueChange = { localQuery = it },
                    placeholder = { Text("Buscar canal o categoría...", color = PampaColors.TextMuted, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = PampaColors.TextMuted, modifier = Modifier.size(18.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    cornerRadiusDp = 12,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PampaColors.ElectricBlue,
                        unfocusedBorderColor = PampaColors.BorderHairline,
                        focusedContainerColor = PampaColors.SurfaceDark,
                        unfocusedContainerColor = PampaColors.SurfaceDark,
                        focusedTextColor = PampaColors.TextPrimary,
                        unfocusedTextColor = PampaColors.TextPrimary,
                        cursorColor = PampaColors.NeonGreen
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Single-row compact Category dropdown (never expands vertically)
            if (showCategoryFilter && groups.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                CompactSelectButton(
                    label = if (selectedGroup == "Todas") "Todas las categorías" else selectedGroup,
                    onClick = { groupMenuOpen = true },
                    modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(240.dp),
                    menuExpanded = groupMenuOpen,
                    onDismiss = { groupMenuOpen = false }
                ) {
                    groups.forEach { grp ->
                        DropdownMenuItem(
                            text = { Text(if (grp == "Todas") "Todas las categorías" else grp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                selectedGroup = grp
                                groupMenuOpen = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                val emptyShape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(emptyShape)
                        .background(PampaColors.SurfaceElevated)
                        .border(1.dp, PampaColors.BorderHairline, emptyShape)
                        .padding(horizontal = 24.dp, vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (!syncStatusMessage.isNullOrBlank()) syncStatusMessage else "No se encontraron canales con el filtro actual.",
                            color = PampaColors.TextMuted,
                            fontSize = 14.sp
                        )
                        if (isCompact) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (onRetrySync != null) {
                                    Button(
                                        onClick = onRetrySync,
                                        enabled = !isSyncing,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.ElectricBlue),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text(
                                            text = if (isSyncing) "Actualizando..." else "Actualizar lista",
                                            color = PampaColors.DeepBlack,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                if (onOpenAdmin != null) {
                                    Button(
                                        onClick = onOpenAdmin,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text("Cargar lista IPTV", color = PampaColors.DeepBlack, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (onRetrySync != null) {
                                    Button(
                                        onClick = onRetrySync,
                                        enabled = !isSyncing,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.ElectricBlue),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text(
                                            text = if (isSyncing) "Actualizando..." else "Actualizar lista",
                                            color = PampaColors.DeepBlack,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                if (onOpenAdmin != null) {
                                    Button(
                                        onClick = onOpenAdmin,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text("Cargar lista IPTV", color = PampaColors.DeepBlack, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = cardMinWidth),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { ch ->
                        val epgInfo = remember(ch.id, epgPrograms) { matchEpgForChannel(ch, epgPrograms) }
                        DemoChannelCard(
                            channel = ch,
                            epgInfo = epgInfo,
                            onPlay = { onPlayChannel(ch) },
                            onToggleFavorite = { onToggleFavorite(ch) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoChannelCard(
    channel: ChannelEntity,
    epgInfo: EpgMatchInfo,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val cardShape = RoundedCornerShape(16.dp)
    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF0E141E), Color(0xFF090D14))
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(bgBrush)
            .tvFocusBorder(cornerRadiusDp = 16)
            .clickable { onPlay() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelBadgeLogo(name = channel.name, logoUrl = channel.logoUrl)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    color = PampaColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${channel.groupTitle.ifBlank { "General" }} · ${channel.country.ifBlank { "Internacional" }}",
                    color = PampaColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${channel.protocol} · ${channel.videoCodec}/${channel.audioCodec}",
                    color = Color(0xFF64748B),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val currentProg = epgInfo.current
        if (currentProg != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Ahora: ${currentProg.title}",
                    color = PampaColors.NeonGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x22FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(epgInfo.progress.coerceIn(0.02f, 1f))
                            .height(3.dp)
                            .background(Brush.horizontalGradient(listOf(PampaColors.NeonGreen, PampaColors.ElectricBlue)))
                    )
                }
                if (epgInfo.next != null) {
                    Text(
                        text = "Sigue: ${epgInfo.next.title}",
                        color = PampaColors.TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0x12FFFFFF))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(PampaColors.NeonGreen)
                    .tvFocusBorder(cornerRadiusDp = 10, focusedBorderColor = PampaColors.ElectricBlue)
                    .clickable { onPlay() }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF04110B),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Reproducir",
                    color = Color(0xFF04110B),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (channel.isFavorite) PampaColors.NeonGreen.copy(alpha = 0.16f) else Color(0xFF070B11))
                    .tvFocusBorder(
                        cornerRadiusDp = 10,
                        focusedBorderColor = PampaColors.NeonGreen,
                        highlightBackground = true
                    )
                    .clickable { onToggleFavorite() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (channel.isFavorite) "Quitar de favoritos" else "Agregar a favoritos",
                    tint = if (channel.isFavorite) PampaColors.NeonGreen else PampaColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ChannelBadgeLogo(name: String, logoUrl: String?) {
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "TV"
        }
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0E2A38), Color(0xFF091B24))
                )
            )
            .border(1.dp, PampaColors.ElectricBlue.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = PampaColors.ElectricBlue,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (!logoUrl.isNullOrBlank() && (logoUrl.startsWith("http://") || logoUrl.startsWith("https://"))) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
            )
        }
    }
}

@Composable
private fun CompactSelectButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true,
    menuExpanded: Boolean,
    onDismiss: () -> Unit,
    menuContent: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(shape)
                .background(PampaColors.SurfaceDark)
                .tvFocusBorder(cornerRadiusDp = 10)
                .clickable { onClick() }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = PampaColors.TextPrimary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (fillWidth) Modifier.weight(1f, fill = false) else Modifier
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = PampaColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.background(PampaColors.SurfaceElevated)
        ) {
            menuContent()
        }
    }
}

@Composable
private fun CompactIconPill(
    label: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(PampaColors.SurfaceDark)
            .tvFocusBorder(cornerRadiusDp = 10)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.CleaningServices,
            contentDescription = null,
            tint = PampaColors.ElectricBlue,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = PampaColors.TextPrimary,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}
Paste December 25, 2026 - 5:33PM
Gemini
Canceled
Permiso denegado. Verifica los permisos de tu cuenta y la configuración del proyecto.
There was an unexpected error. Finish what you were doing.
Gemini Helium
Ran for 8s

Worked for 8s
Hubo un error inesperado en el envío anterior, pero el archivo app/src/main/java/com/pampatv/player/ui/screens/ChannelListScreen.kt ya quedó guardado y verificado correctamente en el proyecto.
¿Querés que te lo pase de nuevo completo en un solo bloque o dividido en 2 partes más cortas para copiarlo sin cortes en GitHub?
completo
Gemini Helium
Ran for 23s
Kotlin
package com.pampatv.player.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.local.EpgProgramEntity
import com.pampatv.player.ui.components.TvOutlinedTextField
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class EpgMatchInfo(
    val current: EpgProgramEntity? = null,
    val next: EpgProgramEntity? = null,
    val progress: Float = 0f
)

internal fun matchEpgForChannel(
    channel: ChannelEntity,
    programs: List<EpgProgramEntity>,
    nowMs: Long = System.currentTimeMillis()
): EpgMatchInfo {
    if (programs.isEmpty()) return EpgMatchInfo()
    val idLower = channel.tvgId.orEmpty().lowercase()
    val nameLower = (channel.tvgName ?: channel.name).lowercase()
    val chIdLower = channel.id.lowercase()
    val matched = programs
        .filter { p ->
            val target = p.channelId.lowercase()
            (idLower.isNotBlank() && target == idLower) || target == chIdLower || target == nameLower
        }
        .sortedBy { it.startMs }
    val current = matched.firstOrNull { it.startMs <= nowMs && nowMs < it.endMs }
    val next = matched.firstOrNull { it.startMs > nowMs }
    val progress = if (current != null && current.endMs > current.startMs) {
        ((nowMs - current.startMs).toFloat() / (current.endMs - current.startMs).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    return EpgMatchInfo(current = current, next = next, progress = progress)
}

internal fun formatEpgTime(ms: Long): String {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return fmt.format(Date(ms))
}

@Composable
fun ChannelListScreen(
    title: String,
    channels: List<ChannelEntity>,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onRemoveDuplicates: () -> Unit,
    onBack: () -> Unit = {},
    externalQuery: String? = null,
    showCategoryFilter: Boolean = true,
    onOpenAdmin: (() -> Unit)? = null,
    syncStatusMessage: String? = null,
    isSyncing: Boolean = false,
    onRetrySync: (() -> Unit)? = null,
    epgPrograms: List<EpgProgramEntity> = emptyList()
) {
    var localQuery by remember { mutableStateOf("") }
    val activeQuery = externalQuery ?: localQuery

    var selectedGroup by remember(title) { mutableStateOf("Todas") }
    var sortMode by remember { mutableStateOf("default") }
    var groupMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val groups = remember(channels) {
        val list = linkedSetOf("Todas")
        channels.forEach { ch ->
            if (ch.groupTitle.isNotBlank()) list.add(ch.groupTitle)
        }
        list.toList()
    }

    val filtered = remember(channels, activeQuery, selectedGroup, sortMode) {
        var list = channels.filter { !it.isHidden }
        if (showCategoryFilter && selectedGroup != "Todas") {
            list = list.filter { it.groupTitle == selectedGroup }
        }
        if (activeQuery.isNotBlank()) {
            val q = activeQuery.trim()
            list = list.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.groupTitle.contains(q, ignoreCase = true) ||
                    it.country.contains(q, ignoreCase = true) ||
                    it.protocol.contains(q, ignoreCase = true)
            }
        }
        when (sortMode) {
            "name" -> list.sortedBy { it.name.lowercase() }
            "group" -> list.sortedBy { it.groupTitle.lowercase() }
            else -> list.sortedBy { it.orderIndex }
        }
    }

    val sortLabel = when (sortMode) {
        "name" -> "Orden: A–Z"
        "group" -> "Orden: Categoría"
        else -> "Orden original"
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
    ) {
        val isCompact = maxWidth < 600.dp
        val cardMinWidth = when {
            maxWidth >= 980.dp -> 260.dp
            maxWidth >= 600.dp -> 220.dp
            else -> 280.dp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompact) 14.dp else 24.dp, vertical = if (isCompact) 12.dp else 18.dp)
        ) {
            // Section Heading + Controls
            if (isCompact) {
                Text(
                    text = title,
                    color = PampaColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${filtered.size} elementos disponibles",
                    color = PampaColors.TextMuted,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactSelectButton(
                        label = sortLabel,
                        onClick = { sortMenuOpen = true },
                        modifier = Modifier.weight(1f),
                        menuExpanded = sortMenuOpen,
                        onDismiss = { sortMenuOpen = false }
                    ) {
                        DropdownMenuItem(text = { Text("Orden original") }, onClick = { sortMode = "default"; sortMenuOpen = false })
                        DropdownMenuItem(text = { Text("Ordenar: A–Z") }, onClick = { sortMode = "name"; sortMenuOpen = false })
                        DropdownMenuItem(text = { Text("Ordenar: Categoría") }, onClick = { sortMode = "group"; sortMenuOpen = false })
                    }
                    CompactIconPill(
                        label = "Duplicados",
                        onClick = onRemoveDuplicates
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = title,
                            color = PampaColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${filtered.size} elementos disponibles",
                            color = PampaColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactSelectButton(
                            label = sortLabel,
                            onClick = { sortMenuOpen = true },
                            fillWidth = false,
                            menuExpanded = sortMenuOpen,
                            onDismiss = { sortMenuOpen = false }
                        ) {
                            DropdownMenuItem(text = { Text("Orden original") }, onClick = { sortMode = "default"; sortMenuOpen = false })
                            DropdownMenuItem(text = { Text("Ordenar: A–Z") }, onClick = { sortMode = "name"; sortMenuOpen = false })
                            DropdownMenuItem(text = { Text("Ordenar: Categoría") }, onClick = { sortMode = "group"; sortMenuOpen = false })
                        }
                        CompactIconPill(
                            label = "Limpiar duplicados",
                            onClick = onRemoveDuplicates
                        )
                    }
                }
            }

            // Mobile search input (desktop/TV uses top bar search)
            if (externalQuery == null) {
                Spacer(modifier = Modifier.height(10.dp))
                TvOutlinedTextField(
                    value = localQuery,
                    onValueChange = { localQuery = it },
                    placeholder = { Text("Buscar canal o categoría...", color = PampaColors.TextMuted, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = PampaColors.TextMuted, modifier = Modifier.size(18.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    cornerRadiusDp = 12,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PampaColors.ElectricBlue,
                        unfocusedBorderColor = PampaColors.BorderHairline,
                        focusedContainerColor = PampaColors.SurfaceDark,
                        unfocusedContainerColor = PampaColors.SurfaceDark,
                        focusedTextColor = PampaColors.TextPrimary,
                        unfocusedTextColor = PampaColors.TextPrimary,
                        cursorColor = PampaColors.NeonGreen
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Single-row compact Category dropdown (never expands vertically)
            if (showCategoryFilter && groups.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                CompactSelectButton(
                    label = if (selectedGroup == "Todas") "Todas las categorías" else selectedGroup,
                    onClick = { groupMenuOpen = true },
                    modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.width(240.dp),
                    menuExpanded = groupMenuOpen,
                    onDismiss = { groupMenuOpen = false }
                ) {
                    groups.forEach { grp ->
                        DropdownMenuItem(
                            text = { Text(if (grp == "Todas") "Todas las categorías" else grp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                selectedGroup = grp
                                groupMenuOpen = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                val emptyShape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(emptyShape)
                        .background(PampaColors.SurfaceElevated)
                        .border(1.dp, PampaColors.BorderHairline, emptyShape)
                        .padding(horizontal = 24.dp, vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (!syncStatusMessage.isNullOrBlank()) syncStatusMessage else "No se encontraron canales con el filtro actual.",
                            color = PampaColors.TextMuted,
                            fontSize = 14.sp
                        )
                        if (isCompact) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (onRetrySync != null) {
                                    Button(
                                        onClick = onRetrySync,
                                        enabled = !isSyncing,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.ElectricBlue),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text(
                                            text = if (isSyncing) "Actualizando..." else "Actualizar lista",
                                            color = PampaColors.DeepBlack,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                if (onOpenAdmin != null) {
                                    Button(
                                        onClick = onOpenAdmin,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text("Cargar lista IPTV", color = PampaColors.DeepBlack, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (onRetrySync != null) {
                                    Button(
                                        onClick = onRetrySync,
                                        enabled = !isSyncing,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.ElectricBlue),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text(
                                            text = if (isSyncing) "Actualizando..." else "Actualizar lista",
                                            color = PampaColors.DeepBlack,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                if (onOpenAdmin != null) {
                                    Button(
                                        onClick = onOpenAdmin,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PampaColors.NeonGreen),
                                        modifier = Modifier.tvFocusBorder(cornerRadiusDp = 10)
                                    ) {
                                        Text("Cargar lista IPTV", color = PampaColors.DeepBlack, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = cardMinWidth),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { ch ->
                        val epgInfo = remember(ch.id, epgPrograms) { matchEpgForChannel(ch, epgPrograms) }
                        DemoChannelCard(
                            channel = ch,
                            epgInfo = epgInfo,
                            onPlay = { onPlayChannel(ch) },
                            onToggleFavorite = { onToggleFavorite(ch) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DemoChannelCard(
    channel: ChannelEntity,
    epgInfo: EpgMatchInfo,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val cardShape = RoundedCornerShape(16.dp)
    val bgBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF0E141E), Color(0xFF090D14))
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(bgBrush)
            .tvFocusBorder(cornerRadiusDp = 16)
            .clickable { onPlay() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChannelBadgeLogo(name = channel.name, logoUrl = channel.logoUrl)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    color = PampaColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${channel.groupTitle.ifBlank { "General" }} · ${channel.country.ifBlank { "Internacional" }}",
                    color = PampaColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${channel.protocol} · ${channel.videoCodec}/${channel.audioCodec}",
                    color = Color(0xFF64748B),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val currentProg = epgInfo.current
        if (currentProg != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Ahora: ${currentProg.title}",
                    color = PampaColors.NeonGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0x22FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(epgInfo.progress.coerceIn(0.02f, 1f))
                            .height(3.dp)
                            .background(Brush.horizontalGradient(listOf(PampaColors.NeonGreen, PampaColors.ElectricBlue)))
                    )
                }
                if (epgInfo.next != null) {
                    Text(
                        text = "Sigue: ${epgInfo.next.title}",
                        color = PampaColors.TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0x12FFFFFF))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(PampaColors.NeonGreen)
                    .tvFocusBorder(cornerRadiusDp = 10, focusedBorderColor = PampaColors.ElectricBlue)
                    .clickable { onPlay() }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF04110B),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Reproducir",
                    color = Color(0xFF04110B),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (channel.isFavorite) PampaColors.NeonGreen.copy(alpha = 0.16f) else Color(0xFF070B11))
                    .tvFocusBorder(
                        cornerRadiusDp = 10,
                        focusedBorderColor = PampaColors.NeonGreen,
                        highlightBackground = true
                    )
                    .clickable { onToggleFavorite() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (channel.isFavorite) "Quitar de favoritos" else "Agregar a favoritos",
                    tint = if (channel.isFavorite) PampaColors.NeonGreen else PampaColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ChannelBadgeLogo(name: String, logoUrl: String?) {
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "TV"
        }
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0E2A38), Color(0xFF091B24))
                )
            )
            .border(1.dp, PampaColors.ElectricBlue.copy(alpha = 0.25f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = PampaColors.ElectricBlue,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (!logoUrl.isNullOrBlank() && (logoUrl.startsWith("http://") || logoUrl.startsWith("https://"))) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
            )
        }
    }
}

@Composable
private fun CompactSelectButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true,
    menuExpanded: Boolean,
    onDismiss: () -> Unit,
    menuContent: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(shape)
                .background(PampaColors.SurfaceDark)
                .tvFocusBorder(cornerRadiusDp = 10)
                .clickable { onClick() }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = PampaColors.TextPrimary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (fillWidth) Modifier.weight(1f, fill = false) else Modifier
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = PampaColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.background(PampaColors.SurfaceElevated)
        ) {
            menuContent()
        }
    }
}

@Composable
private fun CompactIconPill(
    label: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(PampaColors.SurfaceDark)
            .tvFocusBorder(cornerRadiusDp = 10)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.CleaningServices,
            contentDescription = null,
            tint = PampaColors.ElectricBlue,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = PampaColors.TextPrimary,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

Ningún archivo seleccionadoNingún archivo seleccionado





Finalizado
