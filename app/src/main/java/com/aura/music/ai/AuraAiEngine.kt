package com.aura.music.ai

import kotlinx.coroutines.ensureActive
import android.content.Context
import com.aura.lyrics.model.LyricLine
import com.aura.lyrics.model.ParsedLyrics
import com.aura.music.data.AiProtocol
import com.aura.music.data.AiProviderProfile
import com.aura.music.data.AppLanguage
import com.aura.music.data.TrackEntity
import com.aura.music.data.TranslationStrategy
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class OfflinePackStatus(
  val mlkitLangCode: String,
  val displayName: String,
  val isDownloaded: Boolean,
)

data class LyricTranslationOutcome(
  val parsedLyrics: ParsedLyrics,
  val usedEngineLabel: String,
)

data class AiPlaylistDraft(
  val name: String,
  val description: String,
  val trackIds: List<String>,
  val generatedByAi: Boolean,
)

sealed class ChatStreamError(val detail: String) {
  object UnconfiguredKey : ChatStreamError("API key missing")
  class Unauthorized(detail: String) : ChatStreamError(detail)
  class RateLimited(detail: String) : ChatStreamError(detail)
  class ModelNotFound(detail: String) : ChatStreamError(detail)
  class NetworkError(detail: String) : ChatStreamError(detail)
  class ProtocolError(detail: String) : ChatStreamError(detail)
}

sealed class StreamChatEvent {
  data class Delta(val text: String) : StreamChatEvent()
  object Done : StreamChatEvent()
  data class Failure(val error: ChatStreamError) : StreamChatEvent()
}

@Serializable
private data class CachedTranslationPayload(
  val trackId: String,
  val targetLang: String,
  val engineLabel: String,
  val sourceSignature:String="",
  val lines: Map<Int, String>,
)

class AuraAiEngine(private val context: Context, private val downloads:com.aura.automix.ModelDownloadManager = com.aura.automix.ModelDownloadManager(context)) {

  private val json = Json { ignoreUnknownKeys = true; isLenient = true }

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  private val cacheDir: File
    get() = File(context.filesDir, "ai_lyric_translations").apply { if (!exists()) mkdirs() }

  // --- Model Discovery (OpenAI / DeepSeek / Custom, Claude, Gemini) ---

  suspend fun fetchModels(profile: AiProviderProfile): Result<List<String>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val base = profile.baseUrl.trim().trimEnd('/')
        require(base.startsWith("http://") || base.startsWith("https://")) {
          "Invalid Base URL"
        }
        val key = profile.apiKey.trim()
        require(key.isNotEmpty() || base.contains("localhost") || base.contains("127.0.0.1")) {
          "API Key is empty"
        }

