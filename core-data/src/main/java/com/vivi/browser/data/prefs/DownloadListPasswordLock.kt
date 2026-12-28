package com.vivi.browser.data.prefs

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

object DownloadListPasswordLock {

    const val MIN_PASSWORD_LENGTH = 4
    const val TRUST_WINDOW_MS = 10 * 60 * 1000L

    val securityQuestions: List<Pair<String, String>> = listOf(
        "pet" to "你的第一只宠物叫什么？",
        "city" to "你出生的城市是？",
        "school" to "你的小学名称是？",
        "food" to "你最喜欢的食物是？",
        "book" to "你印象最深的一本书是？",
    )

    fun questionLabel(questionId: String): String =
        securityQuestions.firstOrNull { it.first == questionId }?.second ?: "密保问题"

    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hash(secret: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt\u0000$secret".toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun verify(secret: String, salt: String?, storedHash: String?): Boolean {
        if (salt.isNullOrBlank() || storedHash.isNullOrBlank()) return false
        return hash(secret, salt) == storedHash
    }

    fun normalizeAnswer(answer: String): String =
        answer.trim().lowercase(Locale.ROOT)
}