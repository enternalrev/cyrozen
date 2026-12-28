package com.enternalrev.cyrozen.data.movies

import android.util.Base64
import com.enternalrev.cyrozen.core.network.CyrozenHttp
import com.enternalrev.cyrozen.data.phtv.StreamSource
import com.enternalrev.cyrozen.data.phtv.VideoStreams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class MovieItem(
    val subjectId: String,
    val title: String,
    val coverUrl: String,
    val genre: String,
    val rating: String,
    val releaseDate: String,
    val subjectType: Int, // 1 = movie, 2 = series
) {
    val typeBadge: String get() = if (subjectType == 2) "SERIES" else "MOVIE"
}

data class MovieCategory(val id: String, val label: String)

object MovieCategories {
    val PRESETS = listOf(
        MovieCategory("trending", "Trending"),
        MovieCategory("movie", "Movies"),
        MovieCategory("tv", "TV Series"),
        MovieCategory("q:action", "Action"),
        MovieCategory("q:sci-fi", "Sci-Fi"),
        MovieCategory("q:comedy", "Comedy"),
        MovieCategory("q:horror", "Horror"),
        MovieCategory("q:romance", "Romance"),
        MovieCategory("q:animation", "Animation"),
        MovieCategory("q:thriller", "Thriller"),
        MovieCategory("q:fantasy", "Fantasy"),
        MovieCategory("q:drama", "Drama"),
    )
}

class MovieBoxRepository {

    private val hosts = listOf(
        "https://api6.aoneroom.com",
        "https://apig.inmoviebox.com",
        "https://api5.aoneroom.com",
        "https://api4.aoneroom.com",
        "https://api4sg.aoneroom.com",
        "https://api3.aoneroom.com",
        "https://api6sg.aoneroom.com",
        "https://api.inmoviebox.com",
    )

    private val secretBytes = Base64.decode("76iRl07s0xSN9jqmEWAt79EBJZulIQIsV64FZr2O", Base64.DEFAULT)
    private val certSha = "03d4b741632d136bc23e2de4c6adcdb7712f1980b619c183221801730bbd0410"
    private val jsonMediaType = "application/json;charset=UTF-8".toMediaType()

    @Volatile
    private var cachedToken: String? = null

    suspend fun browse(category: String = "trending", page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        ensureToken()
        when {
            category == "trending" -> {
                val res = request("POST", "/wefeed-mobile-bff/subject-api/daily-movie-rec", body = """{"page":$page,"pageSize":24}""")
                parseItems(res.optJSONObject("data")?.optJSONArray("items"))
            }
            category == "movie" || category == "tv" -> {
                val res = request("POST", "/wefeed-mobile-bff/subject-api/genre-top", body = """{"type":"$category","page":$page,"perPage":24}""")
                val data = res.optJSONObject("data")
                parseItems(data?.optJSONArray("items") ?: data?.optJSONArray("subjectList"))
            }
            category.startsWith("q:") -> search(category.removePrefix("q:"), page)
            else -> search(category, page)
        }
    }

    suspend fun search(keyword: String, page: Int = 1): List<MovieItem> = withContext(Dispatchers.IO) {
        ensureToken()
        val payload = JSONObject().apply {
            put("keyword", keyword)
            put("page", page)
            put("perPage", 24)
            put("pageSize", 24)
            put("subjectType", 0)
            put("type", 0)
            put("q", keyword)
        }.toString()
        val res = request("POST", "/wefeed-mobile-bff/subject-api/search/v2", body = payload)
        val data = res.optJSONObject("data") ?: return@withContext emptyList()
        val direct = parseItems(data.optJSONArray("items"))
        if (direct.isNotEmpty()) return@withContext direct
        val results = data.optJSONArray("results") ?: JSONArray()
        val out = mutableListOf<MovieItem>()
        for (i in 0 until results.length()) {
            val group = results.optJSONObject(i) ?: continue
            out += parseItems(group.optJSONArray("subjects"))
        }
        out.distinctBy { it.subjectId }
    }

