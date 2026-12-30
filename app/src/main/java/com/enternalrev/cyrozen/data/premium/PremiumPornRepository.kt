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
    val viewsText: String = "",
)

data class PremiumChannel(
    val slug: String,
    val name: String,
)

data class PremiumModel(
    val slug: String,
    val name: String,
    val avatarUrl: String = "",
    val videoCount: String = "",
)

enum class PremiumOrder(val path: String, val searchSuffix: String, val label: String) {
    LATEST("/latest-updates/", "", "NEW"),
    POPULAR("/most-popular/", "most-popular/", "POPULAR"),
    TOP_RATED("/top-rated/", "top-rated/", "RATED"),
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

    val FEATURED_CHANNELS = listOf(
        PremiumChannel("", "All Channels"),
        PremiumChannel("brazzers2", "Brazzers"),
        PremiumChannel("naughty-america", "Naughty America"),
        PremiumChannel("blacked", "Blacked"),
        PremiumChannel("blacked-raw", "Blacked Raw"),
        PremiumChannel("tushy", "Tushy"),
        PremiumChannel("vixen", "Vixen"),
        PremiumChannel("bang", "Bang"),
        PremiumChannel("reality-kings", "Reality Kings"),
        PremiumChannel("bangbros", "BangBros"),
        PremiumChannel("team-skeet", "TeamSkeet"),
        PremiumChannel("sexmex", "SexMex"),
        PremiumChannel("sexart", "SexArt"),
        PremiumChannel("ftvgirls", "FTV Girls"),
        PremiumChannel("wow-girls", "WOW Girls"),
        PremiumChannel("lustery", "Lustery"),
        PremiumChannel("mature-nl", "Mature NL"),
        PremiumChannel("deeper", "Deeper"),
        PremiumChannel("pure-taboo", "Pure Taboo"),
        PremiumChannel("jules-jordan", "Jules Jordan"),
        PremiumChannel("evil-angel", "Evil Angel"),
    )
}

class PremiumPornRepository {

    private val base = "https://www.freepornvideos.xxx"
    private val mp4Regex = Regex("""https?://[^\s"'<>]+?/get_file/[^\s"'<>]+?\.mp4/""")
    private val heightRegex = Regex("""_(\d+)m\.mp4""")
    private val idRegex = Regex("""/videos/(\d+)/""")
    private val siteSlugRegex = Regex("""/sites/([a-z0-9-]+)/?$""")
    private val modelSlugRegex = Regex("""/models/([a-z0-9-]+)/?$""")
    private val ignoredSlugs = setOf("title-az", "title-za", "top-rated", "total-videos")

    suspend fun browse(
        order: PremiumOrder = PremiumOrder.LATEST,
        categorySlug: String = "",
        channelSlug: String = "",
        modelSlug: String = "",
        page: Int = 1,
    ): List<PremiumVideo> = withContext(Dispatchers.IO) {
        val url = when {
            modelSlug.isNotBlank() -> pagedSectionUrl("$base/models/$modelSlug/", order, page)
            channelSlug.isNotBlank() -> pagedSectionUrl("$base/sites/$channelSlug/", order, page)
            categorySlug.isNotBlank() -> pagedSectionUrl("$base/categories/$categorySlug/", order, page)
            page <= 1 -> "$base${order.path}"
            else -> "$base${order.path}$page/"
        }
        parseList(CyrozenHttp.getText(url, referer = "$base/", useCache = true))
    }

    private fun pagedSectionUrl(sectionBase: String, order: PremiumOrder, page: Int): String = when {
        order == PremiumOrder.POPULAR && page <= 1 -> "${sectionBase}most-popular/"
        order == PremiumOrder.POPULAR -> "${sectionBase}most-popular/$page/"
        order == PremiumOrder.TOP_RATED && page <= 1 -> "${sectionBase}top-rated/"
        order == PremiumOrder.TOP_RATED -> "${sectionBase}top-rated/$page/"
        page <= 1 -> sectionBase
        else -> "$sectionBase$page/"
    }

