package com.aura.music.data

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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest

object AlbumKeyHelper {
  fun normalizeText(raw: String): String =
    raw.trim()
      .lowercase()
      .replace(Regex("[\\s　]+"), " ")

  fun compute(albumName: String, albumArtist: String): String {
    val cleanAlbum = normalizeText(albumName).ifBlank { "未知专辑" }
    val primaryArtist =
      normalizeText(albumArtist)
        .split("/", ";", "、", ",", " feat. ", " ft. ")
        .firstOrNull()
        ?.trim()
        .orEmpty()
        .ifBlank { "未知艺人" }
    val input = "$cleanAlbum|$primaryArtist"
    val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
    return "alb_" + digest.take(10).joinToString("") { "%02x".format(it) }
  }
}

@Entity(tableName = "tracks")
data class TrackEntity(
  @PrimaryKey val id: String,
  val uriString: String,
  val folderTreeUri: String?,
  val title: String,
  val artist: String,
  val splitArtistsPipe: String, // e.g. "|Artist A|Artist B|"
  val album: String,
  val albumArtist: String = artist,
  val albumKey: String = AlbumKeyHelper.compute(album, albumArtist),
  val genre: String,
  val trackNumber: Int,
  val year: Int,
  val isrc: String,
  val durationMs: Long,
  val bitrateKbps: Int,
  val sampleRateHz: Int,
  val channels: Int,
  val bitDepth: Int,
  val codecName: String,
  val bpm: Double?,
  val initialKey: String?,
  val replayGainDb: Double?,
  val embeddedLyrics: String?,
  val coverPath: String?,
  val lyricOffsetMs: Long = 0L,
  val addedAtMs: Long = System.currentTimeMillis(),
  val isFavorite: Boolean = false,
)

/**
 * 专辑库包实体（Album Library Package）：
 * 记住专辑名称、专辑作者、静态高清封面、动态封面本地缓存路径与远程流 URL。
 * 同一专辑的任何歌曲播放或入库时自动复用对应的动态专辑封面。
 */
