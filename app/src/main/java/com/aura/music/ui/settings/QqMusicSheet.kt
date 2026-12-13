package com.aura.music.ui.settings

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aura.liquidglass.LiquidGlassPillButton
import com.aura.liquidglass.LiquidGlassStyle
import com.aura.liquidglass.gelPress
import com.aura.liquidglass.liquidGlass
import com.aura.music.qq.QqAudioQuality
import com.aura.music.qq.QqPlaylistSummary
import com.aura.music.qq.QqQrChallenge
import com.aura.music.qq.QqQrPollStatus
import com.aura.music.qq.QqSessionState
import com.aura.music.ui.components.TrackArtworkBox
import com.aura.music.ui.i18n.LocalAuraStrings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QqMusicSheet(
  session: QqSessionState,
  qrChallenge: QqQrChallenge?,
  qrPollStatus: QqQrPollStatus,
  playlists: List<QqPlaylistSummary>,
  isLoadingPlaylists: Boolean,
  isDarkTheme: Boolean,
  onStartQrLogin: () -> Unit,
  onSelectQuality: (QqAudioQuality) -> Unit,
  onImportManualCookie: (String) -> Unit,
  onRefreshPlaylists: () -> Unit,
  onImportPlaylist: (QqPlaylistSummary, playNow: Boolean) -> Unit,
  onLogout: () -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val sheetBg = if (isDarkTheme) Color(0xFF121520) else Color(0xFFF6F8FC)
  val cardTint = if (isDarkTheme) Color(0xB81E2332) else Color(0xE8FFFFFF)
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  val subFg = fg.copy(alpha = 0.65f)
  val accent = MaterialTheme.colorScheme.primary

  var showManualCookie by remember { mutableStateOf(false) }
  var showWebLoginDialog by remember { mutableStateOf(false) }
  var cookieInput by remember { mutableStateOf("") }

  LaunchedEffect(session.isLoggedIn) {
    if (session.isLoggedIn && playlists.isEmpty()) {
      onRefreshPlaylists()
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = sheetBg,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (session.isLoggedIn && session.avatarUrl.isNotBlank()) {
          TrackArtworkBox(
            coverPath = session.avatarUrl,
            modifier = Modifier.size(38.dp).clip(CircleShape),
          )
        } else {
          Icon(
            imageVector = if (session.isLoggedIn) Icons.Rounded.CloudDone else Icons.Rounded.QrCode2,
            contentDescription = null,
            tint = if (session.isLoggedIn) Color(0xFF10B981) else accent,
            modifier = Modifier.size(26.dp),
          )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(s.qqPluginTitle, color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
          Text(
            text =
              if (session.isLoggedIn) "${session.nickname.ifBlank { "QQ ${session.uin}" }} (UIN ${session.uin})"
              else s.qqDisconnectedSub,
            color = if (session.isLoggedIn) Color(0xFF10B981) else subFg,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Quality Selection (Halcyon style)
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .liquidGlass(style = LiquidGlassStyle(cornerRadius = 18.dp, tintColor = cardTint, isDarkBehind = isDarkTheme))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(s.qqQualityTitle, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          QqAudioQuality.entries.forEach { q ->
            val selected = session.preferredQuality == q
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (selected) accent.copy(alpha = 0.24f) else fg.copy(alpha = 0.08f))
                  .gelPress { onSelectQuality(q) }
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("qq_quality_${q.name}"),
            ) {
              Text(
                text = q.localizedLabel(s),
                color = if (selected) accent else fg,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              )
            }
          }
        }
      }

      // QR Login + Built-in WebView Fallback + Cookie Card
      if (!session.isLoggedIn) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .liquidGlass(style = LiquidGlassStyle(cornerRadius = 20.dp, tintColor = cardTint, isDarkBehind = isDarkTheme))
              .padding(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (qrChallenge != null) {
            val bitmap = remember(qrChallenge.qrImageBytes) {
              runCatching {
                BitmapFactory.decodeByteArray(qrChallenge.qrImageBytes, 0, qrChallenge.qrImageBytes.size)?.asImageBitmap()
              }.getOrNull()
            }
            if (bitmap != null) {
              Box(
                modifier =
                  Modifier
                    .size(180.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Image(
                  bitmap = bitmap,
                  contentDescription = "QQ QR Code",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.size(160.dp),
                )
              }
            }

            val pollLabel =
              when (qrPollStatus) {
                QqQrPollStatus.WAITING_SCAN -> s.qqQrWaiting
                QqQrPollStatus.SCANNED_CONFIRMING -> s.qqQrScannedConfirm
                QqQrPollStatus.EXPIRED -> s.qqQrExpired
                QqQrPollStatus.SUCCESS -> s.qqQrSuccess
                else -> s.qqQrScanHint
              }
            Text(
              text = pollLabel,
              color = if (qrPollStatus == QqQrPollStatus.EXPIRED) Color(0xFFEF4444) else accent,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
            )
            Text(s.qqQrScanHint, color = subFg, fontSize = 11.sp)
          }

          LiquidGlassPillButton(
            text = if (qrChallenge == null) s.qqQrLoginBtn else s.qqRefreshQrBtn,
            icon = if (qrChallenge == null) Icons.Rounded.QrCode2 else Icons.Rounded.Refresh,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.fillMaxWidth().testTag("qq_generate_qr_btn"),
            onClick = onStartQrLogin,
          )

          LiquidGlassPillButton(
            text = s.qqWebLoginBtn,
            icon = Icons.Rounded.Language,
            isDarkTheme = isDarkTheme,
            highlighted = false,
            modifier = Modifier.fillMaxWidth().testTag("qq_webview_login_btn"),
            onClick = { showWebLoginDialog = true },
          )

          Text(
            text = s.qqManualCookieTitle,
            color = subFg,
            fontSize = 12.sp,
            modifier = Modifier.gelPress { showManualCookie = !showManualCookie }.padding(vertical = 4.dp),
          )

          AnimatedVisibility(visible = showManualCookie) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(s.qqManualCookieHint, color = subFg, fontSize = 11.sp)
              OutlinedTextField(
                value = cookieInput,
                onValueChange = { cookieInput = it },
                label = { Text("Cookie (uin=...; qm_keyst=...)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("qq_manual_cookie_input"),
              )
              LiquidGlassPillButton(
                text = s.qqImportCookieBtn,
                icon = Icons.Rounded.CheckCircle,
                isDarkTheme = isDarkTheme,
                highlighted = cookieInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("qq_import_cookie_btn"),
                onClick = {
                  if (cookieInput.isNotBlank()) onImportManualCookie(cookieInput)
                },
              )
            }
          }
        }
      } else {
        // Logged in: Sync QQ Playlists & Sign Out
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LiquidGlassPillButton(
            text = s.qqMyPlaylistsBtn,
            icon = Icons.Rounded.Sync,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            modifier = Modifier.weight(1f).testTag("qq_sync_playlists_btn"),
            onClick = onRefreshPlaylists,
          )
          LiquidGlassPillButton(
            text = s.qqLogoutBtn,
            icon = Icons.Rounded.Logout,
            isDarkTheme = isDarkTheme,
            modifier = Modifier.testTag("qq_logout_btn"),
            onClick = onLogout,
          )
        }

        if (isLoadingPlaylists) {
          Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = accent)
          }
        } else if (playlists.isNotEmpty()) {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(playlists, key = { it.disstid }) { pl ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .liquidGlass(style = LiquidGlassStyle(cornerRadius = 16.dp, tintColor = cardTint, isDarkBehind = isDarkTheme))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TrackArtworkBox(
                  coverPath = pl.coverUrl,
                  modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(pl.title, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(s.playlistTracksCount(pl.songCount), color = subFg, fontSize = 11.sp)
                }
                LiquidGlassPillButton(
                  text = s.qqImportPlaylistBtn,
                  icon = Icons.Rounded.Download,
                  isDarkTheme = isDarkTheme,
                  onClick = { onImportPlaylist(pl, false) },
                )
                Spacer(Modifier.width(6.dp))
                LiquidGlassPillButton(
                  text = "",
                  icon = Icons.Rounded.PlayArrow,
                  isDarkTheme = isDarkTheme,
                  highlighted = true,
                  onClick = {
                    onImportPlaylist(pl, true)
                    onDismiss()
                  },
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(10.dp))
    }
  }

  if (showWebLoginDialog) {
    QqWebLoginDialog(
      isDarkTheme = isDarkTheme,
      onCapturedCookies = { rawCookie ->
        onImportManualCookie(rawCookie)
        showWebLoginDialog = false
      },
      onDismiss = { showWebLoginDialog = false },
    )
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun QqWebLoginDialog(
  isDarkTheme: Boolean,
  onCapturedCookies: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val s = LocalAuraStrings.current
  val bg = if (isDarkTheme) Color(0xFF0E111A) else Color(0xFFF6F8FC)
  val fg = if (isDarkTheme) Color.White else Color(0xFF10131C)
  var capturedAlready by remember { mutableStateOf(false) }

  fun extractCombinedCookies(): String? {
    val cm = CookieManager.getInstance()
    cm.flush()
    val c1 = cm.getCookie("https://y.qq.com").orEmpty()
    val c2 = cm.getCookie("https://u.y.qq.com").orEmpty()
    val c3 = cm.getCookie("https://c.y.qq.com").orEmpty()
    val merged = linkedMapOf<String, String>()
    listOf(c1, c2, c3).forEach { str ->
      str.split(";").forEach { part ->
        val idx = part.indexOf('=')
        if (idx > 0) {
          val k = part.substring(0, idx).trim()
          val v = part.substring(idx + 1).trim()
          if (k.isNotEmpty() && v.isNotEmpty()) merged[k] = v
        }
      }
    }
    val hasUin = !merged["uin"].isNullOrBlank() || !merged["p_uin"].isNullOrBlank() || !merged["wxuin"].isNullOrBlank()
    val hasKey = !merged["qm_keyst"].isNullOrBlank() || !merged["qqmusic_key"].isNullOrBlank() || !merged["musickey"].isNullOrBlank()
    return if (hasUin && hasKey) {
      merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
    } else {
      null
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      color = bg,
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = s.cancel, tint = fg)
          }
          Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(s.qqWebLoginTitle, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.qqWebLoginHint, color = fg.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          LiquidGlassPillButton(
            text = s.qqWebLoginConfirmBtn,
            icon = Icons.Rounded.CheckCircle,
            isDarkTheme = isDarkTheme,
            highlighted = true,
            onClick = {
              val cookie = extractCombinedCookies()
              if (cookie != null) {
                capturedAlready = true
                onCapturedCookies(cookie)
              }
            },
          )
        }

        AndroidView(
          factory = { ctx ->
            WebView(ctx).apply {
              val cm = CookieManager.getInstance()
              cm.setAcceptCookie(true)
              cm.setAcceptThirdPartyCookies(this, true)
              settings.javaScriptEnabled = true
              settings.domStorageEnabled = true
              settings.useWideViewPort = true
              settings.loadWithOverviewMode = true
              settings.userAgentString =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
              webChromeClient = WebChromeClient()
              webViewClient =
                object : WebViewClient() {
                  override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return false
                  }

                  override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!capturedAlready) {
                      val captured = extractCombinedCookies()
                      if (captured != null) {
                        capturedAlready = true
                        onCapturedCookies(captured)
                      }
                    }
                  }
                }
              loadUrl("https://y.qq.com/portal/profile.html")
            }
          },
          modifier = Modifier.weight(1f).fillMaxWidth(),
        )
      }
    }
  }
}
