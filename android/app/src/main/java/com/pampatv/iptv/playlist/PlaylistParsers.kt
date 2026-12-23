package com.pampatv.iptv.playlist

import com.pampatv.iptv.data.ChannelEntity
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.UUID

interface XtreamApiService {
    @GET("player_api.php")
    suspend fun authenticate(
        @Query("username") username: String,
        @Query("password") password: String
    ): Map<String, Any>

    @GET("player_api.php")
    suspend fun getLiveStreams(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_streams"
    ): List<Map<String, Any>>

    @GET
    suspend fun downloadRaw(@Url url: String): String
}

object PlaylistParsers {
    private val attrRegex = Regex("""(\w[\w-]*)="([^"]*)"""")

    /**
     * Parses M3U, M3U8, or TXT IPTV link lists into Room ChannelEntity items.
     */
    fun parseM3u(content: String, playlistId: String): List<ChannelEntity> {
        val channels = mutableListOf<ChannelEntity>()
        val lines = content.lineSequence()
        var pendingName = ""
        var pendingLogo: String? = null
        var pendingGroup = "General"
        var pendingTvgId: String? = null
        var counter = 1

        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                val attrs = attrRegex.findAll(line).associate {
                    it.groupValues[1].lowercase() to it.groupValues[2].trim()
                }
                pendingTvgId = attrs["tvg-id"]
                pendingLogo = attrs["tvg-logo"]
                pendingGroup = attrs["group-title"]?.ifBlank { "General" } ?: "General"
                pendingName = line.substringAfterLast(',').trim()
                continue
            }

            if (line.startsWith("#")) continue

            val url = if (line.startsWith("http://") || line.startsWith("https://") || line.startsWith("rtsp://")) {
                line
            } else {
                val parts = line.split(Regex("[,|;]"), limit = 2)
                if (parts.size == 2 && parts[1].trim().startsWith("http")) {
                    pendingName = parts[0].trim()
                    parts[1].trim()
                } else continue
            }

            val format = when {
                url.startsWith("rtsp://", true) -> "rtsp"
                url.contains(".m3u8", true) -> "hls"
                url.contains(".mpd", true) -> "dash"
                url.contains(".ts", true) -> "mpegts"
                url.contains(".mp4", true) -> "mp4"
                url.contains(".mkv", true) -> "mkv"
                else -> "hls"
            }

            channels.add(
                ChannelEntity(
                    id = "$playlistId-${UUID.nameUUIDFromBytes("$url|$pendingName|$counter".toByteArray())}",
                    playlistId = playlistId,
                    name = pendingName.ifBlank { "Canal $counter" },
                    url = url,
                    logoUrl = pendingLogo,
                    groupName = pendingGroup,
                    tvgId = pendingTvgId,
                    number = counter++,
                    format = format
                )
            )
            pendingName = ""
            pendingLogo = null
            pendingGroup = "General"
            pendingTvgId = null
        }

        return channels
    }
}
