package com.enternalrev.cyrozen.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class SavedBookmark(
    val id: String,
    val kind: String, // "video", "eporner", "manga", "doujin"
    val title: String,
    val thumbUrl: String,
    val subtitle: String = "",
)

@Serializable
data class DownloadedVideo(
    val id: String,
    val title: String,
    val filePath: String,
    val thumbUrl: String = "",
    val sizeBytes: Long = 0L,
)

class CyrozenPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("cyrozen_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _isDark = MutableStateFlow(prefs.getBoolean(KEY_DARK, true))
    val isDark: StateFlow<Boolean> = _isDark.asStateFlow()

    private val _verticalReader = MutableStateFlow(prefs.getBoolean(KEY_VERTICAL, true))
    val verticalReader: StateFlow<Boolean> = _verticalReader.asStateFlow()

    private val _safeMode = MutableStateFlow(prefs.getBoolean(KEY_SAFE_MODE, false))
    val safeMode: StateFlow<Boolean> = _safeMode.asStateFlow()

    private val _bookmarks = MutableStateFlow(loadBookmarks())
    val bookmarks: StateFlow<List<SavedBookmark>> = _bookmarks.asStateFlow()

    private val _downloads = MutableStateFlow(loadDownloads())
    val downloads: StateFlow<List<DownloadedVideo>> = _downloads.asStateFlow()

    fun toggleDark() {
        val next = !_isDark.value
        _isDark.value = next
        prefs.edit().putBoolean(KEY_DARK, next).apply()
    }

    fun setVerticalReader(vertical: Boolean) {
        _verticalReader.value = vertical
        prefs.edit().putBoolean(KEY_VERTICAL, vertical).apply()
    }

    fun toggleSafeMode() {
        val next = !_safeMode.value
        _safeMode.value = next
        prefs.edit().putBoolean(KEY_SAFE_MODE, next).apply()
    }

    fun toggleBookmark(item: SavedBookmark) {
        val current = _bookmarks.value.toMutableList()
        val idx = current.indexOfFirst { it.id == item.id && it.kind == item.kind }
        if (idx >= 0) current.removeAt(idx) else current.add(0, item)
        _bookmarks.value = current
        prefs.edit().putString(KEY_BOOKMARKS, json.encodeToString(current)).apply()
    }

    fun addDownload(video: DownloadedVideo) {
        val current = _downloads.value.filterNot { it.id == video.id }.toMutableList()
        current.add(0, video)
        _downloads.value = current
        prefs.edit().putString(KEY_DOWNLOADS, json.encodeToString(current)).apply()
    }

    fun removeDownload(video: DownloadedVideo) {
        runCatching { File(video.filePath).delete() }
        val current = _downloads.value.filterNot { it.id == video.id }
        _downloads.value = current
        prefs.edit().putString(KEY_DOWNLOADS, json.encodeToString(current)).apply()
    }

    private fun loadBookmarks(): List<SavedBookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedBookmark>>(raw) }.getOrDefault(emptyList())
    }

    private fun loadDownloads(): List<DownloadedVideo> {
        val raw = prefs.getString(KEY_DOWNLOADS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<DownloadedVideo>>(raw) }
            .getOrDefault(emptyList())
            .filter { File(it.filePath).exists() }
    }

    private companion object {
        const val KEY_DARK = "dark_theme"
        const val KEY_VERTICAL = "vertical_reader"
        const val KEY_SAFE_MODE = "safe_mode"
        const val KEY_BOOKMARKS = "bookmarks_json"
        const val KEY_DOWNLOADS = "downloads_json"
    }
}
