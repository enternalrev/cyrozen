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

data class MangaGenre(val id: String?, val label: String)

object MangaGenres {
    val ALL = listOf(
        MangaGenre(null, "Popular"),
        MangaGenre("391b0423-d847-456f-aff0-8b0cfc03066b", "Action"),
        MangaGenre("423e2eae-a7a2-4a8b-ac03-a8351462d71d", "Romance"),
        MangaGenre("cdc58593-87dd-415e-bbc0-2ec27bf404cc", "Fantasy"),
        MangaGenre("ace04997-f6bd-436e-b261-779182193d3d", "Isekai"),
        MangaGenre("4d32cc48-9f00-4cca-9b5a-a839f0764984", "Comedy"),
        MangaGenre("b9af3a63-f058-46de-a9a0-e0c13906197a", "Drama"),
        MangaGenre("cdad7e68-1419-41dd-bdce-27753074a640", "Horror"),
        MangaGenre("256c8bd9-4904-4360-bf4f-508a76d67183", "Sci-Fi"),
        MangaGenre("e5301a23-ebd9-49dd-a0cb-2add944c7fe9", "Slice of Life"),
        MangaGenre("aafb99c1-7f60-43fa-b75f-fc9502ce29c7", "Harem"),
        MangaGenre("799c202e-7daa-44eb-9cf7-8a3c0441531e", "Martial Arts"),
        MangaGenre("eabc5b4c-6aff-42f3-b657-3e90cbd00b75", "Supernatural"),
        MangaGenre("3b60b75c-a2d7-4860-ab56-05f391bb889c", "Psychological"),
    )
}
