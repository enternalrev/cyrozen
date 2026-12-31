package com.enternalrev.cyrozen.data.hentaiser

import android.util.Base64
import com.enternalrev.cyrozen.core.network.CyrozenHttp
import com.enternalrev.cyrozen.data.phtv.StreamSource
import com.enternalrev.cyrozen.data.phtv.VideoStreams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException

data class HentaiserVideo(
    val gid: String,
    val title: String,
    val coverUrl: String,
    val views: Long,
    val rating: String,
) {
    val viewsText: String
        get() = when {
            views >= 1_000_000 -> "${views / 1_000_000}M"
            views >= 1_000 -> "${views / 1_000}K"
            views > 0 -> views.toString()
            else -> ""
        }
}

enum class HentaiserSort(val label: String) {
    HOT("HOT"),
    LATEST("LATEST"),
    TOP_VIEWS("TOP VIEWS"),
}

object HentaiserTags {
    val PRESETS = listOf(
        "All" to "",
        "Big Boobs" to "large-breasts",
        "Dark Skin" to "dark-skin",
        "Uncensored" to "uncensored",
        "MILF" to "milf",
        "Ahegao" to "ahegao",
        "Futa" to "futa",
        "Schoolgirl" to "schoolgirl",
        "Creampie" to "creampie",
        "Yuri" to "yuri",
        "NTR" to "ntr",
        "Maid" to "maid",
        "Blow Job" to "blow-job",
        "Anal" to "anal",
        "3D" to "3d",
    )
}

class HentaiserRepository {

    private val base = "https://api.hentaiser.app/v1"

    suspend fun browse(
        sort: HentaiserSort = HentaiserSort.HOT,
        tag: String = "",
        page: Int = 1,
    ): List<HentaiserVideo> = withContext(Dispatchers.IO) {
        val url = when {
            tag.isNotBlank() -> "$base/videos?tags=$tag&page=$page"
            sort == HentaiserSort.HOT -> "$base/videos/hot?page=$page"
            sort == HentaiserSort.TOP_VIEWS -> "$base/videos?sort=views&page=$page"
            else -> "$base/videos?page=$page"
        }
        parseVideos(getJson(url))
    }

    suspend fun search(query: String, page: Int = 1): List<HentaiserVideo> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        val tagSlug = q.replace(Regex("""\s+"""), "-")
        val byTag = runCatching { parseVideos(getJson("$base/videos?tags=$tagSlug&page=$page")) }.getOrDefault(emptyList())
        if (byTag.isNotEmpty()) return@withContext byTag

