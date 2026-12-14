package com.aura.plugin

import android.util.Base64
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
import okhttp3.Headers.Companion.toHeaders
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
data class NativeHttpRequest(
  val url: String,
  val method: String = "GET",
  val headers: Map<String, String> = emptyMap(),
  val body: String? = null,
  val timeoutMs: Long = 12_000L,
)

@Serializable
data class NativeHttpResponse(
  val status: Int,
  val ok: Boolean,
  val body: String,
  val headers: Map<String, String> = emptyMap(),
  val error: String? = null,
)

/**
 * Sandboxed QuickJS-ng host runtime compatible with Replica0110/Lyrico JS plugins.
 * Provides OkHttp async/sync network bridge, Promise job handling, URL/crypto utilities,
 * and strict JsValue resource cleanup.
 */
class QuickJsHostEngine(
  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .build(),
) {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }
  private val execMutex = Mutex()

  private val pluginCache = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()

  suspend fun executePluginFunction(
    pluginCode: String,
    functionName: String,
    requestJson: String,
  ): Result<String> =
    execMutex.withLock {
      withContext(Dispatchers.IO) {
        runCatching {
          val jsContext =
            JSContext { ex ->
              Log.w("QuickJsHost", "JS unhandled exception: ${ex.message}", ex)
            }
          try {
            jsContext.runInJsThread {
              jsContext.initialize()
              installHostBindings(jsContext)
              val normalizedCode =
                pluginCode
                  .replace(Regex("""^\s*export\s+default\s+""", RegexOption.MULTILINE), "module.exports = ")
                  .replace(Regex("""^\s*export\s+async\s+function\s+""", RegexOption.MULTILINE), "async function ")
                  .replace(Regex("""^\s*export\s+function\s+""", RegexOption.MULTILINE), "function ")
              jsContext.eval(normalizedCode, "plugin_source.js")?.use { }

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
                  return typeof res === 'string' ? res : JSON.stringify(res ?? null);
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
              } ?: "{}"
            }
          } finally {
            jsContext.dispose()
          }
        }
      }
    }

  private fun installHostBindings(ctx: JSContext) {
    ctx.defineAsyncFunction("__nativeHttpAsync") { args ->
      val reqJson = args.firstOrNull()?.toString() ?: "{}"
      executeOkHttp(reqJson)
    }

    ctx.defineFunction("__nativeHttpSync") { args ->
      val reqJson = args.firstOrNull()?.toString() ?: "{}"
      executeOkHttpSync(reqJson)
    }

    ctx.defineFunction("__nativeMd5") { args ->
      val input = args.firstOrNull()?.toString() ?: ""
      hashHex("MD5", input)
    }

    ctx.defineFunction("__nativeSha256") { args ->
      val input = args.firstOrNull()?.toString() ?: ""
      hashHex("SHA-256", input)
    }

    ctx.defineFunction("__nativeBase64Encode") { args ->
      val input = args.firstOrNull()?.toString() ?: ""
      Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    ctx.defineFunction("__nativeBase64Decode") { args ->
      val input = args.firstOrNull()?.toString() ?: ""
      runCatching {
        String(Base64.decode(input, Base64.DEFAULT), Charsets.UTF_8)
      }.getOrDefault("")
    }

    ctx.defineFunction("__nativeUrlEncode") { args ->
      val input = args.firstOrNull()?.toString() ?: ""
      URLEncoder.encode(input, "UTF-8")
    }

    ctx.defineFunction("__nativeUrlDecode") { args ->
      val input = args.firstOrNull()?.toString() ?: ""
      runCatching { URLDecoder.decode(input, "UTF-8") }.getOrDefault(input)
    }

    ctx.defineFunction("__nativeCacheGet") { args ->
      val key = args.firstOrNull()?.toString().orEmpty()
      val entry = pluginCache[key] ?: return@defineFunction null
      if (entry.second > 0L && System.currentTimeMillis() > entry.second) {
        pluginCache.remove(key)
        null
      } else {
        entry.first
      }
    }

    ctx.defineFunction("__nativeCacheSet") { args ->
      val key = args.getOrNull(0)?.toString().orEmpty()
      val value = args.getOrNull(1)?.toString().orEmpty()
      val ttlMs = args.getOrNull(2)?.toString()?.toLongOrNull() ?: 300_000L
      if (key.isNotBlank()) {
        val expiry = if (ttlMs <= 0L) 0L else System.currentTimeMillis() + ttlMs
        pluginCache[key] = value to expiry
      }
      null
    }

    ctx.defineFunction("__nativeCacheRemove") { args ->
      val key = args.getOrNull(0)?.toString().orEmpty()
      pluginCache.remove(key)
      null
    }

    ctx.defineFunction("__nativeLog") { args ->
      val level = args.getOrNull(0)?.toString() ?: "INFO"
      val msg = args.getOrNull(1)?.toString() ?: ""
      Log.d("LyricoPluginJS", "[$level] $msg")
      null
    }

    val bootstrap =
      """
      globalThis.module = { exports: {} };
      globalThis.exports = globalThis.module.exports;

      globalThis.console = {
        log: (...a) => __nativeLog("LOG", a.map(String).join(" ")),
        warn: (...a) => __nativeLog("WARN", a.map(String).join(" ")),
        error: (...a) => __nativeLog("ERROR", a.map(String).join(" "))
      };
      globalThis.btoa = (s) => __nativeBase64Encode(String(s ?? ""));
      globalThis.atob = (s) => __nativeBase64Decode(String(s ?? ""));
      globalThis.encodeURIComponent = (s) => __nativeUrlEncode(String(s ?? ""));
      globalThis.decodeURIComponent = (s) => __nativeUrlDecode(String(s ?? ""));

      globalThis.Platform = {
        http: {
          request: (opts) => {
            const payload = JSON.stringify(typeof opts === 'string' ? { url: opts } : (opts || {}));
            return JSON.parse(__nativeHttpSync(payload));
          },
          requestAsync: async (opts) => {
            const payload = JSON.stringify(typeof opts === 'string' ? { url: opts } : (opts || {}));
            return JSON.parse(await __nativeHttpAsync(payload));
          },
          get: (url, headers) => {
            return JSON.parse(__nativeHttpSync(JSON.stringify({ url, method: 'GET', headers: headers || {} })));
          },
          post: (url, body, headers) => {
            return JSON.parse(__nativeHttpSync(JSON.stringify({ url, method: 'POST', body: typeof body === 'string' ? body : JSON.stringify(body), headers: headers || {} })));
          }
        },
        crypto: {
          md5: (s) => __nativeMd5(String(s ?? "")),
          sha256: (s) => __nativeSha256(String(s ?? "")),
          base64Encode: (s) => __nativeBase64Encode(String(s ?? "")),
          base64Decode: (s) => __nativeBase64Decode(String(s ?? ""))
        },
        cache: {
          get: (k) => {
            const raw = __nativeCacheGet(String(k ?? ""));
            if (raw == null) return null;
            try { return JSON.parse(raw); } catch (e) { return raw; }
          },
          set: (k, v, ttlMs) => {
            const encoded = typeof v === 'string' ? v : JSON.stringify(v);
            __nativeCacheSet(String(k ?? ""), encoded, String(ttlMs || 300000));
          },
          remove: (k) => __nativeCacheRemove(String(k ?? ""))
        },
        xml: {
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
        log: (level, msg) => __nativeLog(String(level || "INFO"), String(msg || ""))
      };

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
          headers: res.headers || {},
          text: async () => res.body,
          json: async () => JSON.parse(res.body)
        };
      };
      """
    ctx.eval(bootstrap, "host_bootstrap.js")?.use { }
  }

  private suspend fun executeOkHttp(reqJson: String): String =
    withContext(Dispatchers.IO) { executeOkHttpSync(reqJson) }

  private fun executeOkHttpSync(reqJson: String): String {
    val req = runCatching { json.decodeFromString<NativeHttpRequest>(reqJson) }.getOrNull()
      ?: return json.encodeToString(NativeHttpResponse(0, false, "", error = "Invalid request JSON"))

    return runCatching {
      val client =
        if (req.timeoutMs != 12_000L) {
          okHttpClient.newBuilder().readTimeout(req.timeoutMs, TimeUnit.MILLISECONDS).build()
        } else {
          okHttpClient
        }
      val method = req.method.uppercase()
      val contentType = req.headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
        ?: "application/json; charset=utf-8"
      val body =
        if (method == "POST" || method == "PUT" || method == "PATCH") {
          (req.body ?: "").toRequestBody(contentType.toMediaTypeOrNull())
        } else {
          null
        }
      val builder = Request.Builder().url(req.url).method(method, body)
      if (req.headers.isNotEmpty()) {
        builder.headers(req.headers.toHeaders())
      }
      if (!req.headers.keys.any { it.equals("User-Agent", true) }) {
        builder.header("User-Agent", "AuraMusic-LyricoHost/1.0")
      }
      client.newCall(builder.build()).execute().use { resp ->
        val respBody = resp.body?.string().orEmpty()
        val respHeaders = resp.headers.toMap()
        json.encodeToString(
          NativeHttpResponse(
            status = resp.code,
            ok = resp.isSuccessful,
            body = respBody,
            headers = respHeaders,
          )
        )
      }
    }.getOrElse { err ->
      json.encodeToString(
        NativeHttpResponse(
          status = 0,
          ok = false,
          body = "",
          error = err.message ?: "Network error",
        )
      )
    }
  }

  private fun hashHex(algo: String, input: String): String {
    val digest = MessageDigest.getInstance(algo).digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }
}
