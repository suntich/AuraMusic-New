package com.aura.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Broadcasts synchronized active lyric lines for system status bar lyric protocols
 * (ColorOS Fluid Cloud / Flyme StatusBarLyric / standard Android metadata hooks).
 */
object AuraStatusBarLyricBroadcaster {
  const val ACTION_AURA_STATUS_LYRIC = "com.aura.music.STATUS_BAR_LYRIC"
  const val ACTION_FLYME_LYRIC = "com.meizu.media.music.LYRIC_CHANGE"
  const val ACTION_STATUS_BAR_LYRIC = "miui.intent.action.MUSIC_LYRIC"

  fun broadcastLyricLine(
    context: Context,
    enabled: Boolean,
    title: String,
    artist: String,
    lyricLine: String,
  ) {
    if (!enabled || lyricLine.isBlank()) return
    val intents =
      listOf(
        Intent(ACTION_AURA_STATUS_LYRIC).apply {
          putExtra("title", title)
          putExtra("artist", artist)
          putExtra("lyric", lyricLine)
        },
        Intent(ACTION_FLYME_LYRIC).apply {
          putExtra("lyric", lyricLine)
          putExtra("track", title)
          putExtra("artist", artist)
        },
        Intent(ACTION_STATUS_BAR_LYRIC).apply {
          putExtra("lyric", lyricLine)
          putExtra("package", context.packageName)
        },
      )
    intents.forEach { intent ->
      runCatching { context.sendBroadcast(intent) }
    }
  }
}

object AudioEngineLocator {
  @Volatile
  var playerManager: DualDeckPlayerManager? = null
    private set

  fun getOrCreate(context: Context): DualDeckPlayerManager {
    return playerManager ?: synchronized(this) {
      playerManager ?: DualDeckPlayerManager(context.applicationContext).also {
        playerManager = it
      }
    }
  }
}

class PlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null

  override fun onCreate() {
    super.onCreate()
    createPlaybackChannel()
    runCatching {
      val manager = AudioEngineLocator.getOrCreate(this)
      mediaSession = MediaSession.Builder(this, manager.activePlayer).build()
    }
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onDestroy() {
    runCatching {
      mediaSession?.release()
    }
    mediaSession = null
    super.onDestroy()
  }

  private fun createPlaybackChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
      val channel =
        NotificationChannel(
          "aura_playback",
          "AuraMusic Playback",
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = "Lossless audio playback and Auto Mix controls"
        }
      nm.createNotificationChannel(channel)
    }
  }
}
