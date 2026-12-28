package com.enternalrev.cyrozen.data.phtv

data class VideoItem(
    val viewkey: String,
    val title: String,
    val thumbUrl: String,
    val previewUrl: String = "",
    val durationText: String = "",
    val viewsText: String = "",
    val ratingText: String = "",
    val uploader: String = "",
)

data class StreamSource(
    val qualityLabel: String,
    val height: Int,
    val url: String,
    val isHls: Boolean = true,
)

data class VideoStreams(
    val title: String,
    val durationSeconds: Int,
    val posterUrl: String,
    val sources: List<StreamSource>,
) {
    val best: StreamSource? get() = sources.firstOrNull()
}

enum class VideoSort(val param: String, val label: String) {
    HOT("ht", "HOT"),
    MOST_VIEWED("mv", "TOP VIEWS"),
    TOP_RATED("tr", "RATED"),
    NEWEST("cm", "NEW"),
}

enum class VideoOrientation(
    val label: String,
    private val listBase: String,
    private val searchBase: String,
) {
    STRAIGHT("ALL", "/video", "/video/search"),
    LESBIAN("LESBIAN", "/lesbian/video", "/lesbian/video/search"),
    GAY("GAY", "/gay/video", "/gay/video/search"),
    TRANS("TRANS", "/transgender", "/transgender/video/search");

    fun homePath(sortParam: String, page: Int) = "$listBase?o=$sortParam&page=$page"
    fun categoryPath(id: String, sortParam: String, page: Int) = "$listBase?c=$id&o=$sortParam&page=$page"
    fun searchPath(encodedQuery: String, page: Int) = "$searchBase?search=$encodedQuery&page=$page"
}

data class VideoCategory(val id: String, val name: String, val searchQuery: String = "")

object VideoCategories {
    val POPULAR = listOf(
        VideoCategory("", "Trending"),
        VideoCategory("5", "Big Boobs"),
        VideoCategory("4", "Black Skin"),
        VideoCategory("1", "Asian"),
        VideoCategory("28", "Japanese"),
        VideoCategory("29", "MILF"),
        VideoCategory("3", "Amateur"),
        VideoCategory("27", "Lesbian"),
        VideoCategory("41", "POV"),
        VideoCategory("15", "Anal"),
        VideoCategory("13", "Blowjob"),
        VideoCategory("65", "Threesome"),
        VideoCategory("26", "Latina"),
        VideoCategory("33", "Cosplay"),
        VideoCategory("69", "Squirt"),
        VideoCategory("121", "Creampie"),
        VideoCategory("67", "Rough"),
        VideoCategory("73", "School"),
    )

    val HENTAI_TAGS = listOf(
        "All" to "hentai",
        "Big Boobs" to "hentai big boobs",
        "Black Skin" to "hentai dark skin",
        "Ebony" to "hentai ebony",
        "Uncensored" to "uncensored hentai",
        "3D / SFM" to "3d hentai",
        "MILF" to "hentai milf",
        "Ahegao" to "ahegao",
        "Cosplay" to "hentai cosplay",
        "Schoolgirl" to "hentai schoolgirl",
        "Elf / Fantasy" to "hentai elf",
        "Tentacles" to "tentacle hentai",
        "Yuri" to "yuri hentai",
        "Creampie" to "hentai creampie",
        "NTR" to "ntr hentai",
        "Maid" to "hentai maid",
        "Futanari" to "futanari",
    )
}
