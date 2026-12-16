package com.aura.plugin

import android.os.Build
import android.util.Base64 as AndroidBase64
import android.util.Log
import io.github.peacefulprogram.kuickjs.JSContext
import io.github.peacefulprogram.kuickjs.JsValue
import io.github.peacefulprogram.kuickjs.use
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64 as JavaBase64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

@Serializable
data class PluginScriptPart(
  val path: String,
  val code: String,
)

data class PluginRuntimeConfig(
  val pluginId: String = "custom",
  val pluginName: String = "Custom Plugin",
  val scriptParts: List<PluginScriptPart>,
  val i18nCatalogs: Map<String, Map<String, String>> = emptyMap(),
  val defaultLocale: String = "en",
  val preferredLocales: List<String> = listOf("zh-Hans", "zh", "en"),
  val hostAppVersionName: String = "1.1-beta",
  val hostAppVersionCode: Int = 11,
)

data class PluginExecutionOutcome(
  val rawJson: String,
  val logs: List<String> = emptyList(),
)

@Serializable
data class NativeHttpRequest(
  val url: String,
  val method: String = "GET",
  val headers: Map<String, String> = emptyMap(),
  val body: String? = null,
  val bodyBase64: String? = null,
  val contentType: String? = null,
  val followRedirects: Boolean = true,
  val binaryResponse: Boolean = false,
  val connectTimeoutMs: Long = 10_000L,
  val readTimeoutMs: Long = 15_000L,
)

fun interface QuickJsTestExecutor {
  suspend fun execute(
    bundle: PluginRuntimeConfig,
    functionName: String,
    requestJson: String,
    engine: QuickJsHostEngine,
  ): PluginExecutionOutcome
}

/**
 * Sandboxed QuickJS-ng host runtime compatible with Replica0110/Lyrico API v1–v5 plugins.
 * Supports multi-file scripts (`includeDirs` + `entry`), ES module flattening (`scriptType: "module"`),
 * full `Platform.*` APIs (http, crypto/AES-ECB, base64, bytes, compression, xml, cache, i18n, app,
 * runtime, log), Promise await handling, and structured error propagation.
 */
