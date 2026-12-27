package com.aura.music.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalCoverScope=staticCompositionLocalOf<SharedTransitionScope?> { null }
private val LocalCoverVisibility=staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable internal fun CoverTransitionHost(content:@Composable ()->Unit) {
  SharedTransitionLayout { CompositionLocalProvider(LocalCoverScope provides this) {content()} }
}
@Composable internal fun CoverTransitionSide(scope:AnimatedVisibilityScope?,content:@Composable ()->Unit){
  CompositionLocalProvider(LocalCoverVisibility provides scope,content=content)
}
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable internal fun Modifier.transitionCover(trackId:String?):Modifier {
  val host=LocalCoverScope.current ?: return this
  val visibility=LocalCoverVisibility.current ?: return this
  if(trackId==null) return this
  return with(host){this@transitionCover.sharedElement(rememberSharedContentState("player-art:$trackId"),visibility)}
}


@OptIn(ExperimentalSharedTransitionApi::class)
@Composable internal fun Modifier.transitionCoverTitle(trackId: String?): Modifier {
  val host = LocalCoverScope.current ?: return this
  val visibility = LocalCoverVisibility.current ?: return this
  if (trackId == null) return this
  return with(host) {
    this@transitionCoverTitle.sharedElement(
      rememberSharedContentState("player-title:$trackId"),
      visibility,
    )
  }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable internal fun Modifier.transitionCoverArtist(trackId: String?): Modifier {
  val host = LocalCoverScope.current ?: return this
  val visibility = LocalCoverVisibility.current ?: return this
  if (trackId == null) return this
  return with(host) {
    this@transitionCoverArtist.sharedElement(
      rememberSharedContentState("player-artist:$trackId"),
      visibility,
    )
  }
}
