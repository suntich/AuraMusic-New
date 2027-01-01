package com.aura.music.ui.browse

import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.aura.music.data.CloudService
import com.aura.music.ui.i18n.LocalAuraStrings
import java.net.URI

internal fun CloudService.allowsWebsite(raw: String): Boolean {
  val uri = runCatching { URI(raw) }.getOrNull() ?: return false
  if (uri.scheme != "https" || uri.rawUserInfo != null || uri.port !in listOf(-1,443)) return false
  val hosts = when(this) {
    CloudService.NETEASE -> setOf("music.163.com", "interface.music.163.com", "reg.163.com", "dl.reg.163.com")
    CloudService.KUGOU -> setOf("www.kugou.com", "m.kugou.com", "passport.kugou.com")
    CloudService.APPLE -> setOf("music.apple.com", "account.apple.com", "idmsa.apple.com", "appleid.apple.com")
    CloudService.QQ -> emptySet()
  }
  return uri.host?.lowercase() in hosts
}

/** Website-owned sign-in and media. No JS bridge, cookie extraction or native account impersonation. */
@Composable internal fun ProviderWebsite(service:CloudService, initial:String, close:()->Unit) {
  val s=LocalAuraStrings.current
  val ctx=androidx.compose.ui.platform.LocalContext.current
  var browser by remember { mutableStateOf<WebView?>(null) }
  var host by remember { mutableStateOf(URI(initial).host) }
  var failed by remember { mutableStateOf(false) }
  BackHandler { val view=browser; if(view!=null && view.canGoBack()) view.goBack() else close() }
  Column(Modifier.fillMaxSize().systemBarsPadding()) {
    Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
      Column(Modifier.weight(1f)){Text(service.label);Text(host,style=MaterialTheme.typography.labelSmall)}
      TextButton({ val url=browser?.url?.takeIf(service::allowsWebsite) ?: service.official
        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url))) }.onFailure {failed=true}
      }) {Text(copy("官方浏览器登录","Open in browser","ブラウザでログイン"))}
      TextButton(close){Text(s.close)}
    }
    if(failed) Text(copy("网页加载失败或此操作不支持内嵌浏览。","Page unavailable or action not supported in embedded browsing.","ページを開けないか、埋め込み非対応の操作です。"),Modifier.padding(12.dp))
    AndroidView(modifier=Modifier.fillMaxSize(), factory={ctx -> WebView(ctx).apply {
      settings.javaScriptEnabled=true; settings.domStorageEnabled=true
      settings.allowFileAccess=false; settings.allowContentAccess=false
      settings.mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
      webViewClient=object:WebViewClient(){
        override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean {
          if(!request.isForMainFrame) return request.url.scheme!="https"
          val blocked=!service.allowsWebsite(request.url.toString()); failed=blocked; return blocked
        }
        override fun onPageStarted(view:WebView,url:String,icon:android.graphics.Bitmap?){host=android.net.Uri.parse(url).host.orEmpty(); failed=false}
        override fun onReceivedError(view:WebView,request:WebResourceRequest,error:android.webkit.WebResourceError){if(request.isForMainFrame) failed=true}
      }
      browser=this; if(service.allowsWebsite(initial)) loadUrl(initial) else failed=true
    } },onRelease={view->view.stopLoading();view.webViewClient=WebViewClient();view.destroy();browser=null})
  }
}
