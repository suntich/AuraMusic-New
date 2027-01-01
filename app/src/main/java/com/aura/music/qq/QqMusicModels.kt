package com.aura.music.qq

import com.aura.music.data.AlbumKeyHelper
import com.aura.music.data.AppLanguage
import com.aura.music.data.TrackEntity
import com.aura.music.ui.i18n.AuraStrings
import kotlinx.serialization.Serializable

enum class QqAudioQuality(
  val prefix: String,
  val ext: String,
  val codec: String,
  val bitrateKbps: Int,
  val bitDepth: Int,
  val sampleRateHz: Int,
) {
  STANDARD_128("M500", ".mp3", "MP3", 128, 16, 44100),
  HQ_320("M800", ".mp3", "MP3", 320, 16, 44100),
  SQ_FLAC("F000", ".flac", "FLAC", 960, 16, 44100),
  HIRES("RS01", ".flac", "FLAC", 2400, 24, 96000),
  ;

  fun localizedLabel(s: AuraStrings): String =
    when (this) {
      STANDARD_128 -> "128k MP3"
      HQ_320 ->
        when (s.lang) {
          AppLanguage.ZH_CN -> "320k HQ 高品质"
          AppLanguage.EN -> "320k HQ MP3"
          AppLanguage.JA -> "320k 高音質 MP3"
        }
      SQ_FLAC ->
        when (s.lang) {
          AppLanguage.ZH_CN -> "SQ 无损 FLAC"
          AppLanguage.EN -> "SQ Lossless FLAC"
          AppLanguage.JA -> "SQ ロスレス FLAC"
        }
      HIRES ->
        when (s.lang) {
          AppLanguage.ZH_CN -> "Hi-Res 臻品母带"
          AppLanguage.EN -> "Hi-Res 24-bit Master"
          AppLanguage.JA -> "Hi-Res 24-bit マスター"
        }
    }
}

@Serializable
data class QqSessionState(
  val uin: String = "",
  val qmKeyst: String = "",
  val cookie: String = "",
  val nickname: String = "",
  val avatarUrl: String = "",
  val preferredQuality: QqAudioQuality = QqAudioQuality.HQ_320,
) {
  val isLoggedIn: Boolean
    get() = uin.isNotBlank() && qmKeyst.isNotBlank()
}

enum class QqQrPollStatus {
  IDLE,
  WAITING_SCAN,
  SCANNED_CONFIRMING,
  EXPIRED,
  SUCCESS,
  ERROR,
}

data class QqQrChallenge(
  val qrImageBytes: ByteArray,
  val qrsig: String,
  val ptqrToken: Long,
)

data class QqPlaylistSummary(
  val disstid: String,
  val title: String,
  val songCount: Int,
  val coverUrl: String,
)

data class QqTrackItem(
  val songMid: String,
  val mediaMid: String,
  val songId: Long,
  val title: String,
  val artist: String,
  val album: String,
  val albumMid: String,
  val durationMs: Long,
  val coverUrl: String,
) {
  fun toTrackEntity(quality: QqAudioQuality): TrackEntity {
    val cleanArtist = artist.ifBlank { "QQ Music" }
    val cleanAlbum = album.ifBlank { "QQ Music Single" }
    val uriMedia = mediaMid.ifBlank { songMid }
    return TrackEntity(
      id = "qq_$songMid",
      uriString = "qqmusic://track/$songMid/$uriMedia",
      folderTreeUri = "qqmusic://cloud",
      title = title.ifBlank { songMid },
      artist = cleanArtist,
      splitArtistsPipe = "|$cleanArtist|",
      album = cleanAlbum,
      albumArtist = cleanArtist,
      albumKey = AlbumKeyHelper.compute(cleanAlbum, cleanArtist),
      genre = "QQ Music",
      trackNumber = 0,
      year = 0,
      isrc = "",
      durationMs = durationMs.coerceAtLeast(1000L),
      bitrateKbps = quality.bitrateKbps,
      sampleRateHz = quality.sampleRateHz,
      channels = 2,
      bitDepth = quality.bitDepth,
      codecName = quality.codec,
      bpm = null,
      initialKey = null,
      replayGainDb = null,
      embeddedLyrics = null,
      coverPath = coverUrl.takeIf { it.isNotBlank() },
      sourceType = com.aura.music.data.TrackSourceType.ONLINE,
      sourcePluginId = "qq_music",
      remoteId = songMid,
      remoteUrl = "qqmusic://track/$songMid/$uriMedia",
    )
  }
}

enum class QqSearchType(val section:String) { SONG("song"), ALBUM("album"), ARTIST("singer") }
data class QqSearchHit(val mid:String,val title:String,val subtitle:String,val track:QqTrackItem?)
