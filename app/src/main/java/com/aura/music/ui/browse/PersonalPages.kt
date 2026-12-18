package com.aura.music.ui.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.aura.liquidglass.*
import com.aura.music.data.*
import com.aura.music.ui.components.LargeTitleScaffold
import com.aura.music.ui.i18n.LocalAuraStrings
import com.kyant.backdrop.catalog.components.LiquidButton

@Composable private fun copy(zh:String,en:String,ja:String)=when(LocalAuraStrings.current.lang.name){"EN"->en;"JA"->ja;else->zh}
@Composable private fun GlassAction(label:String,click:()->Unit,content:@Composable ()->Unit={ Text(label) }) {
  val backdrop=LocalLiquidBackdrop.current
  if(backdrop!=null && !LocalGlassStyle.current.reduced && android.os.Build.VERSION.SDK_INT>=33) LiquidButton(click,backdrop,Modifier.heightIn(min=48.dp)){content()}
  else FilledTonalButton(onClick=click){content()}
}
@Composable private fun Entry(title:String,sub:String,click:()->Unit){
  Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceContainer){
    Column(Modifier.fillMaxWidth().clickable(onClick=click).padding(18.dp)) { Text(title,style=MaterialTheme.typography.titleMedium); Text(sub,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant) }
  }
}
@Composable fun AccountPage(qqName:String,openQq:()->Unit,plugins:()->Unit){
  val handler=LocalUriHandler.current; val ctx=LocalContext.current; val s=LocalAuraStrings.current
  val title=copy("音乐账号","Music accounts","音楽アカウント"); var failed by remember { mutableStateOf(false) }
  LargeTitleScaffold(title,rememberLazyListState(),contentPadding=PaddingValues(18.dp,16.dp,18.dp,180.dp)){
    item { Text(title,style=MaterialTheme.typography.displaySmall) }
    items(CloudService.entries.toList()){ p -> Entry(p.label,if(p==CloudService.QQ) qqName.ifBlank { copy("登录与管理","Sign in and manage","ログインと管理") } else copy("前往官方服务 · 不向 Aura 共享登录状态","Open official service · session not shared with Aura","公式サービスで管理 · Aura とは未連携")) {
      if(p==CloudService.QQ) openQq() else failed=runCatching {
        val app=when(p){ CloudService.NETEASE->"com.netease.cloudmusic"; CloudService.KUGOU->"com.kugou.android.lite"; CloudService.APPLE->"com.apple.android.music"; else->null }
        val intent=app?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
        if(intent!=null) ctx.startActivity(intent) else handler.openUri(p.official)
      }.isFailure
    } }
    if(failed) item { Text(copy("未找到可打开此链接的应用","No app can open this link","リンクを開けません")) }
    item { TextButton(plugins){Text(s.pluginMgrTitle)} }
  }
}
@Composable fun PersonalPage(state:LazyListState,qqName:String,lists:List<PlaylistEntity>,log:List<String>,tracks:List<TrackEntity>,settings:()->Unit,accounts:()->Unit,create:()->Unit,openList:(String)->Unit,importQq:(String,String)->Unit){
  val s=LocalAuraStrings.current; val ctx=LocalContext.current; val handler=LocalUriHandler.current
  val store=remember(ctx){ctx.getSharedPreferences("cloud_playlist_links",0)}
  var saved by remember { mutableStateOf(store.getStringSet("links",emptySet()).orEmpty().toSortedSet().toList()) }; var dialog by rememberSaveable { mutableStateOf(false) }; var input by rememberSaveable {mutableStateOf("")}; var err by remember {mutableStateOf(false)}
  val report=remember(log,tracks){val counts=log.groupingBy{it}.eachCount(); tracks.filter { it.id in counts }.maxByOrNull { counts[it.id]?:0 } }
  LargeTitleScaffold(s.navMe,state,contentPadding=PaddingValues(18.dp,16.dp,18.dp,180.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
    item { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Text(s.navMe,style=MaterialTheme.typography.displaySmall); GlassAction(s.settingsTitle,settings){Icon(Icons.Rounded.Settings,s.settingsTitle)} } }
    item { Entry(qqName.ifBlank { copy("我的账号","My accounts","アカウント") },"QQ Music  ·  网易云  ·  酷狗  ·  Apple Music",accounts) }
    item { Spacer(Modifier.height(8.dp));Text(s.catPlaylists,style=MaterialTheme.typography.headlineMedium);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){TextButton(create){Text(s.playlistCreateManualBtn)};TextButton({dialog=true}){Text(copy("从链接添加","Add from link","リンクから追加"))}} }
    items(lists,key={"list:${it.id}"}) { p -> Entry(p.name,s.catPlaylists){openList(p.id)} }
    items(saved,key={"url:$it"}) { url -> val link=CloudPlaylistLink.parse(url);if(link!=null) Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.weight(1f)){Entry(link.service.label,url){err=runCatching{handler.openUri(url)}.isFailure}};TextButton({saved=saved-url;store.edit().putStringSet("links",saved.toSet()).apply()}){Text(copy("移除","Remove","削除"))}} }
    if(err) item {Text(copy("无法打开链接","Unable to open link","リンクを開けません"))}
    item { Spacer(Modifier.height(8.dp));Text(copy("听歌报告","Listening report","再生レポート"),style=MaterialTheme.typography.headlineMedium);Surface(color=MaterialTheme.colorScheme.secondaryContainer,shape=RoundedCornerShape(24.dp)){Column(Modifier.fillMaxWidth().padding(20.dp)){Text(copy("最近的播放记录（最多 200 次）","Recent plays (up to 200)","最近の再生履歴（最大200件）"));Text("${log.size}",style=MaterialTheme.typography.displayMedium);Text(copy("不同曲目","Distinct tracks","曲数")+" · ${log.distinct().size}"); report?.let{ Text(copy("常听","Most played","よく聴く曲")+" · ${it.title}") }}} }
  }
  if(dialog){ val link=remember(input){CloudPlaylistLink.parse(input)};val action=if(link?.service==CloudService.QQ) copy("导入曲目","Import tracks","曲を取り込む") else copy("保存官方链接","Save official link","公式リンクを保存")
    AlertDialog(onDismissRequest={dialog=false},title={Text(copy("在线歌单","Online playlist","オンラインプレイリスト"))},text={Column{OutlinedTextField(input,{input=it.take(2048)},singleLine=true,label={Text("HTTPS URL")});Text(copy("粘贴官方歌单完整链接。QQ 可导入曲目；其他平台保存入口，在官方服务播放。","Paste a full playlist URL. QQ imports tracks; other links open in the official service.","公式URLを貼り付け。QQ は曲を取り込み、他は公式サービスで開きます。"));if(input.isNotBlank()&&link==null)Text(copy("无法识别此歌单链接","Unrecognized playlist URL","未対応のリンクです"))}},confirmButton={TextButton(enabled=link!=null,onClick={if(link!=null){if(link.qqId!=null)importQq(link.qqId,"QQ Music · ${link.qqId}") else {saved=(saved+link.url).distinct();store.edit().putStringSet("links",saved.toSet()).apply()};input="";dialog=false}}){Text(action)}},dismissButton={TextButton({dialog=false}){Text(s.cancel)}})
  }
}
