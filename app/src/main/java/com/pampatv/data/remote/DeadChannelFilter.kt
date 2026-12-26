package com.pampatv.player.data.remote

import android.content.Context
import com.pampatv.player.data.local.ChannelEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class StreamHealthOutcome(
    val url: String,
    val statusCode: Int,
    val ok: Boolean,
    val isDead: Boolean,
    val reason: String? = null
)

/**
 * Automatic filter that omits confirmed dead (404/410/502/503/unreachable) stream URLs
 * across all playlists without modifying the Room database schema.
 * Confirmed dead URLs are cached in SharedPreferences for 48 hours so recovered streams
 * can be retried automatically later, or restored manually from Settings.
 */
object DeadChannelFilter {
    private const val PREFS_NAME = "pampatv_dead_channels_v1"
    private const val KEY_MAP = "dead_url_timestamps"
    private const val DEAD_TTL_MS = 48L * 60L * 60L * 1000L
    private const val MAX_CONCURRENCY = 6

    private val deadHttpStatuses = setOf(404, 410, 502, 503, 520, 521, 522, 523, 524, 525, 526)
    private val mediaExtRegex = Regex("""\.(m3u8|ts|mp4|mkv|webm|mpd)(\?|$|#)""", RegexOption.IGNORE_CASE)

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(false)
        .build()

    private val _deadUrls = MutableStateFlow<Set<String>>(emptySet())
    val deadUrls: StateFlow<Set<String>> = _deadUrls.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scanProgress = MutableStateFlow<String?>(null)
    val scanProgress: StateFlow<String?> = _scanProgress.asStateFlow()

    private val sessionCheckedUrls = ConcurrentHashMap.newKeySet<String>()
    private val scanLock = AtomicBoolean(false)
    private var loaded = false

