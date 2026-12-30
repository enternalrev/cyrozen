package com.enternalrev.cyrozen.data.premium

import com.enternalrev.cyrozen.core.network.CyrozenHttp
import com.enternalrev.cyrozen.data.phtv.StreamSource
import com.enternalrev.cyrozen.data.phtv.VideoStreams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.net.URLEncoder

data class PremiumVideo(
    val id: String,
    val title: String,
    val url: String,
    val thumbUrl: String,
    val durationText: String,
)

enum class PremiumOrder(val path: String, val label: String) {
    LATEST("/latest-updates/", "NEW"),
    POPULAR("/most-popular/", "POPULAR"),
    TOP_RATED("/top-rated/", "RATED"),
}

object PremiumCategories {
    val PRESETS = listOf(
        "All" to "",
        "Big Boobs" to "big-tits",
        "Black Skin" to "ebony",
        "Asian" to "asian",
        "MILF" to "milf",
        "Anal" to "anal",
        "Blowjob" to "blowjob",
        "Lesbian" to "lesbian",
        "Creampie" to "creampie",
        "POV" to "pov",
        "Latina" to "latina",
        "Threesome" to "threesome",
        "4K" to "4k",
    )
}

class PremiumPornRepository {

    private val base = "https://www.freepornvideos.xxx"
    private val mp4Regex = Regex("""https?://[^\s"'<>]+?/get_file/[^\s"'<>]+?\.mp4/""")
    private val heightRegex = Regex("""_(\d+)m\.mp4""")
    private val idRegex = Regex("""/videos/(\d+)/""")

    suspend fun browse(
        order: PremiumOrder = PremiumOrder.LATEST,
        categorySlug: String = "",
        page: Int = 1,
    ): List<PremiumVideo> = withContext(Dispatchers.IO) {
        val url = when {
            categorySlug.isNotBlank() && page <= 1 -> "$base/categories/$categorySlug/"
            categorySlug.isNotBlank() -> "$base/categories/$categorySlug/$page/"
            page <= 1 -> "$base${order.path}"
            else -> "$base${order.path}$page/"
        }
        parseList(CyrozenHttp.getText(url, referer = "$base/", useCache = true))
    }

    suspend fun search(query: String, page: Int = 1): List<PremiumVideo> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim().replace(" ", "-"), "UTF-8")
        val url = if (page <= 1) "$base/search/$q/" else "$base/search/$q/$page/"
        parseList(CyrozenHttp.getText(url, referer = "$base/", useCache = true))
    }

    suspend fun resolveStreams(videoUrl: String, titleHint: String): VideoStreams = withContext(Dispatchers.IO) {
        val html = CyrozenHttp.getText(videoUrl, referer = "$base/")
        val doc = Jsoup.parse(html, base)
        val title = doc.selectFirst("h1")?.text()?.trim()?.ifBlank { titleHint } ?: titleHint

        val sources = mp4Regex.findAll(html)
            .map { it.value }
            .distinct()
            .map { url ->
                val h = heightRegex.find(url)?.groupValues?.get(1)?.toIntOrNull() ?: 720
                StreamSource(
                    qualityLabel = "${h}p",
                    height = h,
                    url = url,
                    isHls = false,
                )
            }
            .distinctBy { it.height }
            .sortedByDescending { it.height }
            .toList()

        VideoStreams(
            title = title,
            durationSeconds = 0,
            posterUrl = "",
            sources = sources,
        )
    }

    private fun parseList(html: String): List<PremiumVideo> {
        val doc = Jsoup.parse(html, base)
        val out = mutableListOf<PremiumVideo>()
        doc.select("div.item").forEach { el ->
            val link = el.selectFirst("a[href*=/videos/]") ?: return@forEach
            val url = link.absUrl("href")
            if (url.isBlank()) return@forEach
            val id = idRegex.find(url)?.groupValues?.get(1) ?: url.hashCode().toString()
            val img = el.selectFirst("img")
            val thumb = sequenceOf("data-src", "src", "data-original")
                .mapNotNull { attr -> img?.absUrl(attr)?.takeIf { it.startsWith("http") } }
                .firstOrNull()
                .orEmpty()
            val title = listOf(
                link.attr("title"),
                img?.attr("alt").orEmpty(),
                el.selectFirst("strong.title, .title")?.text().orEmpty(),
            ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            if (title.isBlank()) return@forEach
            val dur = el.selectFirst("span.duration")?.text()?.replace("Full Video", "", ignoreCase = true)?.trim().orEmpty()
            out += PremiumVideo(id = id, title = title, url = url, thumbUrl = thumb, durationText = dur)
        }
        return out
    }
}
