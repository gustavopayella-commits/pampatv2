package com.pampatv.player.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.pampatv.player.data.hardware.HardwareProfile
import com.pampatv.player.data.local.ChannelEntity
import com.pampatv.player.data.local.EpgProgramEntity
import com.pampatv.player.data.local.PampaDatabase
import com.pampatv.player.data.local.PlaylistEntity
import com.pampatv.player.data.local.WatchHistoryEntity
import com.pampatv.player.data.parser.M3uParser
import com.pampatv.player.data.parser.XmltvParser
import com.pampatv.player.data.parser.ZipPlaylistExtractor
import com.pampatv.player.data.remote.XtreamClient
import com.pampatv.player.data.remote.XtreamCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID

class IptvRepository(
    private val context: Context,
    private val db: PampaDatabase,
    val hardwareProfile: HardwareProfile,
    private val xtreamClient: XtreamClient = XtreamClient()
) {
    val playlists: Flow<List<PlaylistEntity>> = db.playlistDao().observeAll()
    val channels: Flow<List<ChannelEntity>> = db.channelDao().observeVisible()
    val favorites: Flow<List<ChannelEntity>> = db.channelDao().observeFavorites()
    val history: Flow<List<WatchHistoryEntity>> = db.historyDao().observeRecent()
    val epgPrograms: Flow<List<EpgProgramEntity>> =
        db.epgDao().observeUpcoming(System.currentTimeMillis() - 3600_000L)

    suspend fun importFromUrl(name: String, url: String, autoRefreshHours: Int = 12): Result<Int> =
        withContext(Dispatchers.IO) {
            if (!M3uParser.isSafeStreamUrl(url)) return@withContext Result.failure(IllegalArgumentException("URL inválida"))
            val text = xtreamClient.fetchPlaylistText(url).getOrElse { return@withContext Result.failure(it) }
            saveParsedPlaylist(name, "URL", url, text, autoRefreshHours)
        }

    suspend fun importFromXtream(name: String, creds: XtreamCredentials): Result<Int> =
        withContext(Dispatchers.IO) {
            val m3u = xtreamClient.fetchM3u(creds).getOrElse { return@withContext Result.failure(it) }
            val result = saveParsedPlaylist(name, "XTREAM", creds.m3uPlaylistUrl(), m3u, 12, creds)
            // Intenta cargar guía EPG asociada automáticamente
            xtreamClient.fetchTextUrl(creds.xmltvUrl()).onSuccess { xml ->
                val epg = XmltvParser.parse(xml)
                if (epg.isNotEmpty()) db.epgDao().upsertAll(epg)
            }
            result
        }

    suspend fun importDirectStream(name: String, streamUrl: String, group: String = "Conexión directa"): Result<Int> =
        withContext(Dispatchers.IO) {
            if (!M3uParser.isSafeStreamUrl(streamUrl)) {
                return@withContext Result.failure(IllegalArgumentException("Dirección o puerto inválido"))
            }
            val content = "#EXTINF:-1 group-title=\"$group\",$name\n$streamUrl"
            saveParsedPlaylist(name, "DIRECT", streamUrl, content, 0)
        }

    suspend fun importFromUri(name: String, uri: Uri, fileName: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val lower = fileName.lowercase()
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    if (lower.endsWith(".zip")) {
                        var total = 0
                        val entries = ZipPlaylistExtractor.extract(stream)
                        entries.forEach { entry ->
                            if (entry.fileName.lowercase().endsWith(".xml")) {
                                db.epgDao().upsertAll(XmltvParser.parse(entry.content))
                            } else {
                                saveParsedPlaylist("$name (${entry.fileName})", "FILE", null, entry.content, 0)
                                    .onSuccess { total += it }
                            }
                        }
                        total
                    } else {
                        val content = stream.bufferedReader(Charsets.UTF_8).readText()
                        if (lower.endsWith(".xml")) {
                            val epg = XmltvParser.parse(content)
                            db.epgDao().upsertAll(epg)
                            epg.size
                        } else {
                            saveParsedPlaylist(name, "FILE", null, content, 0).getOrThrow()
                        }
                    }
                } ?: error("No se pudo abrir el archivo")
            }
        }

    private suspend fun saveParsedPlaylist(
        name: String,
        sourceType: String,
        sourceUrl: String?,
        rawContent: String,
        refreshHours: Int,
        xtream: XtreamCredentials? = null
    ): Result<Int> = runCatching {
        val id = "pl_" + UUID.randomUUID().toString().take(8)
        val parsed = M3uParser.parse(rawContent, id)
        val playlist = PlaylistEntity(
            id = id,
            name = name.ifBlank { "Lista IPTV" },
            sourceType = sourceType,
            sourceUrl = sourceUrl,
            epgUrl = parsed.epgUrl,
            xtreamHost = xtream?.serverUrl,
            xtreamPort = xtream?.port,
            xtreamUser = xtream?.username,
            autoRefreshHours = refreshHours,
            channelCount = parsed.channels.size
        )
        db.playlistDao().upsert(playlist)
        if (parsed.channels.isNotEmpty()) {
            db.channelDao().upsertAll(parsed.channels)
        }
        parsed.epgUrl?.let { epgUrl ->
            xtreamClient.fetchTextUrl(epgUrl).onSuccess { xml ->
                val items = XmltvParser.parse(xml)
                if (items.isNotEmpty()) db.epgDao().upsertAll(items)
            }
        }
        parsed.channels.size
    }

    suspend fun toggleFavorite(channelId: String, favorite: Boolean) {
        db.channelDao().setFavorite(channelId, favorite)
    }

    suspend fun hideChannel(channelId: String) {
        db.channelDao().setHidden(channelId, true)
    }

    suspend fun deletePlaylist(playlistId: String) {
        db.channelDao().deleteByPlaylist(playlistId)
        db.playlistDao().deleteById(playlistId)
    }

    suspend fun removeDuplicates(): Int = withContext(Dispatchers.IO) {
        val all = db.channelDao().observeVisible().first()
        val seen = mutableSetOf<String>()
        val dupIds = mutableListOf<String>()
        all.forEach { ch ->
            val key = "${ch.name.trim().lowercase()}::${ch.streamUrl.trim().lowercase().trimEnd('/')}"
            if (!seen.add(key)) dupIds.add(ch.id)
        }
        if (dupIds.isNotEmpty()) db.channelDao().deleteByIds(dupIds)
        dupIds.size
    }

    suspend fun recordHistory(channel: ChannelEntity, engineUsed: String) {
        db.historyDao().upsert(
            WatchHistoryEntity(
                channelId = channel.id,
                channelName = channel.name,
                groupTitle = channel.groupTitle,
                contentKind = channel.contentKind,
                engineUsed = engineUsed
            )
        )
    }

    suspend fun refreshAutoUpdatePlaylists() = withContext(Dispatchers.IO) {
        syncDefaultRemoteLists()
        val all = db.playlistDao().observeAll().first()
        all.filter {
            it.enabled &&
                it.autoRefreshHours > 0 &&
                !it.sourceUrl.isNullOrBlank() &&
                !it.id.startsWith(AUTO_PLAYLIST_ID_PREFIX)
        }.forEach { pl ->
            xtreamClient.fetchTextUrl(pl.sourceUrl!!).onSuccess { text ->
                val parsed = M3uParser.parse(text, pl.id)
                if (parsed.channels.isNotEmpty()) {
                    db.channelDao().deleteByPlaylist(pl.id)
                    db.channelDao().upsertAll(parsed.channels)
                    db.playlistDao().updateStats(pl.id, parsed.channels.size, System.currentTimeMillis())
                }
            }
        }
    }

    data class SyncReport(
        val loadedCount: Int,
        val totalChannels: Int,
        val skippedCount: Int,
        val loadedNames: List<String>
    )

    suspend fun syncDefaultRemoteList(baseUrl: String = DEFAULT_AUTO_PLAYLIST_URL): Result<Int> =
        syncDefaultRemoteLists(if (baseUrl in AUTO_PLAYLIST_URLS) AUTO_PLAYLIST_URLS else listOf(baseUrl))

    suspend fun syncDefaultRemoteLists(urls: List<String> = AUTO_PLAYLIST_URLS): Result<Int> =
        syncDefaultRemoteListsWithReport(urls).map { it.totalChannels }

    suspend fun syncDefaultRemoteListsWithReport(urls: List<String> = AUTO_PLAYLIST_URLS): Result<SyncReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                data class FetchOutcome(
                    val url: String,
                    val plId: String,
                    val body: String?,
                    val isNotFound: Boolean,
                    val errorMsg: String
                )

                val outcomes = coroutineScope {
                    urls.map { targetUrl ->
                        async {
                            val plId = autoPlaylistIdFor(targetUrl)
                            val fetchResult = xtreamClient.fetchPlaylistText(targetUrl)
                            val body = fetchResult.getOrNull()
                            val errMsg = fetchResult.exceptionOrNull()?.message.orEmpty()
                            if (body == null) {
                                Log.w("PaMpA-TV", "Lista omitida ($targetUrl): $errMsg")
                            }
                            FetchOutcome(
                                url = targetUrl,
                                plId = plId,
                                body = body,
                                isNotFound = errMsg.contains("404") || errMsg.contains("410"),
                                errorMsg = errMsg
                            )
                        }
                    }.awaitAll()
                }

                var totalChannels = 0
                var skippedCount = 0
                val loadedIds = mutableSetOf<String>()
                val loadedNames = mutableListOf<String>()
                val epgUrlsToFetch = mutableSetOf<String>()
                val plainUrlRegex = Regex("^https?://", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))

                outcomes.forEach { outcome ->
                    val body = outcome.body
                    if (body == null) {
                        skippedCount++
                        // Si el servidor confirmó 404/410, omitir/eliminar esa lista automática previa
                        if (outcome.isNotFound) {
                            db.channelDao().deleteByPlaylist(outcome.plId)
                            db.playlistDao().deleteById(outcome.plId)
                        }
                        return@forEach
                    }

                    val trimmed = body.removePrefix("\uFEFF").trimStart()
                    val looksLikeHtml = trimmed.startsWith("<!doctype html", ignoreCase = true) ||
                        trimmed.startsWith("<html", ignoreCase = true)
                    val looksLikePlaylist = !looksLikeHtml && (
                        trimmed.startsWith("#EXTM3U") ||
                            trimmed.contains("#EXTINF:") ||
                            plainUrlRegex.containsMatchIn(trimmed)
                        )
                    if (!looksLikePlaylist) {
                        skippedCount++
                        Log.w("PaMpA-TV", "Contenido inválido omitido (${outcome.url})")
                        return@forEach
                    }

                    val parsed = M3uParser.parse(trimmed, outcome.plId)
                    if (parsed.channels.isEmpty()) {
                        skippedCount++
                        return@forEach
                    }

                    val fileName = outcome.url.substringBefore('?').substringAfterLast('/').ifBlank { "Lista PaMpA" }
                    val playlist = PlaylistEntity(
                        id = outcome.plId,
                        name = "$fileName (apli.xo.je)",
                        sourceType = "URL",
                        sourceUrl = outcome.url,
                        epgUrl = parsed.epgUrl,
                        xtreamHost = null,
                        xtreamPort = null,
                        xtreamUser = null,
                        autoRefreshHours = 12,
                        channelCount = parsed.channels.size,
                        lastUpdatedMs = System.currentTimeMillis(),
                        enabled = true
                    )
                    db.playlistDao().upsert(playlist)
                    db.channelDao().deleteByPlaylist(outcome.plId)
                    db.channelDao().upsertAll(parsed.channels)
                    loadedIds.add(outcome.plId)
                    loadedNames.add(fileName)
                    totalChannels += parsed.channels.size
                    parsed.epgUrl?.let { if (epgUrlsToFetch.size < 2) epgUrlsToFetch.add(it) }
                }

                // Limpiar la entrada antigua combinada si existía de una versión previa
                if (loadedIds.isNotEmpty() && AUTO_PLAYLIST_ID !in loadedIds) {
                    db.channelDao().deleteByPlaylist(AUTO_PLAYLIST_ID)
                    db.playlistDao().deleteById(AUTO_PLAYLIST_ID)
                }

                epgUrlsToFetch.forEach { epgUrl ->
                    xtreamClient.fetchTextUrl(epgUrl).onSuccess { xml ->
                        val epg = XmltvParser.parse(xml)
                        if (epg.isNotEmpty()) db.epgDao().upsertAll(epg)
                    }
                }
                SyncReport(
                    loadedCount = loadedIds.size,
                    totalChannels = totalChannels,
                    skippedCount = skippedCount,
                    loadedNames = loadedNames
                )
            }
        }

    private fun autoPlaylistIdFor(url: String): String {
        val fileName = url.substringBefore('?').substringAfterLast('/').lowercase()
        val slug = fileName.replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "lista" }
        return "$AUTO_PLAYLIST_ID_PREFIX$slug"
    }

    companion object {
        const val AUTO_PLAYLIST_ID_PREFIX = "pl_auto_"
        const val AUTO_PLAYLIST_ID = "pl_auto_apli"
        const val DEFAULT_AUTO_PLAYLIST_URL = "https://apli.xo.je/listas/CA.m3u"
        val AUTO_PLAYLIST_URLS = listOf(
            "https://apli.xo.je/listas/CA.m3u",
            "https://apli.xo.je/listas/CA.m3u8",
            "https://apli.xo.je/listas/CB.m3u",
            "https://apli.xo.je/listas/CB.m3u8",
            "https://apli.xo.je/listas/CC.m3u",
            "https://apli.xo.je/listas/CC.m3u8",
            "https://apli.xo.je/listas/CD.m3u",
            "https://apli.xo.je/listas/CD.m3u8",
            "https://apli.xo.je/listas/CE.m3u",
            "https://apli.xo.je/listas/CE.m3u8"
        )
    }
}
