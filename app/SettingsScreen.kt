package com.pampatv.player.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pampatv.player.data.hardware.HardwareProfile
import com.pampatv.player.data.remote.AppSettings
import com.pampatv.player.data.remote.BufferPreset
import com.pampatv.player.data.remote.DecoderPreference
import com.pampatv.player.data.remote.EnginePreference
import com.pampatv.player.data.remote.ExtensionCompatibilityManager
import com.pampatv.player.data.remote.SmartConnectionManager
import com.pampatv.player.ui.components.tvFocusBorder
import com.pampatv.player.ui.theme.PampaColors
import kotlin.math.roundToInt

private const val SETTINGS_PREFS = "pampatv_settings_v1"

fun loadAppSettings(context: Context, isLowRamDevice: Boolean): AppSettings {
    val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
    val engine = runCatching {
        EnginePreference.valueOf(prefs.getString("engine", EnginePreference.AUTO.name) ?: EnginePreference.AUTO.name)
    }.getOrDefault(EnginePreference.AUTO)
    val decoder = runCatching {
        DecoderPreference.valueOf(prefs.getString("decoder", DecoderPreference.AUTO.name) ?: DecoderPreference.AUTO.name)
    }.getOrDefault(DecoderPreference.AUTO)
    val preset = runCatching {
        val def = BufferPreset.BALANCED.name
        BufferPreset.valueOf(prefs.getString("buffer_preset", def) ?: def)
    }.getOrDefault(BufferPreset.BALANCED)
    val lowRamMode = prefs.getBoolean("low_ram", isLowRamDevice)
    val base = SmartConnectionManager.presetProfile(preset, lowRamMode)
    val buffer = base.copy(
        minBufferMs = prefs.getInt("min_buffer_ms", base.minBufferMs).coerceIn(1000, 20000),
        maxBufferMs = prefs.getInt("max_buffer_ms", base.maxBufferMs).coerceIn(8000, 60000),
        playbackStartMs = prefs.getInt("playback_start_ms", base.playbackStartMs),
        rebufferMs = prefs.getInt("rebuffer_ms", base.rebufferMs),
        timeoutSec = prefs.getInt("timeout_sec", base.timeoutSec),
        maxRetries = prefs.getInt("max_retries", base.maxRetries),
        preloadNextChannel = prefs.getBoolean("preload_next", base.preloadNextChannel)
    )
    return AppSettings(
        enginePreference = engine,
        decoderPreference = decoder,
        autoFailover = prefs.getBoolean("auto_failover", true),
        adaptiveQuality = prefs.getBoolean("adaptive_quality", true),
        lowRamMode = lowRamMode,
        reduceAnimations = prefs.getBoolean("reduce_animations", isLowRamDevice),
        autoFilterDeadChannels = prefs.getBoolean("auto_filter_dead", true),
        buffer = buffer
    )
}

fun saveAppSettings(context: Context, settings: AppSettings) {
    val prefs = context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE)
    prefs.edit()
        .putString("engine", settings.enginePreference.name)
        .putString("decoder", settings.decoderPreference.name)
        .putBoolean("auto_failover", settings.autoFailover)
        .putBoolean("adaptive_quality", settings.adaptiveQuality)
        .putBoolean("low_ram", settings.lowRamMode)
        .putBoolean("reduce_animations", settings.reduceAnimations)
        .putBoolean("auto_filter_dead", settings.autoFilterDeadChannels)
        .putString("buffer_preset", settings.buffer.preset.name)
        .putInt("min_buffer_ms", settings.buffer.minBufferMs)
        .putInt("max_buffer_ms", settings.buffer.maxBufferMs)
        .putInt("playback_start_ms", settings.buffer.playbackStartMs)
        .putInt("rebuffer_ms", settings.buffer.rebufferMs)
        .putInt("timeout_sec", settings.buffer.timeoutSec)
        .putInt("max_retries", settings.buffer.maxRetries)
        .putBoolean("preload_next", settings.buffer.preloadNextChannel)
        .apply()
}

