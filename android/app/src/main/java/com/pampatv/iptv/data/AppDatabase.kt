package com.pampatv.iptv.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String, // file, url, xtream, direct
    val sourceUri: String,
    val epgUrl: String? = null,
    val autoRefreshMinutes: Int = 360,
    val lastUpdated: Long = System.currentTimeMillis(),
    val enabled: Boolean = true
)

@Entity(
    tableName = "channels",
    indices = [Index("playlistId"), Index("groupName"), Index("isFavorite")]
)
data class ChannelEntity(
    @PrimaryKey val id: String,
    val playlistId: String,
    val name: String,
    val url: String,
    val logoUrl: String? = null,
    val groupName: String,
    val kind: String = "live", // live, movie, series
    val tvgId: String? = null,
    val number: Int = 0,
    val format: String = "hls",
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val lastPlayedAt: Long = 0L
)

@Entity(tableName = "epg_programs", indices = [Index("channelId"), Index("startMs")])
data class EpgProgramEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val title: String,
    val description: String,
    val category: String,
    val startMs: Long,
    val stopMs: Long
)

@Dao
interface IptvDao {
    @Query("SELECT * FROM playlists ORDER BY lastUpdated DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: String)

    @Query("SELECT * FROM channels WHERE isHidden = 0 ORDER BY number ASC, name ASC")
    fun observeChannels(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE isFavorite = 1 AND isHidden = 0 ORDER BY name ASC")
    fun observeFavorites(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 50")
    fun observeHistory(): Flow<List<ChannelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannels(channels: List<ChannelEntity>)

    @Query("UPDATE channels SET isFavorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: String, fav: Boolean)

    @Query("UPDATE channels SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean)

    @Query("UPDATE channels SET lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun markPlayed(id: String, timestamp: Long)

    @Query("SELECT * FROM epg_programs WHERE stopMs > :nowMs ORDER BY startMs ASC")
    fun observeUpcomingEpg(nowMs: Long): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpg(programs: List<EpgProgramEntity>)
}

@Database(
    entities = [PlaylistEntity::class, ChannelEntity::class, EpgProgramEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun iptvDao(): IptvDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "pampatv.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
