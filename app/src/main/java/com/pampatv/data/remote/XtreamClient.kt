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

    private fun probeHttpStatus(url: String): Int = runCatching {
        val probeClient = okHttp.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "VLC/3.0.20 LibVLC/3.0.20")
            .header("Accept", "*/*")
            .build()
        probeClient.newCall(request).execute().use { it.code }
    }.getOrDefault(0)

    private fun convertPlayerApiJsonToM3u(
        base: String,
        encUser: String,
        encPass: String,
        streamsJson: String,
        categoriesJson: String?
    ): String? {
        val catMap = mutableMapOf<String, String>()
        if (!categoriesJson.isNullOrBlank() && categoriesJson.trimStart().startsWith("[")) {
            runCatching {
                val cats = org.json.JSONArray(categoriesJson)
                for (i in 0 until cats.length()) {
                    val obj = cats.optJSONObject(i) ?: continue
                    val id = obj.optString("category_id")
                    val name = obj.optString("category_name")
                    if (id.isNotBlank() && name.isNotBlank()) catMap[id] = name
                }
            }
        }
        val arr = runCatching { org.json.JSONArray(streamsJson) }.getOrNull() ?: return null
        if (arr.length() == 0) return null

        var firstMissingId = ""
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val direct = obj.optString("direct_source", "").trim()
            val urlField = obj.optString("url", "").trim()
            val hasDirect = direct.startsWith("http://", true) || direct.startsWith("https://", true) ||
                urlField.startsWith("http://", true) || urlField.startsWith("https://", true)
            if (!hasDirect && firstMissingId.isBlank()) {
                firstMissingId = obj.optString("stream_id").ifBlank { obj.optString("id") }
                break
            }
        }

        var preferredExt = "m3u8"
        var skipMissingUrls = false
        if (firstMissingId.isNotBlank()) {
            val encFirst = URLEncoder.encode(firstMissingId, "UTF-8")
            val m3u8Code = probeHttpStatus("$base/live/$encUser/$encPass/$encFirst.m3u8")
            if (m3u8Code == 404 || m3u8Code == 400 || m3u8Code == 405) {
                val tsCode = probeHttpStatus("$base/live/$encUser/$encPass/$encFirst.ts")
                if (tsCode in 200..399) {
                    preferredExt = "ts"
                } else if (tsCode == 404 || tsCode == 400 || tsCode == 405) {
                    skipMissingUrls = true
                }
            }
        }

        val sb = StringBuilder("#EXTM3U\n")
        var addedCount = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("stream_id").ifBlank { obj.optString("id") }
            if (id.isBlank()) continue
            val direct = obj.optString("direct_source", "").trim()
            val urlField = obj.optString("url", "").trim()
            val embeddedUrl = when {
                direct.startsWith("http://", true) || direct.startsWith("https://", true) -> direct
                urlField.startsWith("http://", true) || urlField.startsWith("https://", true) -> urlField
                else -> ""
            }
            if (embeddedUrl.isBlank() && skipMissingUrls) continue
            val name = obj.optString("name", "Canal $id").replace(Regex("[\r\n\"]"), " ").trim()
            val logo = obj.optString("stream_icon", "").replace(Regex("[\r\n\"]"), " ").trim()
            val tvgId = obj.optString("epg_channel_id", "").replace(Regex("[\r\n\"]"), " ").trim()
            val cat = (catMap[obj.optString("category_id")] ?: obj.optString("category_name", "TV en vivo"))
                .replace(Regex("[\r\n\"]"), " ").trim()
            val resolvedUrl = embeddedUrl.ifBlank {
                "$base/live/$encUser/$encPass/${URLEncoder.encode(id, "UTF-8")}.$preferredExt"
            }
            sb.append("#EXTINF:-1 tvg-id=\"$tvgId\" tvg-logo=\"$logo\" group-title=\"$cat\",$name\n")
            sb.append("$resolvedUrl\n")
            addedCount++
        }
        if (addedCount == 0 && skipMissingUrls) {
            error("El servidor entregó ${arr.length()} canales pero no publica enlaces de reproducción estándar (.m3u8 / .ts devuelven HTTP 404). Ese proveedor solo reproduce dentro de su propia app oficial.")
        }
        return if (addedCount > 0) sb.toString() else null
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

    private fun normalizeGoogleDriveUrl(rawUrl: String): String {
        val fileMatch = Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]{10,})""", RegexOption.IGNORE_CASE).find(rawUrl)
        val openMatch = Regex("""drive\.google\.com/(?:open|uc)\?[^#]*\bid=([a-zA-Z0-9_-]{10,})""", RegexOption.IGNORE_CASE).find(rawUrl)
        val fileId = fileMatch?.groupValues?.getOrNull(1) ?: openMatch?.groupValues?.getOrNull(1)
        return if (!fileId.isNullOrBlank()) {
            "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"
        } else {
            rawUrl
        }
    }

    private fun isGoogleDriveSignIn(raw: String): Boolean {
        val lower = raw.take(4000).lowercase()
        return lower.contains("google drive: sign-in") ||
            (lower.contains("accounts.google.com") && lower.contains("servicelogin"))
    }

    private fun isAntiBotOrHtml(raw: String): Boolean {
        val body = raw.removePrefix("\uFEFF").trimStart()
        return body.startsWith("<!doctype html", ignoreCase = true) ||
            body.startsWith("<html", ignoreCase = true) ||
            body.contains("aes.js", ignoreCase = true) ||
            body.contains("__test=", ignoreCase = true) ||
            body.contains("slowAES.decrypt", ignoreCase = true)
    }

    suspend fun fetchPlaylistText(url: String): Result<String> = withContext(Dispatchers.IO) {
        val effectiveUrl = normalizeGoogleDriveUrl(url)
        val userAgents = listOf(
            "VLC/3.0.20 LibVLC/3.0.20",
            "IPTVSmartersPro",
            "Mozilla/5.0 (Linux; Android 12; TV Box) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        )
        var lastResult: Result<String>? = null
        var sawHtmlChallenge = false
        var sawPrivateDrive = false

        for (ua in userAgents) {
            val res = executeText(effectiveUrl, ua)
            lastResult = res
            if (res.isSuccess) {
                val body = res.getOrNull().orEmpty()
                if (isGoogleDriveSignIn(body)) {
                    sawPrivateDrive = true
                    break
                }
                if (!isAntiBotOrHtml(body) && body.isNotBlank()) {
                    return@withContext res
                }
                sawHtmlChallenge = true
            } else {
                val msg = res.exceptionOrNull()?.message.orEmpty()
                if (msg.contains("404") || msg.contains("410")) return@withContext res
            }
        }

        if (sawPrivateDrive) {
            return@withContext Result.failure(
                IllegalStateException("El archivo de Google Drive es privado. Cambiá el permiso a \"Cualquier persona con el enlace\" (Lector).")
            )
        }

        // Reintento HTTP plano para TV Box antiguas con problemas TLS/SSL (no aplica a Google Drive)
        if (effectiveUrl.startsWith("https://", ignoreCase = true) && !effectiveUrl.contains("google.com", ignoreCase = true)) {
            val httpUrl = effectiveUrl.replaceFirst(Regex("^https://", RegexOption.IGNORE_CASE), "http://")
            val httpRes = executeText(httpUrl, "VLC/3.0.20 LibVLC/3.0.20")
            if (httpRes.isSuccess) {
                val body = httpRes.getOrNull().orEmpty()
                if (!isAntiBotOrHtml(body) && body.isNotBlank()) {
                    return@withContext httpRes
                }
                sawHtmlChallenge = true
            }
        }

        if (sawHtmlChallenge) {
            return@withContext Result.failure(
                IllegalStateException("El servidor devolvió una página HTML o filtro anti-bot en lugar de la lista M3U.")
            )
        }
        lastResult ?: Result.failure(IllegalStateException("No se pudo descargar la lista."))
    }
}