@Composable
fun SettingsScreen(
    hardware: HardwareProfile,
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onBack: () -> Unit,
    deadCount: Int = 0,
    isScanningDead: Boolean = false,
    scanProgressLabel: String? = null,
    onScanDeadNow: (() -> Unit)? = null,
    onRestoreDeadChannels: (() -> Unit)? = null
) {
    val buttonShape = RoundedCornerShape(12.dp)
    val cardShape = RoundedCornerShape(16.dp)
    val effectiveLowRam = hardware.isLowRamDevice || settings.lowRamMode
    val recommendedPreset = BufferPreset.BALANCED
    val recommendedLabel = "Equilibrado"
    val reduceAnim = settings.reduceAnimations

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PampaColors.DeepBlack)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Configuración y Hardware",
                color = PampaColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(buttonShape)
                    .background(PampaColors.SurfaceElevated)
                    .tvFocusBorder(reduceAnimations = reduceAnim, cornerRadiusDp = 12, highlightBackground = true)
                    .clickable { onBack() }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Volver", color = PampaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }

        // 1. Motor de reproducción universal
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(PampaColors.SurfaceElevated)
                .border(1.dp, PampaColors.BorderHairline, cardShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = PampaColors.ElectricBlue,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "Motor de reproducción universal",
                    color = PampaColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val engineOptions = listOf(
                listOf(
                    EnginePreference.AUTO to "Automático",
                    EnginePreference.MEDIA3 to "Media3"
                ),
                listOf(
                    EnginePreference.EXOPLAYER_CLASSIC to "ExoPlayer clásico",
                    EnginePreference.LIBVLC to "LibVLC"
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                engineOptions.forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { (pref, label) ->
                            val selected = settings.enginePreference == pref
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) PampaColors.ElectricBlue else PampaColors.DeepBlack)
                                    .tvFocusBorder(
                                        reduceAnimations = reduceAnim,
                                        cornerRadiusDp = 10,
                                        focusedBorderColor = PampaColors.ElectricBlue,
                                        highlightBackground = !selected
                                    )
                                    .clickable { onUpdateSettings(settings.copy(enginePreference = pref)) }
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    color = if (selected) Color(0xFF041118) else PampaColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Decodificación", color = PampaColors.TextMuted, fontSize = 12.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        DecoderPreference.AUTO to "Auto",
                        DecoderPreference.HARDWARE to "Hardware",
                        DecoderPreference.SOFTWARE to "Software"
                    ).forEach { (pref, label) ->
                        val selected = settings.decoderPreference == pref
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) PampaColors.NeonGreen else PampaColors.DeepBlack)
                                .tvFocusBorder(
                                    reduceAnimations = reduceAnim,
                                    cornerRadiusDp = 10,
                                    highlightBackground = !selected
                                )
                                .clickable { onUpdateSettings(settings.copy(decoderPreference = pref)) }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (selected) Color(0xFF04110B) else PampaColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0x18FFFFFF))
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsCheckRow(
                    label = "Cambio automático de motor ante errores (Failover)",
                    checked = settings.autoFailover,
                    reduceAnimations = reduceAnim,
                    onToggle = { onUpdateSettings(settings.copy(autoFailover = !settings.autoFailover)) }
                )
                SettingsCheckRow(
                    label = "Omitir automáticamente canales caídos (404 / no abren)",
                    checked = settings.autoFilterDeadChannels,
                    reduceAnimations = reduceAnim,
                    onToggle = {
                        onUpdateSettings(settings.copy(autoFilterDeadChannels = !settings.autoFilterDeadChannels))
                    }
                )
                SettingsCheckRow(
                    label = "Calidad adaptativa cuando el servidor lo permita",
                    checked = settings.adaptiveQuality,
                    reduceAnimations = reduceAnim,
                    onToggle = { onUpdateSettings(settings.copy(adaptiveQuality = !settings.adaptiveQuality)) }
                )
                SettingsCheckRow(
                    label = "Modo compatibilidad TV Box (baja RAM)",
                    checked = settings.lowRamMode,
                    reduceAnimations = reduceAnim,
                    onToggle = {
                        val nextLowRam = !settings.lowRamMode
                        val adjustedBuf = if (nextLowRam) {
                            settings.buffer.copy(
                                maxBufferMs = minOf(settings.buffer.maxBufferMs, 18000),
                                preloadNextChannel = false
                            )
                        } else {
                            settings.buffer
                        }
                        onUpdateSettings(settings.copy(lowRamMode = nextLowRam, buffer = adjustedBuf))
                    }
                )
                SettingsCheckRow(
                    label = "Reducir animaciones de interfaz",
                    checked = settings.reduceAnimations,
                    reduceAnimations = reduceAnim,
                    onToggle = { onUpdateSettings(settings.copy(reduceAnimations = !settings.reduceAnimations)) }
                )
                if (onScanDeadNow != null || (onRestoreDeadChannels != null && deadCount > 0)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onScanDeadNow != null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PampaColors.ElectricBlue.copy(alpha = 0.16f))
                                    .border(1.dp, PampaColors.ElectricBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .tvFocusBorder(
                                        reduceAnimations = reduceAnim,
                                        cornerRadiusDp = 10,
                                        focusedBorderColor = PampaColors.ElectricBlue,
                                        highlightBackground = true
                                    )
                                    .clickable(enabled = !isScanningDead) { onScanDeadNow() }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isScanningDead) scanProgressLabel ?: "Analizando..." else "Reanalizar canales",
                                    color = PampaColors.ElectricBlue,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (onRestoreDeadChannels != null && deadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PampaColors.DeepBlack)
                                    .border(1.dp, PampaColors.BorderHairline, RoundedCornerShape(10.dp))
                                    .tvFocusBorder(reduceAnimations = reduceAnim, cornerRadiusDp = 10, highlightBackground = true)
                                    .clickable { onRestoreDeadChannels() }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Restaurar ($deadCount)",
                                    color = PampaColors.TextPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Conexión inteligente y búfer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(PampaColors.SurfaceElevated)
                .border(1.dp, PampaColors.BorderHairline, cardShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Conexión inteligente y búfer",
                    color = PampaColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 2
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .tvFocusBorder(reduceAnimations = reduceAnim, cornerRadiusDp = 8, highlightBackground = true)
                        .clickable {
                            val rec = SmartConnectionManager.presetProfile(recommendedPreset, effectiveLowRam)
                            onUpdateSettings(settings.copy(buffer = rec))
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Aplicar recomendado\n($recommendedLabel)",
                        color = PampaColors.NeonGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 14.sp
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(BufferPreset.FAST to "Rápido", BufferPreset.BALANCED to "Equilibrado").forEach { (preset, label) ->
                        PresetTile(
                            label = label,
                            selected = settings.buffer.preset == preset,
                            reduceAnimations = reduceAnim,
                            onClick = {
                                val nextBuf = SmartConnectionManager.presetProfile(preset, settings.lowRamMode)
                                onUpdateSettings(settings.copy(buffer = nextBuf))
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(BufferPreset.STABLE to "Estable", BufferPreset.CUSTOM to "Personalizado").forEach { (preset, label) ->
                        PresetTile(
                            label = label,
                            selected = settings.buffer.preset == preset,
                            reduceAnimations = reduceAnim,
                            onClick = {
                                val nextBuf = if (preset == BufferPreset.CUSTOM) {
                                    settings.buffer.copy(preset = BufferPreset.CUSTOM)
                                } else {
                                    SmartConnectionManager.presetProfile(preset, settings.lowRamMode)
                                }
                                onUpdateSettings(settings.copy(buffer = nextBuf))
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Slider: Búfer mínimo
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Búfer mínimo", color = PampaColors.TextPrimary, fontSize = 12.5.sp)
                    Text("${settings.buffer.minBufferMs} ms", color = PampaColors.TextMuted, fontSize = 12.5.sp)
                }
                Slider(
                    value = settings.buffer.minBufferMs.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 500f).roundToInt() * 500).coerceIn(1000, 12000)
                        val nextMax = maxOf(settings.buffer.maxBufferMs, snapped + 2000).coerceAtMost(60000)
                        onUpdateSettings(
                            settings.copy(
                                buffer = settings.buffer.copy(
                                    preset = BufferPreset.CUSTOM,
                                    minBufferMs = snapped,
                                    maxBufferMs = nextMax
                                )
                            )
                        )
                    },
                    valueRange = 1000f..12000f,
                    colors = SliderDefaults.colors(
                        thumbColor = PampaColors.ElectricBlue,
                        activeTrackColor = PampaColors.ElectricBlue,
                        inactiveTrackColor = Color(0xFF334155)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { evt ->
                            if (evt.type == KeyEventType.KeyDown) {
                                when (evt.key) {
                                    Key.DirectionLeft -> {
                                        val next = (settings.buffer.minBufferMs - 500).coerceIn(1000, 12000)
                                        onUpdateSettings(settings.copy(buffer = settings.buffer.copy(preset = BufferPreset.CUSTOM, minBufferMs = next)))
                                        true
                                    }
                                    Key.DirectionRight -> {
                                        val next = (settings.buffer.minBufferMs + 500).coerceIn(1000, 12000)
                                        val nextMax = maxOf(settings.buffer.maxBufferMs, next + 2000).coerceAtMost(60000)
                                        onUpdateSettings(settings.copy(buffer = settings.buffer.copy(preset = BufferPreset.CUSTOM, minBufferMs = next, maxBufferMs = nextMax)))
                                        true
                                    }
                                    else -> false
                                }
                            } else false
                        }
                )
            }

            // Slider: Búfer máximo
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Búfer máximo", color = PampaColors.TextPrimary, fontSize = 12.5.sp)
                    Text("${settings.buffer.maxBufferMs} ms", color = PampaColors.TextMuted, fontSize = 12.5.sp)
                }
                Slider(
                    value = settings.buffer.maxBufferMs.toFloat(),
                    onValueChange = { raw ->
                        val snapped = ((raw / 1000f).roundToInt() * 1000).coerceIn(8000, 60000)
                        onUpdateSettings(
                            settings.copy(
                                buffer = settings.buffer.copy(
                                    preset = BufferPreset.CUSTOM,
                                    maxBufferMs = maxOf(snapped, settings.buffer.minBufferMs + 1000)
                                )
                            )
                        )
                    },
                    valueRange = 8000f..60000f,
                    colors = SliderDefaults.colors(
                        thumbColor = PampaColors.ElectricBlue,
                        activeTrackColor = PampaColors.ElectricBlue,
                        inactiveTrackColor = Color(0xFF334155)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { evt ->
                            if (evt.type == KeyEventType.KeyDown) {
                                when (evt.key) {
                                    Key.DirectionLeft -> {
                                        val next = (settings.buffer.maxBufferMs - 1000).coerceAtLeast(maxOf(8000, settings.buffer.minBufferMs + 1000))
                                        onUpdateSettings(settings.copy(buffer = settings.buffer.copy(preset = BufferPreset.CUSTOM, maxBufferMs = next)))
                                        true
                                    }
                                    Key.DirectionRight -> {
                                        val next = (settings.buffer.maxBufferMs + 1000).coerceAtMost(60000)
                                        onUpdateSettings(settings.copy(buffer = settings.buffer.copy(preset = BufferPreset.CUSTOM, maxBufferMs = next)))
                                        true
                                    }
                                    else -> false
                                }
                            } else false
                        }
                )
            }

            // Summary 2x2
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Tiempo de espera: ${settings.buffer.timeoutSec} s",
                        color = PampaColors.TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "Reintentos: ${settings.buffer.maxRetries}",
                        color = PampaColors.TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Inicio rápido: ${settings.buffer.playbackStartMs} ms",
                        color = PampaColors.TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "Precarga siguiente: ${if (settings.buffer.preloadNextChannel) "Sí" else "No"}",
                        color = PampaColors.TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Diagnóstico de hardware detectado
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(PampaColors.SurfaceElevated)
                .tvFocusBorder(reduceAnimations = reduceAnim, cornerRadiusDp = 16, highlightBackground = true)
                .focusable()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Storage,
                    contentDescription = null,
                    tint = PampaColors.NeonGreen,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "Diagnóstico de hardware detectado",
                    color = PampaColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text("Arquitectura: ${hardware.primaryAbi} (${hardware.supportedAbis.joinToString()})", color = PampaColors.TextPrimary, fontSize = 12.5.sp)
            Text("RAM total: ${hardware.totalRamMb} MB · Bajo consumo: ${if (hardware.isLowRamDevice) "Activo" else "No"}", color = PampaColors.TextMuted, fontSize = 11.5.sp)
            Text("Tipo: ${if (hardware.isTelevision) "TV / Leanback" else "Móvil / Tablet"} · OpenGL ES ${hardware.openGlVersion}", color = PampaColors.TextMuted, fontSize = 11.5.sp)
            Text("Códecs HW: ${hardware.hardwareCodecs.joinToString(", ")}", color = PampaColors.TextMuted, fontSize = 11.5.sp)
        }

        // 4. Extensiones oficiales verificadas (SHA-256)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = PampaColors.ElectricBlue,
                modifier = Modifier.size(17.dp)
            )
            Text(
                "Extensiones oficiales verificadas (SHA-256)",
                color = PampaColors.ElectricBlue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp
            )
        }
        ExtensionCompatibilityManager.registry.forEach { ext ->
            val shape = RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(PampaColors.SurfaceElevated)
                    .tvFocusBorder(reduceAnimations = reduceAnim, cornerRadiusDp = 12, highlightBackground = true)
                    .focusable()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("${ext.name} ${ext.version}", color = PampaColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${ext.mavenCoordinate} · ${ext.repository}", color = PampaColors.NeonGreen, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ext.purpose, color = PampaColors.TextMuted, fontSize = 11.5.sp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun PresetTile(
    label: String,
    selected: Boolean,
    reduceAnimations: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) PampaColors.NeonGreen else PampaColors.DeepBlack)
            .tvFocusBorder(reduceAnimations = reduceAnimations, cornerRadiusDp = 10, highlightBackground = !selected)
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) Color(0xFF04110B) else PampaColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsCheckRow(
    label: String,
    checked: Boolean,
    reduceAnimations: Boolean,
    onToggle: () -> Unit
) {
    val rowShape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .tvFocusBorder(reduceAnimations = reduceAnimations, cornerRadiusDp = 10, highlightBackground = true)
            .clickable { onToggle() }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = Color(0xFFCBD5E1),
            fontSize = 12.5.sp,
            modifier = Modifier.weight(1f).padding(end = 10.dp)
        )
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (checked) PampaColors.NeonGreen else Color.White)
                .border(
                    width = 1.dp,
                    color = if (checked) PampaColors.NeonGreen else Color(0xFF94A3B8),
                    shape = RoundedCornerShape(5.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color(0xFF04110B),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
