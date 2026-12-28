package com.pampatv.player.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import com.pampatv.player.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Envía una señal anónima y liviana a Google Sheets cada vez que se abre o retoma la app
 * para registrar los dispositivos conectados sin pedir usuario ni contraseña.
 */
object DeviceHeartbeatReporter {
    private const val PREFS_NAME = "pampatv_device_presence"
    private const val KEY_INSTALL_ID = "install_id"
    private const val MIN_INTERVAL_MS = 5L * 60L * 1000L // 5 min
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = AtomicBoolean(false)
    private val lastSentAtMs = AtomicLong(0L)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun reportAsync(context: Context, force: Boolean = false) {
        val url = BuildConfig.DEVICE_HEARTBEAT_URL.trim()
        if (!url.startsWith("https://script.google.com/macros/s/") || !url.endsWith("/exec")) {
            return
        }
        val now = System.currentTimeMillis()
        val last = lastSentAtMs.get()
        if (!force && last > 0L && now - last < MIN_INTERVAL_MS) {
            return
        }
        if (!inFlight.compareAndSet(false, true)) {
            return
        }
        val appContext = context.applicationContext
        scope.launch {
            try {
                val installId = getOrCreateInstallId(appContext)
                val deviceType = detectDeviceType(appContext)
                val model = buildDeviceModel()
                val osVersion = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}"
                val alias = buildAlias(deviceType, model)

                val payload = JSONObject().apply {
                    put("action", "heartbeat")
                    put("installId", installId)
                    put("alias", alias)
                    put("deviceModel", model)
                    put("deviceType", deviceType)
                    put("appVersion", BuildConfig.VERSION_NAME.ifBlank { "1.0" })
                    put("osVersion", osVersion)
                }.toString()

                val request = Request.Builder()
                    .url(url)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .header("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        lastSentAtMs.set(System.currentTimeMillis())
                    }
                }
            } catch (_: Throwable) {
                // Nunca interrumpir la app si no hay internet o Google no responde
            } finally {
                inFlight.set(false)
            }
        }
    }

    @SuppressLint("HardwareIds")
    private fun getOrCreateInstallId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_INSTALL_ID, null)?.trim()
        if (!existing.isNullOrBlank() && existing.length >= 6) {
            return existing
        }
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.trim().orEmpty()

        val generated = if (androidId.length >= 8 && androidId != "9774d56d682e549c") {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("pampatv-v1:$androidId".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(12)
            "and-$digest"
        } else {
            "and-${UUID.randomUUID().toString().replace("-", "").take(12)}"
        }
        prefs.edit().putString(KEY_INSTALL_ID, generated).apply()
        return generated
    }

    private fun detectDeviceType(context: Context): String {
        val pm = context.packageManager
        val isTv = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
        val hasTouch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        val modelLower = "${Build.MANUFACTURER} ${Build.MODEL}".lowercase()

        if (modelLower.contains("aft") ||
            modelLower.contains("mibox") ||
            modelLower.contains("mi box") ||
            modelLower.contains("tv box") ||
            modelLower.contains("shield") ||
            (isTv && !hasTouch && modelLower.contains("box"))
        ) {
            return "box"
        }
        if (isTv) return "tv"
        val screenLayout = context.resources.configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
        if (screenLayout >= Configuration.SCREENLAYOUT_SIZE_LARGE) {
            return "tablet"
        }
        return "phone"
    }

    private fun buildDeviceModel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val combined = when {
            model.isBlank() && manufacturer.isBlank() -> "Equipo Android"
            model.lowercase().startsWith(manufacturer.lowercase()) -> model
            manufacturer.isBlank() -> model
            else -> "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
        }
        return combined.take(80)
    }

    private fun buildAlias(deviceType: String, model: String): String {
        val clean = model.take(52)
        return when (deviceType) {
            "tv" -> if (clean.lowercase().contains("tv")) clean else "TV $clean"
            "box" -> if (clean.lowercase().contains("box")) clean else "Box $clean"
            else -> clean
        }.take(60)
    }
}
