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
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import java.util.concurrent.TimeUnit

class IptvRepository(
    private val context: Context,
    private val db: PampaDatabase,
    val hardwareProfile: HardwareProfile,
    private val xtreamClient: XtreamClient = XtreamClient()
) {
    private val fastFolderClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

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
    }

    data class DriveEntry(
        val name: String,
        val url: String,
        val plId: String
    )

    data class DriveFolderSnapshot(
        val folderScanSucceeded: Boolean,
        val playlistEntries: List<DriveEntry>,
        val epgUrls: List<String>,
        val appUpdate: AppUpdateInfo?,
        val errorReason: String? = null
    )

    data class SyncReport(
        val loadedCount: Int,
        val totalChannels: Int,
        val skippedCount: Int,
        val loadedNames: List<String>,
        val lastErrorReason: String? = null,
        val appUpdate: AppUpdateInfo? = null,
        val folderScanSucceeded: Boolean = true
    )

    suspend fun syncDefaultRemoteList(baseUrl: String = ""): Result<Int> =
        syncDefaultRemoteLists(if (baseUrl.isBlank()) emptyList() else listOf(baseUrl))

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

    private fun fetchFolderHtmlFast(): Result<String> = runCatching {
        val freshUrl = "https://drive.google.com/embeddedfolderview?id=$DEFAULT_DRIVE_FOLDER_ID&_ts=${System.currentTimeMillis()}#list"
        val request = Request.Builder()
            .url(freshUrl)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Cache-Control", "no-cache, no-store")
            .header("Pragma", "no-cache")
            .header("User-Agent", "Mozilla/5.0 (compatible; PaMpA-TV/1.0)")
            .build()
        fastFolderClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Error HTTP ${response.code} al consultar Google Drive")
            response.body?.string().orEmpty()
        }
    }

    suspend fun fetchDriveFolderSnapshot(): DriveFolderSnapshot = withContext(Dispatchers.IO) {
        val htmlResult = fetchFolderHtmlFast()
        val htmlText = htmlResult.getOrNull()
        if (htmlText.isNullOrBlank()) {
            return@withContext DriveFolderSnapshot(
                folderScanSucceeded = false,
                playlistEntries = emptyList(),
                epgUrls = emptyList(),
                appUpdate = null,
                errorReason = htmlResult.exceptionOrNull()?.message ?: "No se pudo consultar la carpeta de Google Drive."
            )
        }

        val regex = Regex("""id="entry-([a-zA-Z0-9_-]+)"[\s\S]*?flip-entry-title">([^<]+)<""")
        val seen = mutableSetOf<String>()
        val discoveredEntries = mutableListOf<DriveEntry>()
        val epgUrls = mutableListOf<String>()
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
                (lower.endsWith(".xml") || lower.endsWith(".xmltv")) && epgUrls.size < 2 -> {
                    epgUrls.add(downloadUrl)
                }
            }
        }

        val pickedApk = pickApkEntry(apkCandidates)
        val pendingApk = if (pickedApk != null && AppUpdateManager.shouldPromptUpdate(context, pickedApk)) {
            pickedApk
        } else {
            null
        }

        DriveFolderSnapshot(
            folderScanSucceeded = true,
            playlistEntries = discoveredEntries,
            epgUrls = epgUrls,
            appUpdate = pendingApk
        )
    }

    suspend fun checkForAppUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        fetchDriveFolderSnapshot().appUpdate
    }

    suspend fun syncDefaultRemoteListsWithReport(
        urls: List<String> = emptyList(),
        preFetchedSnapshot: DriveFolderSnapshot? = null
    ): Result<SyncReport> = withContext(Dispatchers.IO) {
        runCatching {
            data class FetchOutcome(
                val entry: DriveEntry,
                val body: String?,
                val isNotFound: Boolean,
                val errorMsg: String
            )

            // Borrar cualquier lista legacy/seed que no pertenezca a Google Drive
            LEGACY_NON_DRIVE_IDS.forEach { legacyId ->
                db.channelDao().deleteByPlaylist(legacyId)
                db.playlistDao().deleteById(legacyId)
            }

            val snapshot = if (urls.isNotEmpty()) {
                val explicit = urls.map { targetUrl ->
                    val fname = targetUrl.substringBefore('?').substringAfterLast('/').ifBlank { "Lista IPTV" }
                    DriveEntry(fname, targetUrl, autoPlaylistIdFor(targetUrl))
                }
                DriveFolderSnapshot(
                    folderScanSucceeded = false,
                    playlistEntries = explicit,
                    epgUrls = emptyList(),
                    appUpdate = null
                )
            } else {
                preFetchedSnapshot ?: fetchDriveFolderSnapshot()
            }

            val discoveredEntries = snapshot.playlistEntries
            val epgUrlsToFetch = snapshot.epgUrls.toMutableSet()

            // Poda estricta: eliminar del reproductor toda lista/canal que ya no exista en Google Drive
            if (urls.isEmpty() && snapshot.folderScanSucceeded) {
                val activeIds = discoveredEntries.map { it.plId }.distinct()
                if (activeIds.isEmpty()) {
                    db.channelDao().clearAll()
                    db.playlistDao().clearAll()
                    db.epgDao().clearAll()
                    return@runCatching SyncReport(
                        loadedCount = 0,
                        totalChannels = 0,
                        skippedCount = 0,
                        loadedNames = emptyList(),
                        lastErrorReason = "No hay listas M3U en la carpeta de Google Drive.",
                        appUpdate = snapshot.appUpdate,
                        folderScanSucceeded = true
                    )
                } else {
                    db.channelDao().deleteNotInPlaylists(activeIds)
                    db.playlistDao().deleteNotIn(activeIds)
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
            var lastErrorReason: String? = snapshot.errorReason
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
                appUpdate = snapshot.appUpdate,
                folderScanSucceeded = snapshot.folderScanSucceeded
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
        private val LEGACY_NON_DRIVE_IDS = listOf(AUTO_PLAYLIST_ID, "pl_pampatv_oficial")
        const val DEFAULT_DRIVE_FOLDER_ID = "1JE-VhX37lf_Nk8EkcjNLkLeHAMB2oPTJ"
        const val DEFAULT_DRIVE_FOLDER_URL =
            "https://drive.google.com/embeddedfolderview?id=$DEFAULT_DRIVE_FOLDER_ID#list"
    }
}
