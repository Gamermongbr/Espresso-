package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.NocturneTrack
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recent_tracks")
data class RecentTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistHandle: String,
    val album: String,
    val artworkUrl: String?,
    val streamUrl: String,
    val videoStreamUrl: String?,
    val durationSec: Int,
    val genre: String,
    val mood: String?,
    val playCount: Long,
    val sourceLabel: String,
    val licenseInfo: String,
    val isVideo: Boolean,
    val playedAtMs: Long
) {
    fun toDomain(): NocturneTrack = NocturneTrack(
        id = id,
        title = title,
        artist = artist,
        artistHandle = artistHandle,
        album = album,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        videoStreamUrl = videoStreamUrl,
        durationSec = durationSec,
        genre = genre,
        mood = mood,
        playCount = playCount,
        sourceLabel = sourceLabel,
        licenseInfo = licenseInfo,
        isVideo = isVideo
    )

    companion object {
        fun fromDomain(track: NocturneTrack, playedAtMs: Long): RecentTrackEntity = RecentTrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            artistHandle = track.artistHandle,
            album = track.album,
            artworkUrl = track.artworkUrl,
            streamUrl = track.streamUrl,
            videoStreamUrl = track.videoStreamUrl,
            durationSec = track.durationSec,
            genre = track.genre,
            mood = track.mood,
            playCount = track.playCount,
            sourceLabel = track.sourceLabel,
            licenseInfo = track.licenseInfo,
            isVideo = track.isVideo,
            playedAtMs = playedAtMs
        )
    }
}

@Entity(tableName = "cached_catalog")
data class CachedTrackEntity(
    @PrimaryKey val cacheKey: String,
    val trackId: String,
    val category: String,
    val sortOrder: Int,
    val title: String,
    val artist: String,
    val artistHandle: String,
    val album: String,
    val artworkUrl: String?,
    val streamUrl: String,
    val videoStreamUrl: String?,
    val durationSec: Int,
    val genre: String,
    val mood: String?,
    val playCount: Long,
    val sourceLabel: String,
    val licenseInfo: String,
    val isVideo: Boolean
) {
    fun toDomain(): NocturneTrack = NocturneTrack(
        id = trackId,
        title = title,
        artist = artist,
        artistHandle = artistHandle,
        album = album,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        videoStreamUrl = videoStreamUrl,
        durationSec = durationSec,
        genre = genre,
        mood = mood,
        playCount = playCount,
        sourceLabel = sourceLabel,
        licenseInfo = licenseInfo,
        isVideo = isVideo
    )

    companion object {
        fun fromDomain(track: NocturneTrack, category: String, index: Int): CachedTrackEntity =
            CachedTrackEntity(
                cacheKey = "${category}_${track.id}",
                trackId = track.id,
                category = category,
                sortOrder = index,
                title = track.title,
                artist = track.artist,
                artistHandle = track.artistHandle,
                album = track.album,
                artworkUrl = track.artworkUrl,
                streamUrl = track.streamUrl,
                videoStreamUrl = track.videoStreamUrl,
                durationSec = track.durationSec,
                genre = track.genre,
                mood = track.mood,
                playCount = track.playCount,
                sourceLabel = track.sourceLabel,
                licenseInfo = track.licenseInfo,
                isVideo = track.isVideo
            )
    }
}

@Entity(tableName = "downloaded_tracks")
data class DownloadedTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String?,
    val localFilePath: String,
    val mimeType: String,
    val durationSec: Int,
    val genre: String,
    val sourceLabel: String,
    val fileSizeBytes: Long,
    val isVideo: Boolean,
    val downloadedAtMs: Long
) {
    fun toDomain(): NocturneTrack {
        val playableUri = if (localFilePath.startsWith("content://")) {
            localFilePath
        } else {
            "file://$localFilePath"
        }
        return NocturneTrack(
            id = id,
            title = title,
            artist = artist,
            album = album,
            artworkUrl = artworkUrl,
            streamUrl = playableUri,
            videoStreamUrl = if (isVideo) playableUri else null,
            localFilePath = localFilePath,
            durationSec = durationSec,
            genre = genre,
            sourceLabel = sourceLabel,
            isVideo = isVideo
        )
    }
}

@Dao
interface NocturneDao {
    @Query("SELECT * FROM recent_tracks ORDER BY playedAtMs DESC LIMIT 40")
    fun observeRecentTracks(): Flow<List<RecentTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentTrack(track: RecentTrackEntity)

    @Query("DELETE FROM recent_tracks")
    suspend fun clearHistory()

    @Query("SELECT * FROM cached_catalog WHERE category = :category ORDER BY sortOrder ASC")
    suspend fun getCachedByCategory(category: String): List<CachedTrackEntity>

    @Query("DELETE FROM cached_catalog WHERE category = :category")
    suspend fun clearCategoryCache(category: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedTracks(tracks: List<CachedTrackEntity>)

    @Query("SELECT * FROM downloaded_tracks ORDER BY downloadedAtMs DESC")
    fun observeDownloadedTracks(): Flow<List<DownloadedTrackEntity>>

    @Query("SELECT * FROM downloaded_tracks WHERE id = :trackId LIMIT 1")
    suspend fun getDownloadedById(trackId: String): DownloadedTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadedTrack(track: DownloadedTrackEntity)

    @Query("DELETE FROM downloaded_tracks WHERE id = :trackId")
    suspend fun deleteDownloadedById(trackId: String)
}

@Database(
    entities = [RecentTrackEntity::class, CachedTrackEntity::class, DownloadedTrackEntity::class],
    version = 2,
    exportSchema = false
)
abstract class NocturneDatabase : RoomDatabase() {
    abstract fun nocturneDao(): NocturneDao

    companion object {
        @Volatile
        private var INSTANCE: NocturneDatabase? = null

        fun getInstance(context: Context): NocturneDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NocturneDatabase::class.java,
                    "nocturne_cache.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