    fun normalizeUrl(raw: String): String =
        raw.trim().lowercase().trimEnd('/')

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MAP, null) ?: return
        val now = System.currentTimeMillis()
        val kept = mutableSetOf<String>()
        val freshJson = JSONObject()
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val ts = obj.optLong(key, 0L)
                if (ts > 0L && now - ts < DEAD_TTL_MS) {
                    kept.add(key)
                    freshJson.put(key, ts)
                }
            }
        }
        if (kept.size != _deadUrls.value.size) {
            _deadUrls.value = kept
        }
        prefs.edit().putString(KEY_MAP, freshJson.toString()).apply()
    }

    private fun persistMap(context: Context, mutate: (JSONObject) -> Unit) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = runCatching { JSONObject(prefs.getString(KEY_MAP, "{}") ?: "{}") }.getOrDefault(JSONObject())
        mutate(obj)
        val keys = mutableSetOf<String>()
        val iter = obj.keys()
        while (iter.hasNext()) keys.add(iter.next())
        _deadUrls.value = keys
        prefs.edit().putString(KEY_MAP, obj.toString()).apply()
    }

    fun isDead(url: String): Boolean =
        normalizeUrl(url) in _deadUrls.value

    fun markDead(context: Context, url: String) {
        ensureLoaded(context)
        val key = normalizeUrl(url)
        if (key.isBlank()) return
        sessionCheckedUrls.add(key)
        if (key in _deadUrls.value) return
        val now = System.currentTimeMillis()
        persistMap(context) { obj -> obj.put(key, now) }
    }

    fun markAlive(context: Context, url: String) {
        ensureLoaded(context)
        val key = normalizeUrl(url)
        if (key.isBlank()) return
        sessionCheckedUrls.add(key)
        if (key !in _deadUrls.value) return
        persistMap(context) { obj -> obj.remove(key) }
    }

    fun clearAll(context: Context) {
        ensureLoaded(context)
        sessionCheckedUrls.clear()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_MAP).apply()
        _deadUrls.value = emptySet()
    }

    suspend fun probeUrl(url: String, userAgent: String? = null, referrer: String? = null): StreamHealthOutcome =
        withContext(Dispatchers.IO) {
            val trimmed = url.trim()
            if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
                return@withContext StreamHealthOutcome(trimmed, 0, ok = false, isDead = false)
            }
            runCatching {
                val reqBuilder = Request.Builder()
                    .url(trimmed)
                    .get()
                    .header("User-Agent", userAgent?.takeIf { it.isNotBlank() } ?: "VLC/3.0.20 LibVLC/3.0.20")
                    .header("Accept", "*/*")
                    .header("Accept-Encoding", "identity")
                    .header("Range", "bytes=0-1023")
                    .header("Connection", "close")
                if (!referrer.isNullOrBlank()) {
                    reqBuilder.header("Referer", referrer)
                }
                probeClient.newCall(reqBuilder.build()).execute().use { res ->
                    val code = res.code
                    val ct = (res.header("Content-Type") ?: "").lowercase()
                    val finalUrl = res.request.url.toString()
                    val isMedia = mediaExtRegex.containsMatchIn(finalUrl) || mediaExtRegex.containsMatchIn(trimmed)
                    when {
                        code in deadHttpStatuses ->
                            StreamHealthOutcome(trimmed, code, ok = false, isDead = true, reason = "HTTP $code")
                        code in 200..299 && ct.contains("text/html") && isMedia ->
                            StreamHealthOutcome(trimmed, code, ok = false, isDead = true, reason = "HTML en lugar de stream")
                        code in 200..399 || code == 416 ->
                            StreamHealthOutcome(trimmed, code, ok = true, isDead = false)
                        else ->
                            StreamHealthOutcome(trimmed, code, ok = false, isDead = false)
                    }
                }
            }.getOrElse { err ->
                when (err) {
                    is UnknownHostException,
                    is ConnectException,
                    is NoRouteToHostException ->
                        StreamHealthOutcome(trimmed, 0, ok = false, isDead = true, reason = "Servidor inaccesible")
                    else ->
                        StreamHealthOutcome(trimmed, 0, ok = false, isDead = false)
                }
            }
        }

    suspend fun scanChannels(
        context: Context,
        channels: List<ChannelEntity>,
        forceRescan: Boolean = false
    ): Int = withContext(Dispatchers.IO) {
        ensureLoaded(context)
        if (!scanLock.compareAndSet(false, true)) return@withContext 0
        if (forceRescan) {
            sessionCheckedUrls.clear()
        }
        val currentDead = _deadUrls.value
        val uniqueCandidates = LinkedHashMap<String, ChannelEntity>()
        channels.forEach { ch ->
            if (!ch.streamUrl.startsWith("http://", ignoreCase = true) &&
                !ch.streamUrl.startsWith("https://", ignoreCase = true)
            ) return@forEach
            val key = normalizeUrl(ch.streamUrl)
            if (key in currentDead && !forceRescan) return@forEach
            if (key in sessionCheckedUrls) return@forEach
            uniqueCandidates.putIfAbsent(key, ch)
        }
        if (uniqueCandidates.isEmpty()) {
            scanLock.set(false)
            return@withContext 0
        }

        val queue = uniqueCandidates.values.toList()
        val total = queue.size
        val done = AtomicInteger(0)
        val newlyDead = mutableSetOf<String>()
        val newlyAlive = mutableSetOf<String>()
        val semaphore = Semaphore(MAX_CONCURRENCY)

        _isScanning.value = true
        _scanProgress.value = "Analizando 0/$total..."
        try {
            queue.chunked(24).forEach { batch ->
                val outcomes = coroutineScope {
                    batch.map { ch ->
                        async {
                            semaphore.withPermit {
                                val out = probeUrl(ch.streamUrl, ch.userAgent, ch.referrer)
                                val c = done.incrementAndGet()
                                _scanProgress.value = "Analizando $c/$total..."
                                out
                            }
                        }
                    }.awaitAll()
                }
                val batchDead = mutableListOf<String>()
                val batchAlive = mutableListOf<String>()
                outcomes.forEach { out ->
                    val key = normalizeUrl(out.url)
                    sessionCheckedUrls.add(key)
                    if (out.isDead) {
                        batchDead.add(key)
                        newlyDead.add(key)
                    } else if (out.ok) {
                        batchAlive.add(key)
                        newlyAlive.add(key)
                    }
                }
                if (batchDead.isNotEmpty() || batchAlive.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    persistMap(context) { obj ->
                        batchDead.forEach { k -> if (!obj.has(k)) obj.put(k, now) }
                        batchAlive.forEach { k -> obj.remove(k) }
                    }
                }
            }
            newlyDead.size
        } finally {
            _isScanning.value = false
            _scanProgress.value = null
            scanLock.set(false)
        }
    }
}
