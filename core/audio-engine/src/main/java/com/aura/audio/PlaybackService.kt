package com.aura.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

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

  @Volatile
  private var controllerFuture: ListenableFuture<MediaController>? = null

  fun getOrCreate(context: Context): DualDeckPlayerManager {
    return playerManager ?: synchronized(this) {
      playerManager ?: DualDeckPlayerManager(context.applicationContext).also {
        playerManager = it
      }
    }
  }

  /**
   * Connects a MediaController to PlaybackService via SessionToken so Media3 automatically
   * binds the MediaSessionService and promotes it to foreground while playing.
   */
  fun ensureSessionConnected(context: Context) {
    val appCtx = context.applicationContext
    if (controllerFuture != null) return
    synchronized(this) {
      if (controllerFuture != null) return
      runCatching {
        val token = SessionToken(appCtx, ComponentName(appCtx, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(appCtx, token).buildAsync()
      }
    }
  }
}

class PlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null
  private var managerRef: DualDeckPlayerManager? = null

  override fun onCreate() {
    super.onCreate()
    createPlaybackChannel()
    runCatching {
      val manager = AudioEngineLocator.getOrCreate(this)
      managerRef = manager
      val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
      val builder = MediaSession.Builder(this, manager.activePlayer)
      if (launchIntent != null) {
        val pi =
          PendingIntent.getActivity(
            this,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
        builder.setSessionActivity(pi)
      }
      val session = builder.build()
      mediaSession = session
      manager.onActivePlayerChanged = { newPlayer ->
        runCatching { session.player = newPlayer }
      }
    }
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.playbackState == androidx.media3.common.Player.STATE_ENDED) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    managerRef?.onActivePlayerChanged = null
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
