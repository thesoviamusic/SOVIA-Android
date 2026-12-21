package com.sovia.music.playback

import org.json.JSONObject

/** Preserves the existing preferences JSON wire format. Invalid entries are ignored. */
internal object DownloadMarkCodec {
    fun decode(stored: String?): Map<String, Long> {
        if (stored.isNullOrBlank()) return emptyMap()
        val objectValue = try { JSONObject(stored) } catch (_: Exception) { return emptyMap() }
        val result = linkedMapOf<String, Long>()
        val keys = objectValue.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = objectValue.opt(key)
            val mark = when (value) {
                is Number -> value.toString().toLongOrNull()
                is String -> value.toLongOrNull()
                else -> null
            }
            if (key.isNotBlank() && mark != null && mark >= 0L) result[key] = mark
        }
        return result
    }
    fun encode(marks: Map<String, Long>): String = JSONObject().apply {
        marks.forEach { (id, mark) -> if (id.isNotBlank() && mark >= 0L) put(id, mark) }
    }.toString()
}
