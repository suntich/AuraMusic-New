package com.aura.music.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.music.ui.i18n.LocalAuraStrings
import com.example.R

private data class Destination(val id:String,val icon:ImageVector,val tint:Color)
private val sections=listOf(
  R.string.pref_listening to listOf(Destination("play",Icons.Rounded.GraphicEq,com.aura.music.ui.theme.AuraColorTokens.TierRed),Destination("lyrics",Icons.Rounded.Lyrics,com.aura.music.ui.theme.AuraColorTokens.TierPurple)),
  R.string.pref_personal to listOf(Destination("appearance",Icons.Rounded.Palette,com.aura.music.ui.theme.AuraColorTokens.TierIndigo),Destination("language",Icons.Rounded.Language,com.aura.music.ui.theme.AuraColorTokens.TierBlue)),
  R.string.pref_library to listOf(Destination("storage",Icons.Rounded.Folder,com.aura.music.ui.theme.AuraColorTokens.TierAmber),Destination("plugins",Icons.Rounded.Extension,com.aura.music.ui.theme.AuraColorTokens.TierGreen),Destination("ai",Icons.Rounded.Psychology,com.aura.music.ui.theme.AuraColorTokens.TierViolet),Destination("comments",Icons.Rounded.Forum,com.aura.music.ui.theme.AuraColorTokens.TierTeal)),
  R.string.pref_information to listOf(Destination("about",Icons.Rounded.Info,com.aura.music.ui.theme.AuraColorTokens.TierSlate),Destination("diagnostics",Icons.Rounded.BugReport,com.aura.music.ui.theme.AuraColorTokens.TierGraphite))
)

@Composable internal fun SettingsDirectory(labels:Map<String,String>,keywords:Map<String,List<String>>,values:Map<String,String>,query:String,
  changeQuery:(String)->Unit,selected:String?,open:(String,String,String)->Unit) {
  val s=LocalAuraStrings.current
  val term=query.trim()
  Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
    TextField(value=query,onValueChange={changeQuery(it.take(120))},singleLine=true,placeholder={Text(s.searchTitle)},
      leadingIcon={Icon(Icons.Rounded.Search,null)},trailingIcon=if(query.isEmpty()) null else {{IconButton({changeQuery("")}){Icon(Icons.Rounded.Close,stringResource(R.string.pref_clear_search))}}},
      shape=RoundedCornerShape(16.dp),colors=TextFieldDefaults.colors(focusedIndicatorColor=com.aura.music.ui.theme.AuraColorTokens.Transparent,unfocusedIndicatorColor=com.aura.music.ui.theme.AuraColorTokens.Transparent),modifier=Modifier.fillMaxWidth())
    var found=false
    for((title,destinations) in sections) {
      val hits=destinations.flatMap { dest ->
        val label=labels[dest.id] ?: return@flatMap emptyList()
        val names=if(term.isEmpty()) listOf(label) else (listOf(label)+keywords[dest.id].orEmpty()).distinct().filter { it.contains(term,true) }
        names.map { Triple(dest,label,it) }
      }
      if(hits.isEmpty()) continue
      found=true
      Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        SettingsCaption(stringResource(title))
        SettingsGroup {
          hits.forEachIndexed { i,(dest,label,hit) ->
            if(i>0) HorizontalDivider(Modifier.padding(start=60.dp),thickness=.5.dp,color=MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().background(if(dest.id==selected) MaterialTheme.colorScheme.primary.copy(alpha=.09f) else com.aura.music.ui.theme.AuraColorTokens.Transparent)
              .clickable { open(dest.id,hit,label) }.heightIn(min=64.dp).padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
              Box(Modifier.size(32.dp).background(dest.tint,RoundedCornerShape(9.dp)),contentAlignment=Alignment.Center){Icon(dest.icon,null,Modifier.size(21.dp),tint=com.aura.music.ui.theme.AuraColorTokens.PlayerInk)}
              Column(Modifier.weight(1f).padding(horizontal=12.dp)) {
                Text(hit,fontSize=16.sp); if(hit!=label) Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
              }
              values[dest.id]?.takeIf { it.isNotBlank() && term.isEmpty() }?.let { Text(it,Modifier.widthIn(max=92.dp),fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant) }
              Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight,null,Modifier.size(19.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }
    if(!found) Text(stringResource(R.string.pref_no_results),Modifier.padding(12.dp),color=MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable internal fun SettingsCaption(text:String) = Text(text,Modifier.padding(start=12.dp),color=MaterialTheme.colorScheme.onSurfaceVariant,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
@Composable internal fun SettingsGroup(content:@Composable ColumnScope.()->Unit) {
  Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceContainer){ Column(content=content) }
}
@Composable internal fun SettingsChoice(title:String,selected:Boolean,onClick:()->Unit,modifier:Modifier=Modifier) {
  Row(modifier.fillMaxWidth().clickable(onClick=onClick).heightIn(min=48.dp).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
    Text(title,Modifier.weight(1f));if(selected) Icon(Icons.Rounded.Check,null,tint=MaterialTheme.colorScheme.primary)
  }
}
