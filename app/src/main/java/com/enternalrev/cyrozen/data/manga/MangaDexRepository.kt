package com.enternalrev.cyrozen.data.manga

import com.enternalrev.cyrozen.core.network.CyrozenHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class MangaDexRepository {

    suspend fun browse(
        filter: MangaFilter = MangaFilter.ALL,
        genreId: String? = null,
        query: String = "",
        offset: Int = 0,
        limit: Int = 24,
        safeOnly: Boolean = false,
    ): List<MangaItem> = withContext(Dispatchers.IO) {
        val sb = StringBuilder("${CyrozenHttp.MD_BASE}/manga?limit=$limit&offset=$offset&includes[]=cover_art")
        sb.append("&contentRating[]=safe")
        if (!safeOnly) {
            sb.append("&contentRating[]=suggestive&contentRating[]=erotica")
        }
        if (filter.langCode != null) {
            sb.append("&originalLanguage[]=${filter.langCode}")
        }
        if (!genreId.isNullOrBlank()) {
            sb.append("&includedTags[]=$genreId")
        }
        if (query.isNotBlank()) {
            sb.append("&title=${URLEncoder.encode(query.trim(), "UTF-8")}")
        } else {
            sb.append("&order[followedCount]=desc")
        }
        val body = CyrozenHttp.getText(sb.toString(), useCache = true)
        parseMangaList(body)
    }

    suspend fun chapters(mangaId: String): List<MangaChapter> = withContext(Dispatchers.IO) {
        val enUrl = "${CyrozenHttp.MD_BASE}/manga/$mangaId/feed?limit=100&translatedLanguage[]=en&order[chapter]=desc&contentRating[]=safe&contentRating[]=suggestive&contentRating[]=erotica"
        val enList = parseChapters(CyrozenHttp.getText(enUrl, useCache = true))
        if (enList.isNotEmpty()) return@withContext enList
        val allUrl = "${CyrozenHttp.MD_BASE}/manga/$mangaId/feed?limit=100&order[chapter]=desc&contentRating[]=safe&contentRating[]=suggestive&contentRating[]=erotica"
        parseChapters(CyrozenHttp.getText(allUrl, useCache = true))
    }

    suspend fun pages(chapterId: String): List<String> = withContext(Dispatchers.IO) {
        val body = CyrozenHttp.getText("${CyrozenHttp.MD_BASE}/at-home/server/$chapterId")
        val root = JSONObject(body)
        val baseUrl = root.optString("baseUrl").trimEnd('/')
        val ch = root.optJSONObject("chapter") ?: return@withContext emptyList()
        val hash = ch.optString("hash")
        val data = ch.optJSONArray("data") ?: JSONArray()
        val out = ArrayList<String>(data.length())
        for (i in 0 until data.length()) {
            val file = data.optString(i)
            if (file.isNotBlank()) out += "$baseUrl/data/$hash/$file"
        }
        out
    }

    private fun parseMangaList(body: String): List<MangaItem> {
        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<MangaItem>(data.length())
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val attrs = obj.optJSONObject("attributes") ?: continue
            val titleObj = attrs.optJSONObject("title")
            val title = titleObj?.optString("en")?.ifBlank { null }
                ?: titleObj?.keys()?.asSequence()?.firstOrNull()?.let { titleObj.optString(it) }
                ?: "Untitled"
            val descObj = attrs.optJSONObject("description")
            val desc = descObj?.optString("en").orEmpty()
            val status = attrs.optString("status", "ongoing").uppercase()
            val origLang = attrs.optString("originalLanguage", "ja")

            var coverFile = ""
            val rels = obj.optJSONArray("relationships") ?: JSONArray()
            for (j in 0 until rels.length()) {
                val r = rels.optJSONObject(j) ?: continue
                if (r.optString("type") == "cover_art") {
                    coverFile = r.optJSONObject("attributes")?.optString("fileName").orEmpty()
                    break
                }
            }
            val coverUrl = if (coverFile.isNotBlank()) {
                "https://uploads.mangadex.org/covers/$id/$coverFile.256.jpg"
            } else ""

            val tagsArr = attrs.optJSONArray("tags") ?: JSONArray()
            val tags = mutableListOf<String>()
            for (j in 0 until tagsArr.length()) {
                val tName = tagsArr.optJSONObject(j)
                    ?.optJSONObject("attributes")
                    ?.optJSONObject("name")
                    ?.optString("en")
                    .orEmpty()
                if (tName.isNotBlank()) tags += tName
            }

            out += MangaItem(
                id = id,
                title = title,
                description = desc,
                coverUrl = coverUrl,
                status = status,
                originalLanguage = origLang,
                tags = tags.take(8),
            )
        }
        return out
    }

    private fun parseChapters(body: String): List<MangaChapter> {
        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
        val out = ArrayList<MangaChapter>(data.length())
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val attrs = obj.optJSONObject("attributes") ?: continue
            val pages = attrs.optInt("pages", 0)
            if (pages <= 0) continue
            out += MangaChapter(
                id = id,
                chapter = attrs.optString("chapter", ""),
                title = attrs.optString("title", ""),
                language = attrs.optString("translatedLanguage", "en"),
                pagesCount = pages,
            )
        }
        return out
    }
}
