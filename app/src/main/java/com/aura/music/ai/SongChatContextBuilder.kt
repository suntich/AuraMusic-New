package com.aura.music.ai

import com.aura.lyrics.model.ParsedLyrics
import com.aura.music.comments.CommentItem
import com.aura.music.data.AppLanguage
import com.aura.music.data.ChatMessageEntity
import com.aura.music.data.TrackEntity

data class ChatStreamTurn(
  val role: String,
  val content: String,
)

object SongChatContextBuilder {
  private const val MAX_LYRICS_CHARS = 1500
  private const val MAX_COMMENTS = 10
  private const val MAX_COMMENT_CHARS = 120
  private const val MAX_HISTORY_TURNS = 14
  private const val MAX_HISTORY_CHARS = 6000

  fun buildSystemPrompt(
    track: TrackEntity,
    lyrics: ParsedLyrics?,
    hotComments: List<CommentItem>,
    language: AppLanguage,
  ): String {
    val lyricsText =
      lyrics?.lines
        ?.map { it.text.trim() }
        ?.filter { it.isNotEmpty() }
        ?.joinToString("\n")
        ?.take(MAX_LYRICS_CHARS)
        .orEmpty()

    val commentsText =
      hotComments
        .take(MAX_COMMENTS)
        .mapIndexed { idx, c ->
          val clean = c.content.replace('\n', ' ').trim().take(MAX_COMMENT_CHARS)
          "${idx + 1}. [${c.likeCount} likes] $clean"
        }
        .joinToString("\n")

    val header =
      when (language) {
        AppLanguage.ZH_CN ->
          "你是 AuraMusic 的音乐解读助手。请基于以下歌曲信息、歌词与精选评论回答用户提问，回答精炼、客观且富有音乐洞察力；不要捏造未提供的事实。"
        AppLanguage.EN ->
          "You are AuraMusic's music companion. Answer the user's questions thoughtfully and concisely using the song metadata, lyrics, and top listener comments below without fabricating unverified facts."
        AppLanguage.JA ->
          "あなたはAuraMusicの音楽アシスタントです。以下の楽曲情報・歌詞・人気コメントを参考に、事実を捏造せず簡潔かつ深く回答してください。"
      }

    return buildString {
      appendLine(header)
      appendLine()
      appendLine("## Track")
      appendLine("Title: ${track.title}")
      appendLine("Artist: ${track.artist}")
      if (track.album.isNotBlank()) appendLine("Album: ${track.album}")
      if (track.genre.isNotBlank()) appendLine("Genre: ${track.genre}")
      if (track.durationMs > 0L) appendLine("DurationSec: ${track.durationMs / 1000L}")
      if (lyricsText.isNotBlank()) {
        appendLine()
        appendLine("## Lyrics Excerpt")
        appendLine(lyricsText)
      }
      if (commentsText.isNotBlank()) {
        appendLine()
        appendLine("## Top Listener Comments")
        appendLine(commentsText)
      }
    }.trim()
  }

  fun buildConversationTurns(messages: List<ChatMessageEntity>): List<ChatStreamTurn> {
    val valid =
      messages
        .filter { (it.role == "user" || it.role == "assistant") && it.content.isNotBlank() && it.status != "ERROR" }
        .takeLast(MAX_HISTORY_TURNS)

    val out = ArrayList<ChatStreamTurn>(valid.size)
    var charBudget = MAX_HISTORY_CHARS
    for (msg in valid.asReversed()) {
      val trimmed = msg.content.trim()
      if (charBudget - trimmed.length < 0 && out.isNotEmpty()) break
      charBudget -= trimmed.length
      out.add(ChatStreamTurn(role = msg.role, content = trimmed))
    }
    return out.asReversed()
  }
}
