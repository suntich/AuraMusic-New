package com.aura.music.ui.nowplaying

import androidx.compose.runtime.*
import com.aura.lyrics.model.*
@Composable internal fun StageRenderer(lyrics:ParsedLyrics?,config:LyricCustomizationConfig,dark:Boolean,offset:Long,
 clock:()->Long,playing:Boolean,serial:Int,blur:Boolean,quality:Float,legacyRequired:Boolean,seek:(Long)->Unit,standard:@Composable ()->Unit) = standard()