    suspend fun resolveStreams(subjectId: String, titleHint: String, isSeries: Boolean): VideoStreams = withContext(Dispatchers.IO) {
        ensureToken()
        val se = if (isSeries) 1 else 0
        val ep = if (isSeries) 1 else 0
        var res = runCatching {
            request("GET", "/wefeed-mobile-bff/subject-api/play-info", params = mapOf("subjectId" to subjectId, "se" to "$se", "ep" to "$ep"))
        }.getOrElse {
            request("GET", "/wefeed-mobile-bff/subject-api/play-info/v2", params = mapOf("subjectId" to subjectId, "se" to "$se", "ep" to "$ep"))
        }
        var data = res.optJSONObject("data")
        var streamsArr = data?.optJSONArray("streams") ?: data?.optJSONArray("streamList")
        if ((streamsArr == null || streamsArr.length() == 0) && !isSeries) {
            res = runCatching {
                request("GET", "/wefeed-mobile-bff/subject-api/play-info", params = mapOf("subjectId" to subjectId, "se" to "1", "ep" to "1"))
            }.getOrDefault(res)
            data = res.optJSONObject("data")
            streamsArr = data?.optJSONArray("streams") ?: data?.optJSONArray("streamList")
        }

        val sources = mutableListOf<StreamSource>()
        if (streamsArr != null) {
            for (i in 0 until streamsArr.length()) {
                val s = streamsArr.optJSONObject(i) ?: continue
                val url = s.optString("url")
                if (url.isBlank()) continue
                val fmt = s.optString("format", "MP4")
                val resStr = s.optString("resolutions", "720")
                val maxH = resStr.split(",").mapNotNull { it.trim().toIntOrNull() }.maxOrNull() ?: 720
                sources += StreamSource(
                    qualityLabel = "${maxH}p",
                    height = maxH,
                    url = url,
                    isHls = fmt.equals("HLS", ignoreCase = true) || url.contains(".m3u8"),
                )
            }
        }

        VideoStreams(
            title = data?.optString("title")?.ifBlank { titleHint } ?: titleHint,
            durationSeconds = 0,
            posterUrl = "",
            sources = sources.distinctBy { it.url }.sortedWith(compareBy<StreamSource> { it.isHls }.thenByDescending { it.height }),
        )
    }

    private fun ensureToken() {
        if (!cachedToken.isNullOrBlank()) return
        val res = request("POST", "/wefeed-mobile-bff/user-api/visitor-login", body = "{}", skipToken = true)
        val tok = res.optJSONObject("data")?.optString("token").orEmpty()
        if (tok.isNotBlank()) cachedToken = tok
    }

