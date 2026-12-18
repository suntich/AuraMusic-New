package com.aura.music.ui.comments

import com.aura.music.ui.theme.auraPalette
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aura.audio.PlayerPlaybackState
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassSegmentedSwitch
import com.aura.liquidglass.gelPress
import com.aura.music.AuraMusicViewModel
import com.aura.music.ai.ChatStreamError
import com.aura.music.comments.CommentError
import com.aura.music.comments.CommentItem
import com.aura.music.comments.CommentSort
import com.aura.music.comments.CommentSource
import com.aura.music.comments.MatchConfidence
import com.aura.music.comments.SongMatchCandidate
import com.aura.music.data.AppLanguage
import com.aura.music.data.ChatMessageEntity
import com.aura.music.data.TrackEntity
import com.aura.music.ui.components.InsetGroupedList
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.AuraStrings
import com.aura.music.ui.i18n.LocalAuraStrings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SongCommentsChatScreen(
  track: TrackEntity?,
  playbackState: PlayerPlaybackState,
  commentsState: AuraMusicViewModel.SongCommentsUiState,
  chatMessages: List<ChatMessageEntity>,
  isChatStreaming: Boolean,
  chatStreamError: ChatStreamError?,
  isAiConfigured: Boolean,
  aiChatPrivacyConfirmed: Boolean,
  activeAiLabel: String?,
  isDarkTheme: Boolean,
  onBack: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSelectCommentSource: (CommentSource) -> Unit,
  onSelectCommentSort: (CommentSort) -> Unit,
  onRefreshComments: () -> Unit,
  onLoadMoreComments: () -> Unit,
  onToggleCommentReplies: (CommentItem) -> Unit,
  onSearchManualCandidates: (String) -> Unit,
  onSelectManualCandidate: (SongMatchCandidate) -> Unit,
  onAgreeAiPrivacy: () -> Unit,
  onSendChatMessage: (String) -> Unit,
  onStopChatGeneration: () -> Unit,
  onRegenerateLastChat: () -> Unit,
  onClearChatHistory: () -> Unit,
  onOpenAiSettings: () -> Unit,
  onOpenCommentCookieSettings: () -> Unit,
  onShowStatusMessage: (String) -> Unit,
) {
  val s = LocalAuraStrings.current
  val fg = auraPalette(isDarkTheme).ink
  val subFg = fg.copy(alpha = 0.68f)
  val accent = MaterialTheme.colorScheme.primary

  var activeTabIndex by rememberSaveable { mutableIntStateOf(0) }
  var showManualMatchDialog by remember { mutableStateOf(false) }
  var pendingChatPromptForPrivacy by remember { mutableStateOf<String?>(null) }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 16.dp)
        .testTag("song_comments_chat_screen"),
  ) {
    Spacer(Modifier.height(6.dp))

    // Persistent Top Mini-Player Bar (playback keeps running uninterrupted)
    PersistentCommentMiniBar(
      track = track,
      playbackState = playbackState,
      fg = fg,
      subFg = subFg,
      accent = accent,
      isDarkTheme = isDarkTheme,
      onBack = onBack,
      onTogglePlayPause = onTogglePlayPause,
      onSkipNext = onSkipNext,
    )

    Spacer(Modifier.height(10.dp))

    // Segmented Switch: Comments | AI Chat
    LiquidGlassSegmentedSwitch(
      options = listOf(s.commentsTabTitle, s.aiChatTabTitle),
      selectedIndex = activeTabIndex,
      onSelect = { idx -> activeTabIndex = idx.coerceIn(0, 1) },
      isDarkTheme = isDarkTheme,
      testTags = listOf("comments_tab_comments", "comments_tab_ai_chat"),
      modifier = Modifier.fillMaxWidth().testTag("comments_chat_tab_switch"),
    )

    Spacer(Modifier.height(10.dp))

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      if (activeTabIndex == 0) {
        CommentsTabContent(
          track = track,
          state = commentsState,
          fg = fg,
          subFg = subFg,
          accent = accent,
          isDarkTheme = isDarkTheme,
          s = s,
          onSelectSource = onSelectCommentSource,
          onSelectSort = onSelectCommentSort,
          onRefresh = onRefreshComments,
          onLoadMore = onLoadMoreComments,
          onToggleReplies = onToggleCommentReplies,
          onOpenManualMatch = { showManualMatchDialog = true },
          onOpenCookieSettings = onOpenCommentCookieSettings,
        )
      } else {
        AiSongChatTabContent(
          messages = chatMessages,
          isStreaming = isChatStreaming,
          streamError = chatStreamError,
          isAiConfigured = isAiConfigured,
          activeAiLabel = activeAiLabel,
          fg = fg,
          subFg = subFg,
          accent = accent,
          isDarkTheme = isDarkTheme,
          s = s,
          onSubmitPrompt = { prompt ->
            if (!aiChatPrivacyConfirmed) {
              pendingChatPromptForPrivacy = prompt
            } else {
              onSendChatMessage(prompt)
            }
          },
          onStopGeneration = onStopChatGeneration,
          onRegenerateLast = onRegenerateLastChat,
          onClearHistory = onClearChatHistory,
          onOpenAiSettings = onOpenAiSettings,
          onShowCopiedToast = { msg -> onShowStatusMessage(msg) },
        )
      }
    }
  }

  // First-use AI Privacy Confirmation Dialog
  if (pendingChatPromptForPrivacy != null) {
    com.aura.music.ui.components.GlassDialog(
      onDismissRequest = { pendingChatPromptForPrivacy = null },
      modifier = Modifier.testTag("ai_chat_privacy_dialog"),
      title = { Text(s.aiChatPrivacyTitle, fontWeight = FontWeight.Bold) },
      text = { Text(s.aiChatPrivacyBody, fontSize = 13.sp, lineHeight = 19.sp) },
      confirmButton = {
        TextButton(
          modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_chat_privacy_agree_btn"),
          onClick = {
            val prompt = pendingChatPromptForPrivacy
            pendingChatPromptForPrivacy = null
            onAgreeAiPrivacy()
            if (!prompt.isNullOrBlank()) {
              onSendChatMessage(prompt)
            }
          },
        ) {
          Text(s.aiChatPrivacyAgree, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          modifier = Modifier.minimumInteractiveComponentSize(),
          onClick = { pendingChatPromptForPrivacy = null },
        ) {
          Text(s.cancel)
        }
      },
    )
  }

  // Manual Match Picker Dialog
  if (showManualMatchDialog) {
    ManualCommentMatchDialog(
      initialKeyword = "${track?.title.orEmpty()} ${track?.artist.orEmpty()}".trim(),
      isSearching = commentsState.isSearchingManualCandidates,
      candidates = commentsState.manualCandidates,
      searchError = commentsState.manualSearchError,
      fg = fg,
      subFg = subFg,
      accent = accent,
      isDarkTheme = isDarkTheme,
      s = s,
      onSearch = onSearchManualCandidates,
      onPick = { cand ->
        onSelectManualCandidate(cand)
        showManualMatchDialog = false
      },
      onDismiss = { showManualMatchDialog = false },
    )
  }
}