    suspend fun search(
        query: String,
        order: PremiumOrder = PremiumOrder.POPULAR,
        page: Int = 1,
    ): List<PremiumVideo> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim().replace(Regex("""\s+"""), "-"), "UTF-8")
        val suffix = order.searchSuffix
        val url = if (page <= 1) "$base/search/$q/$suffix" else "$base/search/$q/$suffix$page/"
        parseList(CyrozenHttp.getText(url, referer = "$base/", useCache = true))
    }

    suspend fun fetchAllChannels(maxPages: Int = 12): List<PremiumChannel> = withContext(Dispatchers.IO) {
        val out = LinkedHashMap<String, PremiumChannel>()
        for (p in 1..maxPages) {
            val url = if (p == 1) "$base/sites/total-videos/" else "$base/sites/total-videos/$p/"
            val html = runCatching { CyrozenHttp.getText(url, referer = "$base/", useCache = true) }.getOrNull() ?: break
            val doc = Jsoup.parse(html, base)
            var foundOnPage = 0
            // Parse only the site listing items, ignoring navigation "See all" links
            val anchors = doc.select("div.list-channels a[href*=/sites/], div.list-sponsors a[href*=/sites/], div.item a[href*=/sites/], a[href*=/sites/]")
            anchors.forEach { a ->
                val href = a.absUrl("href")
                val slug = siteSlugRegex.find(href)?.groupValues?.get(1) ?: return@forEach
                if (slug in ignoredSlugs || slug.all { it.isDigit() }) return@forEach
                val rawName = a.attr("title")
                    .ifBlank { a.selectFirst("strong, .title, span")?.text().orEmpty() }
                    .ifBlank { a.text() }
                    .trim()
                if (rawName.startsWith("see all", ignoreCase = true) || rawName.startsWith("view all", ignoreCase = true)) {
                    return@forEach
                }
                val cleanName = rawName.replace(Regex("""\s+\d+\s+videos?$""", RegexOption.IGNORE_CASE), "").trim()
                    .ifBlank { slug.replace("-", " ").replaceFirstChar { it.uppercase() } }
                if (slug !in out) {
                    out[slug] = PremiumChannel(slug, cleanName)
                    foundOnPage++
                }
            }
            if (foundOnPage == 0) break
        }
        out.values.toList()
    }

    suspend fun fetchModels(query: String = "", page: Int = 1): List<PremiumModel> = withContext(Dispatchers.IO) {
        val url = when {
            query.isNotBlank() -> "$base/models/?q=${URLEncoder.encode(query.trim(), "UTF-8")}"
            page <= 1 -> "$base/models/"
            else -> "$base/models/$page/"
        }
        val html = CyrozenHttp.getText(url, referer = "$base/", useCache = true)
        val doc = Jsoup.parse(html, base)
        val out = LinkedHashMap<String, PremiumModel>()
        val cards = doc.select("#custom_list_models_models_list_items a.item, div.list-models a.item")
        cards.forEach { a ->
            val href = a.absUrl("href")
            val slug = modelSlugRegex.find(href)?.groupValues?.get(1) ?: return@forEach
            val name = a.attr("title").ifBlank { a.selectFirst("strong, .title")?.text().orEmpty() }.ifBlank { a.text() }.trim()
            if (name.isBlank() || name.startsWith("see all", ignoreCase = true)) return@forEach
            val img = a.selectFirst("img")
            val avatar = sequenceOf("data-original", "data-src", "src")
                .mapNotNull { attr -> img?.absUrl(attr)?.takeIf { it.startsWith("http") && !it.startsWith("data:") } }
                .firstOrNull()
                .orEmpty()
            val count = a.selectFirst(".videos")?.text()?.trim().orEmpty()
            if (slug !in out) {
                out[slug] = PremiumModel(slug = slug, name = name, avatarUrl = avatar, videoCount = count)
            }
        }
        val qLower = query.trim().lowercase()
        val list = out.values.toList()
        if (qLower.isBlank()) list
        else list.sortedByDescending { it.name.lowercase().contains(qLower) }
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
        val containers = doc.select("div.margin-fix:not([id*=watched_right_now])")
        val items = if (containers.isNotEmpty()) containers.select("div.item") else doc.select("div.item")
        val out = mutableListOf<PremiumVideo>()
        items.forEach { el ->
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
            val views = el.selectFirst(".views")?.text()?.trim().orEmpty()
            out += PremiumVideo(id = id, title = title, url = url, thumbUrl = thumb, durationText = dur, viewsText = views)
        }
        return out
    }
}
