package com.pampatv.player.data.repository

import android.content.Context
import android.net.Uri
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
            val text = xtreamClient.fetchTextUrl(url).getOrElse { return@withContext Result.failure(it) }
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
        val all = db.playlistDao().observeAll().first()
        all.filter { it.enabled && it.autoRefreshHours > 0 && !it.sourceUrl.isNullOrBlank() }.forEach { pl ->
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
}
