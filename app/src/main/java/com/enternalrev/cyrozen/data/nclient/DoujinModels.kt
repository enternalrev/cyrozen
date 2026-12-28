package com.enternalrev.cyrozen.data.nclient

data class DoujinGallery(
    val id: Int,
    val mediaId: String,
    val title: String,
    val thumbUrl: String,
    val numPages: Int = 0,
)

data class DoujinTag(
    val name: String,
    val type: String,
)

data class DoujinDetail(
    val id: Int,
    val mediaId: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String,
    val numPages: Int,
    val favorites: Int,
    val tags: List<DoujinTag>,
    val pages: List<String>,
)

enum class DoujinSort(val param: String?, val label: String) {
    RECENT(null, "RECENT"),
    POPULAR_TODAY("popular-today", "TODAY"),
    POPULAR_WEEK("popular-week", "WEEK"),
    POPULAR_ALL("popular", "ALL TIME"),
}

object DoujinTags {
    val PRESETS = listOf(
        "All" to "",
        "Big Boobs" to "tag:\"big breasts\"",
        "Black Skin" to "tag:\"dark skin\"",
        "Full Color" to "tag:\"full color\"",
        "Uncensored" to "tag:uncensored",
        "MILF" to "tag:milf",
        "Sole Female" to "tag:\"sole female\"",
        "Stockings" to "tag:stockings",
        "Ahegao" to "tag:ahegao",
        "Schoolgirl" to "tag:\"schoolgirl uniform\"",
        "Yuri" to "tag:yuri",
        "Catgirl" to "tag:catgirl",
        "Maid" to "tag:maid",
        "Elf" to "tag:elf",
        "English" to "language:english",
    )
}
