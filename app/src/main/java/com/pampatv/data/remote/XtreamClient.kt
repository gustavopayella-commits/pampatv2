package com.pampatv.player.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class XtreamCredentials(
    val serverUrl: String,
    val port: String,
    val username: String,
    val password: String
) {
    fun normalizedBaseUrl(): String {
        val raw = serverUrl.trim().trimEnd('/')
        val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "http://$raw"
        return if (port.isNotBlank() && !withScheme.substringAfter("://").contains(":")) {
            "$withScheme:${port.trim()}"
        } else {
            withScheme
        }
    }

    fun m3uPlaylistUrl(): String {
        val u = URLEncoder.encode(username.trim(), "UTF-8")
        val p = URLEncoder.encode(password.trim(), "UTF-8")
        return "${normalizedBaseUrl()}/get.php?username=$u&password=$p&type=m3u_plus&output=hls"
    }

    fun xmltvUrl(): String {
        val u = URLEncoder.encode(username.trim(), "UTF-8")
        val p = URLEncoder.encode(password.trim(), "UTF-8")
        return "${normalizedBaseUrl()}/xmltv.php?username=$u&password=$p"
    }
}

class XtreamClient(
    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    suspend fun fetchM3u(credentials: XtreamCredentials): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val primary = credentials.normalizedBaseUrl()
            val candidates = buildList {
                add(primary)
                val hostOnly = primary.substringAfter("://").substringBefore("/").substringBefore(":")
                val hasCustomPort = credentials.port.isNotBlank() &&
                    credentials.port != "80" &&
                    credentials.port != "443"
                if (hasCustomPort && hostOnly.isNotBlank()) {
                    add("http://$hostOnly")
                    add("https://$hostOnly")
                }
            }.distinct()

            val u = URLEncoder.encode(credentials.username.trim(), "UTF-8")
            val p = URLEncoder.encode(credentials.password.trim(), "UTF-8")
            var sawTimeout = false
            var lastCode = 0

            for (base in candidates) {
                for (output in listOf("hls", "ts")) {
                    val url = "$base/get.php?username=$u&password=$p&type=m3u_plus&output=$output"
                    val res = executeText(url)
                    res.onSuccess { text ->
                        if (text.contains("#EXTINF:") || text.trimStart().startsWith("#EXTM3U")) {
                            return@runCatching text
                        }
                    }.onFailure { err ->
                        val msg = err.message.orEmpty()
                        if (msg.contains("timeout", ignoreCase = true) || msg.contains("timed out", ignoreCase = true)) {
                            sawTimeout = true
                        }
                        if (msg.contains("401") || msg.contains("403")) {
                            error("Usuario o contraseña rechazados por el servidor Xtream.")
                        }
                        Regex("HTTP (\\d{3})").find(msg)?.groupValues?.get(1)?.toIntOrNull()?.let { lastCode = it }
                    }
                    if (sawTimeout && base == primary && candidates.size > 1) break
                }

                // Fallback: player_api.php (JSON -> M3U)
                val apiBase = "$base/player_api.php?username=$u&password=$p"
                val streamsText = executeText("$apiBase&action=get_live_streams").getOrNull()
                if (!streamsText.isNullOrBlank() && streamsText.trimStart().startsWith("[")) {
                    val converted = convertPlayerApiJsonToM3u(base, u, p, streamsText, executeText("$apiBase&action=get_live_categories").getOrNull())
                    if (converted != null) return@runCatching converted
                }
            }

            when {
                sawTimeout -> error("Tiempo de espera agotado al conectar con $primary. Verifica el puerto (si usa Cloudflare, déjalo vacío) y tus credenciales.")
                lastCode == 404 -> error("El servidor respondió pero no devolvió la lista (404). Verifica usuario, contraseña y puerto.")
                else -> error("No se pudo cargar la lista Xtream desde $primary${if (lastCode > 0) " (HTTP $lastCode)" else ""}.")
            }
        }
    }

    private fun convertPlayerApiJsonToM3u(
        base: String,
        encUser: String,
        encPass: String,
        streamsJson: String,
        categoriesJson: String?
    ): String? {
        return runCatching {
            val catMap = mutableMapOf<String, String>()
            if (!categoriesJson.isNullOrBlank() && categoriesJson.trimStart().startsWith("[")) {
                val cats = org.json.JSONArray(categoriesJson)
                for (i in 0 until cats.length()) {
                    val obj = cats.optJSONObject(i) ?: continue
                    val id = obj.optString("category_id")
                    val name = obj.optString("category_name")
                    if (id.isNotBlank() && name.isNotBlank()) catMap[id] = name
                }
            }
            val arr = org.json.JSONArray(streamsJson)
            if (arr.length() == 0) return null
            val sb = StringBuilder("#EXTM3U\n")
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("stream_id").ifBlank { obj.optString("id") }
                if (id.isBlank()) continue
                val name = obj.optString("name", "Canal $id").replace(Regex("[\r\n\"]"), " ").trim()
                val logo = obj.optString("stream_icon", "").replace(Regex("[\r\n\"]"), " ").trim()
                val tvgId = obj.optString("epg_channel_id", "").replace(Regex("[\r\n\"]"), " ").trim()
                val cat = (catMap[obj.optString("category_id")] ?: obj.optString("category_name", "TV en vivo"))
                    .replace(Regex("[\r\n\"]"), " ").trim()
                sb.append("#EXTINF:-1 tvg-id=\"$tvgId\" tvg-logo=\"$logo\" group-title=\"$cat\",$name\n")
                sb.append("$base/live/$encUser/$encPass/${URLEncoder.encode(id, "UTF-8")}.m3u8\n")
            }
            sb.toString()
        }.getOrNull()
    }

    private fun executeText(url: String, userAgent: String = "VLC/3.0.20 LibVLC/3.0.20"): Result<String> = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
            .header("Accept-Language", "es-AR,es;q=0.9,en;q=0.8")
            .build()
        okHttp.newCall(request).execute().use { response ->
            val finalUrl = response.request.url.toString()
            if (finalUrl.contains("errors.infinityfree.net")) {
                error("Error HTTP 404 (lista no encontrada)")
            }
            if (!response.isSuccessful) error("Error HTTP ${response.code}")
            response.body?.string().orEmpty().removePrefix("\uFEFF")
        }
    }

    suspend fun fetchTextUrl(url: String): Result<String> = withContext(Dispatchers.IO) {
        executeText(url)
    }

    suspend fun fetchPlaylistText(url: String): Result<String> = withContext(Dispatchers.IO) {
        val primary = executeText(url, "VLC/3.0.20 LibVLC/3.0.20")
        if (primary.isSuccess) {
            val body = primary.getOrNull().orEmpty().trimStart()
            val isHtml = body.startsWith("<!doctype html", ignoreCase = true) ||
                body.startsWith("<html", ignoreCase = true)
            if (!isHtml) return@withContext primary
        } else {
            val msg = primary.exceptionOrNull()?.message.orEmpty()
            // Si el servidor confirmó 404/410, no insistir
            if (msg.contains("404") || msg.contains("410")) return@withContext primary
        }

        // Reintento con User-Agent IPTV alternativo
        val altUa = executeText(url, "IPTVSmartersPro")
        if (altUa.isSuccess) {
            val body = altUa.getOrNull().orEmpty().trimStart()
            val isHtml = body.startsWith("<!doctype html", ignoreCase = true) ||
                body.startsWith("<html", ignoreCase = true)
            if (!isHtml) return@withContext altUa
        }

        // Reintento HTTP plano para TV Box antiguas con problemas TLS/SSL
        if (url.startsWith("https://", ignoreCase = true)) {
            val httpUrl = "http://" + url.removePrefix("https://").removePrefix("HTTPS://")
            val httpRes = executeText(httpUrl, "VLC/3.0.20 LibVLC/3.0.20")
            if (httpRes.isSuccess) return@withContext httpRes
        }

        primary
    }
}