@Entity(tableName = "albums")
data class AlbumEntity(
  @PrimaryKey val albumKey: String,
  val albumName: String,
  val albumArtist: String,
  val staticCoverPath: String? = null,
  val animatedCoverPath: String? = null,
  val animatedCoverUrl: String? = null,
  val appleCollectionUrl: String? = null,
  val trackCount: Int = 0,
  val lookupAttemptedAtMs: Long = 0L,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey val id: String,
  val name: String,
  val description: String = "",
  val isAiGenerated: Boolean = false,
  val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId"])
data class PlaylistTrackCrossRef(
  val playlistId: String,
  val trackId: String,
  val position: Int,
)

@Dao
interface TrackDao {
  @Query("SELECT * FROM tracks ORDER BY addedAtMs DESC")
  fun observeAllTracks(): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): TrackEntity?

  @Query("SELECT * FROM tracks")
  suspend fun getAllSnapshot(): List<TrackEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(tracks: List<TrackEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(track: TrackEntity)

  @Query("UPDATE tracks SET lyricOffsetMs = :offsetMs WHERE id = :trackId")
  suspend fun updateLyricOffset(trackId: String, offsetMs: Long)

  @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :trackId")
  suspend fun updateFavorite(trackId: String, favorite: Boolean)

  @Query("UPDATE tracks SET coverPath = :coverPath WHERE id = :trackId")
  suspend fun updateCoverPath(trackId: String, coverPath: String)

  @Query("UPDATE tracks SET coverPath = :coverPath WHERE albumKey = :albumKey AND (coverPath IS NULL OR coverPath = '')")
  suspend fun backfillCoverPathByAlbumKey(albumKey: String, coverPath: String)

  @Query("UPDATE tracks SET embeddedLyrics = :lyrics WHERE id = :trackId")
  suspend fun updateEmbeddedLyrics(trackId: String, lyrics: String)

  @Query(
    """
    UPDATE tracks
    SET bpm = COALESCE(:bpm, bpm),
        initialKey = COALESCE(:initialKey, initialKey),
        replayGainDb = COALESCE(:replayGainDb, replayGainDb),
        embeddedLyrics = COALESCE(:embeddedLyrics, embeddedLyrics),
        sampleRateHz = CASE WHEN :sampleRateHz > 0 THEN :sampleRateHz ELSE sampleRateHz END,
        bitrateKbps = CASE WHEN :bitrateKbps > 0 THEN :bitrateKbps ELSE bitrateKbps END,
        bitDepth = CASE WHEN :bitDepth > 0 THEN :bitDepth ELSE bitDepth END,
        codecName = CASE WHEN :codecName != '' THEN :codecName ELSE codecName END
    WHERE id = :trackId
    """
  )
  suspend fun updateEnrichedTags(
    trackId: String,
    bpm: Double?,
    initialKey: String?,
    replayGainDb: Double?,
    embeddedLyrics: String?,
    sampleRateHz: Int,
    bitrateKbps: Int,
    bitDepth: Int,
    codecName: String,
  )

  @Query("DELETE FROM tracks WHERE folderTreeUri = :treeUri")
  suspend fun deleteByFolder(treeUri: String)
}

@Dao
interface AlbumDao {
  @Query("SELECT * FROM albums ORDER BY updatedAtMs DESC")
  fun observeAllAlbums(): Flow<List<AlbumEntity>>

  @Query("SELECT * FROM albums WHERE albumKey = :albumKey LIMIT 1")
  suspend fun getByKey(albumKey: String): AlbumEntity?

  @Query("SELECT * FROM albums")
  suspend fun getAllSnapshot(): List<AlbumEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(album: AlbumEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(albums: List<AlbumEntity>)

  @Query(
    """
    UPDATE albums
    SET animatedCoverPath = :animatedCoverPath,
        animatedCoverUrl = :animatedCoverUrl,
        appleCollectionUrl = :appleCollectionUrl,
        lookupAttemptedAtMs = :attemptedAtMs,
        updatedAtMs = :attemptedAtMs
    WHERE albumKey = :albumKey
    """
  )
  suspend fun updateAnimatedCover(
    albumKey: String,
    animatedCoverPath: String?,
    animatedCoverUrl: String?,
    appleCollectionUrl: String?,
    attemptedAtMs: Long,
  )

  @Query("UPDATE albums SET staticCoverPath = :staticCoverPath, updatedAtMs = :updatedAtMs WHERE albumKey = :albumKey")
  suspend fun updateStaticCover(albumKey: String, staticCoverPath: String, updatedAtMs: Long = System.currentTimeMillis())

  @Query("UPDATE albums SET lookupAttemptedAtMs = :attemptedAtMs WHERE albumKey = :albumKey")
  suspend fun updateLookupAttempted(albumKey: String, attemptedAtMs: Long)

  @Query("UPDATE albums SET animatedCoverPath = NULL, animatedCoverUrl = NULL, lookupAttemptedAtMs = 0")
  suspend fun clearAnimatedCache()
}

@Dao
interface PlaylistDao {
  @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
  fun observePlaylists(): Flow<List<PlaylistEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPlaylist(playlist: PlaylistEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addTrackToPlaylist(ref: PlaylistTrackCrossRef)

  @Query("SELECT t.* FROM tracks t INNER JOIN playlist_tracks p ON t.id = p.trackId WHERE p.playlistId = :playlistId ORDER BY p.position ASC")
  fun observeTracksInPlaylist(playlistId: String): Flow<List<TrackEntity>>

  @Query("SELECT t.* FROM tracks t INNER JOIN playlist_tracks p ON t.id = p.trackId WHERE p.playlistId = :playlistId ORDER BY p.position ASC")
  suspend fun getTracksInPlaylist(playlistId: String): List<TrackEntity>

  @Query("SELECT playlistId, COUNT(*) as count FROM playlist_tracks GROUP BY playlistId")
  fun observePlaylistTrackCounts(): Flow<List<PlaylistTrackCount>>

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
  suspend fun clearPlaylistTracks(playlistId: String)

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylist(playlistId: String)
}

data class PlaylistTrackCount(
  val playlistId: String,
  val count: Int,
)

@Database(
  entities = [TrackEntity::class, AlbumEntity::class, PlaylistEntity::class, PlaylistTrackCrossRef::class],
  version = 4,
  exportSchema = false,
)
abstract class AuraDatabase : RoomDatabase() {
  abstract fun trackDao(): TrackDao
  abstract fun albumDao(): AlbumDao
  abstract fun playlistDao(): PlaylistDao

  companion object {
    @Volatile
    private var INSTANCE: AuraDatabase? = null

    private val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE playlists ADD COLUMN description TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE playlists ADD COLUMN isAiGenerated INTEGER NOT NULL DEFAULT 0")
        }
      }

    fun getInstance(context: Context): AuraDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          AuraDatabase::class.java,
          "aura_music.db",
        )
          .addMigrations(MIGRATION_3_4)
          .fallbackToDestructiveMigration(true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
