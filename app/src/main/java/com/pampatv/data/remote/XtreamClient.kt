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
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    suspend fun fetchM3u(credentials: XtreamCredentials): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(credentials.m3uPlaylistUrl())
                .header("User-Agent", "PaMpA-TV/1.0 (Android TV)")
                .build()
            okHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Error Xtream HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
        }
    }

    suspend fun fetchTextUrl(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PaMpA-TV/1.0 (Android TV)")
                .build()
            okHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Error HTTP ${response.code}")
                response.body?.string().orEmpty()
            }
        }
    }
}
