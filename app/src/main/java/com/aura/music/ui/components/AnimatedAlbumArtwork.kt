package com.aura.music.ui.components

import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import java.io.File

@Composable
fun TrackArtworkBox(
  coverPath: String?,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isRemoteUrl =
    remember(coverPath) {
      !coverPath.isNullOrBlank() &&
        (coverPath.startsWith("http://", ignoreCase = true) ||
          coverPath.startsWith("https://", ignoreCase = true))
    }
  val hasFile =
    remember(coverPath, isRemoteUrl) {
      !isRemoteUrl &&
        !coverPath.isNullOrBlank() &&
        File(coverPath).let { it.exists() && it.length() > 64L }
    }

  when {
    isRemoteUrl -> {
      val placeholderPainter = painterResource(R.drawable.img_default_album_art_1797180667532)
      AsyncImage(
        model =
          remember(coverPath) {
            ImageRequest.Builder(context)
              .data(coverPath)
              .addHeader("Referer", "https://y.qq.com/")
              .size(720)
              .allowHardware(false)
              .crossfade(true)
              .build()
          },
        placeholder = placeholderPainter,
        error = placeholderPainter,
        contentDescription = "Album Artwork",
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
    }
    hasFile -> {
      val placeholderPainter = painterResource(R.drawable.img_default_album_art_1797180667532)
      AsyncImage(
        model =
          remember(coverPath) {
            ImageRequest.Builder(context)
              .data(File(coverPath!!))
              .size(720)
              .allowHardware(false)
              .crossfade(true)
              .build()
          },
        placeholder = placeholderPainter,
        error = placeholderPainter,
        contentDescription = "Album Artwork",
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
    }
    else -> {
      val fallbackBmp =
        remember {
          com.aura.music.data.ProceduralArtworkGenerator.renderArtBitmap(sizePx = 320, seedIndex = 0)
            .asImageBitmap()
        }
      Image(
        bitmap = fallbackBmp,
        contentDescription = "Album Artwork",
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
    }
  }
}

/**
 * Animated album artwork stage:
 * - Zero-flicker static artwork underneath
 * - Silent looping ExoPlayer + TextureView for local .mp4 or remote .m3u8/.mp4 streams
 * - Gracefully falls back to static artwork on any hardware decoder failure
 */
@OptIn(UnstableApi::class)
@Composable
fun AnimatedAlbumArtwork(
  staticCoverPath: String?,
  animatedCoverPath: String?,
  animatedCoverUrl: String?,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val mediaSourceUri =
    remember(animatedCoverPath, animatedCoverUrl) {
      val localOk =
        !animatedCoverPath.isNullOrBlank() &&
          File(animatedCoverPath).let { it.exists() && it.length() > 16_384L }
      when {
        localOk -> Uri.fromFile(File(animatedCoverPath!!)).toString()
        !animatedCoverUrl.isNullOrBlank() -> animatedCoverUrl
        else -> null
      }
    }

  var firstFrameRendered by remember(mediaSourceUri) { mutableStateOf(false) }
  var decoderFailed by remember(mediaSourceUri) { mutableStateOf(false) }

  val exoPlayer =
    remember(mediaSourceUri) {
      if (mediaSourceUri == null) null
      else {
        runCatching {
          val trackSelector =
            androidx.media3.exoplayer.trackselection.DefaultTrackSelector(context).apply {
              parameters =
                buildUponParameters()
                  .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                  .build()
            }
          val httpFactory =
            DefaultHttpDataSource.Factory()
              .setUserAgent("Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15")
              .setAllowCrossProtocolRedirects(true)
              .setConnectTimeoutMs(10_000)
              .setReadTimeoutMs(12_000)
          val mediaSourceFactory =
            DefaultMediaSourceFactory(context).setDataSourceFactory(
              androidx.media3.datasource.DefaultDataSource.Factory(context, httpFactory)
            )

          ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, false)
            .build()
            .apply {
              repeatMode = Player.REPEAT_MODE_ONE
              volume = 0f
              videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
              setMediaItem(MediaItem.fromUri(mediaSourceUri))
              prepare()
              playWhenReady = isPlaying
            }
        }.getOrNull()
      }
    }

  DisposableEffect(exoPlayer) {
    if (exoPlayer == null) {
      return@DisposableEffect onDispose {}
    }
    val listener =
      object : Player.Listener {
        override fun onRenderedFirstFrame() {
          firstFrameRendered = true
        }

        override fun onPlayerError(error: PlaybackException) {
          decoderFailed = true
        }
      }
    val lifecycleObserver =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> runCatching { exoPlayer.pause() }
          Lifecycle.Event.ON_RESUME -> if (isPlaying && !decoderFailed) runCatching { exoPlayer.play() }
          else -> Unit
        }
      }
    exoPlayer.addListener(listener)
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      exoPlayer.removeListener(listener)
      runCatching { exoPlayer.release() }
    }
  }

  LaunchedEffect(exoPlayer, isPlaying, decoderFailed) {
    if (exoPlayer != null && !decoderFailed) {
      runCatching {
        if (isPlaying) exoPlayer.play() else exoPlayer.pause()
      }
    }
  }

  val videoAlpha by
    animateFloatAsState(
      targetValue = if (firstFrameRendered && !decoderFailed && mediaSourceUri != null) 1f else 0f,
      animationSpec = tween(durationMillis = 480),
      label = "animatedArtworkAlpha",
    )

  Box(modifier = modifier) {
    TrackArtworkBox(coverPath = staticCoverPath, modifier = Modifier.fillMaxSize())

    if (exoPlayer != null && !decoderFailed) {
      AndroidView(
        factory = { ctx ->
          TextureView(ctx).apply {
            layoutParams =
              ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
            runCatching { exoPlayer.setVideoTextureView(this) }
          }
        },
        update = { view ->
          runCatching { exoPlayer.setVideoTextureView(view) }
        },
        modifier = Modifier.fillMaxSize().alpha(videoAlpha),
      )
    }
  }
}
