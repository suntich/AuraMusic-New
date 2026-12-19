package com.aura.music.data

import android.content.Context
import android.util.Log
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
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

object TrackSourceType {
  const val LOCAL = "LOCAL"
  const val ONLINE = "ONLINE"
}

@Entity(
  tableName = "tracks",
  indices = [
    Index(value = ["sourceType"]),
    Index(value = ["addedAtMs"]),
    Index(value = ["title"]),
    Index(value = ["artist"]),
    Index(value = ["albumKey"]),
    Index(value = ["durationMs"]),
  ],
)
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
  val sourceType: String = TrackSourceType.LOCAL,
  val sourcePluginId: String? = null,
  val remoteId: String? = null,
  val remoteUrl: String? = null,
) {
  val isOnlineSource: Boolean
    get() =
      sourceType.equals(TrackSourceType.ONLINE, ignoreCase = true) ||
        uriString.startsWith("qqmusic://", ignoreCase = true) ||
        uriString.startsWith("http://", ignoreCase = true) ||
        uriString.startsWith("https://", ignoreCase = true)
}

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

@Entity(
  tableName = "comment_cache",
  indices = [Index(value = ["fetchedAtMs"])],
)
data class CommentCacheEntity(
  @PrimaryKey val cacheKey: String,
  val source: String,
  val remoteId: String,
  val sortOrder: String,
  val page: Int,
  val commentsJson: String,
  val totalCount: Int,
  val hasMore: Boolean,
  val fetchedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "song_match",
  indices = [Index(value = ["trackId"])],
)
data class SongMatchEntity(
  @PrimaryKey val matchKey: String,
  val trackId: String,
  val source: String,
  val remoteId: String,
  val matchedTitle: String,
  val matchedArtist: String,
  val matchedAlbum: String = "",
  val confidence: Float = 0f,
  val isManualOverride: Boolean = false,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "chat_session",
  indices = [Index(value = ["trackId"])],
)
data class ChatSessionEntity(
  @PrimaryKey val sessionId: String,
  val trackId: String,
  val title: String,
  val artist: String,
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "chat_message",
  indices = [Index(value = ["sessionId", "createdAtMs"])],
)
data class ChatMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val sessionId: String,
  val role: String,
  val content: String,
  val status: String = "DONE",
  val errorMessage: String? = null,
  val modelLabel: String? = null,
  val createdAtMs: Long = System.currentTimeMillis(),
)

data class ArtistIndexRow(val id:String,val artist:String,val splitArtistsPipe:String)

@Dao
interface TrackDao {
  @Query("SELECT id, artist, splitArtistsPipe FROM tracks ORDER BY id LIMIT 256 OFFSET :offset")
  suspend fun artistIndexPage(offset:Int):List<ArtistIndexRow>