class QuickJsHostEngine(
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build(),
  private val testExecutor: QuickJsTestExecutor? = null,
) {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }
  private val execMutex = Mutex()
  private val pluginCache = ConcurrentHashMap<String, Pair<String, Long>>()

  suspend fun executePluginFunction(
    pluginCode: String,
    functionName: String,
    requestJson: String,
  ): Result<String> =
    executePluginBundle(
      bundle =
        PluginRuntimeConfig(
          scriptParts = listOf(PluginScriptPart("source.js", pluginCode)),
        ),
      functionName = functionName,
      requestJson = requestJson,
    ).map { it.rawJson }

  suspend fun executePluginBundle(
    bundle: PluginRuntimeConfig,
    functionName: String,
    requestJson: String,
  ): Result<PluginExecutionOutcome> =
    execMutex.withLock {
      withContext(Dispatchers.IO) {
        val sessionLogs = ArrayList<String>(32)
        runCatching {
          if (bundle.scriptParts.isEmpty()) {
            error("Plugin contains no JavaScript files")
          }
          if (testExecutor != null) {
            return@runCatching testExecutor.execute(bundle, functionName, requestJson, this@QuickJsHostEngine)
          }
          val jsContext =
            JSContext { ex ->
              val msg = ex.message ?: ex.toString()
              sessionLogs.add("UNHANDLED: $msg")
              runCatching { Log.w("QuickJsHost", "JS unhandled exception: $msg", ex) }
            }
          try {
            val rawOutput =
              jsContext.runInJsThread {
                jsContext.initialize()
                installHostBindings(jsContext, bundle, sessionLogs)

                for (part in bundle.scriptParts) {
                  val normalizedCode = stripEsModuleSyntax(part.code)
                  jsContext.eval(normalizedCode, part.path.ifBlank { "plugin.js" })?.use { }
                }

                val safeRequestJson = requestJson.ifBlank { "{}" }
                val fnLiteral = json.encodeToString(functionName)
                val wrapperScript =
                  """
                  (async function() {
                    var fn = null;
                    if (typeof globalThis[$fnLiteral] === 'function') {
                      fn = globalThis[$fnLiteral];
                    } else if (globalThis.module && globalThis.module.exports) {
                      var exp = globalThis.module.exports;
                      if (typeof exp[$fnLiteral] === 'function') fn = exp[$fnLiteral];
                      else if (exp.default && typeof exp.default[$fnLiteral] === 'function') fn = exp.default[$fnLiteral];
                    }
                    if (typeof fn !== 'function') {
                      return JSON.stringify({ __missing: true });
                    }
                    const reqObj = $safeRequestJson;
                    const res = await Promise.resolve(fn(reqObj));
                    if (res === undefined) return "null";
                    return typeof res === 'string' ? res : JSON.stringify(res);
                  })()
                  """.trimIndent()

                jsContext.eval(wrapperScript, "invoke_$functionName.js")?.use { resultVal ->
                  val resolved =
                    if (resultVal is JsValue.JsPromise) {
                      resultVal.await()
                    } else {
                      resultVal
                    }
                  try {
                    when (resolved) {
                      is JsValue.JsString -> resolved.toString()
                      is JsValue.JsObject -> resolved.toJsonString()
                      else -> resolved?.toString().orEmpty()
                    }
                  } finally {
                    if (resolved !== resultVal) {
                      resolved?.free()
                    }
                  }
                } ?: "null"
              }
            PluginExecutionOutcome(rawJson = rawOutput, logs = sessionLogs.toList())
          } finally {
            jsContext.dispose()
          }
        }.onFailure { err ->
          val logHint = sessionLogs.takeLast(3).joinToString(" | ")
          runCatching {
            Log.w(
              "QuickJsHost",
              "Plugin ${bundle.pluginId}.$functionName failed: ${err.message} logs=[$logHint]",
              err,
            )
          }
        }
      }
    }

  private fun installHostBindings(
    ctx: JSContext,
    bundle: PluginRuntimeConfig,
    sessionLogs: MutableList<String>,
  ) {
    ctx.defineAsyncFunction("__nativeHttpAsync") { args ->
      val reqJson = args.firstOrNull()?.toString() ?: "{}"
      executeOkHttpSync(reqJson)
    }

    ctx.defineFunction("__nativeHttpSync") { args ->
      val reqJson = args.firstOrNull()?.toString() ?: "{}"
      executeOkHttpSync(reqJson)
    }

    ctx.defineFunction("__nativeMd5") { args ->
      hashHex("MD5", args.firstOrNull()?.toString().orEmpty())
    }

    ctx.defineFunction("__nativeSha256") { args ->
      hashHex("SHA-256", args.firstOrNull()?.toString().orEmpty())
    }

    ctx.defineFunction("__nativeAesEcbEncrypt") { args ->
      val text = args.getOrNull(0)?.toString().orEmpty()
      val key = args.getOrNull(1)?.toString().orEmpty()
      val mode = args.getOrNull(2)?.toString() ?: "base64"
      aesEcbEncrypt(text, key, mode)
    }

    ctx.defineFunction("__nativeAesEcbDecrypt") { args ->
      val base64 = args.getOrNull(0)?.toString().orEmpty()
      val key = args.getOrNull(1)?.toString().orEmpty()
      aesEcbDecrypt(base64, key)
    }

    ctx.defineFunction("__nativeBase64Encode") { args ->
      val input = args.firstOrNull()?.toString().orEmpty()
      encodeBase64(input.toByteArray(Charsets.UTF_8))
    }

    ctx.defineFunction("__nativeBase64Decode") { args ->
      val input = args.firstOrNull()?.toString().orEmpty()
      runCatching {
        String(decodeBase64(input), Charsets.UTF_8)
      }.getOrDefault("")
    }

    ctx.defineFunction("__nativeBase64EncodeBytesJson") { args ->
      val bytesJson = args.firstOrNull()?.toString() ?: "[]"
      val bytes = parseByteArrayJson(bytesJson)
      encodeBase64(bytes)
    }

    ctx.defineFunction("__nativeBase64DecodeBytesJson") { args ->
      val input = args.firstOrNull()?.toString().orEmpty()
      val bytes = runCatching { decodeBase64(input) }.getOrElse { ByteArray(0) }
      bytes.joinToString(prefix = "[", postfix = "]", separator = ",") { (it.toInt() and 0xFF).toString() }
    }

    ctx.defineFunction("__nativeBase64UrlEncode") { args ->
      val input = args.firstOrNull()?.toString().orEmpty()
      encodeBase64Url(input.toByteArray(Charsets.UTF_8))
    }

    ctx.defineFunction("__nativeBase64UrlDecode") { args ->
      val input = args.firstOrNull()?.toString().orEmpty()
      runCatching {
        String(decodeBase64Url(input), Charsets.UTF_8)
      }.getOrDefault("")
    }

    ctx.defineFunction("__nativeBase64UrlEncodeBytesJson") { args ->
      val bytesJson = args.firstOrNull()?.toString() ?: "[]"
      encodeBase64Url(parseByteArrayJson(bytesJson))
    }

    ctx.defineFunction("__nativeBase64UrlDecodeBytesJson") { args ->
      val input = args.firstOrNull()?.toString().orEmpty()
      val bytes = runCatching { decodeBase64Url(input) }.getOrElse { ByteArray(0) }
      bytes.joinToString(prefix = "[", postfix = "]", separator = ",") { (it.toInt() and 0xFF).toString() }
    }

    ctx.defineFunction("__nativeInflateBase64ToText") { args ->
      val base64 = args.firstOrNull()?.toString().orEmpty()
      val raw = runCatching { decodeBase64(base64) }.getOrElse { ByteArray(0) }
      inflateBytesToUtf8(raw)
    }

    ctx.defineFunction("__nativeInflateBytesJsonToText") { args ->
      val bytesJson = args.firstOrNull()?.toString() ?: "[]"
      inflateBytesToUtf8(parseByteArrayJson(bytesJson))
    }

    ctx.defineFunction("__nativeUrlEncode") { args ->
      val input = args.firstOrNull()?.toString().orEmpty()
      URLEncoder.encode(input, "UTF-8").replace("+", "%20")
    }

    ctx.defineFunction("__nativeUrlDecode") { args ->
      val input = args.firstOrNull()?.toString().orEmpty()
      runCatching { URLDecoder.decode(input, "UTF-8") }.getOrDefault(input)
    }

    ctx.defineFunction("__nativeCacheGet") { args ->
      val key = args.firstOrNull()?.toString().orEmpty()
      val entry = pluginCache[key] ?: return@defineFunction ""
      if (entry.second > 0L && System.currentTimeMillis() > entry.second) {
        pluginCache.remove(key)
        ""
      } else {
        entry.first
      }
    }

    ctx.defineFunction("__nativeCacheSet") { args ->
      val key = args.getOrNull(0)?.toString().orEmpty()
      val value = args.getOrNull(1)?.toString().orEmpty()
      val ttlMs = args.getOrNull(2)?.toString()?.toDoubleOrNull()?.toLong() ?: 0L
      if (key.isNotBlank()) {
        val expiry = if (ttlMs <= 0L) 0L else System.currentTimeMillis() + ttlMs
        pluginCache[key] = value to expiry
      }
      ""
    }

    ctx.defineFunction("__nativeCacheRemove") { args ->
      val key = args.getOrNull(0)?.toString().orEmpty()
      pluginCache.remove(key)
      ""
    }

    ctx.defineFunction("__nativeCacheClear") { _ ->
      pluginCache.clear()
      ""
    }

    ctx.defineFunction("__nativeLog") { args ->
      val level = args.getOrNull(0)?.toString() ?: "INFO"
      val tag = args.getOrNull(1)?.toString() ?: "PlatformPlugin"
      val msg = args.getOrNull(2)?.toString().orEmpty()
      if (sessionLogs.size < 80) {
        sessionLogs.add("[$level][$tag] $msg")
      }
      runCatching { Log.d("LyricoPluginJS", "[$level][$tag] $msg") }
      ""
    }

    val i18nBundleJson = buildI18nStateJson(bundle)
    val appInfoJson =
      buildJsonObject {
        put("id", "com.aura.music")
        put("name", "AuraMusic")
        put("versionName", bundle.hostAppVersionName)
        put("versionCode", bundle.hostAppVersionCode)
      }.toString()
    val runtimeInfoJson =
      buildJsonObject {
        put("name", "QuickJS-ng")
        put("platform", "android")
        put("apiVersion", 5)
      }.toString()

    val bootstrap =
      """
      globalThis.module = { exports: {} };
      globalThis.exports = globalThis.module.exports;

      globalThis.console = {
        log: (...a) => __nativeLog("LOG", "console", a.map(String).join(" ")),
        warn: (...a) => __nativeLog("WARN", "console", a.map(String).join(" ")),
        error: (...a) => __nativeLog("ERROR", "console", a.map(String).join(" "))
      };
      globalThis.btoa = (s) => __nativeBase64Encode(String(s ?? ""));
      globalThis.atob = (s) => __nativeBase64Decode(String(s ?? ""));
      globalThis.encodeURIComponent = (s) => __nativeUrlEncode(String(s ?? ""));
      globalThis.decodeURIComponent = (s) => __nativeUrlDecode(String(s ?? ""));

      if (typeof globalThis.TextEncoder === 'undefined') {
        globalThis.TextEncoder = function TextEncoder() {};
        globalThis.TextEncoder.prototype.encode = function(str) {
          const b64 = __nativeBase64Encode(String(str ?? ""));
          return Uint8Array.from(JSON.parse(__nativeBase64DecodeBytesJson(b64)));
        };
      }
      if (typeof globalThis.TextDecoder === 'undefined') {
        globalThis.TextDecoder = function TextDecoder() {};
        globalThis.TextDecoder.prototype.decode = function(arr) {
          if (!arr) return "";
          const b64 = __nativeBase64EncodeBytesJson(JSON.stringify(Array.from(arr)));
          return __nativeBase64Decode(b64);
        };
      }

      const __i18nState = $i18nBundleJson;
      function __formatI18n(text, args) {
        if (!args || args.length === 0) return text;
        let implicit = 0;
        return String(text).replace(/%(?:([1-9][0-9]*)\$)?([sd%])/g, function(_, pos, type) {
          if (type === '%') return '%';
          const idx = pos ? (Number(pos) - 1) : implicit++;
          const val = idx >= 0 && idx < args.length ? args[idx] : '';
          return String(val == null ? '' : val);
        });
      }

      function __normalizeHttpOpts(method, url, body, optsOrHeaders, binaryResponse) {
        const opts = (optsOrHeaders && typeof optsOrHeaders === 'object' && !Array.isArray(optsOrHeaders))
          ? optsOrHeaders
          : {};
        const looksLikeOptionsObj =
          (opts.headers && typeof opts.headers === 'object') ||
          'contentType' in opts ||
          'connectTimeoutMs' in opts ||
          'readTimeoutMs' in opts ||
          'followRedirects' in opts ||
          'bodyBase64' in opts ||
          'bodyBytes' in opts;
        const headers = looksLikeOptionsObj ? Object.assign({}, opts.headers || {}) : Object.assign({}, opts);
        let bodyText = null;
        let bodyBase64 = null;
        if (method !== 'GET') {
          if (opts.bodyBase64) {
            bodyBase64 = String(opts.bodyBase64);
          } else if (opts.bodyBytes) {
            bodyBase64 = __nativeBase64EncodeBytesJson(JSON.stringify(Array.from(opts.bodyBytes)));
          } else if (body != null) {
            bodyText = typeof body === 'string' ? body : JSON.stringify(body);
          } else {
            bodyText = '';
          }
        }
        return JSON.stringify({
          url: String(url || ''),
          method: method,
          headers: headers,
          body: bodyText,
          bodyBase64: bodyBase64,
          contentType: opts.contentType ? String(opts.contentType) : null,
          followRedirects: opts.followRedirects !== false,
          binaryResponse: !!binaryResponse,
          connectTimeoutMs: Number(opts.connectTimeoutMs || 10000),
          readTimeoutMs: Number(opts.readTimeoutMs || 15000)
        });
      }

      function __padBase64(b64) {
        const rem = b64.length % 4;
        if (rem === 2) return b64 + '==';
        if (rem === 3) return b64 + '=';
        return b64;
      }

      function __xorBytes(bytes, key) {
        const k = Array.from(key || []);
        const arr = Array.from(bytes || []);
        if (k.length === 0) return arr;
        return arr.map((b, i) => (b ^ k[i % k.length]) & 0xff);
      }

      // Replica0110/Lyrico XML utility (matching tools/plugin-devkit/src/host-api.js)
      function __decodeXmlEntities(v) {
        return String(v ?? '').replace(/&(#x[0-9a-f]+|#\d+|amp|lt|gt|quot|apos);/gi, (_, ent) => {
          const n = ent.toLowerCase();
          if (n === 'amp') return '&';
          if (n === 'lt') return '<';
          if (n === 'gt') return '>';
          if (n === 'quot') return '"';
          if (n === 'apos') return "'";
          const cp = n.startsWith('#x') ? parseInt(n.slice(2), 16) : parseInt(n.slice(1), 10);
          return Number.isFinite(cp) ? String.fromCodePoint(cp) : _;
        });
      }
      function __escapeXmlText(v) {
        return String(v ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
      }
      function __escapeXmlAttr(v) {
        return __escapeXmlText(v).replace(/"/g, '&quot;');
      }
      function __parseXmlAttrs(src) {
        const attrs = {};
        let rest = String(src || '');
        while (rest.trim().length > 0) {
          rest = rest.trimStart();
          const nm = /^([^\s=/>]+)/.exec(rest);
          if (!nm) break;
          const name = nm[1];
          rest = rest.slice(nm[0].length).trimStart();
          if (!rest.startsWith('=')) break;
          rest = rest.slice(1).trimStart();
          const q = rest[0];
          if (q !== '"' && q !== "'") break;
          const end = rest.indexOf(q, 1);
          if (end < 0) break;
          attrs[name] = __decodeXmlEntities(rest.slice(1, end));
          rest = rest.slice(end + 1);
        }
        return attrs;
      }
      function __parseXml(xml) {
        const input = String(xml ?? '');
        const re = /<!\[CDATA\[[\s\S]*?\]\]>|<!--[\s\S]*?-->|<\?[\s\S]*?\?>|<\/[\s\S]*?>|<[^>]*>|[^<]+/g;
        const stack = [];
        let root = null;
        let m;
        while ((m = re.exec(input)) !== null) {
          const tok = m[0];
          if (tok.startsWith('<!--') || tok.startsWith('<?') || /^<!DOCTYPE/i.test(tok)) continue;
          if (tok.startsWith('<![CDATA[')) {
            if (stack.length) stack[stack.length - 1].children.push({ type: 'text', text: tok.slice(9, -3) });
            continue;
          }
          if (tok.startsWith('</')) {
            const closing = tok.slice(2, -1).trim();
            while (stack.length) {
              const cur = stack.pop();
              if (cur.name === closing) break;
            }
            continue;
          }
          if (tok.startsWith('<!')) continue;
          if (tok.startsWith('<')) {
            const selfClose = /\/\s*>$/.test(tok);
            const body = tok.slice(1, selfClose ? tok.lastIndexOf('/') : -1).trim();
            const nm = /^([^\s/>]+)/.exec(body);
            if (!nm) continue;
            const node = { type: 'element', name: nm[1], attributes: __parseXmlAttrs(body.slice(nm[0].length)), children: [] };
            if (stack.length) stack[stack.length - 1].children.push(node);
            else if (!root) root = node;
            if (!selfClose) stack.push(node);
            continue;
          }
          if (stack.length && tok.length > 0) {
            stack[stack.length - 1].children.push({ type: 'text', text: __decodeXmlEntities(tok) });
          }
        }
        return root || { type: 'element', name: 'root', attributes: {}, children: [] };
      }
      function __xmlTextContent(node) {
        if (node.type === 'text') return node.text;
        return node.children.map(__xmlTextContent).join('');
      }
      function __serializeXml(node) {
        if (node.type === 'text') return __escapeXmlText(node.text);
        const attrs = Object.entries(node.attributes || {})
          .map(([k, v]) => ' ' + k + '="' + __escapeXmlAttr(v) + '"')
          .join('');
        if (!node.children || node.children.length === 0) return '<' + node.name + attrs + ' />';
        return '<' + node.name + attrs + '>' + node.children.map(__serializeXml).join('') + '</' + node.name + '>';
      }
      function __walkXml(node, fn) {
        fn(node);
        if (node.type === 'element' && node.children) {
          node.children.forEach(c => __walkXml(c, fn));
        }
      }
      function __matchesXmlQuery(node, query) {
        if (node.type !== 'element') return false;
        const tag = String((query && query.tag) || '');
        if (tag && node.name !== tag) return false;
        const attrs = (query && query.attrs && typeof query.attrs === 'object') ? query.attrs : {};
        return Object.entries(attrs).every(([k, v]) => node.attributes[k] === (v == null ? '' : String(v)));
      }
      function __xmlNodeToObj(node) {
        return {
          tag: node.name,
          attrs: Object.assign({}, node.attributes),
          text: __xmlTextContent(node),
          innerXml: node.children.map(__serializeXml).join(''),
          children: node.children.filter(c => c.type === 'element').map(__xmlNodeToObj)
        };
      }

      const __appInfo = $appInfoJson;
      const __runtimeInfo = $runtimeInfoJson;

      globalThis.Platform = {
        app: {
          getInfo: () => __appInfo,
          getUserAgent: () => __appInfo.name + '/' + __appInfo.versionName
        },
        runtime: {
          getInfo: () => __runtimeInfo
        },
        i18n: {
          getLocale: () => __i18nState.locale || 'en',
          text: (v) => {
            const s = String(v ?? '');
            if (s.startsWith('@@')) return s.slice(1);
            if (s.startsWith('@')) {
              const key = s.slice(1);
              return Object.prototype.hasOwnProperty.call(__i18nState.strings, key) ? __i18nState.strings[key] : key;
            }
            return s;
          },
          t: (key, ...args) => {
            const k = String(key ?? '');
            const tpl = Object.prototype.hasOwnProperty.call(__i18nState.strings, k) ? __i18nState.strings[k] : k;
            return args.length ? __formatI18n(tpl, args) : tpl;
          }
        },
        cache: {
          get: (k) => __nativeCacheGet(String(k ?? '')),
          set: (k, v, ttlMs) => {
            const encoded = v == null ? '' : (typeof v === 'string' ? v : JSON.stringify(v));
            return __nativeCacheSet(String(k ?? ''), encoded, String(ttlMs || 0));
          },
          remove: (k) => __nativeCacheRemove(String(k ?? '')),
          clear: () => __nativeCacheClear()
        },
        crypto: {
          md5: (s) => __nativeMd5(String(s ?? '')),
          sha256: (s) => __nativeSha256(String(s ?? '')),
          aesEcbPkcs5EncryptBase64: (text, key) => __nativeAesEcbEncrypt(String(text ?? ''), String(key ?? ''), 'base64'),
          aesEcbPkcs5EncryptHex: (text, key) => __nativeAesEcbEncrypt(String(text ?? ''), String(key ?? ''), 'hex'),
          aesEcbPkcs5DecryptBase64ToText: (b64, key) => __nativeAesEcbDecrypt(String(b64 ?? ''), String(key ?? '')),
          base64Encode: (s) => __nativeBase64Encode(String(s ?? '')),
          base64Decode: (s) => __nativeBase64Decode(String(s ?? ''))
        },
        base64: {
          encodeText: (s) => __nativeBase64Encode(String(s ?? '')),
          decodeText: (s) => __nativeBase64Decode(String(s ?? '')),
          dropBytes: (b64, count) => {
            const arr = JSON.parse(__nativeBase64DecodeBytesJson(String(b64 ?? '')));
            return __nativeBase64EncodeBytesJson(JSON.stringify(arr.slice(Number(count) || 0)));
          },
          decodeBytes: (b64) => JSON.parse(__nativeBase64DecodeBytesJson(String(b64 ?? ''))),
          encodeBytes: (bytes) => __nativeBase64EncodeBytesJson(JSON.stringify(Array.from(bytes || []))),
          encodeUrlText: (s) => __nativeBase64UrlEncode(String(s ?? '')),
          decodeUrlText: (s) => __nativeBase64UrlDecode(String(s ?? '')),
          encodeUrlBytes: (bytes) => __nativeBase64UrlEncodeBytesJson(JSON.stringify(Array.from(bytes || []))),
          decodeUrlBytes: (s) => JSON.parse(__nativeBase64UrlDecodeBytesJson(String(s ?? ''))),
          toUrl: (b64) => String(b64 || '').trim().replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, ''),
          fromUrl: (b64Url) => __padBase64(String(b64Url || '').trim().replace(/-/g, '+').replace(/_/g, '/'))
        },
        bytes: {
          xor: (bytes, key) => __xorBytes(bytes, key),
          xorBase64: (b64, key) => {
            const raw = JSON.parse(__nativeBase64DecodeBytesJson(String(b64 ?? '')));
            return __nativeBase64EncodeBytesJson(JSON.stringify(__xorBytes(raw, key)));
          }
        },
        compression: {
          inflateBytesToText: (bytes) => __nativeInflateBytesJsonToText(JSON.stringify(Array.from(bytes || []))),
          inflateBase64ToText: (b64) => __nativeInflateBase64ToText(String(b64 ?? ''))
        },
        http: {
          request: (opts) => JSON.parse(__nativeHttpSync(JSON.stringify(typeof opts === 'string' ? { url: opts } : (opts || {})))),
          requestAsync: async (opts) => JSON.parse(await __nativeHttpAsync(JSON.stringify(typeof opts === 'string' ? { url: opts } : (opts || {})))),
          get: (url, opts) => JSON.parse(__nativeHttpSync(__normalizeHttpOpts('GET', url, null, opts, false))),
          post: (url, body, opts) => JSON.parse(__nativeHttpSync(__normalizeHttpOpts('POST', url, body, opts, false))),
          getText: (url, opts) => JSON.parse(__nativeHttpSync(__normalizeHttpOpts('GET', url, null, opts, false))).body || '',
          postText: (url, body, opts) => JSON.parse(__nativeHttpSync(__normalizeHttpOpts('POST', url, body, opts, false))).body || '',
          getBytes: (url, opts) => JSON.parse(__nativeHttpSync(__normalizeHttpOpts('GET', url, null, opts, true))),
          postBytes: (url, body, opts) => JSON.parse(__nativeHttpSync(__normalizeHttpOpts('POST', url, body, opts, true))).bodyBase64 || '',
          postBytesResponse: (url, body, opts) => JSON.parse(__nativeHttpSync(__normalizeHttpOpts('POST', url, body, opts, true)))
        },
        xml: {
          getRootAttributes: (xml) => Object.assign({}, __parseXml(xml).attributes),
          findElements: (xml, query) => {
            const matches = [];
            __walkXml(__parseXml(xml), n => { if (__matchesXmlQuery(n, query)) matches.push(__xmlNodeToObj(n)); });
            return matches;
          },
          replaceChildrenByAttr: (xml, options) => {
            const opts = options || {};
            const targetTag = String(opts.targetTag || '');
            const keyAttr = String(opts.keyAttr || '');
            if (!targetTag || !keyAttr) return String(xml ?? '');
            const root = __parseXml(xml);
            if (opts.rootAttributes && typeof opts.rootAttributes === 'object') {
              Object.entries(opts.rootAttributes).forEach(([k, v]) => { root.attributes[k] = v == null ? '' : String(v); });
            }
            const replacements = (opts.replacements && typeof opts.replacements === 'object') ? opts.replacements : {};
            __walkXml(root, n => {
              if (n.type !== 'element' || n.name !== targetTag) return;
              const key = n.attributes[keyAttr] || '';
              const rep = replacements[key];
              if (!key || !rep || typeof rep !== 'object') return;
              const val = rep.value == null ? '' : String(rep.value);
              n.children = rep.mode === 'xml'
                ? __parseXml('<root>' + val + '</root>').children
                : [{ type: 'text', text: val }];
            });
            return __serializeXml(root);
          },
          removeElements: (xml, query) => {
            const root = __parseXml(xml);
            function rm(n) {
              if (n.type !== 'element') return;
              n.children = n.children.filter(c => {
                if (c.type === 'element' && __matchesXmlQuery(c, query)) return false;
                rm(c);
                return true;
              });
            }
            rm(root);
            return __serializeXml(root);
          },
          extractAttr: (xmlStr, tagName, attrName) => {
            const re = new RegExp("<" + tagName + "[^>]*?" + attrName + "=['\"]([^'\"]*)['\"]", "i");
            const m = re.exec(String(xmlStr || ""));
            return m ? m[1] : "";
          },
          extractTagText: (xmlStr, tagName) => {
            const re = new RegExp("<" + tagName + "[^>]*>([\\s\\S]*?)</" + tagName + ">", "i");
            const m = re.exec(String(xmlStr || ""));
            return m ? m[1] : "";
          }
        },
        log: {
          debug: (tag, msg) => __nativeLog("DEBUG", msg === undefined ? "PlatformPlugin" : String(tag || "PlatformPlugin"), msg === undefined ? String(tag || "") : String(msg || "")),
          warn: (tag, msg) => __nativeLog("WARN", msg === undefined ? "PlatformPlugin" : String(tag || "PlatformPlugin"), msg === undefined ? String(tag || "") : String(msg || "")),
          error: (tag, msg) => __nativeLog("ERROR", msg === undefined ? "PlatformPlugin" : String(tag || "PlatformPlugin"), msg === undefined ? String(tag || "") : String(msg || ""))
        }
      };

      globalThis.app = globalThis.Platform.app;
      globalThis.runtime = globalThis.Platform.runtime;

      globalThis.fetch = async (url, init = {}) => {
        const res = await Platform.http.requestAsync({
          url: String(url),
          method: init.method || 'GET',
          headers: init.headers || {},
          body: init.body != null ? String(init.body) : null
        });
        return {
          ok: res.ok,
          status: res.status,
          code: res.code,
          headers: res.headers || {},
          text: async () => res.body,
          json: async () => JSON.parse(res.body)
        };
      };
      """
    ctx.eval(bootstrap, "host_bootstrap.js")?.use { }
  }

  fun buildI18nStateJson(bundle: PluginRuntimeConfig): String {
    val catalogs = bundle.i18nCatalogs
    val selectedLocale =
      resolveBestLocale(
        available = catalogs.keys,
        preferred = bundle.preferredLocales,
        defaultLocale = bundle.defaultLocale,
      )
    val merged = LinkedHashMap<String, String>()
    catalogs[bundle.defaultLocale]?.let { merged.putAll(it) }
    val langOnly = selectedLocale.substringBefore('-')
    catalogs[langOnly]?.let { merged.putAll(it) }
    catalogs[selectedLocale]?.let { merged.putAll(it) }

    val obj =
      buildJsonObject {
        put("locale", selectedLocale)
        put(
          "strings",
          buildJsonObject {
            merged.forEach { (k, v) -> put(k, v) }
          },
        )
      }
    return obj.toString()
  }

  fun executeOkHttpSync(reqJson: String): String {
    val req =
      runCatching { json.decodeFromString<NativeHttpRequest>(reqJson) }.getOrElse { err ->
        return errorHttpJson(0, "Invalid request JSON: ${err.message}")
      }

    return runCatching {
      val needsCustomTimeout = req.timeoutNeedsOverride()
      val client =
        if (needsCustomTimeout || !req.followRedirects) {
          okHttpClient.newBuilder()
            .connectTimeout(req.connectTimeoutMs.coerceIn(1_000L, 60_000L), TimeUnit.MILLISECONDS)
            .readTimeout(req.readTimeoutMs.coerceIn(1_000L, 60_000L), TimeUnit.MILLISECONDS)
            .followRedirects(req.followRedirects)
            .followSslRedirects(req.followRedirects)
            .build()
        } else {
          okHttpClient
        }
      val method = req.method.uppercase()
      val contentType =
        req.contentType?.takeIf { it.isNotBlank() }
          ?: req.headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
          ?: if (req.binaryResponse) "application/octet-stream" else "application/json; charset=utf-8"

      val body =
        if (method == "POST" || method == "PUT" || method == "PATCH") {
          val rawBytes =
            if (!req.bodyBase64.isNullOrBlank()) {
              runCatching { decodeBase64(req.bodyBase64) }.getOrElse { ByteArray(0) }
            } else {
              (req.body ?: "").toByteArray(Charsets.UTF_8)
            }
          rawBytes.toRequestBody(contentType.toMediaTypeOrNull())
        } else {
          null
        }

      val builder = Request.Builder().url(req.url).method(method, body)
      if (req.headers.isNotEmpty()) {
        builder.headers(req.headers.toHeaders())
      }
      if (!req.headers.keys.any { it.equals("User-Agent", true) }) {
        builder.header("User-Agent", "AuraMusic-LyricoHost/1.1")
      }
      client.newCall(builder.build()).execute().use { resp ->
        val bytes = resp.body?.bytes() ?: ByteArray(0)
        val headersObj = buildHeadersJsonObject(resp.headers.toMultimap())
        buildJsonObject {
          put("code", resp.code)
          put("status", resp.code)
          put("ok", resp.isSuccessful)
          put("message", resp.message)
          put("error", if (resp.isSuccessful) "" else "HTTP ${resp.code} ${resp.message}".trim())
          put("headers", headersObj)
          put("body", if (req.binaryResponse) "" else bytes.toString(Charsets.UTF_8))
          put("bodyBase64", if (req.binaryResponse) encodeBase64(bytes) else "")
        }.toString()
      }
    }.getOrElse { err ->
      errorHttpJson(0, err.message ?: err.javaClass.simpleName)
    }
  }

  private fun NativeHttpRequest.timeoutNeedsOverride(): Boolean =
    connectTimeoutMs != 10_000L || readTimeoutMs != 15_000L

  private fun buildHeadersJsonObject(multimap: Map<String, List<String>>): JsonObject =
    buildJsonObject {
      for ((name, values) in multimap) {
        if (values.isEmpty()) continue
        val elem: JsonElement =
          if (name.equals("set-cookie", ignoreCase = true) || values.size > 1) {
            JsonArray(values.map { JsonPrimitive(it) })
          } else {
            JsonPrimitive(values.first())
          }
        put(name, elem)
        put(name.lowercase(), elem)
      }
    }

  private fun errorHttpJson(code: Int, message: String): String =
    buildJsonObject {
      put("code", code)
      put("status", code)
      put("ok", false)
      put("message", message)
      put("error", message)
      put("headers", buildJsonObject { })
      put("body", "")
      put("bodyBase64", "")
    }.toString()

  fun hashHex(algo: String, input: String): String {
    val digest = MessageDigest.getInstance(algo).digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun aesEcbEncrypt(text: String, key: String, mode: String): String {
    val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
    val keySpec = SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES")
    cipher.init(Cipher.ENCRYPT_MODE, keySpec)
    val encrypted = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
    return if (mode.equals("hex", ignoreCase = true)) {
      encrypted.joinToString("") { "%02X".format(it) }
    } else {
      encodeBase64(encrypted)
    }
  }

  fun aesEcbDecrypt(base64: String, key: String): String {
    if (base64.isBlank()) return ""
    val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
    val keySpec = SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES")
    cipher.init(Cipher.DECRYPT_MODE, keySpec)
    val decoded = decodeBase64(base64)
    val decrypted = cipher.doFinal(decoded)
    return String(decrypted, Charsets.UTF_8)
  }

  fun inflateBytesToUtf8(input: ByteArray): String {
    if (input.isEmpty()) return ""
    fun runInflate(nowrap: Boolean): String {
      val inflater = Inflater(nowrap)
      return try {
        inflater.setInput(input)
        val buffer = ByteArray(4096)
        val out = ByteArrayOutputStream()
        while (!inflater.finished()) {
          val count = inflater.inflate(buffer)
          if (count == 0) {
            if (inflater.needsInput() || inflater.needsDictionary()) break
          } else {
            out.write(buffer, 0, count)
          }
        }
        out.toString(Charsets.UTF_8.name())
      } finally {
        inflater.end()
      }
    }
    return runCatching { runInflate(nowrap = false) }
      .recoverCatching { runInflate(nowrap = true) }
      .getOrDefault("")
  }

  private fun parseByteArrayJson(raw: String): ByteArray {
    val arr = runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return ByteArray(0)
    return ByteArray(arr.size) { i ->
      val num = (arr[i] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0
      (num and 0xFF).toByte()
    }
  }

  private fun encodeBase64(bytes: ByteArray): String =
    if (isJavaBase64Available()) {
      JavaBase64.getEncoder().encodeToString(bytes)
    } else {
      AndroidBase64.encodeToString(bytes, AndroidBase64.NO_WRAP)
    }

  private fun decodeBase64(input: String): ByteArray =
    if (isJavaBase64Available()) {
      val cleaned = input.trim().replace('-', '+').replace('_', '/')
      val padded =
        when (cleaned.length % 4) {
          2 -> "$cleaned=="
          3 -> "$cleaned="
          else -> cleaned
        }
      JavaBase64.getDecoder().decode(padded)
    } else {
      AndroidBase64.decode(input.trim(), AndroidBase64.DEFAULT)
    }

  private fun encodeBase64Url(bytes: ByteArray): String =
    if (isJavaBase64Available()) {
      JavaBase64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    } else {
      AndroidBase64.encodeToString(bytes, AndroidBase64.URL_SAFE or AndroidBase64.NO_WRAP or AndroidBase64.NO_PADDING)
    }

  private fun decodeBase64Url(input: String): ByteArray =
    if (isJavaBase64Available()) {
      JavaBase64.getUrlDecoder().decode(input.trim())
    } else {
      AndroidBase64.decode(input.trim(), AndroidBase64.URL_SAFE)
    }

  private fun isJavaBase64Available(): Boolean =
    Build.VERSION.SDK_INT == 0 || Build.VERSION.SDK_INT >= 26

  companion object {
    fun stripEsModuleSyntax(code: String): String =
      code
        .replace(Regex("""^\s*import\s+[\s\S]*?\s+from\s+['"][^'"]+['"]\s*;?\s*$""", RegexOption.MULTILINE), "")
        .replace(Regex("""^\s*import\s+['"][^'"]+['"]\s*;?\s*$""", RegexOption.MULTILINE), "")
        .replace(Regex("""^\s*export\s+\{[\s\S]*?\}\s*;?\s*$""", RegexOption.MULTILINE), "")
        .replace(Regex("""^\s*export\s+default\s+""", RegexOption.MULTILINE), "module.exports = ")
        .replace(Regex("""^\s*export\s+async\s+function\s+""", RegexOption.MULTILINE), "async function ")
        .replace(Regex("""^\s*export\s+function\s+""", RegexOption.MULTILINE), "function ")
        .replace(Regex("""^\s*export\s+(?:const|let|var)\s+""", RegexOption.MULTILINE), "var ")

    fun resolveBestLocale(
      available: Set<String>,
      preferred: List<String>,
      defaultLocale: String,
    ): String {
      if (available.isEmpty()) return defaultLocale
      for (pref in preferred) {
        available.firstOrNull { it.equals(pref, ignoreCase = true) }?.let { return it }
        val prefLang = pref.substringBefore('-').lowercase()
        available.firstOrNull { it.substringBefore('-').equals(prefLang, ignoreCase = true) }?.let { return it }
      }
      return available.firstOrNull { it.equals(defaultLocale, ignoreCase = true) } ?: available.first()
    }
  }
}
