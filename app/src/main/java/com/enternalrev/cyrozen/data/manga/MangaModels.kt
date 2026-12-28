package com.enternalrev.cyrozen.data.manga

data class MangaItem(
    val id: String,
    val title: String,
    val description: String,
    val coverUrl: String,
    val status: String,
    val originalLanguage: String,
    val tags: List<String>,
) {
    val typeLabel: String
        get() = when (originalLanguage) {
            "ko" -> "MANHWA"
            "zh", "zh-hk" -> "MANHUA"
            "ja" -> "MANGA"
            else -> originalLanguage.uppercase()
        }
}

data class MangaChapter(
    val id: String,
    val chapter: String,
    val title: String,
    val language: String,
    val pagesCount: Int,
) {
    val displayTitle: String
        get() = buildString {
            if (chapter.isNotBlank()) append("CH. ").append(chapter) else append("CHAPTER")
            if (title.isNotBlank()) append(" · ").append(title)
        }
}

enum class MangaFilter(val langCode: String?, val label: String) {
    ALL(null, "ALL"),
    MANGA("ja", "MANGA"),
    MANHWA("ko", "MANHWA"),
    MANHUA("zh", "MANHUA"),
}