@Composable
private fun PersistentCommentMiniBar(
  track: TrackEntity?,
  playbackState: PlayerPlaybackState,
  fg: Color,
  subFg: Color,
  accent: Color,
  isDarkTheme: Boolean,
  onBack: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val displayTitle = playbackState.currentTrack?.title ?: track?.title ?: s.selectTrackTitle
  val displayArtist = playbackState.currentTrack?.artist ?: track?.artist.orEmpty()
  val displayCover = playbackState.currentTrack?.coverPath ?: track?.coverPath

  InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 20.dp) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp)
          .testTag("comments_mini_player_bar"),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("comments_back_btn"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = s.back,
          tint = fg,
        )
      }
      TrackArtworkBox(
        coverPath = displayCover,
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
      )
      Spacer(Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = displayTitle,
          color = fg,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (displayArtist.isNotBlank()) {
          Text(
            text = displayArtist,
            color = subFg,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      IconButton(
        onClick = onTogglePlayPause,
        modifier = Modifier.testTag("comments_mini_play_pause"),
      ) {
        Icon(
          imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (playbackState.isPlaying) s.pausedBadge else s.nowPlayingBadge,
          tint = accent,
        )
      }
      IconButton(
        onClick = onSkipNext,
        modifier = Modifier.testTag("comments_mini_next"),
      ) {
        Icon(
          imageVector = Icons.Rounded.SkipNext,
          contentDescription = "Next",
          tint = fg,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsTabContent(
  track: TrackEntity?,
  state: AuraMusicViewModel.SongCommentsUiState,
  fg: Color,
  subFg: Color,
  accent: Color,
  isDarkTheme: Boolean,
  s: AuraStrings,
  onSelectSource: (CommentSource) -> Unit,
  onSelectSort: (CommentSort) -> Unit,
  onRefresh: () -> Unit,
  onLoadMore: () -> Unit,
  onToggleReplies: (CommentItem) -> Unit,
  onOpenManualMatch: () -> Unit,
  onOpenCookieSettings: () -> Unit,
) {
  val listState = rememberLazyListState()
  val expandedBodies = remember { mutableStateMapOf<String, Boolean>() }

  // Infinite scroll trigger when user reaches last 3 items
  val shouldLoadMore by remember(state.items.size, state.hasMore, state.isPaginating, state.isLoading) {
    derivedStateOf {
      if (!state.hasMore || state.isPaginating || state.isLoading || state.items.isEmpty()) {
        false
      } else {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        lastVisible >= (state.items.size - 3).coerceAtLeast(0)
      }
    }
  }

  LaunchedEffect(shouldLoadMore) {
    if (shouldLoadMore) {
      onLoadMore()
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // Source + Sort Controls Bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        CommentPillChip(
          label = s.commentSourceNetease,
          selected = state.source == CommentSource.NETEASE,
          accent = accent,
          fg = fg,
          testTag = "comment_source_netease",
          onClick = { onSelectSource(CommentSource.NETEASE) },
        )
        CommentPillChip(
          label = s.commentSourceQq,
          selected = state.source == CommentSource.QQ,
          accent = accent,
          fg = fg,
          testTag = "comment_source_qq",
          onClick = { onSelectSource(CommentSource.QQ) },
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        CommentPillChip(
          label = s.commentSortHot,
          selected = state.sort == CommentSort.HOT,
          accent = accent,
          fg = fg,
          testTag = "comment_sort_hot",
          onClick = { onSelectSort(CommentSort.HOT) },
        )
        CommentPillChip(
          label = s.commentSortLatest,
          selected = state.sort == CommentSort.LATEST,
          accent = accent,
          fg = fg,
          testTag = "comment_sort_latest",
          onClick = { onSelectSort(CommentSort.LATEST) },
        )
      }
    }

    // Match Status / Uncertain Badge / Manual Match Action
    if (track != null) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (state.matchConfidence == MatchConfidence.UNCERTAIN) {
            Row(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(auraPalette(isDarkTheme).warning.copy(alpha = 0.2f))
                  .padding(horizontal = 8.dp, vertical = 3.dp)
                  .testTag("comment_uncertain_badge"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = auraPalette(isDarkTheme).warning,
                modifier = Modifier.size(13.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = s.matchUncertainBadge,
                color = auraPalette(isDarkTheme).warning,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }
          if (state.matchedTitle.isNotBlank()) {
            Text(
              text = "${state.matchedTitle} · ${state.matchedArtist}",
              color = subFg,
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        TextButton(
          onClick = onOpenManualMatch,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("comment_manual_match_btn"),
        ) {
          Text(s.manualMatchBtn, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }

    // Stale Offline Cache Banner
    AnimatedVisibility(visible = state.isOfflineStale) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(auraPalette(isDarkTheme).warning.copy(alpha = 0.18f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("comment_offline_banner"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = auraPalette(isDarkTheme).warning, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(s.commentOfflineBanner, color = fg, fontSize = 12.sp, modifier = Modifier.weight(1f))
      }
    }

    // Body: Skeleton | Error | Empty | PullToRefresh List
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when {
        state.isLoading && state.items.isEmpty() -> {
          CommentsSkeletonPlaceholder(isDarkTheme = isDarkTheme)
        }
        state.error != null && state.items.isEmpty() -> {
          CommentErrorStateCard(
            error = state.error,
            fg = fg,
            subFg = subFg,
            accent = accent,
            isDarkTheme = isDarkTheme,
            s = s,
            onRetry = onRefresh,
            onOpenManualMatch = onOpenManualMatch,
            onOpenCookieSettings = onOpenCookieSettings,
          )
        }
        state.items.isEmpty() -> {
          Box(
            modifier = Modifier.fillMaxSize().testTag("comment_empty_state"),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(24.dp),
            ) {
              Text(s.commentEmptyHint, color = subFg, fontSize = 13.sp)
              LiquidGlassPillButton(
                text = s.manualMatchBtn,
                icon = Icons.Rounded.Search,
                isDarkTheme = isDarkTheme,
                highlighted = true,
                onClick = onOpenManualMatch,
              )
            }
          }
        }
        else -> {
          PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
          ) {
            LazyColumn(
              state = listState,
              modifier = Modifier.fillMaxSize().testTag("comments_lazy_column"),
              contentPadding = PaddingValues(bottom = 24.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(
                items = state.items,
                key = { item -> "${item.source.name}_${item.id}" },
                contentType = { "comment_item" },
              ) { item ->
                val isBodyExpanded = expandedBodies[item.id] == true
                val areRepliesExpanded = item.id in state.expandedRepliesIds
                val isLoadingReplies = state.loadingRepliesForId == item.id

                CommentRowCard(
                  item = item,
                  isBodyExpanded = isBodyExpanded,
                  areRepliesExpanded = areRepliesExpanded,
                  isLoadingReplies = isLoadingReplies,
                  fg = fg,
                  subFg = subFg,
                  accent = accent,
                  isDarkTheme = isDarkTheme,
                  s = s,
                  onToggleExpandBody = { expandedBodies[item.id] = !isBodyExpanded },
                  onToggleReplies = { onToggleReplies(item) },
                )
              }

              if (state.isPaginating) {
                item(key = "paginating", contentType = "footer") {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                    Spacer(Modifier.width(8.dp))
                    Text(s.commentLoadMore, color = subFg, fontSize = 12.sp)
                  }
                }
              }

              if (state.error != null) {
                item(key = "inline_error", contentType = "footer") {
                  CommentErrorStateCard(
                    error = state.error,
                    fg = fg,
                    subFg = subFg,
                    accent = accent,
                    isDarkTheme = isDarkTheme,
                    s = s,
                    onRetry = onLoadMore,
                    onOpenManualMatch = onOpenManualMatch,
                    onOpenCookieSettings = onOpenCookieSettings,
                  )
                }
              }

              item(key = "attribution", contentType = "footer") {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text =
                      if (state.source == CommentSource.NETEASE) s.commentAttributionNetease
                      else s.commentAttributionQq,
                    color = subFg.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CommentRowCard(
  item: CommentItem,
  isBodyExpanded: Boolean,
  areRepliesExpanded: Boolean,
  isLoadingReplies: Boolean,
  fg: Color,
  subFg: Color,
  accent: Color,
  isDarkTheme: Boolean,
  s: AuraStrings,
  onToggleExpandBody: () -> Unit,
  onToggleReplies: () -> Unit,
) {
  InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 18.dp) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (!item.authorAvatarUrl.isNullOrBlank()) {
          AsyncImage(
            model = item.authorAvatarUrl,
            contentDescription = item.authorName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(34.dp).clip(CircleShape).background(fg.copy(alpha = 0.1f)),
          )
        } else {
          Box(
            modifier = Modifier.size(34.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = item.authorName.take(1).uppercase(),
              color = accent,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp,
            )
          }
        }

        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.authorName,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val relTime = s.formatRelativeTime(item.timeMs)
          val loc = item.ipLocation?.takeIf { it.isNotBlank() }
          val subMeta = listOfNotNull(relTime.takeIf { it.isNotEmpty() }, loc).joinToString(" · ")
          if (subMeta.isNotEmpty()) {
            Text(text = subMeta, color = subFg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Icon(
            imageVector = Icons.Rounded.ThumbUp,
            contentDescription = null,
            tint = if (item.likeCount > 0) accent else subFg,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = s.formatLikeCount(item.likeCount),
            color = subFg,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }

      var hasOverflow by remember(item.id, item.content) { mutableStateOf(false) }
      Text(
        text = item.content,
        color = fg.copy(alpha = 0.92f),
        fontSize = 14.sp,
        lineHeight = 20.sp,
        maxLines = if (isBodyExpanded) Int.MAX_VALUE else 4,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { res ->
          if (!isBodyExpanded) hasOverflow = res.hasVisualOverflow
        },
      )

      if (hasOverflow || isBodyExpanded) {
        Text(
          text = if (isBodyExpanded) s.commentCollapseBtn else s.commentExpandBtn,
          color = accent,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onToggleExpandBody)
              .padding(horizontal = 4.dp, vertical = 4.dp),
        )
      }

      if (item.replyCount > 0 || item.replies.isNotEmpty()) {
        val totalRep = maxOf(item.replyCount, item.replies.size)
        Row(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(10.dp))
              .background(fg.copy(alpha = 0.06f))
              .clickable(onClick = onToggleReplies)
              .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (areRepliesExpanded) s.commentHideReplies else s.commentRepliesCount(totalRep),
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
          if (isLoadingReplies) {
            Spacer(Modifier.width(8.dp))
            CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.6.dp, color = accent)
          }
        }
      }

      AnimatedVisibility(visible = areRepliesExpanded && item.replies.isNotEmpty()) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(fg.copy(alpha = 0.05f))
              .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item.replies.forEach { rep ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = rep.authorName,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = rep.content,
                color = fg.copy(alpha = 0.86f),
                fontSize = 12.sp,
                lineHeight = 17.sp,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CommentsSkeletonPlaceholder(isDarkTheme: Boolean) {
  val inf = rememberInfiniteTransition(label = "commentSkeleton")
  val alpha by inf.animateFloat(
    initialValue = 0.25f,
    targetValue = 0.65f,
    animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
    label = "skelAlpha",
  )
  val tint = auraPalette(isDarkTheme).ink.copy(alpha = alpha.coerceIn(0.15f, 0.7f) * 0.22f)
  Column(
    modifier = Modifier.fillMaxSize().testTag("comments_loading_skeleton"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    repeat(4) {
      InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 18.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(tint))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.width(120.dp).height(14.dp).clip(RoundedCornerShape(7.dp)).background(tint))
          }
          Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(tint))
          Box(Modifier.fillMaxWidth(0.75f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(tint))
        }
      }
    }
  }
}

@Composable
private fun CommentErrorStateCard(
  error: CommentError,
  fg: Color,
  subFg: Color,
  accent: Color,
  isDarkTheme: Boolean,
  s: AuraStrings,
  onRetry: () -> Unit,
  onOpenManualMatch: () -> Unit,
  onOpenCookieSettings: () -> Unit,
) {
  val msgText =
    when (error) {
      is CommentError.Network ->
        when (s.lang) {
          AppLanguage.ZH_CN -> "网络连接超时或不可用，请检查网络后重试"
          AppLanguage.EN -> "Network unavailable or timed out. Check connection and retry."
          AppLanguage.JA -> "ネットワークエラーです。接続を確認して再試行してください。"
        }
      is CommentError.ApiChanged ->
        when (s.lang) {
          AppLanguage.ZH_CN -> "音源接口返回异常 (${error.rawDetail})，可切换音源或手动匹配"
          AppLanguage.EN -> "Comment endpoint returned unexpected data (${error.rawDetail})."
          AppLanguage.JA -> "コメントAPI応答が異常です (${error.rawDetail})。"
        }
      is CommentError.CookieRequired ->
        when (s.lang) {
          AppLanguage.ZH_CN -> "该音源当前需要登录 Cookie 才能完整拉取评论，请前往设置配置"
          AppLanguage.EN -> "This source requires an optional Cookie in Settings to access comments."
          AppLanguage.JA -> "このソースのコメント取得には設定でのCookie登録が必要です。"
        }
      is CommentError.RateLimited ->
        when (s.lang) {
          AppLanguage.ZH_CN -> "请求过于频繁，已被音源限流，请稍后再试"
          AppLanguage.EN -> "Rate limited by music provider. Please wait a moment and retry."
          AppLanguage.JA -> "リクエスト制限に達しました。しばらくしてから再試行してください。"
        }
    }

  InsetGroupedList(isDarkTheme = isDarkTheme, cornerRadius = 18.dp) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp).testTag("comment_error_card"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = auraPalette(isDarkTheme).danger, modifier = Modifier.size(30.dp))
      Text(msgText, color = fg, fontSize = 13.sp, lineHeight = 19.sp)
      if (error.rawDetail.isNotBlank() && error !is CommentError.ApiChanged) {
        Text(error.rawDetail, color = subFg, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LiquidGlassPillButton(
          text = s.commentRetry,
          icon = Icons.Rounded.Refresh,
          isDarkTheme = isDarkTheme,
          highlighted = true,
          modifier = Modifier.testTag("comment_retry_btn"),
          onClick = onRetry,
        )
        if (error is CommentError.CookieRequired) {
          LiquidGlassPillButton(
            text = s.aiChatOpenSettingsBtn.replace("AI ", ""),
            icon = Icons.Rounded.Settings,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.testTag("comment_cookie_settings_btn"),
            onClick = onOpenCookieSettings,
          )
        } else {
          LiquidGlassPillButton(
            text = s.manualMatchBtn,
            icon = Icons.Rounded.Search,
            isDarkTheme = isDarkTheme,
            onClick = onOpenManualMatch,
          )
        }
      }
    }
  }
}

@Composable
private fun ManualCommentMatchDialog(
  initialKeyword: String,
  isSearching: Boolean,
  candidates: List<SongMatchCandidate>,
  searchError: String?,
  fg: Color,
  subFg: Color,
  accent: Color,
  isDarkTheme: Boolean,
  s: AuraStrings,
  onSearch: (String) -> Unit,
  onPick: (SongMatchCandidate) -> Unit,
  onDismiss: () -> Unit,
) {
  var keyword by remember(initialKeyword) { mutableStateOf(initialKeyword) }

  com.aura.music.ui.components.GlassDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("manual_match_dialog"),
    title = { Text(s.manualMatchDialogTitle, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = keyword,
            onValueChange = { keyword = it },
            placeholder = { Text(s.manualMatchSearchHint, fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("manual_match_input"),
          )
          IconButton(
            onClick = { onSearch(keyword) },
            modifier = Modifier.testTag("manual_match_search_btn"),
          ) {
            Icon(Icons.Rounded.Search, contentDescription = s.manualMatchBtn, tint = accent)
          }
        }
        if (isSearching) {
          Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = accent)
          }
        } else if (!searchError.isNullOrBlank()) {
          Text(searchError, color = auraPalette(isDarkTheme).danger, fontSize = 12.sp)
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(candidates, key = { "${it.source.name}_${it.remoteId}" }) { cand ->
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(fg.copy(alpha = if (isDarkTheme) 0.08f else 0.05f))
                    .gelPress { onPick(cand) }
                    .padding(10.dp),
              ) {
                Text(cand.title, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val albumPart = if (cand.album.isNotBlank()) " · ${cand.album}" else ""
                Text(
                  text = "${cand.artist}$albumPart (${cand.matchScore}%)",
                  color = subFg,
                  fontSize = 11.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onSearch(keyword) }, modifier = Modifier.minimumInteractiveComponentSize()) {
        Text(s.manualMatchBtn)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
        Text(s.close)
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiSongChatTabContent(
  messages: List<ChatMessageEntity>,
  isStreaming: Boolean,
  streamError: ChatStreamError?,
  isAiConfigured: Boolean,
  activeAiLabel: String?,
  fg: Color,
  subFg: Color,
  accent: Color,
  isDarkTheme: Boolean,
  s: AuraStrings,
  onSubmitPrompt: (String) -> Unit,
  onStopGeneration: () -> Unit,
  onRegenerateLast: () -> Unit,
  onClearHistory: () -> Unit,
  onOpenAiSettings: () -> Unit,
  onShowCopiedToast: (String) -> Unit,
) {
  var inputText by rememberSaveable { mutableStateOf("") }
  val clipboardManager = LocalClipboardManager.current
  val chatListState = rememberLazyListState()

  LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
    if (messages.isNotEmpty()) {
      chatListState.scrollToItem(messages.lastIndex)
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // Model + Clear bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
          text = activeAiLabel ?: s.aiChatUnconfiguredTitle,
          color = subFg,
          fontSize = 11.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (messages.isNotEmpty()) {
        TextButton(
          onClick = onClearHistory,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_chat_clear_btn"),
        ) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = subFg, modifier = Modifier.size(14.dp))
          Spacer(Modifier.width(4.dp))
          Text(s.aiChatClearSong, color = subFg, fontSize = 11.sp)
        }
      }
    }

    // Unconfigured key CTA card
    if (!isAiConfigured) {
      InsetGroupedList(
        isDarkTheme = isDarkTheme,
        cornerRadius = 18.dp,
        modifier = Modifier.padding(bottom = 10.dp).testTag("ai_chat_unconfigured_banner"),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(s.aiChatUnconfiguredTitle, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          Text(s.aiChatUnconfiguredDesc, color = subFg, fontSize = 12.sp, lineHeight = 18.sp)
          LiquidGlassPillButton(
            text = s.aiChatOpenSettingsBtn,
            icon = Icons.Rounded.Settings,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.testTag("ai_chat_open_settings_btn"),
            onClick = onOpenAiSettings,
          )
        }
      }
    }

    // Message list or empty quick-prompt starter
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      if (messages.isEmpty()) {
        Column(
          modifier =
            Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(s.aiChatEmptyHint, color = subFg, fontSize = 13.sp, lineHeight = 19.sp)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            s.aiChatQuickPrompts.forEachIndexed { idx, prompt ->
              Surface(
                onClick = { onSubmitPrompt(prompt) },
                shape = RoundedCornerShape(14.dp),
                color = fg.copy(alpha = if (isDarkTheme) 0.10f else 0.06f),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_quick_prompt_$idx"),
              ) {
                Text(
                  text = prompt,
                  color = fg,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
              }
            }
          }
        }
      } else {
        LazyColumn(
          state = chatListState,
          modifier = Modifier.fillMaxSize().testTag("ai_chat_messages_list"),
          contentPadding = PaddingValues(vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(
            items = messages,
            key = { m -> m.id },
            contentType = { m -> m.role },
          ) { msg ->
            val isUser = msg.role == "user"
            val isLastMsg = msg.id == messages.lastOrNull()?.id
            ChatBubbleItem(
              msg = msg,
              isUser = isUser,
              isLastAssistant = !isUser && isLastMsg,
              isCurrentlyStreaming = isStreaming && msg.status == "STREAMING",
              fg = fg,
              subFg = subFg,
              accent = accent,
              isDarkTheme = isDarkTheme,
              s = s,
              onCopy = {
                clipboardManager.setText(AnnotatedString(msg.content))
                val copiedTxt =
                  when (s.lang) {
                    AppLanguage.ZH_CN -> "已复制回复内容"
                    AppLanguage.EN -> "Copied to clipboard"
                    AppLanguage.JA -> "コピーしました"
                  }
                onShowCopiedToast(copiedTxt)
              },
              onRegenerate = onRegenerateLast,
            )
          }
        }
      }
    }

    // Stream Error Banner (with Retry / Switch Model CTA)
    AnimatedVisibility(visible = streamError != null) {
      streamError?.let { err ->
        val errText =
          when (err) {
            ChatStreamError.UnconfiguredKey -> s.aiChatUnconfiguredTitle
            is ChatStreamError.Unauthorized ->
              when (s.lang) {
                AppLanguage.ZH_CN -> "API Key 鉴权失败 (${err.detail})"
                AppLanguage.EN -> "Unauthorized API key (${err.detail})"
                AppLanguage.JA -> "認証エラー (${err.detail})"
              }
            is ChatStreamError.RateLimited ->
              when (s.lang) {
                AppLanguage.ZH_CN -> "AI 接口限流，请稍后重试"
                AppLanguage.EN -> "Provider rate limit reached. Retry shortly."
                AppLanguage.JA -> "レート制限に達しました。少し待って再試行してください。"
              }
            is ChatStreamError.ModelNotFound ->
              when (s.lang) {
                AppLanguage.ZH_CN -> "模型不可用 (${err.detail})"
                AppLanguage.EN -> "Model not found (${err.detail})"
                AppLanguage.JA -> "モデルが見つかりません (${err.detail})"
              }
            is ChatStreamError.NetworkError ->
              when (s.lang) {
                AppLanguage.ZH_CN -> "网络中断：${err.detail}"
                AppLanguage.EN -> "Network error: ${err.detail}"
                AppLanguage.JA -> "通信エラー：${err.detail}"
              }
            is ChatStreamError.ProtocolError ->
              when (s.lang) {
                AppLanguage.ZH_CN -> "接口返回异常：${err.detail}"
                AppLanguage.EN -> "Protocol error: ${err.detail}"
                AppLanguage.JA -> "応答エラー：${err.detail}"
              }
          }
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(bottom = 6.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(auraPalette(isDarkTheme).danger.copy(alpha = 0.16f))
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("ai_chat_error_banner"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(errText, color = auraPalette(isDarkTheme).danger, fontSize = 12.sp, modifier = Modifier.weight(1f))
          TextButton(
            onClick = onOpenAiSettings,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text(s.aiChatSwitchModelBtn, color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
          if (messages.isNotEmpty()) {
            TextButton(
              onClick = onRegenerateLast,
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Text(s.commentRetry, color = fg, fontSize = 12.sp)
            }
          }
        }
      }
    }

    // Bottom Composer Input Bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = inputText,
        onValueChange = { inputText = it },
        placeholder = { Text(s.aiChatPlaceholder, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        maxLines = 4,
        modifier = Modifier.weight(1f).testTag("ai_chat_input"),
      )

      if (isStreaming) {
        IconButton(
          onClick = onStopGeneration,
          modifier =
            Modifier
              .clip(CircleShape)
              .background(auraPalette(isDarkTheme).danger.copy(alpha = 0.2f))
              .testTag("ai_chat_stop_btn"),
        ) {
          Icon(Icons.Rounded.Stop, contentDescription = s.aiChatStop, tint = auraPalette(isDarkTheme).danger)
        }
      } else {
        IconButton(
          onClick = {
            val clean = inputText.trim()
            if (clean.isNotEmpty()) {
              inputText = ""
              onSubmitPrompt(clean)
            }
          },
          modifier =
            Modifier
              .clip(CircleShape)
              .background(accent.copy(alpha = if (inputText.isNotBlank()) 0.92f else 0.28f))
              .testTag("ai_chat_send_btn"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = s.aiChatSend, tint = MaterialTheme.colorScheme.onPrimary)
        }
      }
    }
  }
}

@Composable
private fun ChatBubbleItem(
  msg: ChatMessageEntity,
  isUser: Boolean,
  isLastAssistant: Boolean,
  isCurrentlyStreaming: Boolean,
  fg: Color,
  subFg: Color,
  accent: Color,
  isDarkTheme: Boolean,
  s: AuraStrings,
  onCopy: () -> Unit,
  onRegenerate: () -> Unit,
) {
  val inf = rememberInfiniteTransition(label = "streamCursor")
  val cursorAlpha by inf.animateFloat(
    initialValue = 0.15f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
    label = "cursorBlink",
  )

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
  ) {
    val bgColor =
      when {
        isUser -> accent.copy(alpha = 0.90f)
        else -> auraPalette(isDarkTheme).surface
      }
    val textColor = if (isUser) MaterialTheme.colorScheme.onPrimary else fg

    Column(
      modifier =
        Modifier
          .widthIn(max = 310.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(bgColor)
          .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val renderedText = remember(msg.content) { formatLiteMarkdown(msg.content) }
      if (isCurrentlyStreaming) {
        val withCursor =
          buildAnnotatedString {
            append(renderedText)
            withStyle(SpanStyle(color = accent.copy(alpha = cursorAlpha.coerceIn(0f, 1f)), fontWeight = FontWeight.Bold)) {
              append(" ▍")
            }
          }
        Text(text = withCursor, color = textColor, fontSize = 14.sp, lineHeight = 20.sp)
      } else {
        Text(text = renderedText, color = textColor, fontSize = 14.sp, lineHeight = 20.sp)
      }

      if (!isUser && !isCurrentlyStreaming && msg.content.isNotBlank()) {
        HorizontalDivider(color = fg.copy(alpha = 0.08f))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onCopy,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = subFg, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(s.aiChatCopy, color = subFg, fontSize = 11.sp)
          }
          if (isLastAssistant) {
            TextButton(
              onClick = onRegenerate,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_chat_regenerate_btn"),
            ) {
              Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
              Spacer(Modifier.width(4.dp))
              Text(s.aiChatRegenerate, color = accent, fontSize = 11.sp)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CommentPillChip(
  label: String,
  selected: Boolean,
  accent: Color,
  fg: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .minimumInteractiveComponentSize()
        .heightIn(min = 34.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(if (selected) accent else fg.copy(alpha = 0.09f))
        .gelPress(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (selected) MaterialTheme.colorScheme.onPrimary else fg,
      fontSize = 12.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/**
 * Lightweight zero-dependency Compose AnnotatedString formatter for `**bold**`, `` `code` ``, and `- ` bullets.
 */
fun formatLiteMarkdown(raw: String): AnnotatedString =
  buildAnnotatedString {
    val lines = raw.lines()
    lines.forEachIndexed { lineIdx, origLine ->
      val line =
        if (origLine.startsWith("- ") || origLine.startsWith("* ")) {
          "• " + origLine.drop(2)
        } else {
          origLine
        }

      var i = 0
      while (i < line.length) {
        when {
          line.startsWith("**", i) -> {
            val end = line.indexOf("**", i + 2)
            if (end > i + 2) {
              withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(line.substring(i + 2, end))
              }
              i = end + 2
            } else {
              append(line[i])
              i++
            }
          }
          line[i] == '`' -> {
            val end = line.indexOf('`', i + 1)
            if (end > i + 1) {
              withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)) {
                append(line.substring(i + 1, end))
              }
              i = end + 1
            } else {
              append(line[i])
              i++
            }
          }
          else -> {
            append(line[i])
            i++
          }
        }
      }
      if (lineIdx < lines.lastIndex) append('\n')
    }
  }
