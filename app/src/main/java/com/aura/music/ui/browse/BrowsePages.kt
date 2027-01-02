package com.aura.music.ui.browse

import com.aura.music.qq.QqSearchType
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import coil.imageLoader
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.music.data.*
import com.aura.music.ui.components.*
import com.aura.music.ui.i18n.LocalAuraStrings
import com.aura.liquidglass.*

@Composable private fun Heading(title: String) { Text(title, style = MaterialTheme.typography.displaySmall) }

@Composable private fun TrackLine(track: TrackEntity, onPlay: () -> Unit, query: String = "") {
  Row(Modifier.fillMaxWidth().clickable(onClick = onPlay).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
    TrackArtworkBox(track.coverPath, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)), targetSizePx = 160)
    Column(Modifier.padding(start = 12.dp)) {
      Text(marked(track.title, query), maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(marked(track.artist, query), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}
private fun marked(text: String, query: String) = buildAnnotatedString {
  append(text); val i = text.indexOf(query, ignoreCase = true)
  if (query.isNotBlank() && i >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), i, i + query.length)
}
private val pagePadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 210.dp)

@Composable fun BrowseHome(tracks: List<TrackEntity>, playLog:List<String>, playlists: List<PlaylistEntity>, nowTitle: String?, cover: String?, dark: Boolean,
  state: LazyListState, openPlayer: () -> Unit, playerStart: (List<TrackEntity>, Int) -> Unit, local: () -> Unit,
  me: () -> Unit, showCategory:(String)->Unit, detail: (String, String) -> Unit, features:Map<String,com.aura.automix.TrackAudioFeatures> = emptyMap()) {
  val s = LocalAuraStrings.current
  val day=java.util.concurrent.TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis())
  val mixes by produceState<DailyMix?>(null,tracks,playLog,features,day){
    value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){dailyMix(tracks,playLog,features,day)}
  }
  val artists = remember(tracks,playLog) {
    val byId=tracks.associateBy { it.id }; val heard=playLog.mapNotNull(byId::get)
    heard.flatMap { t -> t.artistNames().map { it to t } }.groupBy { it.first }.values.sortedByDescending { it.size }.take(16).map { it.first() }
  }
  LargeTitleScaffold(s.navHome, state, Modifier.fillMaxSize(), pagePadding, Arrangement.spacedBy(28.dp)) {
    item { Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Heading(s.navHome) }; GlassCircleButton(Icons.Rounded.MoreHoriz,s.navMe,dark,me) } }
    item { SectionHeader(s.resumeMusic, { if (nowTitle != null) openPlayer() else local() }); AlbumCard(nowTitle ?: s.localTab, "", {
      if (nowTitle != null) openPlayer() else local()
    }, Modifier.fillMaxWidth()) { TrackArtworkBox(cover, Modifier.fillMaxSize()) } }
    mixes?.takeIf { it.rediscover.isNotEmpty() }?.let { mix -> item(key="local_daily_mix") {
      Text(androidx.compose.ui.res.stringResource(com.example.R.string.daily_mix_title),style=MaterialTheme.typography.headlineSmall)
      val cards=listOf(com.example.R.string.daily_mix_frequent to mix.frequent,com.example.R.string.daily_mix_rediscover to mix.rediscover,com.example.R.string.daily_mix_similar to mix.similar).filter{it.second.isNotEmpty()}
      LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)) {items(cards,key={it.first}){(label,queue)->
        AlbumCard(androidx.compose.ui.res.stringResource(label),queue.first().artist,{playerStart(queue,0)},Modifier.width(160.dp)){TrackArtworkBox(queue.first().coverPath,Modifier.fillMaxSize())}
      }}
    } }
    item { SectionHeader(s.recentAdded,{showCategory("ALL")}); LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      itemsIndexed(tracks.take(20), key = { _, t -> t.id }, contentType = { _, _ -> "recent" }) { i,t -> AlbumCard(t.title,t.artist,{ playerStart(tracks,i) },Modifier.width(160.dp)) { TrackArtworkBox(t.coverPath, Modifier.fillMaxSize()) } }
    } }
    item { SectionHeader(s.frequentArtists,{showCategory("ARTISTS")}); LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(artists,key={it.first}) { (name,t) -> ArtistCircle(name,{ detail("artist",name) }, Modifier.width(96.dp)) { TrackArtworkBox(t.coverPath,Modifier.fillMaxSize()) } } } }
    item { SectionHeader(s.catPlaylists,{showCategory("PLAYLISTS")}); LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(playlists,key={it.id}) { p -> AlbumCard(p.name,p.description,{detail("playlist",p.id)},Modifier.width(160.dp)) { TrackArtworkBox(null,Modifier.fillMaxSize()) } } } }
  }
}

