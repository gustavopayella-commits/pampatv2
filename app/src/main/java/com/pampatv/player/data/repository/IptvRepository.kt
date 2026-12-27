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
import com.pampatv.player.data.remote.AppUpdateInfo
import com.pampatv.player.data.remote.AppUpdateManager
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
            val trimmed = url.trim()
            val normalizedUrl = if (trimmed.isNotBlank() && !trimmed.contains("://")) {
                "https://$trimmed"
            } else {
                trimmed
            }
            if (!M3uParser.isSafeStreamUrl(normalizedUrl)) {
                return@withContext Result.failure(IllegalArgumentException("URL inválida (ej: https://servidor/lista.m3u8)"))
            }
            val text = xtreamClient.fetchPlaylistText(normalizedUrl).getOrElse { return@withContext Result.failure(it) }
            saveParsedPlaylist(name, "URL", normalizedUrl, text, autoRefreshHours)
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
        val cleaned = rawContent.removePrefix("\uFEFF").trimStart()
        val looksLikeHtml = cleaned.startsWith("<!doctype html", ignoreCase = true) ||
            cleaned.startsWith("<html", ignoreCase = true) ||
            cleaned.contains("aes.js", ignoreCase = true) ||
            cleaned.contains("__test=", ignoreCase = true)
        if (looksLikeHtml) {
            error("El enlace devolvió una página HTML o filtro anti-bot en lugar de una lista M3U.")
        }

        val id = "pl_" + UUID.randomUUID().toString().take(8)
        val parsed = M3uParser.parse(cleaned, id)
        if (parsed.channels.isEmpty()) {
            error("No se encontraron canales válidos en la lista.")
        }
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
        parsed.channels.chunked(500).forEach { batch ->
            db.channelDao().upsertAll(batch)
        }
        parsed.epgUrl?.let { epgUrl ->
            xtreamClient.fetchTextUrl(epgUrl).onSuccess { xml ->
                val items = XmltvParser.parse(xml)
                if (items.isNotEmpty()) {
                    items.chunked(500).forEach { batch -> db.epgDao().upsertAll(batch) }
                }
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
        val loadedNames: List<String>,
        val lastErrorReason: String? = null,
        val appUpdate: AppUpdateInfo? = null
    )

    suspend fun syncDefaultRemoteList(baseUrl: String = ""): Result<Int> =
        syncDefaultRemoteLists(if (baseUrl.isBlank() || baseUrl in AUTO_PLAYLIST_URLS) emptyList() else listOf(baseUrl))

    suspend fun syncDefaultRemoteLists(urls: List<String> = emptyList()): Result<Int> =
        syncDefaultRemoteListsWithReport(urls).map { it.totalChannels }

    private fun decodeBasicHtml(raw: String): String =
        raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")

    private fun driveDownloadUrl(fileId: String): String =
        "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"

    private fun pickApkEntry(candidates: List<AppUpdateInfo>): AppUpdateInfo? {
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { it.fileName.trim().equals("pampatv1.apk", ignoreCase = true) }
            ?: candidates.first()
    }

    suspend fun checkForAppUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val htmlText = xtreamClient.fetchTextUrl(DEFAULT_DRIVE_FOLDER_URL).getOrNull() ?: return@withContext null
        val regex = Regex("""id="entry-([a-zA-Z0-9_-]+)"[\s\S]*?flip-entry-title">([^<]+)<""")
        val seen = mutableSetOf<String>()
        val apkCandidates = mutableListOf<AppUpdateInfo>()
        regex.findAll(htmlText).forEach { m ->
            val fileId = m.groupValues[1].trim()
            val fileName = decodeBasicHtml(m.groupValues[2].trim())
            if (fileId.isBlank() || !seen.add(fileId)) return@forEach
            if (fileName.lowercase().endsWith(".apk")) {
                apkCandidates.add(
                    AppUpdateInfo(
                        fileId = fileId,
                        fileName = fileName,
                        downloadUrl = driveDownloadUrl(fileId)
                    )
                )
            }
        }
        val picked = pickApkEntry(apkCandidates) ?: return@withContext null
        if (AppUpdateManager.shouldPromptUpdate(context, picked)) picked else null
    }

    suspend fun syncDefaultRemoteListsWithReport(urls: List<String> = emptyList()): Result<SyncReport> =
        withContext(Dispatchers.IO) {
            runCatching {
                data class DriveEntry(val name: String, val url: String, val plId: String)
                data class FetchOutcome(
                    val entry: DriveEntry,
                    val body: String?,
                    val isNotFound: Boolean,
                    val errorMsg: String
                )

                val discoveredEntries = mutableListOf<DriveEntry>()
                val epgUrlsToFetch = mutableSetOf<String>()
                var detectedAppUpdate: AppUpdateInfo? = null

                if (urls.isNotEmpty()) {
                    urls.forEach { targetUrl ->
                        val fname = targetUrl.substringBefore('?').substringAfterLast('/').ifBlank { "Lista IPTV" }
                        discoveredEntries.add(DriveEntry(fname, targetUrl, autoPlaylistIdFor(targetUrl)))
                    }
                } else {
                    // 1. Escanear dinámicamente la carpeta pública de Google Drive
                    xtreamClient.fetchTextUrl(DEFAULT_DRIVE_FOLDER_URL).onSuccess { htmlText ->
                        val regex = Regex("""id="entry-([a-zA-Z0-9_-]+)"[\s\S]*?flip-entry-title">([^<]+)<""")
                        val seen = mutableSetOf<String>()
                        val apkCandidates = mutableListOf<AppUpdateInfo>()
                        regex.findAll(htmlText).forEach { m ->
                            val fileId = m.groupValues[1].trim()
                            val fileName = decodeBasicHtml(m.groupValues[2].trim())
                            if (fileId.isBlank() || !seen.add(fileId)) return@forEach
                            val lower = fileName.lowercase()
                            val downloadUrl = driveDownloadUrl(fileId)
                            when {
                                lower.endsWith(".apk") -> {
                                    apkCandidates.add(
                                        AppUpdateInfo(
                                            fileId = fileId,
                                            fileName = fileName,
                                            downloadUrl = downloadUrl
                                        )
                                    )
                                }
                                lower.endsWith(".m3u") || lower.endsWith(".m3u8") || lower.endsWith(".txt") -> {
                                    discoveredEntries.add(
                                        DriveEntry(fileName, downloadUrl, autoPlaylistIdFor(fileName))
                                    )
                                }
                                (lower.endsWith(".xml") || lower.endsWith(".xmltv")) && epgUrlsToFetch.size < 2 -> {
                                    epgUrlsToFetch.add(downloadUrl)
                                }
                            }
                        }
                        val pickedApk = pickApkEntry(apkCandidates)
                        if (pickedApk != null && AppUpdateManager.shouldPromptUpdate(context, pickedApk)) {
                            detectedAppUpdate = pickedApk
                        }
                    }

                    // 2. Respaldo directo si la vista de carpeta no responde
                    if (discoveredEntries.isEmpty()) {
                        discoveredEntries.add(
                            DriveEntry(
                                name = "CA.m3u",
                                url = DEFAULT_AUTO_PLAYLIST_URL,
                                plId = autoPlaylistIdFor("CA.m3u")
                            )
                        )
                    }
                }

                val outcomes = coroutineScope {
                    discoveredEntries.map { entry ->
                        async {
                            val fetchResult = xtreamClient.fetchPlaylistText(entry.url)
                            val body = fetchResult.getOrNull()
                            val errMsg = fetchResult.exceptionOrNull()?.message.orEmpty()
                            if (body == null) {
                                Log.w("PaMpA-TV", "Lista omitida (${entry.name}): $errMsg")
                            }
                            FetchOutcome(
                                entry = entry,
                                body = body,
                                isNotFound = errMsg.contains("404") || errMsg.contains("410"),
                                errorMsg = errMsg
                            )
                        }
                    }.awaitAll()
                }

                var totalChannels = 0
                var skippedCount = 0
                var lastErrorReason: String? = null
                val loadedIds = mutableSetOf<String>()
                val loadedNames = mutableListOf<String>()
                val plainUrlRegex = Regex("^https?://", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))

                outcomes.forEach { outcome ->
                    val entry = outcome.entry
                    val body = outcome.body
                    if (body == null) {
                        skippedCount++
                        if (outcome.errorMsg.isNotBlank() && lastErrorReason == null) {
                            lastErrorReason = outcome.errorMsg
                        }
                        if (outcome.isNotFound) {
                            db.channelDao().deleteByPlaylist(entry.plId)
                            db.playlistDao().deleteById(entry.plId)
                        }
                        return@forEach
                    }

                    val trimmed = body.removePrefix("\uFEFF").trimStart()
                    val looksLikeHtml = trimmed.startsWith("<!doctype html", ignoreCase = true) ||
                        trimmed.startsWith("<html", ignoreCase = true) ||
                        trimmed.contains("aes.js", ignoreCase = true) ||
                        trimmed.contains("__test=", ignoreCase = true)
                    val looksLikePlaylist = !looksLikeHtml && (
                        trimmed.startsWith("#EXTM3U") ||
                            trimmed.contains("#EXTINF:") ||
                            plainUrlRegex.containsMatchIn(trimmed)
                        )
                    if (!looksLikePlaylist) {
                        skippedCount++
                        if (looksLikeHtml) {
                            lastErrorReason = "El archivo devolvió una página HTML en lugar de la lista M3U."
                        }
                        Log.w("PaMpA-TV", "Contenido inválido omitido (${entry.name})")
                        return@forEach
                    }

                    val parsed = M3uParser.parse(trimmed, entry.plId)
                    if (parsed.channels.isEmpty()) {
                        skippedCount++
                        return@forEach
                    }

                    val playlist = PlaylistEntity(
                        id = entry.plId,
                        name = entry.name,
                        sourceType = "URL",
                        sourceUrl = entry.url,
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
                    db.channelDao().deleteByPlaylist(entry.plId)
                    parsed.channels.chunked(500).forEach { batch ->
                        db.channelDao().upsertAll(batch)
                    }
                    loadedIds.add(entry.plId)
                    loadedNames.add(entry.name)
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
                        if (epg.isNotEmpty()) {
                            epg.chunked(500).forEach { batch -> db.epgDao().upsertAll(batch) }
                        }
                    }
                }
                SyncReport(
                    loadedCount = loadedIds.size,
                    totalChannels = totalChannels,
                    skippedCount = skippedCount,
                    loadedNames = loadedNames,
                    lastErrorReason = lastErrorReason,
                    appUpdate = detectedAppUpdate
                )
            }
        }

    private fun autoPlaylistIdFor(urlOrName: String): String {
        val fileName = urlOrName.substringBefore('?').substringAfterLast('/').lowercase()
        val slug = fileName.replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "lista" }
        return "$AUTO_PLAYLIST_ID_PREFIX$slug"
    }

    companion object {
        const val AUTO_PLAYLIST_ID_PREFIX = "pl_auto_"
        const val AUTO_PLAYLIST_ID = "pl_auto_apli"
        const val DEFAULT_DRIVE_FOLDER_ID = "1JE-VhX37lf_Nk8EkcjNLkLeHAMB2oPTJ"
        const val DEFAULT_DRIVE_FOLDER_URL =
            "https://drive.google.com/embeddedfolderview?id=$DEFAULT_DRIVE_FOLDER_ID#list"
        const val DEFAULT_AUTO_PLAYLIST_URL =
            "https://drive.usercontent.google.com/download?id=1y8BCfkppfzvVfbL9qWtk6eFgZkYRo0tF&export=download&confirm=t"
        val AUTO_PLAYLIST_URLS = listOf(DEFAULT_AUTO_PLAYLIST_URL)
    }
}
