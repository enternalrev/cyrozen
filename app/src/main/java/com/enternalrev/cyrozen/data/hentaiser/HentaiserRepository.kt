package com.enternalrev.cyrozen.data.hentaiser

import com.enternalrev.cyrozen.core.network.CyrozenHttp
import com.enternalrev.cyrozen.data.phtv.StreamSource
import com.enternalrev.cyrozen.data.phtv.VideoStreams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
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
}