  @Query("SELECT * FROM tracks ORDER BY addedAtMs DESC")
  fun observeAllTracks(): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks WHERE sourceType = :sourceType ORDER BY addedAtMs DESC")
  fun observeTracksBySource(sourceType: String): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): TrackEntity?

  @Query("SELECT * FROM tracks")
  suspend fun getAllSnapshot(): List<TrackEntity>

  @Query("SELECT id FROM tracks WHERE id LIKE 'ms_%'")
  suspend fun getMediaStoreIds(): List<String>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(tracks: List<TrackEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(track: TrackEntity)

  @Query("DELETE FROM tracks WHERE id IN (:ids)")
  suspend fun deleteByIds(ids: List<String>)

  @Query("UPDATE tracks SET splitArtistsPipe = :names WHERE id = :id AND artist = :original")
  suspend fun updateArtistIndex(id:String, original:String, names:String)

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
  @Query("SELECT * FROM albums WHERE albumKey IN (SELECT albumKey FROM tracks WHERE sourceType = :source) ORDER BY updatedAtMs DESC")
  fun observeBySource(source: String): Flow<List<AlbumEntity>>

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
  @Query("SELECT * FROM playlists WHERE id IN (SELECT p.playlistId FROM playlist_tracks p JOIN tracks t ON t.id=p.trackId WHERE t.sourceType=:source) OR (:source='LOCAL' AND NOT EXISTS (SELECT 1 FROM playlist_tracks p WHERE p.playlistId=playlists.id)) ORDER BY createdAtMs DESC")
  fun observeBySource(source: String): Flow<List<PlaylistEntity>>

  @Query("UPDATE playlists SET name=:name WHERE id=:id")
  suspend fun rename(id:String,name:String)

  @Query("SELECT p.playlistId AS playlistId, COUNT(*) AS count FROM playlist_tracks p JOIN tracks t ON t.id=p.trackId WHERE t.sourceType=:source GROUP BY p.playlistId")
  fun observeCounts(source:String): Flow<List<PlaylistTrackCount>>

  @Query("SELECT t.* FROM tracks t JOIN playlist_tracks p ON t.id=p.trackId WHERE p.playlistId=:id AND t.sourceType=:source ORDER BY p.position")
  fun observeMembers(id: String, source: String): Flow<List<TrackEntity>>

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

@Dao
interface CommentDao {
  @Query("SELECT * FROM comment_cache WHERE cacheKey = :cacheKey LIMIT 1")
  suspend fun getCommentCache(cacheKey: String): CommentCacheEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCommentCache(entity: CommentCacheEntity)

  @Query("DELETE FROM comment_cache")
  suspend fun clearAllCommentCaches()

  @Query("DELETE FROM comment_cache WHERE fetchedAtMs < :expireBeforeMs")
  suspend fun pruneExpiredCaches(expireBeforeMs: Long)

  @Query("SELECT * FROM song_match WHERE matchKey = :matchKey LIMIT 1")
  suspend fun getSongMatch(matchKey: String): SongMatchEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSongMatch(entity: SongMatchEntity)

  @Query("DELETE FROM song_match WHERE trackId = :trackId")
  suspend fun deleteSongMatchesForTrack(trackId: String)
}

@Dao
interface ChatDao {
  @Query("SELECT * FROM chat_session WHERE sessionId = :sessionId LIMIT 1")
  suspend fun getSession(sessionId: String): ChatSessionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSession(session: ChatSessionEntity)

  @Query("SELECT * FROM chat_message WHERE sessionId = :sessionId ORDER BY createdAtMs ASC, id ASC")
  fun observeMessages(sessionId: String): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_message WHERE sessionId = :sessionId ORDER BY createdAtMs ASC, id ASC")
  suspend fun getMessagesSnapshot(sessionId: String): List<ChatMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessage(msg: ChatMessageEntity): Long

  @Query("UPDATE chat_message SET content = :content, status = :status, errorMessage = :errorMessage WHERE id = :id")
  suspend fun updateMessage(id: Long, content: String, status: String, errorMessage: String?)

  @Query("DELETE FROM chat_message WHERE sessionId = :sessionId")
  suspend fun clearSessionMessages(sessionId: String)

  @Query("DELETE FROM chat_message WHERE id = :messageId")
  suspend fun deleteMessageById(messageId: Long)
}

data class PlaylistTrackCount(
  val playlistId: String,
  val count: Int,
)

@Entity(tableName = "lyric_locks")
data class LyricLock(@PrimaryKey val trackId: String, val payload: String)

@Dao interface LyricLockDao {
  @Query("SELECT payload FROM lyric_locks WHERE trackId=:id") suspend fun read(id: String): String?
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(lock: LyricLock)
  @Query("DELETE FROM lyric_locks WHERE trackId=:id") suspend fun remove(id: String)
}

@Database(
  entities = [
    LyricLock::class,
    TrackEntity::class,
    AlbumEntity::class,
    PlaylistEntity::class,
    PlaylistTrackCrossRef::class,
    CommentCacheEntity::class,
    SongMatchEntity::class,
    ChatSessionEntity::class,
    ChatMessageEntity::class,
  ],
  version = 6,
  exportSchema = false,
)
abstract class AuraDatabase : RoomDatabase() {
  abstract fun lyricLocks(): LyricLockDao
  abstract fun trackDao(): TrackDao
  abstract fun albumDao(): AlbumDao
  abstract fun playlistDao(): PlaylistDao
  abstract fun commentDao(): CommentDao
  abstract fun chatDao(): ChatDao

  companion object {
    private const val TAG = "AuraDatabase"
    private const val DB_NAME = "aura_music.db"

    @Volatile
    private var INSTANCE: AuraDatabase? = null

    @Volatile
    var needsRescanAfterRecovery: Boolean = false
      private set

    fun consumeRecoveryRescanFlag(): Boolean {
      val current = needsRescanAfterRecovery
      needsRescanAfterRecovery = false
      return current
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `lyric_locks` (`trackId` TEXT NOT NULL, `payload` TEXT NOT NULL, PRIMARY KEY(`trackId`))")
      }
    }
    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE playlists ADD COLUMN description TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE playlists ADD COLUMN isAiGenerated INTEGER NOT NULL DEFAULT 0")
        }
      }

    val MIGRATION_4_5 =
      object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE tracks ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'LOCAL'")
          db.execSQL("ALTER TABLE tracks ADD COLUMN sourcePluginId TEXT")
          db.execSQL("ALTER TABLE tracks ADD COLUMN remoteId TEXT")
          db.execSQL("ALTER TABLE tracks ADD COLUMN remoteUrl TEXT")
          db.execSQL(
            """
            UPDATE tracks
            SET sourceType = 'ONLINE',
                sourcePluginId = CASE
                  WHEN uriString LIKE 'qqmusic://%' OR folderTreeUri = 'qqmusic://cloud' THEN 'qq_music'
                  ELSE 'online'
                END,
                remoteUrl = uriString
            WHERE uriString LIKE 'qqmusic://%'
               OR uriString LIKE 'http://%'
               OR uriString LIKE 'https://%'
               OR folderTreeUri = 'qqmusic://cloud'
            """.trimIndent(),
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_sourceType ON tracks(sourceType)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_addedAtMs ON tracks(addedAtMs)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_title ON tracks(title)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_artist ON tracks(artist)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_albumKey ON tracks(albumKey)")
          db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_durationMs ON tracks(durationMs)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS comment_cache (
              cacheKey TEXT NOT NULL PRIMARY KEY,
              source TEXT NOT NULL,
              remoteId TEXT NOT NULL,
              sortOrder TEXT NOT NULL,
              page INTEGER NOT NULL,
              commentsJson TEXT NOT NULL,
              totalCount INTEGER NOT NULL,
              hasMore INTEGER NOT NULL,
              fetchedAtMs INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS index_comment_cache_fetchedAtMs ON comment_cache(fetchedAtMs)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS song_match (
              matchKey TEXT NOT NULL PRIMARY KEY,
              trackId TEXT NOT NULL,
              source TEXT NOT NULL,
              remoteId TEXT NOT NULL,
              matchedTitle TEXT NOT NULL,
              matchedArtist TEXT NOT NULL,
              matchedAlbum TEXT NOT NULL,
              confidence REAL NOT NULL,
              isManualOverride INTEGER NOT NULL,
              updatedAtMs INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS index_song_match_trackId ON song_match(trackId)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS chat_session (
              sessionId TEXT NOT NULL PRIMARY KEY,
              trackId TEXT NOT NULL,
              title TEXT NOT NULL,
              artist TEXT NOT NULL,
              createdAtMs INTEGER NOT NULL,
              updatedAtMs INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_session_trackId ON chat_session(trackId)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS chat_message (
              id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              sessionId TEXT NOT NULL,
              role TEXT NOT NULL,
              content TEXT NOT NULL,
              status TEXT NOT NULL,
              errorMessage TEXT,
              modelLabel TEXT,
              createdAtMs INTEGER NOT NULL
            )
            """.trimIndent(),
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_message_sessionId_createdAtMs ON chat_message(sessionId, createdAtMs)")
        }
      }

    private fun buildDatabase(context: Context): AuraDatabase =
      Room.databaseBuilder(
        context.applicationContext,
        AuraDatabase::class.java,
        DB_NAME,
      )
        .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
        .build()

    fun getInstance(context: Context): AuraDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
      }
    }
  }
}
