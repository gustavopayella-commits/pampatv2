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
import androidx.compose.material3.OutlinedTextField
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
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors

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
    onRetrySync: (() -> Unit)? = null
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
            .systemBarsPadding()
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
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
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
                            fontSize = 13.sp
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactSelectButton(
                            label = sortLabel,
                            onClick = { sortMenuOpen = true },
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
                OutlinedTextField(
                    value = localQuery,
                    onValueChange = { localQuery = it },
                    placeholder = { Text("Buscar canal o categoría...", color = PampaColors.TextMuted, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = PampaColors.TextMuted, modifier = Modifier.size(18.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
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
                                            text = if (isSyncing) "Actualizando..." else "Actualizar listas (CA–CE)",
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
                                            text = if (isSyncing) "Actualizando..." else "Actualizar listas (CA–CE)",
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
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { ch ->
                        DemoChannelCard(
                            channel = ch,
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
    menuExpanded: Boolean,
    onDismiss: () -> Unit,
    menuContent: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(PampaColors.SurfaceDark)
                .border(1.dp, PampaColors.BorderHairline, shape)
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
                modifier = Modifier.weight(1f, fill = false)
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
            .border(1.dp, PampaColors.BorderHairline, shape)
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
