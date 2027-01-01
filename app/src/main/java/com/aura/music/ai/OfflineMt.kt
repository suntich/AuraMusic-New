package com.aura.music.ai

import android.content.Context
import android.net.Uri
import android.webkit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** Firefox Translations bilingual Marian models; only verified local resources reach the renderer. */
internal class OfflineMt(private val context: Context) {
  private val catalog by lazy { JSONObject(context.assets.open("mt/catalog.json").bufferedReader().use { it.readText() }) }
  private val dir get() = File(context.filesDir,"translation-pairs").apply { mkdirs() }
  private val client = OkHttpClient()
  private val lock = Mutex()
  private val labels = mapOf("en" to "English", "zh" to "中文", "ja" to "日本語", "ko" to "한국어")
  private fun files(pair:String) = catalog.getJSONArray(pair).let { a -> List(a.length()){a.getJSONObject(it)} }
  private fun file(f:JSONObject) = File(dir,f.getString("name"))
  private fun ready(f:JSONObject) = file(f).length()==f.getLong("bytes")
  fun statuses() = catalog.keys().asSequence().sorted().map { p ->
    val parts=files(p); val size=parts.sumOf { it.getLong("bytes") } / 1048576
    OfflinePackStatus(p,"${labels[p.take(2)]} → ${labels[p.takeLast(2)]} · $size MiB", parts.all(::ready))
  }.toList()
  private fun install(tmp:File,f:JSONObject) {
    require(tmp.length()==f.getLong("bytes")) { "Incomplete model component" }
    val digest=MessageDigest.getInstance("SHA-256")
    tmp.inputStream().buffered().use { input -> val buf=ByteArray(65536); while(true){ val n=input.read(buf); if(n<0)break; digest.update(buf,0,n) } }
    if(digest.digest().joinToString(""){"%02x".format(it)}!=f.getString("sha")){tmp.delete();error("Model checksum mismatch")}
    android.system.Os.rename(tmp.path,file(f).path)
  }
  suspend fun download(pair:String) = lock.withLock {
    for (f in files(pair).filterNot(::ready)) {
      val name=f.getString("name"); val tmp=File(dir,"$name.part"); val length=f.getLong("bytes")
      if(tmp.length()>length) tmp.delete()
      if(tmp.length()<length){
        val start=tmp.length();val req=Request.Builder().url("https://media.githubusercontent.com/media/mozilla/firefox-translations-models/e7957fc407441a5e3e35bbcbf9d60d9b35764618/models/base/$pair/$name")
        if(start>0) req.header("Range","bytes=$start-")
        client.newCall(req.build()).execute().use { r ->
          check(r.isSuccessful){"HTTP ${r.code}"}; val append=r.code==206
          require(!append || r.header("Content-Range")?.startsWith("bytes $start-")==true)
          java.io.FileOutputStream(tmp,append).use { out -> r.body!!.byteStream().use { it.copyTo(out) } }
        }
      }
      install(tmp,f)
    }
  }
  suspend fun import(uri:Uri) = lock.withLock {
    val tmp=File.createTempFile("import", ".tmp",dir)
    try {
      context.contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
      val f=catalog.keys().asSequence().flatMap { files(it).asSequence() }.firstOrNull { it.getLong("bytes")==tmp.length() } ?: error("Unknown model component")
      install(tmp,f)
    } finally {tmp.delete()}
  }
  suspend fun delete(pair:String) = lock.withLock { files(pair).forEach { file(it).delete();File(dir,"${file(it).name}.part").delete() } }
  suspend fun translate(source:String,target:String,lines:List<String>):List<String> {
    if(source==target)return lines
    val pairs=if(source=="en" || target=="en") listOf(source+target) else listOf(source+"en","en"+target)
    val packs=JSONObject(); val allowed=mutableMapOf<String,File>()
    for(pair in pairs){val parts=files(pair);check(parts.all(::ready)){"请先下载 ${labels[pair.take(2)]} → ${labels[pair.takeLast(2)]} 翻译包"};packs.put(pair,JSONArray(parts.map { file(it).name }));parts.forEach { allowed[file(it).name]=file(it) } }
    return withContext(Dispatchers.Main) {
      val result=CompletableDeferred<String>(); val view=WebView(context); val host="translation.invalid"
      try {
        view.settings.apply { javaScriptEnabled=true;allowFileAccess=false;allowContentAccess=false }
        view.addJavascriptInterface(object { @JavascriptInterface fun done(data:String,error:String){ if(error.isEmpty())result.complete(data) else result.completeExceptionally(IllegalStateException(error)) } },"Aura")
        view.webViewClient=object:WebViewClient(){
          override fun shouldInterceptRequest(v:WebView,r:WebResourceRequest):WebResourceResponse {
            val n=r.url.lastPathSegment.orEmpty()
            if(r.url.host==host) {
              allowed[n]?.let { return WebResourceResponse("application/octet-stream",null,GZIPInputStream(it.inputStream())) }
              val type=mapOf("index.html" to "text/html","translator-worker.js" to "text/javascript","bergamot-translator-worker.js" to "text/javascript","bergamot-translator-worker.wasm" to "application/wasm")[n]
              if(type!=null)return WebResourceResponse(type,null,context.assets.open("mt/$n"))
            };return WebResourceResponse("text/plain","UTF-8",404,"Not Found",emptyMap(),null)
          }
          override fun onPageFinished(v:WebView,url:String){ v.evaluateJavascript("translate($packs,${JSONArray(lines)})",null) }
        }
        view.loadUrl("https://$host/index.html");val array=JSONArray(withTimeout(180000){result.await()});List(array.length()){array.getString(it)}
      } finally {view.removeJavascriptInterface("Aura");view.destroy()}
    }
  }
}