    private fun request(
        method: String,
        path: String,
        params: Map<String, String> = emptyMap(),
        body: String = "",
        skipToken: Boolean = false,
    ): JSONObject {
        var lastErr: Throwable? = null
        for (base in hosts) {
            try {
                val result = executeOnHost(base, method, path, params, body, skipToken)
                if (result != null) return result
                // Smart path healing on 404: toggle /wefeed-mobile-bff prefix
                val altPath = if (path.startsWith("/wefeed-mobile-bff")) {
                    path.removePrefix("/wefeed-mobile-bff")
                } else {
                    "/wefeed-mobile-bff$path"
                }
                val healed = executeOnHost(base, method, altPath, params, body, skipToken)
                if (healed != null) return healed
                lastErr = IllegalStateException("HTTP 404")
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw lastErr ?: IllegalStateException("Movie request failed")
    }

    private fun executeOnHost(
        base: String,
        method: String,
        path: String,
        params: Map<String, String>,
        body: String,
        skipToken: Boolean,
    ): JSONObject? {
        val ts = System.currentTimeMillis()
        val hostName = base.removePrefix("https://")
        val allParams = LinkedHashMap<String, String>(params.size + 1)
        allParams.putAll(params)
        allParams["host"] = hostName

        val sortedKeys = allParams.keys.sorted()
        val rawQs = sortedKeys.joinToString("&") { "$it=${allParams[it]}" }
        val encodedQs = sortedKeys.joinToString("&") {
            "${URLEncoder.encode(it, "UTF-8")}=${URLEncoder.encode(allParams[it], "UTF-8")}"
        }

        val bodyBytes = if (method == "POST") body.toByteArray(Charsets.UTF_8) else ByteArray(0)
        val bodyMd5 = if (bodyBytes.isNotEmpty()) md5Hex(bodyBytes.copyOf(minOf(bodyBytes.size, 102400))) else ""
        val clen = if (bodyBytes.isNotEmpty()) bodyBytes.size.toString() else ""
        val canonical = listOf(
            method.uppercase(),
            "application/json",
            "application/json;charset=UTF-8",
            clen,
            ts.toString(),
            bodyMd5,
            "$path?$rawQs",
        ).joinToString("\n")

        val mac = Mac.getInstance("HmacMD5").apply { init(SecretKeySpec(secretBytes, "HmacMD5")) }
        val sigB64 = Base64.encodeToString(mac.doFinal(canonical.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)

        val stamp = "${ts / 1000}${(ts % 1000).toString().padStart(3, '0')}000123"
        val build = "$stamp.${md5Hex((certSha + "oneroom" + stamp).toByteArray(Charsets.UTF_8))}"
        val cinfo = JSONObject().apply {
            put("package_name", "com.community.oneroom")
            put("version_name", "4.0.03.0930.03")
            put("version_code", 50020132)
            put("os", "android")
            put("os_version", "13")
            put("device_id", "0123456789abcdef0123456789abcdef")
            put("region", "US")
            put("X-Client-Build", build)
        }.toString()

        val reqBuilder = Request.Builder()
            .url("$base$path?$encodedQs")
            .header("User-Agent", "com.community.oneroom/50020132 (Linux; U; Android 13; en_US; 23078RKD5C; Build/TQ2A.230405.003; Cronet/135.0.7012.3)")
            .header("Accept", "application/json")
            .header("Content-Type", "application/json;charset=UTF-8")
            .header("Referer", "$base/")
            .header("X-M-Version", "4.0.03.0930.03")
            .header("X-Sign-Version", "2.0")
            .header("X-Client-Token", "$ts,${md5Hex(ts.toString().reversed().toByteArray(Charsets.UTF_8))}")
            .header("X-Client-Build", build)
            .header("X-Client-Info", cinfo)
            .header("X-Client-Status", if (!skipToken && !cachedToken.isNullOrBlank()) "0" else "1")
            .header("X-Play-Mode", "2")
            .header("appid", "4U01pxRu278GqCZKY9")
            .header("region", "IN")
            .header("lang", "en")
            .header("os", "android")
            .header("X-Timestamp", ts.toString())
            .header("x-tr-signature", "$ts|2|$sigB64")

        if (!skipToken && !cachedToken.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $cachedToken")
        }

        if (method == "POST") {
            reqBuilder.post(body.toRequestBody(jsonMediaType))
        } else {
            reqBuilder.get()
        }

        CyrozenHttp.client.newCall(reqBuilder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (resp.isSuccessful && text.isNotBlank()) {
                return JSONObject(text)
            }
            if (resp.code == 404) return null
            if (resp.code == 401 && !skipToken) {
                cachedToken = null
            }
            throw IllegalStateException("HTTP ${resp.code}")
        }
    }

    private fun parseItems(arr: JSONArray?): List<MovieItem> {
        if (arr == null) return emptyList()
        val out = ArrayList<MovieItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("subjectId")
            val title = obj.optString("title")
            if (id.isBlank() || title.isBlank()) continue
            val cover = obj.optJSONObject("cover")?.optString("url").orEmpty()
            out += MovieItem(
                subjectId = id,
                title = title,
                coverUrl = cover,
                genre = obj.optString("genre", ""),
                rating = obj.optString("imdbRatingValue", ""),
                releaseDate = obj.optString("releaseDate", ""),
                subjectType = obj.optInt("subjectType", 1),
            )
        }
        return out
    }

    private fun md5Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("MD5").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
