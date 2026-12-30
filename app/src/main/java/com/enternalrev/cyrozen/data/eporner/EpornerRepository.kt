package com.enternalrev.cyrozen.data.eporner

import com.enternalrev.cyrozen.core.network.CyrozenHttp
import com.enternalrev.cyrozen.data.phtv.StreamSource
import com.enternalrev.cyrozen.data.phtv.VideoStreams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder

data class EpornerVideo(
    val id: String,
    val title: String,
    val url: String,
    val thumbUrl: String,
    val durationText: String,
    val viewsText: String,
    val ratingText: String,
)

enum class EpornerOrder(val param: String, val label: String) {
    TOP_WEEKLY("top-weekly", "HOT"),
    MOST_POPULAR("most-popular", "POPULAR"),
    TOP_RATED("top-rated", "RATED"),
    LATEST("latest", "NEW"),
}

object EpornerCategories {
    val PRESETS = listOf(
        "All" to "all",
        "Big Boobs" to "big boobs",
        "Black Skin" to "ebony",
        "Asian" to "asian",
        "Japanese" to "japanese",
        "MILF" to "milf",
        "Amateur" to "amateur",
        "Lesbian" to "lesbian",
        "POV" to "pov",
        "Anal" to "anal",
        "Blowjob" to "blowjob",
        "4K UHD" to "4k",
        "Hentai" to "hentai",
        "Latina" to "latina",
        "Cosplay" to "cosplay",
    )
}

class EpornerRepository {

    suspend fun search(
        query: String = "all",
        page: Int = 1,
        order: EpornerOrder = EpornerOrder.MOST_POPULAR,
        perPage: Int = 100,
    ): List<EpornerVideo> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.ifBlank { "all" }, "UTF-8")
        val url = "https://www.eporner.com/api/v2/video/search/?query=$q&per_page=$perPage&page=$page&thumbsize=medium&order=${order.param}&gay=1&lq=1&format=json"
        val body = CyrozenHttp.getText(url, referer = "https://www.eporner.com/", useCache = true)
        val arr = JSONObject(body).optJSONArray("videos") ?: JSONArray()
        val out = ArrayList<EpornerVideo>(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.optJSONObject(i) ?: continue
            val id = v.optString("id")
            val pageUrl = v.optString("url")
            val title = v.optString("title")
            if (id.isBlank() || pageUrl.isBlank() || title.isBlank()) continue
            val thumb = v.optJSONObject("default_thumb")?.optString("src").orEmpty()
            val views = v.optLong("views", 0L)
            val viewsText = when {
                views >= 1_000_000 -> "${views / 1_000_000}M"
                views >= 1_000 -> "${views / 1_000}K"
                views > 0 -> views.toString()
                else -> ""
            }
            val rate = v.optString("rate", "").takeIf { it.isNotBlank() }?.let { "$it★" }.orEmpty()
            out += EpornerVideo(
                id = id,
                title = title,
                url = pageUrl,
                thumbUrl = thumb,
                durationText = v.optString("length_min", ""),
                viewsText = viewsText,
                ratingText = rate,
            )
        }
        out
    }

    suspend fun resolveStreams(videoUrl: String, titleHint: String): VideoStreams = withContext(Dispatchers.IO) {
        val html = CyrozenHttp.getText(videoUrl, referer = "https://www.eporner.com/")
        val doc = Jsoup.parse(html, "https://www.eporner.com/")
        val sources = mutableListOf<StreamSource>()
        val qualityRegex = Regex("""(\d+)p""")

        // Prefer h264 MP4s for broadest hardware decoder compatibility, then av1
        for (selector in listOf("span.download-h264 a", "span.download-av1 a")) {
            doc.select(selector).forEach { a ->
                val href = a.absUrl("href").ifBlank { a.attr("href") }
                if (href.isNotBlank()) {
                    val h = qualityRegex.find(href)?.groupValues?.get(1)?.toIntOrNull() ?: 480
                    val codec = if (selector.contains("av1")) " AV1" else ""
                    sources += StreamSource(
                        qualityLabel = "${h}p$codec",
                        height = h,
                        url = href,
                        isHls = false,
                    )
                }
            }
        }

        // Fallback: ld+json contentUrl
        var title = titleHint
        var poster = ""
        doc.select("script[type=application/ld+json]").forEach { script ->
            runCatching {
                val json = JSONObject(script.data())
                if (json.optString("@type").contains("VideoObject")) {
                    title = json.optString("name", title).ifBlank { title }
                    poster = json.optString("image", poster)
                    val contentUrl = json.optString("contentUrl")
                    if (contentUrl.isNotBlank() && sources.none { it.url == contentUrl }) {
                        sources += StreamSource("HD", 720, contentUrl, isHls = contentUrl.contains(".m3u8"))
                    }
                }
            }
        }

        val distinct = sources.distinctBy { it.url }
            .sortedWith(compareByDescending<StreamSource> { !it.qualityLabel.contains("AV1") }.thenByDescending { it.height })

        VideoStreams(
            title = title,
            durationSeconds = 0,
            posterUrl = poster,
            sources = distinct,
        )
    }
}