        when (profile.protocol) {
          AiProtocol.OPENAI_COMPATIBLE -> {
            val url =
              if (base.endsWith("/models")) base
              else "$base/models"
            val reqBuilder = Request.Builder().url(url).get()
            if (key.isNotEmpty()) {
              reqBuilder.header("Authorization", "Bearer $key")
            }
            val raw = executeRequest(reqBuilder.build())
            val root = json.parseToJsonElement(raw).jsonObject
            val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
            data.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
              .distinct()
              .sorted()
              .ifEmpty { error("Empty model list returned") }
          }

          AiProtocol.ANTHROPIC -> {
            val url =
              if (base.endsWith("/models")) base
              else "$base/models"
            val req =
              Request.Builder()
                .url(url)
                .get()
                .header("x-api-key", key)
                .header("anthropic-version", "2023-06-01")
                .build()
            val raw = executeRequest(req)
            val root = json.parseToJsonElement(raw).jsonObject
            val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
            data.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
              .distinct()
              .ifEmpty {
                listOf("claude-sonnet-4-20250514", "claude-3-7-sonnet-latest", "claude-3-5-haiku-latest")
              }
          }

          AiProtocol.GEMINI -> {
            val modelsUrl =
              if (base.endsWith("/models")) "$base?key=$key"
              else "$base/models?key=$key"
            val req = Request.Builder().url(modelsUrl).get().build()
            val raw = executeRequest(req)
            val root = json.parseToJsonElement(raw).jsonObject
            val models = root["models"]?.jsonArray ?: JsonArray(emptyList())
            models.mapNotNull { item ->
              val obj = item.jsonObject
              val methods =
                obj["supportedGenerationMethods"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
              val name = obj["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/")
              if (name != null && (methods.isEmpty() || "generateContent" in methods)) name else null
            }.distinct().sorted().ifEmpty {
              listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")
            }
          }
        }
      }
    }

  // --- ML Kit Offline Translation Packs ---

  suspend fun listOfflinePackStatuses(): List<OfflinePackStatus> =
    withContext(Dispatchers.IO) {
      val item=downloads.statuses.value.first { it.descriptor.id==com.aura.automix.ModelDownloadManager.TRANSLATOR }
      listOf(OfflinePackStatus(item.descriptor.id,"Qwen2.5 · 中文 / English / 日本語 · ~0.55 GB",item.localFilePath!=null))
    }

  suspend fun downloadOfflinePack(mlkitLangCode:String):Result<Unit> = runCatching {
    require(mlkitLangCode==com.aura.automix.ModelDownloadManager.TRANSLATOR)
    check(downloads.downloadModel(mlkitLangCode)) { downloads.statuses.value.first { it.descriptor.id==mlkitLangCode }.errorMessage ?: "Download interrupted or another transfer is running" }
  }

  suspend fun deleteOfflinePack(mlkitLangCode:String):Result<Unit> = runCatching {
    require(mlkitLangCode==com.aura.automix.ModelDownloadManager.TRANSLATOR); downloads.deleteModel(mlkitLangCode)
  }

  // --- Lyric Translation (AI First -> ML Kit Local Fallback) ---

  suspend fun translateLyrics(
    trackId: String,
    parsed: ParsedLyrics,
    forceRefresh: Boolean = false,
    targetLanguage: AppLanguage,
    strategy: TranslationStrategy,
    activeProfile: AiProviderProfile?,
  ): Result<LyricTranslationOutcome> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cacheFile = File(cacheDir, "${sanitizeFileName(trackId)}_${targetLanguage.code}.json")
        val needed=parsed.lines.mapIndexedNotNull { i,l -> i.takeIf { l.text.isNotBlank() } }.toSet()
        val signature=java.security.MessageDigest.getInstance("SHA-256").digest(parsed.lines.joinToString("\u0000"){ it.text }.toByteArray()).joinToString(""){"%02x".format(it)}
        if (!forceRefresh && cacheFile.exists()) {
          val cached =
            runCatching { json.decodeFromString<CachedTranslationPayload>(cacheFile.readText()) }.getOrNull()
          if (cached != null && cached.sourceSignature==signature && needed.isNotEmpty() && cached.lines.keys.containsAll(needed)) {
            val merged = applyTranslatedLines(parsed.lines, cached.lines, targetLanguage.code)
            return@runCatching LyricTranslationOutcome(
              parsedLyrics = parsed.copy(lines = merged),
              usedEngineLabel = "${cached.engineLabel} (Cache)",
            )
          }
        }

        val nonEmptyIndexed =
          parsed.lines.mapIndexedNotNull { idx, line ->
            val trimmed = line.text.trim()
            if (trimmed.isNotEmpty()) idx to trimmed else null
          }
        require(nonEmptyIndexed.isNotEmpty()) { "No translatable lyric lines" }

        var translatedMap: Map<Int, String>? = null
        var usedLabel = ""

        var providerError: Throwable? = null
        val canUseAi =
          strategy == TranslationStrategy.AI_FIRST_FALLBACK_LOCAL &&
            activeProfile != null &&
            (activeProfile.apiKey.isNotBlank() ||
              activeProfile.baseUrl.contains("localhost") ||
              activeProfile.baseUrl.contains("127.0.0.1"))

        if (canUseAi && activeProfile != null) {
          val aiResult = runCatching { translateViaLlm(nonEmptyIndexed, targetLanguage, activeProfile) }
          providerError = aiResult.exceptionOrNull()
          if (aiResult.isSuccess && !aiResult.getOrNull().isNullOrEmpty()) {
            translatedMap = aiResult.getOrNull()
            usedLabel = "${activeProfile.name} (${activeProfile.selectedModel.ifBlank { activeProfile.presetType.defaultModel }})"
          }
        }

        if (translatedMap.isNullOrEmpty()) {
          val path=downloads.statuses.value.firstOrNull {it.descriptor.id==com.aura.automix.ModelDownloadManager.TRANSLATOR}?.localFilePath
          if(path!=null) {
            val options=com.google.mediapipe.tasks.genai.llminference.LlmInference.LlmInferenceOptions.builder().setModelPath(path).setMaxTokens(768).build()
            translatedMap=com.google.mediapipe.tasks.genai.llminference.LlmInference.createFromOptions(context,options).use { model ->
              indexedTranslation(model,nonEmptyIndexed,targetLanguage.nativeName)
            }
            usedLabel="Qwen2.5 · Offline"
          } else {
            translatedMap=try { translateViaMlKit(nonEmptyIndexed,targetLanguage) } catch(e:Exception) {
              if(providerError!=null) error("AI: ${providerError.localizedMessage}; Offline: ${e.localizedMessage}")
              throw e
            };usedLabel="ML Kit Offline"
          }
        }

        require(translatedMap.keys.containsAll(needed)) { "Translation incomplete; no partial translation was saved" }
        if (translatedMap.isNotEmpty()) {
          runCatching {
            val payload =
              CachedTranslationPayload(
                trackId = trackId,
                targetLang = targetLanguage.code,
                engineLabel = usedLabel,
                sourceSignature=signature,
                lines = translatedMap,
              )
            cacheFile.writeText(json.encodeToString(payload))
          }
        }

        LyricTranslationOutcome(
          parsedLyrics = parsed.copy(lines = applyTranslatedLines(parsed.lines, translatedMap, targetLanguage.code)),
          usedEngineLabel = usedLabel,
        )
      }
    }

  private fun applyTranslatedLines(
    original: List<LyricLine>,
    translated: Map<Int, String>,
    language: String,
  ): List<LyricLine> =
    original.mapIndexed { idx, line ->
      val t = translated[idx]
      if (!t.isNullOrBlank()) line.copy(translation = t, translations = line.translations + (language to t)) else line
    }

  private fun translateViaLlm(
    indexedLines: List<Pair<Int, String>>,
    targetLanguage: AppLanguage,
    profile: AiProviderProfile,
  ): Map<Int, String> {
    val targetLangName =
      when (targetLanguage) {
        AppLanguage.ZH_CN -> "Simplified Chinese (简体中文)"
        AppLanguage.EN -> "English"
        AppLanguage.JA -> "Japanese (日本語)"
      }
    val out = linkedMapOf<Int, String>()
    // Bound response size and validate every requested index before caching.
    indexedLines.chunked(16).forEach { chunk ->
      val inputObj =
        buildJsonObject {
          chunk.forEach { (idx, txt) -> put(idx.toString(), txt) }
        }
      val systemPrompt =
        "You are an expert song lyric translator. Translate every lyric line naturally and poetically into $targetLangName. " +
          "Return ONLY a valid JSON object mapping the exact numeric string keys to the translated strings. Do not add markdown fences or explanations."
      val userPrompt = "Lyrics JSON:\n$inputObj"

      val rawContent = callChatCompletion(profile, systemPrompt, userPrompt)
      val jsonText = extractJsonObjectString(rawContent)
      val parsedObj = json.parseToJsonElement(jsonText).jsonObject
      parsedObj.forEach { (k, v) ->
        val idx = k.toIntOrNull()
        val valStr = v.jsonPrimitive.contentOrNull?.trim()
        if (idx != null && chunk.any { it.first==idx } && !valStr.isNullOrEmpty()) {
          out[idx] = valStr
        }
      }
      require(chunk.all { it.first in out }) { "Translation provider omitted lyric lines" }
    }
    return out
  }

  private suspend fun indexedTranslation(model:com.google.mediapipe.tasks.genai.llminference.LlmInference,lines:List<Pair<Int,String>>,target:String):Map<Int,String> {
    val out=linkedMapOf<Int,String>()
    for((index,line) in lines){ kotlinx.coroutines.currentCoroutineContext().ensureActive()
      val text=model.generateResponse("Translate this lyric into $target. Output only the translation.\n$line").trim()
      if(text.isNotBlank()) out[index]=text
    };return out
  }

  private suspend fun translateViaMlKit(
    indexedLines: List<Pair<Int, String>>,
    targetLanguage: AppLanguage,
  ): Map<Int, String> {
    val targetMlkit =
      when (targetLanguage) {
        AppLanguage.ZH_CN -> TranslateLanguage.CHINESE
        AppLanguage.EN -> TranslateLanguage.ENGLISH
        AppLanguage.JA -> TranslateLanguage.JAPANESE
      }
    val sampleText = indexedLines.take(6).joinToString(" ") { it.second }
    val sourceMlkit = detectLikelySourceLanguage(sampleText, targetMlkit)
    if (sourceMlkit == targetMlkit) {
      return emptyMap()
    }

    val options =
      TranslatorOptions.Builder()
        .setSourceLanguage(sourceMlkit)
        .setTargetLanguage(targetMlkit)
        .build()
    val translator = Translation.getClient(options)
    return try {
      val installed=RemoteModelManager.getInstance().getDownloadedModels(TranslateRemoteModel::class.java).awaitTask().map { it.language }
      require(listOf(sourceMlkit,targetMlkit).all { it==TranslateLanguage.ENGLISH || it in installed }) { "Download the offline translation model in AI settings" }
      val out = linkedMapOf<Int, String>()
      indexedLines.forEach { (idx, text) ->
        val res = runCatching { translator.translate(text).awaitTask() }.getOrNull()
        if (!res.isNullOrBlank()) {
          out[idx] = res
        }
      }
      out
    } finally {
      runCatching { translator.close() }
    }
  }

  private fun detectLikelySourceLanguage(sample: String, targetMlkit: String): String {
    var jpKana = 0
    var krHangul = 0
    var cjk = 0
    var latin = 0
    sample.forEach { ch ->
      when (ch.code) {
        in 0x3040..0x30FF -> jpKana++
        in 0xAC00..0xD7AF -> krHangul++
        in 0x4E00..0x9FFF -> cjk++
        in 0x41..0x5A, in 0x61..0x7A -> latin++
      }
    }
    return when {
      jpKana >= 2 -> TranslateLanguage.JAPANESE
      krHangul >= 2 -> TranslateLanguage.KOREAN
      cjk >= 2 && targetMlkit != TranslateLanguage.CHINESE -> TranslateLanguage.CHINESE
      latin >= 4 && targetMlkit != TranslateLanguage.ENGLISH -> TranslateLanguage.ENGLISH
      targetMlkit != TranslateLanguage.ENGLISH -> TranslateLanguage.ENGLISH
      else -> TranslateLanguage.JAPANESE
    }
  }

  // --- AI Playlist Generation (with smart local fallback) ---

  suspend fun generatePlaylist(
    prompt: String,
    desiredCount: Int,
    tracks: List<TrackEntity>,
    activeProfile: AiProviderProfile?,
  ): Result<AiPlaylistDraft> =
    withContext(Dispatchers.IO) {
      runCatching {
        val targetN = desiredCount.coerceIn(3, tracks.size.coerceAtLeast(3))
        val catalog = tracks.distinctBy { it.id }.take(120)
        val validIds = catalog.map { it.id }.toSet()

        val canCallAi =
          activeProfile != null &&
            (activeProfile.apiKey.isNotBlank() ||
              activeProfile.baseUrl.contains("localhost") ||
              activeProfile.baseUrl.contains("127.0.0.1"))

        if (canCallAi && activeProfile != null) {
          val aiDraft =
            runCatching {
              val compactList =
                catalog.joinToString("\n") { t ->
                  val bpmStr = t.bpm?.let { " | ${it.toInt()}BPM" } ?: ""
                  "${t.id} | ${t.title} - ${t.artist} | ${t.genre}$bpmStr"
                }
              val sys =
                "You are an Apple Music curator. Select $targetN tracks from the provided catalog matching the user's vibe/prompt. " +
                  "Reply ONLY with valid JSON: {\"name\": \"...\", \"description\": \"...\", \"trackIds\": [\"id1\", \"id2\"]}. Use only IDs present in the catalog."
              val usr = "Prompt: $prompt\n\nCatalog:\n$compactList"
              val raw = callChatCompletion(activeProfile, sys, usr)
              val obj = json.parseToJsonElement(extractJsonObjectString(raw)).jsonObject
              val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "AI · ${prompt.take(18)}" }
              val desc = obj["description"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
              val chosen =
                obj["trackIds"]?.jsonArray
                  ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                  ?.filter { it in validIds }
                  ?.distinct()
                  .orEmpty()
              if (chosen.isNotEmpty()) {
                AiPlaylistDraft(
                  name = name,
                  description = desc,
                  trackIds = chosen.take(targetN),
                  generatedByAi = true,
                )
              } else null
            }.getOrNull()

          if (aiDraft != null) return@runCatching aiDraft
        }

        // Deterministic local fallback when offline or without API key
        buildLocalSmartPlaylist(prompt, targetN, catalog)
      }
    }

  private fun buildLocalSmartPlaylist(
    prompt: String,
    targetN: Int,
    catalog: List<TrackEntity>,
  ): AiPlaylistDraft {
    val tokens = prompt.lowercase().split(" ", ",", "，", "、").filter { it.length >= 2 }
    val wantHighEnergy =
      prompt.contains("运动", true) || prompt.contains("高能", true) ||
        prompt.contains("workout", true) || prompt.contains("energetic", true) ||
        prompt.contains("ワークアウト", true)
    val wantChill =
      prompt.contains("深夜", true) || prompt.contains("安静", true) ||
        prompt.contains("chill", true) || prompt.contains("ambient", true) ||
        prompt.contains("チル", true) || prompt.contains("night", true)

    val scored =
      catalog.sortedByDescending { t ->
        var score = 0
        val hay = "${t.title} ${t.artist} ${t.album} ${t.genre}".lowercase()
        tokens.forEach { tk -> if (hay.contains(tk)) score += 30 }
        val bpm = t.bpm ?: 105.0
        if (wantHighEnergy && bpm >= 115.0) score += 20
        if (wantChill && bpm <= 108.0) score += 20
        if (t.isFavorite) score += 10
        score
      }

    val picked = scored.take(targetN).map { it.id }
    val cleanTitle = prompt.trim().take(16).ifBlank { "Aura Smart Mix" }
    return AiPlaylistDraft(
      name = cleanTitle,
      description = prompt.trim(),
      trackIds = picked,
      generatedByAi = false,
    )
  }

  // --- Multi-Protocol LLM Completion Helper ---

  private fun callChatCompletion(
    profile: AiProviderProfile,
    systemPrompt: String,
    userPrompt: String,
  ): String {
    val base = profile.baseUrl.trim().trimEnd('/')
    val key = profile.apiKey.trim()
    val model = profile.selectedModel.trim().ifBlank { profile.presetType.defaultModel }

    return when (profile.protocol) {
      AiProtocol.OPENAI_COMPATIBLE -> {
        val url =
          if (base.endsWith("/chat/completions")) base
          else "$base/chat/completions"
        val bodyJson =
          buildJsonObject {
            put("model", model)
            put("temperature", 0.3)
            put(
              "messages",
              buildJsonArray {
                add(buildJsonObject { put("role", "system"); put("content", systemPrompt) })
                add(buildJsonObject { put("role", "user"); put("content", userPrompt) })
              },
            )
          }
        val reqBuilder =
          Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
        if (key.isNotEmpty()) {
          reqBuilder.header("Authorization", "Bearer $key")
        }
        val raw = executeRequest(reqBuilder.build())
        val root = json.parseToJsonElement(raw).jsonObject
        root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
          ?.get("message")?.jsonObject
          ?.get("content")?.jsonPrimitive?.contentOrNull
          ?: error("Invalid OpenAI response")
      }

      AiProtocol.ANTHROPIC -> {
        val url =
          if (base.endsWith("/messages")) base
          else "$base/messages"
        val bodyJson =
          buildJsonObject {
            put("model", model)
            put("max_tokens", 2048)
            put("system", systemPrompt)
            put(
              "messages",
              buildJsonArray {
                add(buildJsonObject { put("role", "user"); put("content", userPrompt) })
              },
            )
          }
        val req =
          Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .header("x-api-key", key)
            .header("anthropic-version", "2023-06-01")
            .build()
        val raw = executeRequest(req)
        val root = json.parseToJsonElement(raw).jsonObject
        root["content"]?.jsonArray?.firstOrNull()?.jsonObject
          ?.get("text")?.jsonPrimitive?.contentOrNull
          ?: error("Invalid Claude response")
      }

      AiProtocol.GEMINI -> {
        val cleanModel = model.removePrefix("models/")
        val url = "$base/models/$cleanModel:generateContent?key=$key"
        val bodyJson =
          buildJsonObject {
            put(
              "systemInstruction",
              buildJsonObject {
                put("parts", buildJsonArray { add(buildJsonObject { put("text", systemPrompt) }) })
              },
            )
            put(
              "contents",
              buildJsonArray {
                add(
                  buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray { add(buildJsonObject { put("text", userPrompt) }) })
                  }
                )
              },
            )
            put(
              "generationConfig",
              buildJsonObject {
                put("temperature", 0.3)
                put("responseMimeType", "application/json")
              },
            )
          }
        val req =
          Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = executeRequest(req)
        val root = json.parseToJsonElement(raw).jsonObject
        root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
          ?.get("content")?.jsonObject
          ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
          ?.get("text")?.jsonPrimitive?.contentOrNull
          ?: error("Invalid Gemini response")
      }
    }
  }

  private fun executeRequest(request: Request): String {
    client.newCall(request).execute().use { resp ->
      val body = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        val snippet = body.take(240).ifBlank { resp.message }
        error("HTTP ${resp.code}: $snippet")
      }
      return body
    }
  }

  private fun extractJsonObjectString(raw: String): String {
    val trimmed = raw.trim()
    val start = trimmed.indexOf('{')
    val end = trimmed.lastIndexOf('}')
    return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
  }

  private fun sanitizeFileName(raw: String): String =
    raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)

  // --- Real-Time SSE Streaming Song Chat (OpenAI / Anthropic / Gemini) ---

  fun isProfileConfigured(profile: AiProviderProfile?): Boolean {
    if (profile == null) return false
    val base = profile.baseUrl.trim()
    if (!base.startsWith("http://") && !base.startsWith("https://")) return false
    return profile.apiKey.trim().isNotEmpty() ||
      base.contains("localhost") ||
      base.contains("127.0.0.1")
  }

  fun streamSongChat(
    profile: AiProviderProfile?,
    systemPrompt: String,
    turns: List<ChatStreamTurn>,
  ): Flow<StreamChatEvent> =
    callbackFlow<StreamChatEvent> {
      if (profile == null || !isProfileConfigured(profile)) {
        trySend(StreamChatEvent.Failure(ChatStreamError.UnconfiguredKey))
        close()
        awaitClose { }
        return@callbackFlow
      }

      val request =
        runCatching { buildStreamingChatRequest(profile, systemPrompt, turns) }.getOrElse { ex ->
          trySend(StreamChatEvent.Failure(ChatStreamError.ProtocolError(ex.localizedMessage ?: "Invalid request")))
          close()
          awaitClose { }
          return@callbackFlow
        }

      val call = client.newCall(request)
      try {
        call.execute().use { resp ->
          if (!resp.isSuccessful) {
            val errBody = runCatching { resp.body?.string().orEmpty().take(240) }.getOrDefault("")
            val mapped =
              when (resp.code) {
                401, 403 -> ChatStreamError.Unauthorized("HTTP ${resp.code}: $errBody")
                404 -> ChatStreamError.ModelNotFound("HTTP 404: $errBody")
                429 -> ChatStreamError.RateLimited("HTTP 429: $errBody")
                else -> ChatStreamError.ProtocolError("HTTP ${resp.code}: $errBody")
              }
            trySend(StreamChatEvent.Failure(mapped))
            close()
            return@use
          }

          val source = resp.body?.source()
          if (source == null) {
            trySend(StreamChatEvent.Failure(ChatStreamError.ProtocolError("Empty response stream")))
            close()
            return@use
          }

          while (!call.isCanceled() && !source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            val trimmed = line.trim()
            if (!trimmed.startsWith("data:")) continue
            val payload = trimmed.removePrefix("data:").trim()
            if (payload.isEmpty()) continue
            if (payload == "[DONE]") break

            val chunkText =
              when (profile.protocol) {
                AiProtocol.OPENAI_COMPATIBLE -> parseOpenAiSseDataLine(payload)
                AiProtocol.ANTHROPIC -> parseAnthropicSseDataLine(payload)
                AiProtocol.GEMINI -> parseGeminiSseDataLine(payload)
              }
            if (!chunkText.isNullOrEmpty()) {
              trySend(StreamChatEvent.Delta(chunkText))
            }
          }
          if (!call.isCanceled()) {
            trySend(StreamChatEvent.Done)
          }
          close()
        }
      } catch (t: Throwable) {
        if (!call.isCanceled()) {
          trySend(StreamChatEvent.Failure(ChatStreamError.NetworkError(t.localizedMessage ?: "Stream interrupted")))
        }
        close()
      }

      awaitClose {
        runCatching { call.cancel() }
      }
    }.flowOn(Dispatchers.IO)

  private fun buildStreamingChatRequest(
    profile: AiProviderProfile,
    systemPrompt: String,
    turns: List<ChatStreamTurn>,
  ): Request {
    val base = profile.baseUrl.trim().trimEnd('/')
    val key = profile.apiKey.trim()
    val model = profile.selectedModel.trim().ifBlank { profile.presetType.defaultModel }
    val safeTurns = if (turns.isEmpty()) listOf(ChatStreamTurn("user", "Hello")) else turns

    return when (profile.protocol) {
      AiProtocol.OPENAI_COMPATIBLE -> {
        val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val bodyJson =
          buildJsonObject {
            put("model", model)
            put("stream", true)
            put("temperature", 0.6)
            put(
              "messages",
              buildJsonArray {
                if (systemPrompt.isNotBlank()) {
                  add(buildJsonObject { put("role", "system"); put("content", systemPrompt) })
                }
                safeTurns.forEach { t ->
                  add(buildJsonObject { put("role", t.role); put("content", t.content) })
                }
              },
            )
          }
        val b =
          Request.Builder()
            .url(url)
            .header("Accept", "text/event-stream")
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
        if (key.isNotEmpty()) b.header("Authorization", "Bearer $key")
        b.build()
      }

      AiProtocol.ANTHROPIC -> {
        val url = if (base.endsWith("/messages")) base else "$base/messages"
        val bodyJson =
          buildJsonObject {
            put("model", model)
            put("max_tokens", 2048)
            put("stream", true)
            if (systemPrompt.isNotBlank()) put("system", systemPrompt)
            put(
              "messages",
              buildJsonArray {
                safeTurns.forEach { t ->
                  val role = if (t.role == "assistant") "assistant" else "user"
                  add(buildJsonObject { put("role", role); put("content", t.content) })
                }
              },
            )
          }
        Request.Builder()
          .url(url)
          .header("Accept", "text/event-stream")
          .header("x-api-key", key)
          .header("anthropic-version", "2023-06-01")
          .post(bodyJson.toString().toRequestBody(jsonMediaType))
          .build()
      }

      AiProtocol.GEMINI -> {
        val cleanModel = model.removePrefix("models/")
        val url = "$base/models/$cleanModel:streamGenerateContent?alt=sse&key=$key"
        val bodyJson =
          buildJsonObject {
            if (systemPrompt.isNotBlank()) {
              put(
                "systemInstruction",
                buildJsonObject {
                  put("parts", buildJsonArray { add(buildJsonObject { put("text", systemPrompt) }) })
                },
              )
            }
            put(
              "contents",
              buildJsonArray {
                safeTurns.forEach { t ->
                  val role = if (t.role == "assistant") "model" else "user"
                  add(
                    buildJsonObject {
                      put("role", role)
                      put("parts", buildJsonArray { add(buildJsonObject { put("text", t.content) }) })
                    }
                  )
                }
              },
            )
            put("generationConfig", buildJsonObject { put("temperature", 0.6) })
          }
        Request.Builder()
          .url(url)
          .header("Accept", "text/event-stream")
          .post(bodyJson.toString().toRequestBody(jsonMediaType))
          .build()
      }
    }
  }

  private suspend fun <T> Task<T>.awaitTask(): T =
    suspendCancellableCoroutine { cont ->
      addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
      }
      addOnFailureListener { ex ->
        if (cont.isActive) cont.resumeWithException(ex)
      }
      addOnCanceledListener {
        if (cont.isActive) cont.cancel()
      }
    }

  companion object {
    private val sseJson = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseOpenAiSseDataLine(dataPayload: String): String? {
      if (dataPayload.isBlank() || dataPayload == "[DONE]") return null
      return runCatching {
        val obj = sseJson.parseToJsonElement(dataPayload).jsonObject
        val choice = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@runCatching null
        val deltaText = choice["delta"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
        deltaText ?: choice["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
      }.getOrNull()
    }

    fun parseAnthropicSseDataLine(dataPayload: String): String? {
      if (dataPayload.isBlank()) return null
      return runCatching {
        val obj = sseJson.parseToJsonElement(dataPayload).jsonObject
        val type = obj["type"]?.jsonPrimitive?.contentOrNull
        when (type) {
          "content_block_delta" -> obj["delta"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
          "content_block_start" -> obj["content_block"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
          else -> obj["delta"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
        }
      }.getOrNull()
    }

    fun parseGeminiSseDataLine(dataPayload: String): String? {
      if (dataPayload.isBlank()) return null
      return runCatching {
        val obj = sseJson.parseToJsonElement(dataPayload).jsonObject
        val parts =
          obj["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?: return@runCatching null
        parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
          .joinToString("")
          .takeIf { it.isNotEmpty() }
      }.getOrNull()
    }
  }
}
