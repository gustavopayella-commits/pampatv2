package com.pampatv.player.data.parser

import com.pampatv.player.data.local.ChannelEntity
import java.security.MessageDigest

data class ParsedM3uResult(
    val channels: List<ChannelEntity>,
    val epgUrl: String?
)

object M3uParser {
    private val allowedSchemes = setOf("http", "https", "rtsp", "rtsps", "rtp", "udp")
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)=("([^"]*)"|'([^']*)')""")
    private val urlPrefixRegex = Regex("""^([a-zA-Z][a-zA-Z0-9+.-]*)://([^/\s?#]+)""")

    fun isSafeStreamUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val cleaned = raw.trim().substringBefore('|').trim()
        if (cleaned.isEmpty()) return false
        val match = urlPrefixRegex.find(cleaned) ?: return false
        val scheme = match.groupValues[1].lowercase()
        val authority = match.groupValues[2]
        val host = authority.substringBefore(':').lowercase()
        return scheme in allowedSchemes &&
            authority.isNotBlank() &&
            !authority.startsWith(":") &&
            host.isNotBlank() &&
            host != "0.0.0.0" &&
            !host.contains("errors.infinityfree.net")
    }

    private fun splitPipeHeaders(rawUrl: String): Triple<String, String?, String?> {
        val trimmed = rawUrl.trim()
        val pipeIdx = trimmed.indexOf('|')
        if (pipeIdx < 0) return Triple(trimmed, null, null)
        val baseUrl = trimmed.substring(0, pipeIdx).trim()
        val headerPart = trimmed.substring(pipeIdx + 1)
        var ua: String? = null
        var ref: String? = null
        headerPart.split('&').forEach { pair ->
            val key = pair.substringBefore('=').trim().lowercase()
            val value = pair.substringAfter('=', "").trim().removeSurrounding("\"")
            if (value.isNotBlank()) {
                when (key) {
                    "user-agent" -> ua = value
                    "referer", "referrer" -> ref = value
                }
            }
        }
        return Triple(baseUrl, ua, ref)
    }

    fun detectProtocol(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.startsWith("rtsp://") || lower.startsWith("rtsps://") -> "RTSP"
            lower.contains(".m3u8") -> "M3U8"
            lower.contains("/hls/") || lower.contains("output=hls") -> "HLS"
            lower.contains(".mpd") -> "DASH"
            lower.contains(".ts") || lower.contains("output=ts") -> "MPEG-TS"
            lower.contains(".mp4") -> "MP4"
            lower.contains(".mkv") -> "MKV"
            lower.contains(".webm") -> "WEBM"
            lower.startsWith("https://") -> "HTTPS"
            else -> "HTTP"
        }
    }

    fun parse(content: String, playlistId: String, defaultGroup: String = "General"): ParsedM3uResult {
        val channels = mutableListOf<ChannelEntity>()
        var epgUrl: String? = null
        var pendingName: String? = null
        var pendingGroup: String = defaultGroup
        var pendingLogo: String? = null
        var pendingTvgId: String? = null
        var pendingTvgName: String? = null
        var pendingUa: String? = null
        var pendingRef: String? = null
        var hasPendingMeta = false

        content.removePrefix("\uFEFF").lineSequence().forEach { rawLine ->
            val line = rawLine.removePrefix("\uFEFF").trim()
            if (line.isEmpty()) return@forEach

            when {
                line.startsWith("#EXTM3U") -> {
                    val attrs = parseAttrs(line)
                    val maybeEpg = attrs["url-tvg"] ?: attrs["x-tvg-url"]
                    if (isSafeStreamUrl(maybeEpg)) epgUrl = maybeEpg
                }
                line.startsWith("#EXTGRP:") -> {
                    pendingGroup = line.removePrefix("#EXTGRP:").trim().ifBlank { defaultGroup }
                }
                line.startsWith("#EXTVLCOPT:http-user-agent=") -> {
                    pendingUa = line.substringAfter("=").trim()
                }
                line.startsWith("#EXTVLCOPT:http-referrer=") -> {
                    pendingRef = line.substringAfter("=").trim()
                }
                line.startsWith("#EXTINF:") -> {
                    val comma = line.lastIndexOf(',')
                    val meta = if (comma >= 0) line.substring(8, comma) else line.substring(8)
                    val title = if (comma >= 0) line.substring(comma + 1).trim() else ""
                    val attrs = parseAttrs(meta)
                    pendingName = title.ifBlank { attrs["tvg-name"] ?: "Canal ${channels.size + 1}" }
                    pendingGroup = attrs["group-title"]?.ifBlank { null } ?: pendingGroup
                    pendingLogo = attrs["tvg-logo"]?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    pendingTvgId = attrs["tvg-id"]?.ifBlank { null }
                    pendingTvgName = attrs["tvg-name"]?.ifBlank { null }
                    hasPendingMeta = true
                }
                line.startsWith("#") -> Unit
                else -> {
                    var name = pendingName
                    var candidateUrl = line
                    if (!hasPendingMeta && line.contains(',')) {
                        val parts = line.split(',', limit = 2)
                        if (isSafeStreamUrl(parts[1].trim())) {
                            name = parts[0].trim()
                            candidateUrl = parts[1].trim()
                        }
                    }
                    if (isSafeStreamUrl(candidateUrl)) {
                        val (cleanUrl, pipeUa, pipeRef) = splitPipeHeaders(candidateUrl)
                        val finalName = name?.ifBlank { null } ?: "Canal ${channels.size + 1}"
                        val protocol = detectProtocol(cleanUrl)
                        val kind = inferKind(pendingGroup, finalName, cleanUrl)
                        channels.add(
                            ChannelEntity(
                                id = stableId("$playlistId|$finalName|$cleanUrl|${channels.size}"),
                                playlistId = playlistId,
                                name = finalName,
                                streamUrl = cleanUrl,
                                logoUrl = pendingLogo,
                                groupTitle = pendingGroup,
                                country = inferCountry(pendingGroup, finalName),
                                tvgId = pendingTvgId,
                                tvgName = pendingTvgName,
                                contentKind = kind,
                                protocol = protocol,
                                videoCodec = inferVideoCodec(cleanUrl, finalName),
                                audioCodec = inferAudioCodec(cleanUrl, finalName),
                                userAgent = pendingUa ?: pipeUa,
                                referrer = pendingRef ?: pipeRef,
                                orderIndex = channels.size
                            )
                        )
                    }
                    pendingName = null
                    pendingGroup = defaultGroup
                    pendingLogo = null
                    pendingTvgId = null
                    pendingTvgName = null
                    pendingUa = null
                    pendingRef = null
                    hasPendingMeta = false
                }
            }
        }
        return ParsedM3uResult(channels, epgUrl)
    }

    private fun parseAttrs(input: String): Map<String, String> =
        attrRegex.findAll(input).associate { match ->
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[3].ifEmpty { match.groupValues[4] }.trim()
            key to value
        }

    private fun inferKind(group: String, name: String, url: String): String {
        val g = "$group $name".lowercase()
        val u = url.lowercase()
        return when {
            u.contains("/series/") || Regex("""\bs\d{1,2}\s*e\d{1,2}\b""", RegexOption.IGNORE_CASE).containsMatchIn(name) || g.contains("serie") -> "SERIES"
            u.contains("/movie/") || u.endsWith(".mp4") || u.endsWith(".mkv") || g.contains("pelicula") || g.contains("película") || g.contains("vod") || g.contains("cine") -> "MOVIE"
            else -> "LIVE"
        }
    }

    private fun inferCountry(group: String, name: String): String {
        val text = "$group $name".uppercase()
        return when {
            "ARGENTINA" in text || "[AR]" in text -> "Argentina"
            "ESPAÑA" in text || "SPAIN" in text || "[ES]" in text -> "España"
            "MEXICO" in text || "MÉXICO" in text || "[MX]" in text -> "México"
            "COLOMBIA" in text || "[CO]" in text -> "Colombia"
            "CHILE" in text || "[CL]" in text -> "Chile"
            "URUGUAY" in text -> "Uruguay"
            "USA" in text || "[US]" in text -> "EE. UU."
            else -> "Internacional"
        }
    }

    private fun inferVideoCodec(url: String, name: String): String {
        val c = "$url $name".lowercase()
        return when {
            "hevc" in c || "h265" in c -> "H.265 / HEVC"
            "av1" in c -> "AV1"
            "vp9" in c || ".webm" in c -> "VP9"
            "mpeg2" in c -> "MPEG-2"
            else -> "H.264"
        }
    }

    private fun inferAudioCodec(url: String, name: String): String {
        val c = "$url $name".lowercase()
        return when {
            "eac3" in c -> "EAC3"
            "ac3" in c -> "AC3"
            "dts" in c -> "DTS"
            ".mp3" in c -> "MP3"
            else -> "AAC"
        }
    }

    private fun stableId(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return "ch_" + digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
