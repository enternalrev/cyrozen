package com.enternalrev.cyrozen.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SavedBookmark(
    val id: String,
    val kind: String, // "video", "hentai", "manga", "doujin"
    val title: String,
    val thumbUrl: String,
    val subtitle: String = "",
)

class CyrozenPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("cyrozen_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _isDark = MutableStateFlow(prefs.getBoolean(KEY_DARK, true))
    val isDark: StateFlow<Boolean> = _isDark.asStateFlow()

    private val _verticalReader = MutableStateFlow(prefs.getBoolean(KEY_VERTICAL, true))
    val verticalReader: StateFlow<Boolean> = _verticalReader.asStateFlow()

    private val _bookmarks = MutableStateFlow(loadBookmarks())
    val bookmarks: StateFlow<List<SavedBookmark>> = _bookmarks.asStateFlow()

    fun toggleDark() {
        val next = !_isDark.value
        _isDark.value = next
        prefs.edit().putBoolean(KEY_DARK, next).apply()
    }

    fun setVerticalReader(vertical: Boolean) {
        _verticalReader.value = vertical
        prefs.edit().putBoolean(KEY_VERTICAL, vertical).apply()
    }

    fun toggleBookmark(item: SavedBookmark) {
        val current = _bookmarks.value.toMutableList()
        val idx = current.indexOfFirst { it.id == item.id && it.kind == item.kind }
        if (idx >= 0) current.removeAt(idx) else current.add(0, item)
        _bookmarks.value = current
        prefs.edit().putString(KEY_BOOKMARKS, json.encodeToString(current)).apply()
    }

    fun isBookmarked(kind: String, id: String): Boolean =
        _bookmarks.value.any { it.kind == kind && it.id == id }

    private fun loadBookmarks(): List<SavedBookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedBookmark>>(raw) }.getOrDefault(emptyList())
    }

    private companion object {
        const val KEY_DARK = "dark_theme"
        const val KEY_VERTICAL = "vertical_reader"
        const val KEY_BOOKMARKS = "bookmarks_json"
    }
}