        // Fallback: filter across recent pages by title
        val collected = mutableListOf<HentaiserVideo>()
        for (p in page..(page + 2)) {
            val list = runCatching { parseVideos(getJson("$base/videos?page=$p")) }.getOrDefault(emptyList())
            collected += list.filter { it.title.lowercase().contains(q) }
            if (collected.size >= 12) break
        }
        collected.distinctBy { it.gid }
    }

    suspend fun random(): HentaiserVideo? = withContext(Dispatchers.IO) {
        val obj = JSONObject(getJson("$base/videos/random"))
        val arr = obj.optJSONArray("videos")
        if (arr != null && arr.length() > 0) parseItem(arr.optJSONObject(0))
        else parseItem(obj)
    }

    suspend fun resolveStreams(gid: String, titleHint: String): VideoStreams = withContext(Dispatchers.IO) {
        val obj = JSONObject(getJson("$base/videos/$gid"))
        val host = obj.optString("host", "https://media.hentaiser.app").trimEnd('/')
        val path = obj.optString("url", "")
        val streamUrl = when {
            path.startsWith("http") -> path
            path.isNotBlank() -> "$host/${path.trimStart('/')}"
            else -> ""
        }
        val coverPath = obj.optString("cover", "")
        val posterUrl = when {
            coverPath.startsWith("http") -> coverPath
            coverPath.isNotBlank() -> "$host/${coverPath.trimStart('/')}"
            else -> ""
        }
        val sources = if (streamUrl.isNotBlank()) {
            listOf(
                StreamSource(
                    qualityLabel = "HD",
                    height = 720,
                    url = streamUrl,
                    isHls = streamUrl.contains(".m3u8"),
                )
            )
        } else emptyList()

        VideoStreams(
            title = obj.optString("title", titleHint).ifBlank { titleHint },
            durationSeconds = 0,
            posterUrl = posterUrl,
            sources = sources,
        )
    }

    private fun getJson(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "okhttp/4.12.0")
            .header("App-Version", "20270001")
            .header("App-Package", "com.hentaiser.app")
            .build()
        CyrozenHttp.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun parseVideos(body: String): List<HentaiserVideo> {
        val root = JSONObject(body)
        val arr = root.optJSONArray("videos") ?: JSONArray()
        val out = ArrayList<HentaiserVideo>(arr.length())
        for (i in 0 until arr.length()) {
            parseItem(arr.optJSONObject(i))?.let { out += it }
        }
        return out
    }

    private fun parseItem(item: JSONObject?): HentaiserVideo? {
        if (item == null) return null
        val gid = item.optString("gid")
        val title = item.optString("title")
        if (gid.isBlank() || title.isBlank()) return null
        val host = item.optString("host", "https://media.hentaiser.app").trimEnd('/')
        val cover = item.optString("cover", "")
        val coverUrl = when {
            cover.startsWith("http") -> cover
            cover.isNotBlank() -> "$host/${cover.trimStart('/')}"
            else -> ""
        }
        return HentaiserVideo(
            gid = gid,
            title = title,
            coverUrl = coverUrl,
            views = item.optLong("views", 0L),
            rating = item.optString("rates", ""),
        )
    }

    private val hmBase = "https://hentaimama.io"
    private val hmStreamRegex = Regex("""https?://[^"'\s<>]+?\.(?:mp4|m3u8)(?=[?"'\s<>#]|$)""")
    private val hmIframeRegex = Regex("""src=["']([^"']+)["']""")

    suspend fun fetchAllChannels(): List<HentaiChannel> = withContext(Dispatchers.IO) {
        val out = LinkedHashMap<String, HentaiChannel>()
        out[""] = HentaiChannel("", "All Channels")
        HentaiChannelCatalog.ALL_CHANNELS.drop(1).forEach { out[it.slug] = it }

        runCatching {
            val html = getHtml("$hmBase/genres-filter/")
            val doc = Jsoup.parse(html, hmBase)
            doc.select("a[href*='/studio/']").forEach { a ->
                val href = a.attr("href")
                val slug = Regex("""/studio/([^/]+)/?""").find(href)?.groupValues?.get(1)?.trim().orEmpty()
                val name = a.text().trim()
                if (slug.isNotBlank() && name.isNotBlank() && !out.containsKey(slug)) {
                    out[slug] = HentaiChannel(slug, name)
                }
            }
        }

        val rest = out.values.drop(1).sortedBy { it.name.lowercase() }
        listOf(HentaiChannel("", "All Channels")) + rest
    }

    suspend fun browseChannel(channelSlug: String, page: Int = 1): List<HentaiserVideo> = withContext(Dispatchers.IO) {
        if (channelSlug.isBlank()) return@withContext browse(HentaiserSort.HOT, "", page)
        val url = if (page <= 1) "$hmBase/studio/$channelSlug/" else "$hmBase/studio/$channelSlug/page/$page/"
        val html = getHtml(url)
        val doc = Jsoup.parse(html, hmBase)
        val out = mutableListOf<HentaiserVideo>()
        doc.select("article.series-card, article.item").forEach { el ->
            val link = el.selectFirst("a[href]") ?: return@forEach
            val seriesUrl = link.absUrl("href")
            if (seriesUrl.isBlank()) return@forEach
            val img = el.selectFirst("img")
            val cover = sequenceOf("data-src", "src", "data-lazy-src")
                .mapNotNull { attr -> img?.absUrl(attr)?.takeIf { it.startsWith("http") } }
                .firstOrNull()
                .orEmpty()
            val title = listOf(
                el.selectFirst(".sc-title a, .data h3 a, h3 a, .title a, .series-title")?.text().orEmpty(),
                img?.attr("alt").orEmpty(),
                link.attr("title"),
            ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            if (title.isBlank()) return@forEach
            val rating = el.selectFirst(".sc-btn-rating, .rating-value, .rating")?.text()
                ?.replace(Regex("""[^\d.]"""), "")
                ?.trim()
                .orEmpty()
            out += HentaiserVideo(
                gid = "hm:$seriesUrl",
                title = title,
                coverUrl = cover,
                views = 0L,
                rating = rating,
            )
        }
        out.distinctBy { it.gid }
    }

    suspend fun fetchChannelSeriesEpisodes(seriesUrl: String): List<HentaiEpisode> = withContext(Dispatchers.IO) {
        val html = getHtml(seriesUrl)
        val doc = Jsoup.parse(html, hmBase)
        val fallbackCover = doc.selectFirst(".poster img, .sheader img, .sc-poster img")?.let { img ->
            img.absUrl("data-src").ifBlank { img.absUrl("src") }
        }.orEmpty()
        val eps = mutableListOf<HentaiEpisode>()
        doc.select("a[href*='/episodes/']").forEach { a ->
            val epUrl = a.absUrl("href")
            if (epUrl.isBlank() || eps.any { it.url == epUrl }) return@forEach
            val row = a.closest("li") ?: a.parent()
            val epImg = row?.selectFirst("img")?.let {
                it.absUrl("data-src").ifBlank { it.absUrl("src") }
            }?.takeIf { it.startsWith("http") } ?: fallbackCover
            val rawLabel = row?.selectFirst(".episodiotitle a, .numerando")?.text()?.trim()
                ?: a.text().trim()
            val cleanTitle = rawLabel.ifBlank { "Episode ${eps.size + 1}" }.take(80)
            eps += HentaiEpisode(
                url = epUrl,
                title = cleanTitle,
                thumbUrl = epImg,
            )
        }
        eps
    }

    suspend fun resolveHentaiMamaStreams(episodeUrl: String, titleHint: String): VideoStreams = withContext(Dispatchers.IO) {
        val html = getHtml(episodeUrl)
        val doc = Jsoup.parse(html, hmBase)
        val pageTitle = doc.selectFirst("h1")?.text()?.trim()?.ifBlank { titleHint } ?: titleHint
        val poster = doc.selectFirst("meta[property='og:image']")?.attr("content").orEmpty()
        val postId = Regex("""data-post=["'](\d+)["']""").find(html)?.groupValues?.get(1)
            ?: Regex("""postid-(\d+)""").find(html)?.groupValues?.get(1)
            ?: throw IOException("Episode ID not found")

        val body = FormBody.Builder()
            .add("action", "get_player_contents")
            .add("a", postId)
            .build()
        val ajaxReq = Request.Builder()
            .url("$hmBase/wp-admin/admin-ajax.php")
            .post(body)
            .header("User-Agent", CyrozenHttp.USER_AGENT)
            .header("Referer", episodeUrl)
            .build()
        val ajaxRaw = CyrozenHttp.client.newCall(ajaxReq).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }

        val arr = JSONArray(ajaxRaw)
        val sources = mutableListOf<StreamSource>()

        for (i in 0 until arr.length()) {
            val iframeHtml = arr.optString(i)
            val rawSrc = hmIframeRegex.find(iframeHtml)?.groupValues?.get(1) ?: continue
            val iframeUrl = Jsoup.parse(rawSrc.replace("\\/", "/")).text()
            if (!iframeUrl.startsWith("http")) continue

            runCatching {
                val playerHtml = getHtml(iframeUrl, referer = episodeUrl).replace("\\/", "/")
                hmStreamRegex.findAll(playerHtml).forEach { m ->
                    val streamUrl = m.value
                    val isHls = streamUrl.contains(".m3u8")
                    val height = Regex("""(1080|720|480|360)p?""", RegexOption.IGNORE_CASE)
                        .find(streamUrl)?.groupValues?.get(1)?.toIntOrNull() ?: 720
                    val q = if (isHls) "HLS" else "${height}P"
                    sources += StreamSource(qualityLabel = q, height = height, url = streamUrl, isHls = isHls)
                }
            }

            Regex("""[?&]p=([^&]+)""").find(iframeUrl)?.groupValues?.get(1)?.let { b64 ->
                runCatching {
                    val decoded = String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                    if (decoded.startsWith("http") && (decoded.contains(".mp4") || decoded.contains(".m3u8"))) {
                        val isHls = decoded.contains(".m3u8")
                        sources += StreamSource(if (isHls) "HLS" else "MP4", 720, decoded, isHls)
                    }
                }
            }
        }

        val distinct = sources
            .filter { !it.url.endsWith(".webp", true) && !it.url.endsWith(".jpg", true) && !it.url.endsWith(".png", true) }
            .distinctBy { it.url }
            .sortedWith(compareBy<StreamSource> { it.isHls }.thenByDescending { it.height })

        VideoStreams(
            title = pageTitle,
            durationSeconds = 0,
            posterUrl = poster,
            sources = distinct,
        )
    }

    private fun getHtml(url: String, referer: String = "$hmBase/"): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", CyrozenHttp.USER_AGENT)
            .header("Referer", referer)
            .build()
        CyrozenHttp.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }
}
