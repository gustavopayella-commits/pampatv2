package com.pampatv.iptv.util

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.os.Build
import java.security.MessageDigest

object HardwareCompatibility {
    data class DeviceProfile(
        val abi: String,
        val totalRamMb: Long,
        val isLowRamDevice: Boolean,
        val androidApi: Int,
        val supportsHevcHw: Boolean,
        val supportsAv1Hw: Boolean,
        val supportsAc3: Boolean,
        val recommendedMode: String
    )

    fun detect(context: Context): DeviceProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024 * 1024)
        val isLowRam = am.isLowRamDevice || totalRamMb <= 2048

        val codecList = MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
        val hasMime = { mime: String ->
            codecList.any { !it.isEncoder && it.supportedTypes.any { t -> t.equals(mime, true) } }
        }

        val mode = when {
            isLowRam -> "Compatibilidad Baja RAM"
            totalRamMb >= 4096 -> "4K Estándar"
            else -> "Full HD Equilibrado"
        }

        return DeviceProfile(
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            totalRamMb = totalRamMb,
            isLowRamDevice = isLowRam,
            androidApi = Build.VERSION.SDK_INT,
            supportsHevcHw = hasMime("video/hevc"),
            supportsAv1Hw = hasMime("video/av01"),
            supportsAc3 = hasMime("audio/ac3"),
            recommendedMode = mode
        )
    }

    /**
     * Verifies integrity of official extensions or downloaded playlist packages via SHA-256.
     */
    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