@Composable fun CloudPage(qq:com.aura.music.qq.QqMusicManager, logged:Boolean, lists:List<com.aura.music.qq.QqPlaylistSummary>, loadingLists:Boolean,
  sources:()->Unit,refreshLists:()->Unit,importShare:(String)->Unit,importList:(com.aura.music.qq.QqPlaylistSummary,Boolean)->Unit,
  play:(List<com.aura.music.qq.QqTrackItem>,Int)->Unit) {
  val s=LocalAuraStrings.current
  var search by rememberSaveable { mutableStateOf(false) };var q by rememberSaveable { mutableStateOf("") };var type by rememberSaveable { mutableStateOf(QqSearchType.SONG) }
  var share by rememberSaveable { mutableStateOf<String?>(null) };var reload by remember { mutableIntStateOf(0) }
  var hits by remember(q,type) { mutableStateOf(emptyList<com.aura.music.qq.QqSearchHit>()) };var chart by remember { mutableStateOf(emptyList<com.aura.music.qq.QqTrackItem>()) }
  var busy by remember { mutableStateOf(false) };var error by remember { mutableStateOf<String?>(null) };val uri=androidx.compose.ui.platform.LocalUriHandler.current
  val focus=remember { androidx.compose.ui.focus.FocusRequester() };val keyboard=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
  fun close(){search=false;q="";keyboard?.hide()};androidx.activity.compose.BackHandler(search){close()}
  LaunchedEffect(search){if(search)focus.requestFocus()};LaunchedEffect(logged){if(logged)refreshLists()}
  LaunchedEffect(search,q,type,reload){error=null;busy=true;try {
    if(!search)chart=qq.cloudChart() else if(q.isNotBlank()){kotlinx.coroutines.delay(350);hits=qq.searchCatalog(q,type).getOrThrow()}
  }catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){error=e.localizedMessage ?: "QQ Music"}finally{busy=false} }
  LargeTitleScaffold(s.cloudTab,rememberLazyListState(),Modifier.fillMaxSize(),pagePadding){
    item { Heading(if(search) s.navSearch else s.cloudTab) }
    item { Row(verticalAlignment=Alignment.CenterVertically){if(!search) Surface(onClick={search=true},modifier=Modifier.fillMaxWidth(),shape=CircleShape,color=MaterialTheme.colorScheme.surfaceVariant){Text("⌕   搜索歌曲、专辑、艺人",Modifier.padding(16.dp))}
      else {OutlinedTextField(q,{q=it.take(200)},Modifier.weight(1f).focusRequester(focus),singleLine=true,shape=CircleShape,placeholder={Text("搜索 QQ 音乐")},keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Search),keyboardActions=androidx.compose.foundation.text.KeyboardActions(onSearch={keyboard?.hide();reload++}));TextButton({close()}){Text(s.cancel)}} } }
    if(search){item { Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){QqSearchType.entries.forEachIndexed { i,t->FilterChip(type==t,{type=t},label={Text(listOf("单曲","专辑","艺人")[i])})} } }}
    if(busy)item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
    if(error!=null)item { TextButton({reload++}){Text("加载失败 · 点击重试：$error")} }
    if(search){if(!busy && error==null && q.isNotBlank() && hits.isEmpty())item { EmptyState(s.searchNoResult,q) }
      items(hits,key={"hit:${it.mid}"}){h->TextButton({if(h.track!=null)play(listOf(h.track),0) else uri.openUri("https://y.qq.com/n/ryqq/${if(type==QqSearchType.ALBUM) "albumDetail" else "singer"}/${android.net.Uri.encode(h.mid)}")}){Text(listOf(h.title,h.subtitle).filter(String::isNotBlank).joinToString(" · "))}}
    }else{
      item { Row { TextButton(sources){Text(if(logged) s.manageSources else "登录 QQ 音乐")};TextButton({share=""}){Text("通过链接导入歌单")} } }
      if(logged){item {SectionHeader("我的 QQ 歌单",refreshLists)};if(loadingLists)item {CircularProgressIndicator()} else if(lists.isEmpty())item{Text("暂无可显示的歌单")};items(lists,key={"pl:${it.disstid}"}){p->Row(verticalAlignment=Alignment.CenterVertically){Text(p.title,Modifier.weight(1f));TextButton({importList(p,false)}){Text("导入")};TextButton({importList(p,true)}){Text("播放")}}}}
      item {SectionHeader("QQ 音乐 · 热歌榜",{reload++})};itemsIndexed(chart,key={_,t->"chart:${t.songMid}"}){i,t->TextButton({play(chart,i)}){Text("${i+1}   ${t.title} · ${t.artist}")}}
    }
  }
  if(share!=null)AlertDialog(onDismissRequest={share=null},title={Text("导入 QQ 音乐歌单")},text={OutlinedTextField(share.orEmpty(),{share=it.take(2048)},placeholder={Text("粘贴 QQ 音乐分享链接")})},confirmButton={TextButton({importShare(share.orEmpty());share=null},enabled=!share.isNullOrBlank()){Text("导入")}},dismissButton={TextButton({share=null}){Text(s.cancel)}})
}

