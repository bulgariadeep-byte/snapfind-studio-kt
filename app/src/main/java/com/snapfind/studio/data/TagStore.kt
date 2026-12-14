package com.snapfind.studio.data

import android.content.Context
import android.content.SharedPreferences

class TagStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): Map<Long, String> {
        val out = mutableMapOf<Long, String>()
        for ((key, value) in prefs.all) {
            val id = key.toLongOrNull()
            val tag = value as? String
            if (id != null && !tag.isNullOrBlank()) {
                out[id] = tag.trim()
            }
        }
        return out
    }

    fun saveTag(mediaId: Long, rawTag: String): Map<Long, String> {
        val cleaned = rawTag.trim()
        if (cleaned.isEmpty()) {
            prefs.edit().remove(mediaId.toString()).apply()
        } else {
            prefs.edit().putString(mediaId.toString(), cleaned).apply()
        }
        return loadAll()
    }

    fun clearTag(mediaId: Long): Map<Long, String> {
        prefs.edit().remove(mediaId.toString()).apply()
        return loadAll()
    }

    companion object {
        private const val PREFS_NAME = "snapfind_studio_tags_v3"
    }
}
