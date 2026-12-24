package com.pampatv.player.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class BufferPreset { FAST, BALANCED, STABLE, CUSTOM }

data class BufferProfile(
    val preset: BufferPreset,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val playbackStartMs: Int,
    val rebufferMs: Int,
    val timeoutSec: Int,
    val maxRetries: Int
)

data class ConnectionProbeResult(
    val reachable: Boolean,
    val latencyMs: Long,
    val statusCode: Int,
    val recommendedProfile: BufferProfile
)

object SmartConnectionManager {
    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    fun presetProfile(preset: BufferPreset, lowRam: Boolean = false): BufferProfile {
        val base = when (preset) {
            BufferPreset.FAST -> BufferProfile(BufferPreset.FAST, 1500, 12000, 700, 1500, 8, 3)
            BufferPreset.BALANCED -> BufferProfile(BufferPreset.BALANCED, 3500, 25000, 1500, 3000, 12, 4)
            BufferPreset.STABLE -> BufferProfile(BufferPreset.STABLE, 8000, 50000, 3000, 5500, 20, 6)
            BufferPreset.CUSTOM -> BufferProfile(BufferPreset.CUSTOM, 4000, 30000, 1800, 3500, 15, 4)
        }
        return if (lowRam) base.copy(maxBufferMs = minOf(base.maxBufferMs, 18000)) else base
    }

    suspend fun probeStream(url: String, isLowRam: Boolean): ConnectionProbeResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        runCatching {
            val req = Request.Builder().url(url).head().build()
            probeClient.newCall(req).execute().use { res ->
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val recommended = when {
                    latency > 220 -> presetProfile(BufferPreset.STABLE, isLowRam)
                    latency < 70 -> presetProfile(BufferPreset.FAST, isLowRam)
                    else -> presetProfile(BufferPreset.BALANCED, isLowRam)
                }
                ConnectionProbeResult(res.isSuccessful, latency, res.code, recommended)
            }
        }.getOrElse {
            ConnectionProbeResult(
                reachable = false,
                latencyMs = -1L,
                statusCode = 0,
                recommendedProfile = presetProfile(BufferPreset.STABLE, isLowRam)
            )
        }
    }
}
