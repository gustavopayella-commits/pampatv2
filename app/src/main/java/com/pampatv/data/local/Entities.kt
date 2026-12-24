package com.pampatv.player.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sourceType: String, // FILE, URL, XTREAM, DIRECT
    val sourceUrl: String?,
    val epgUrl: String?,
    val xtreamHost: String?,
    val xtreamPort: String?,
    val xtreamUser: String?,
    val autoRefreshHours: Int = 12,
    val channelCount: Int = 0,
    val lastUpdatedMs: Long = System.currentTimeMillis(),
    val enabled: Boolean = true
)

@Entity(
    tableName = "channels",
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["groupTitle"]),
        Index(value = ["contentKind"]),
        Index(value = ["isFavorite"])
    ]
)
data class ChannelEntity(
    @PrimaryKey val id: String,
    val playlistId: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String?,
    val groupTitle: String,
    val country: String,
    val tvgId: String?,
    val tvgName: String?,
    val contentKind: String, // LIVE, MOVIE, SERIES
    val protocol: String,
    val videoCodec: String,
    val audioCodec: String,
    val userAgent: String? = null,
    val referrer: String? = null,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val orderIndex: Int = 0
)

@Entity(
    tableName = "epg_programs",
    indices = [Index(value = ["channelId", "startMs"])]
)
data class EpgProgramEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val title: String,
    val description: String,
    val startMs: Long,
    val endMs: Long,
    val category: String?
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val channelId: String,
    val channelName: String,
    val groupTitle: String,
    val contentKind: String,
    val engineUsed: String,
    val watchedAtMs: Long = System.currentTimeMillis()
)
