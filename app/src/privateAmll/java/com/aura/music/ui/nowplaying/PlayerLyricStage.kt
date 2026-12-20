package com.aura.music.ui.nowplaying

import androidx.compose.runtime.*
import com.aura.lyrics.model.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import dev.yaqmc.amll.model.LyricRuby
import dev.yaqmc.amll.model.LyricWord
import dev.yaqmc.amll.model.LyricLine as RenderLine
import dev.yaqmc.amll.state.AMLLPlayerState
import dev.yaqmc.amll.ui.AMLLPlayer
import dev.yaqmc.amll.ui.AMLLStyle
import kotlinx.coroutines.*
import com.example.R

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aura.lyrics.ui.LyricsUiLabels

@Composable internal fun PlayerLyricStage(lyrics:ParsedLyrics?,position:Long,offset:Long,config:LyricCustomizationConfig,dark:Boolean,
 title:String,artist:String,seek:(Long)->Unit,share:(List<LyricLine>)->Unit,labels:LyricsUiLabels,clock:()->Long,playing:Boolean,
 serial:Int,blur:Boolean,quality:Float,reducedMotion:Boolean,search:()->Unit,modifier:Modifier) {
  val source by rememberUpdatedState(clock)
  key(lyrics) {
    val rows = lyrics?.lines.orEmpty()
    if (rows.isEmpty()) {
      Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(labels.noLyricsTitle)
          TextButton(onClick = search) { Text(labels.manualTempSearch) }
        }
      }
      return@key
    }
    var selecting by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<Int, Boolean>() }
    Column(modifier) {
      if (selecting || lyrics?.isSynced != true) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
          itemsIndexed(rows) { index, line ->
            val checked = selected.containsKey(index)
            Row(Modifier.fillMaxWidth().then(if (selecting) Modifier.toggleable(checked, role = Role.Checkbox) {
              if (it) selected[index] = true else selected.remove(index)
            } else Modifier).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              if (selecting) Checkbox(checked, onCheckedChange = null)
              Column {
                Text(line.text, fontSize = config.fontSizeSp.sp)
                if (config.showTranslation) line.translation?.let { Text(it) }
                if (config.showTransliteration) line.transliteration?.let { Text(it) }
              }
            }
          }
        }
      } else {
        val lines by produceState<List<RenderLine>?>(null, rows, config) {
          value = withContext(Dispatchers.Default) { convertAmllRows(rows, config) }
        }
        val ready = lines
        if (ready == null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else {
          fun now() = (source() + offset).coerceAtLeast(0L)
          val state = remember(ready) { AMLLPlayerState(ready, now(), playing) }
          LaunchedEffect(state, serial, offset) { state.seekTo(now()) }
          LaunchedEffect(state, playing, offset) {
            state.update(now(), playing)
            if (playing) while (isActive) withFrameNanos { state.update(now(), true) }
          }
          LaunchedEffect(state, position, playing) { if (!playing) state.update(now(), false) }
          val ink = if (dark) Color.White else Color.Black
          AMLLPlayer(state, Modifier.weight(1f).fillMaxWidth(), style = AMLLStyle(
            horizontalPadding = 0.dp, alignAnchor = dev.yaqmc.amll.ui.AMLLAlignAnchor.Top,
            lyricFontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            activeColor = ink, inactiveColor = ink.copy(alpha = .4f), secondaryActiveColor = ink.copy(alpha = .3f),
            secondaryInactiveColor = ink.copy(alpha = .3f), lineFontSize = config.fontSizeSp.sp,
            secondaryFontSize = (config.fontSizeSp * config.subLineScale).sp,
            activeScale = if (reducedMotion) 1f else config.syllableScaleBoost.coerceIn(1f, 1.08f),
            enableSpring = config.springScroll && !reducedMotion, enableScale = !reducedMotion,
            enableWordEmphasis = !reducedMotion && quality >= 1f, enableBlur = blur && !reducedMotion,
            hidePassedLines = config.hidePassedLines, alignPosition = config.alignPosition,
            wordFadeWidthEm = config.wordFadeWidth), onLineClick = { seek((it.startTimeMs - offset).coerceAtLeast(0L)) }, bottomLine = {
              TextButton(onClick={selecting=true}) { Text(stringResource(R.string.np_selection_tools)) }
            })
        }
      }
      if (selecting || lyrics?.isSynced != true) Row {
        TextButton(onClick = { selecting = !selecting; selected.clear() }) {
          Text(if (selecting) labels.cancelSelection else stringResource(R.string.np_selection_tools))
        }
        if (selecting) TextButton(enabled = selected.isNotEmpty(), onClick = {
          share(rows.filterIndexed { i, _ -> selected.containsKey(i) }); selecting = false; selected.clear()
        }) { Text(labels.shareCard + " · " + labels.selectedCount(selected.size)) }
      }
    }
  }
}
