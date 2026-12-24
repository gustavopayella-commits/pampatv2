package com.pampatv.player.data.hardware

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodecList
import android.os.Build
import android.view.WindowManager

data class HardwareProfile(
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val totalRamMb: Long,
    val isLowRamDevice: Boolean,
    val isTelevision: Boolean,
    val hasTouchscreen: Boolean,
    val maxResolution: String,
    val openGlVersion: String,
    val hardwareCodecs: List<String>,
    val recommendedBufferPreset: String,
    val recommendedDecoder: String
)

object DeviceHardwareProfiler {
    fun detect(context: Context): HardwareProfile {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val isLowRam = activityManager.isLowRamDevice || totalRamMb in 1..2200

        val pm = context.packageManager
        val isTv = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
        val hasTouch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)

        val supportedAbis = Build.SUPPORTED_ABIS.toList()
        val primaryAbi = supportedAbis.firstOrNull() ?: "arm64-v8a"

        val maxRes = runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.currentWindowMetrics.bounds
                when {
                    bounds.width() >= 3000 || bounds.height() >= 2000 -> "4K UHD"
                    bounds.width() >= 1800 || bounds.height() >= 1000 -> "Full HD 1080p"
                    else -> "HD 720p"
                }
            } else {
                "Full HD 1080p"
            }
        }.getOrDefault("Full HD 1080p")

        val codecs = detectHardwareCodecs()
        val glVersion = activityManager.deviceConfigurationInfo.glEsVersion ?: "2.0"

        return HardwareProfile(
            primaryAbi = primaryAbi,
            supportedAbis = supportedAbis,
            totalRamMb = totalRamMb,
            isLowRamDevice = isLowRam,
            isTelevision = isTv,
            hasTouchscreen = hasTouch,
            maxResolution = maxRes,
            openGlVersion = glVersion,
            hardwareCodecs = codecs,
            recommendedBufferPreset = if (isLowRam) "FAST" else "BALANCED",
            recommendedDecoder = if (codecs.isNotEmpty()) "HARDWARE" else "SOFTWARE"
        )
    }

    private fun detectHardwareCodecs(): List<String> {
        val found = linkedSetOf<String>()
        runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in list.codecInfos) {
                if (info.isEncoder) continue
                val isSoftware = info.name.startsWith("OMX.google.", true) ||
                    info.name.startsWith("c2.android.", true)
                if (isSoftware) continue
                for (type in info.supportedTypes) {
                    when {
                        type.equals("video/avc", true) -> found.add("H.264")
                        type.equals("video/hevc", true) -> found.add("H.265 / HEVC")
                        type.equals("video/x-vnd.on2.vp9", true) -> found.add("VP9")
                        type.equals("video/av01", true) -> found.add("AV1")
                        type.equals("video/mpeg2", true) -> found.add("MPEG-2")
                        type.equals("audio/ac3", true) -> found.add("AC3")
                        type.equals("audio/eac3", true) -> found.add("EAC3")
                    }
                }
            }
        }
        return if (found.isEmpty()) listOf("H.264", "AAC") else found.toList()
    }
}