@Composable fun BrowseSearch(history:List<String>, saveSearch:(String)->Unit, local: List<TrackEntity>, online: List<TrackEntity>, state: LazyListState, dark: Boolean, focus: (Boolean)->Unit,
  play: (List<TrackEntity>,Int)->Unit, detail: (String,String,Boolean)->Unit, remote:List<com.aura.music.qq.QqSearchHit> = emptyList(), searching:Boolean=false,
  searchRemote:(String,QqSearchType)->Unit={_,_->},playRemote:(List<com.aura.music.qq.QqTrackItem>,Int)->Unit={_,_->}) {
  val s = LocalAuraStrings.current
  var cloud by rememberSaveable { mutableStateOf(false) }; var query by rememberSaveable { mutableStateOf("") }
  var category by rememberSaveable { mutableIntStateOf(0) }
  var submitted by rememberSaveable { mutableStateOf("") }
  val all = if (cloud) online else local
  val spellings=rememberPhonetics(all)
  val key=remember(query){foldSearch(query)}
  val matches = remember(key,all,spellings) { if(key.isEmpty()) emptyList() else all.filter { t ->
    fun hit(text:String)=spellings[text]?.matches(key) ?: text.contains(query,true)
    hit(t.title)||hit(t.artist)||hit(t.album)||hit(t.splitArtistsPipe)
  } }
  val albumHits = remember(matches) { matches.distinctBy {it.albumKey} }
  val artistHits = remember(matches) { matches.flatMap { it.artistNames() }.distinct() }
  fun record() { if (query.isNotBlank()) saveSearch(query) }
  DisposableEffect(Unit) { onDispose { focus(false) } }
  LargeTitleScaffold(s.navSearch,state,Modifier.fillMaxSize(),pagePadding) {
    item { Heading(s.navSearch) }; item { OutlinedTextField(query,{query=it.take(200)},singleLine=true,label={Text(s.searchHint)},modifier=Modifier.fillMaxWidth().liquidGlass(LiquidGlassStyle(tintColor=MaterialTheme.colorScheme.surface,isDarkBehind=dark)).onFocusChanged { focus(it.hasFocus) }) }
    item { Row { listOf(s.localTab,s.cloudTab).forEachIndexed { i,label -> FilterChip(cloud==(i==1),{cloud=i==1},label={Text(label)}) } } }
    if(cloud && query.isNotBlank()) {
      item { Row { listOf(s.statTracks,s.catAlbums,s.catArtists).forEachIndexed { i,label -> FilterChip(category==i,{
        category=i;submitted=query;searchRemote(query,QqSearchType.entries[i])
      },label={Text(label)}) } } }
      item { TextButton(onClick={record();submitted=query;searchRemote(query,QqSearchType.entries[category])},enabled=!searching){Text(if(searching) "…" else s.qqSearchOnlineBtn)} }
      if(submitted==query && !searching) items(remote.distinctBy {it.mid},key={"qq:${it.mid}"}) { hit ->
        val uri=androidx.compose.ui.platform.LocalUriHandler.current
        TextButton(onClick={ if(hit.track!=null) playRemote(listOf(hit.track),0) else {
          val path=if(category==1) "albumDetail" else "singer";uri.openUri("https://y.qq.com/n/ryqq/$path/${hit.mid}")
        } }) { Text(listOf(hit.title,hit.subtitle).filter(String::isNotBlank).joinToString(" · ")) }
      }
    }
    if(query.isBlank()) {
      item { listOf(s.statTracks,s.catAlbums,s.catArtists,s.cloudTab).chunked(2).forEachIndexed { row, labels -> Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { labels.forEachIndexed { col,label ->
        val index=row*2+col; ElevatedButton({ category=if(index==3) 0 else index; cloud=index==3 },Modifier.weight(1f)) { Text(label) }
      } } } }; item { Text(s.historyTitle) }; items(history,key={"history:$it"}) { TextButton({query=it}) {Text(it)} }
    } else {
      if((!cloud && matches.isEmpty()) || (cloud && submitted==query && !searching && remote.isEmpty())) item { EmptyState(s.searchNoResult,query) }
      if(!cloud && category==0) { item { Text(s.statTracks) }; itemsIndexed(matches,key={_,t->"song:${t.id}"},contentType={_,_->"song"}) { i,t -> TrackLine(t,{record();play(matches,i)},query) } }
      if(!cloud && category!=2) { item { Text(s.catAlbums) }; items(albumHits,key={"album:${it.albumKey}"}) { t -> TextButton({record();detail("album",t.albumKey,cloud)}) {Text(marked(t.album,query))} } }
      if(!cloud && category!=1) { item { Text(s.catArtists) }; items(artistHits,key={"artist:$it"}) { name -> TextButton({record();detail("artist",name,cloud)}) {Text(marked(name,query))} } }
    }
  }
}

