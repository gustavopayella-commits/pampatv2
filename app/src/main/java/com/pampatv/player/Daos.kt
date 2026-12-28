package com.pampatv.player.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY lastUpdatedMs DESC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deleteById(playlistId: String)

    @Query("DELETE FROM playlists WHERE id NOT IN (:ids)")
    suspend fun deleteNotIn(ids: List<String>)

    @Query("DELETE FROM playlists")
    suspend fun clearAll()

    @Query("UPDATE playlists SET channelCount = :count, lastUpdatedMs = :updatedMs WHERE id = :playlistId")
    suspend fun updateStats(playlistId: String, count: Int, updatedMs: Long)
}

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels WHERE isHidden = 0 ORDER BY orderIndex ASC, name ASC")
    fun observeVisible(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE contentKind = :kind AND isHidden = 0 ORDER BY orderIndex ASC, name ASC")
    fun observeByKind(kind: String): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE isFavorite = 1 AND isHidden = 0 ORDER BY name ASC")
    fun observeFavorites(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE isHidden = 0 AND (name LIKE '%' || :query || '%' OR groupTitle LIKE '%' || :query || '%') ORDER BY name ASC")
    fun search(query: String): Flow<List<ChannelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(channels: List<ChannelEntity>)

    @Query("UPDATE channels SET isFavorite = :favorite WHERE id = :channelId")
    suspend fun setFavorite(channelId: String, favorite: Boolean)

    @Query("UPDATE channels SET isHidden = :hidden WHERE id = :channelId")
    suspend fun setHidden(channelId: String, hidden: Boolean)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylist(playlistId: String)

    @Query("DELETE FROM channels WHERE playlistId NOT IN (:playlistIds)")
    suspend fun deleteNotInPlaylists(playlistIds: List<String>)

    @Query("DELETE FROM channels")
    suspend fun clearAll()

    @Query("DELETE FROM channels WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}

@Dao
interface EpgDao {
    @Query("SELECT * FROM epg_programs WHERE endMs >= :nowMs ORDER BY startMs ASC")
    fun observeUpcoming(nowMs: Long): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE endMs < :cutoffMs")
    suspend fun deleteExpired(cutoffMs: Long)

    @Query("DELETE FROM epg_programs")
    suspend fun clearAll()
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY watchedAtMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<WatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}
