package com.vivi.browser.data.bookmark

import org.json.JSONArray
import org.json.JSONObject

data class BookmarkSyncRecord(
    val atMillis: Long,
    val trigger: String,
    val fileName: String,
    val bookmarkCount: Int,
    val success: Boolean,
    val detail: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("at", atMillis)
        put("trigger", trigger)
        put("file", fileName)
        put("count", bookmarkCount)
        put("success", success)
        put("detail", detail)
    }

    companion object {
        const val TRIGGER_MANUAL = "manual"
        const val TRIGGER_AUTO = "auto"

        fun fromJson(obj: JSONObject): BookmarkSyncRecord = BookmarkSyncRecord(
            atMillis = obj.optLong("at"),
            trigger = obj.optString("trigger", TRIGGER_MANUAL),
            fileName = obj.optString("file", ""),
            bookmarkCount = obj.optInt("count", 0),
            success = obj.optBoolean("success", false),
            detail = obj.optString("detail", ""),
        )

        fun parseList(raw: String?): List<BookmarkSyncRecord> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        add(fromJson(arr.getJSONObject(i)))
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun serializeList(records: List<BookmarkSyncRecord>): String {
            val arr = JSONArray()
            records.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}