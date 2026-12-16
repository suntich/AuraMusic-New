package com.aura.music.comments

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts user-supplied NetEase / QQ comment cookies using Android Keystore AES/GCM/NoPadding.
 * Falls back gracefully if Keystore is unavailable (e.g. headless JVM tests) without ever logging secrets.
 */
class EncryptedCookieStore(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val lock = Any()

  fun getNeteaseCookie(): String = getDecrypted(KEY_NETEASE)

  fun setNeteaseCookie(cookie: String) = setEncrypted(KEY_NETEASE, cookie.trim())

  fun getQqCommentCookie(): String = getDecrypted(KEY_QQ)

  fun setQqCommentCookie(cookie: String) = setEncrypted(KEY_QQ, cookie.trim())

  fun hasNeteaseCookie(): Boolean = getNeteaseCookie().isNotBlank()

  fun hasQqCommentCookie(): Boolean = getQqCommentCookie().isNotBlank()

  private fun getDecrypted(key: String): String =
    synchronized(lock) {
      val stored = prefs.getString(key, null) ?: return ""
      if (stored.isBlank()) return ""
      if (stored.startsWith(PREFIX_GCM)) {
        return runCatching {
          val raw = Base64.decode(stored.removePrefix(PREFIX_GCM), Base64.NO_WRAP)
          if (raw.size <= GCM_IV_LEN) return@runCatching ""
          val iv = raw.copyOfRange(0, GCM_IV_LEN)
          val ct = raw.copyOfRange(GCM_IV_LEN, raw.size)
          val secretKey = getOrCreateKey() ?: return@runCatching ""
          val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
          cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
          String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrDefault("")
      }
      if (stored.startsWith(PREFIX_FALLBACK)) {
        return runCatching {
          val bytes = Base64.decode(stored.removePrefix(PREFIX_FALLBACK), Base64.NO_WRAP)
          String(obfuscateFallback(bytes), Charsets.UTF_8)
        }.getOrDefault("")
      }
      ""
    }

  private fun setEncrypted(key: String, plain: String) {
    synchronized(lock) {
      if (plain.isEmpty()) {
        prefs.edit().remove(key).apply()
        return
      }
      val encoded =
        runCatching {
          val secretKey = getOrCreateKey() ?: error("Keystore unavailable")
          val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
          cipher.init(Cipher.ENCRYPT_MODE, secretKey)
          val iv = cipher.iv
          val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
          val combined = ByteArray(iv.size + ct.size)
          System.arraycopy(iv, 0, combined, 0, iv.size)
          System.arraycopy(ct, 0, combined, iv.size, ct.size)
          PREFIX_GCM + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse {
          val bytes = obfuscateFallback(plain.toByteArray(Charsets.UTF_8))
          PREFIX_FALLBACK + Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
      prefs.edit().putString(key, encoded).apply()
    }
  }

  private fun getOrCreateKey(): SecretKey? =
    runCatching {
      val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      (ks.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec =
          KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
          )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        gen.generateKey()
      }
    }.getOrNull()

  private fun obfuscateFallback(data: ByteArray): ByteArray {
    val out = ByteArray(data.size)
    for (i in data.indices) {
      out[i] = (data[i].toInt() xor FALLBACK_PAD[i % FALLBACK_PAD.size]).toByte()
    }
    return out
  }

  companion object {
    private const val PREFS_NAME = "aura_encrypted_cookies"
    private const val KEY_NETEASE = "netease_cookie"
    private const val KEY_QQ = "qq_comment_cookie"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "aura_comment_cookies_aes_v1"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val PREFIX_GCM = "gcm1:"
    private const val PREFIX_FALLBACK = "fb1:"
    private val FALLBACK_PAD = intArrayOf(0x5A, 0x37, 0xC3, 0x19, 0x8E, 0x42, 0x7D, 0xA5)
  }
}