/** Sample a small software bitmap with the application Coil cache. Never decode a full cover for a tint. */
@Composable private fun headerTint(path:String?,dark:Boolean): androidx.compose.ui.graphics.Color {
  val context=androidx.compose.ui.platform.LocalContext.current
  val base=MaterialTheme.colorScheme.background
  val tint by produceState(base,path,dark) {
    value=base
    if(!path.isNullOrBlank()) try {
      val request=coil.request.ImageRequest.Builder(context).data(path).size(48).allowHardware(false).build()
      val result=context.imageLoader.execute(request) as? coil.request.SuccessResult
      val bitmap=(result?.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
      if(bitmap!=null) value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        com.aura.music.ui.theme.artworkTint(AlbumPaletteExtractor.extractFromBitmap(bitmap,dark).primary,dark)
      }
    } catch(cancel:kotlinx.coroutines.CancellationException) { throw cancel } catch(_:Exception) { value=base }
  }
  return tint
}

@Composable fun BrowseDetail(kind:String, title:String, tracks:List<TrackEntity>, dark:Boolean, activeId:String?, playing:Boolean,
  navigate:(String,String)->Unit, play:(List<TrackEntity>,Int)->Unit, rename:(String)->Unit, remove:()->Unit, create:(()->Unit)?) {
  val s=LocalAuraStrings.current; val first=tracks.firstOrNull(); val state=rememberLazyListState()
  var alphabetical by rememberSaveable { mutableStateOf(false) }; var edit by rememberSaveable { mutableStateOf(false) }
  var deleting by rememberSaveable { mutableStateOf(false) }; var draft by rememberSaveable(title) { mutableStateOf(title) }
  val rows=remember(tracks,kind,alphabetical) { when { alphabetical->tracks.sortedBy { it.title.lowercase() };kind=="album"->tracks.sortedBy {it.trackNumber};else->tracks } }
  val tint=headerTint(first?.coverPath,dark); val base=MaterialTheme.colorScheme.background
  val albums=remember(tracks) { tracks.groupBy {it.albumKey}.values }
  LargeTitleScaffold(title,state,Modifier.fillMaxSize(),pagePadding) {
    item { Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tint,base))).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
      val shape=if(kind=="artist") CircleShape else RoundedCornerShape(12.dp)
      TrackArtworkBox(first?.coverPath,Modifier.widthIn(max=300.dp).fillMaxWidth().aspectRatio(1f).shadow(6.dp,shape).clip(shape))
      Heading(title); if(kind!="artist" && first!=null) TextButton({navigate("artist",first.artist)}) {Text(first.artist)}
      Text(listOfNotNull(first?.genre?.takeIf { it.isNotBlank() }, first?.year?.takeIf {it>0}?.toString()).joinToString(" · "))
      Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { PillButton(s.playAlbumBtn,{if(rows.isNotEmpty())play(rows,0)}); PillButton(s.shuffleLabel,{if(rows.isNotEmpty())play(rows.shuffled(),0)}) }
      if(kind=="playlist") { var menu by remember { mutableStateOf(false) }; Box { GlassCircleButton(Icons.Rounded.MoreHoriz,s.moreOptionsTitle,dark) {menu=true}; GlassMenu(menu,{menu=false},dark,listOf(s.editLabel to {edit=true},s.sortLabel to {alphabetical=!alphabetical},s.removeLabel to {deleting=true}) + listOfNotNull(create?.let { s.createPlaylistBtn to it })) } }
    } }
    if(kind=="artist") item { Text(s.statTracks,style=MaterialTheme.typography.headlineMedium) }
    itemsIndexed(rows,key={_,t->t.id},contentType={_,_->"detailSong"}) { i,t ->
      Row(Modifier.fillMaxWidth().heightIn(min=64.dp).clickable {play(rows,i)},verticalAlignment=Alignment.CenterVertically) {
        if(activeId==t.id) AnimatedWaveformBars(playing,0.4f,MaterialTheme.colorScheme.primary) else Text((i+1).toString(),Modifier.width(36.dp))
        Text(t.title,Modifier.weight(1f).padding(horizontal=8.dp),maxLines=2,overflow=TextOverflow.Ellipsis)
        val sec=t.durationMs.coerceAtLeast(0L)/1000; Text("${sec/60}:${(sec%60).toString().padStart(2,'0')}",style=MaterialTheme.typography.bodySmall)
      }
    }
    if(kind=="artist") { item { Text(s.catAlbums,style=MaterialTheme.typography.headlineMedium) }; items(albums.toList(),key={"album:${it.first().albumKey}"}) { group->val album=group.first(); SectionHeader(album.album,{navigate("album",album.albumKey)}) } }
    item { Text(s.playlistTracksCount(tracks.size)) }
  }
  if(edit) GlassDialog({edit=false},confirmButton={TextButton({if(draft.isNotBlank()) {rename(draft);edit=false}}) {Text(s.save)}},title={Text(s.editLabel)},text={OutlinedTextField(draft,{draft=it.take(200)},singleLine=true)})
  if(deleting) ConfirmationDialog(s.removeLabel,title,{deleting=false;remove()},{deleting=false})
}
