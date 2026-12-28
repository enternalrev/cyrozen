package com.enternalrev.cyrozen.data.nclient

import com.enternalrev.cyrozen.core.network.CyrozenHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * NClient-derived nhentai API v2 repository.
 * Supports browsing, sorting, keyword/tag search, direct #code lookup, and full gallery reading.
 */
class NhentaiRepository {

    suspend fun browse(
        page: Int = 1,
        sort: DoujinSort = DoujinSort.RECENT,
    ): List<DoujinGallery> = withContext(Dispatchers.IO) {
        val url = if (sort == DoujinSort.RECENT || sort.param == null) {
            "${CyrozenHttp.NH_BASE}/api/v2/galleries?page=$page"
        } else {
            "${CyrozenHttp.NH_BASE}/api/v2/search?query=-nclientv3&page=$page&sort=${sort.param}"
        }
        parseGalleryList(CyrozenHttp.getText(url, useCache = true))
    }

    suspend fun search(
        query: String,
        page: Int = 1,
        sort: DoujinSort = DoujinSort.RECENT,
    ): List<DoujinGallery> = withContext(Dispatchers.IO) {
        val clean = query.trim().removePrefix("#")
        if (clean.all { it.isDigit() } && clean.isNotEmpty() && page == 1) {
            val detail = runCatching { detail(clean.toInt()) }.getOrNull()
            if (detail != null) {
                return@withContext listOf(
                    DoujinGallery(
                        id = detail.id,
                        mediaId = detail.mediaId,
                        title = detail.title,
                        thumbUrl = detail.coverUrl,
                        numPages = detail.numPages,
                    )
                )
            }
        }
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val sortQ = sort.param?.let { "&sort=$it" }.orEmpty()
        val url = "${CyrozenHttp.NH_BASE}/api/v2/search?query=$encoded&page=$page$sortQ"
        parseGalleryList(CyrozenHttp.getText(url, useCache = true))
    }

    suspend fun detail(id: Int): DoujinDetail = withContext(Dispatchers.IO) {
        val body = CyrozenHttp.getText("${CyrozenHttp.NH_BASE}/api/v2/galleries/$id", useCache = true)
        parseGalleryDetail(JSONObject(body))
    }

    suspend fun random(): DoujinDetail = withContext(Dispatchers.IO) {
        val body = CyrozenHttp.getText("${CyrozenHttp.NH_BASE}/api/v2/galleries/random")
        parseGalleryDetail(JSONObject(body))
    }

    private fun parseGalleryList(body: String): List<DoujinGallery> {
        val root = JSONObject(body)
        val arr = root.optJSONArray("result") ?: JSONArray()
        val out = ArrayList<DoujinGallery>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = item.optInt("id", 0)
            if (id <= 0) continue
            val mediaId = item.optString("media_id", "")
            val titleObj = item.optJSONObject("title")
            val title = if (titleObj != null) {
                titleObj.optString("pretty")
                    .ifBlank { titleObj.optString("english") }
                    .ifBlank { titleObj.optString("japanese") }
            } else {
                item.optString("english_title")
                    .ifBlank { item.optString("japanese_title") }
            }.ifBlank { "#$id" }

            val thumbRaw = item.optString("thumbnail", "")
            val thumbUrl = when {
                thumbRaw.startsWith("http") -> thumbRaw
                thumbRaw.isNotBlank() -> "https://t1.nhentai.net/${thumbRaw.trimStart('/')}"
                mediaId.isNotBlank() -> "https://t1.nhentai.net/galleries/$mediaId/thumb.jpg"
                else -> ""
            }
            out += DoujinGallery(
                id = id,
                mediaId = mediaId,
                title = title,
                thumbUrl = thumbUrl,
                numPages = item.optInt("num_pages", 0),
            )
        }
        return out
    }

    private fun parseGalleryDetail(obj: JSONObject): DoujinDetail {
        val id = obj.optInt("id", 0)
        val mediaId = obj.optString("media_id", "")
        val titleObj = obj.optJSONObject("title")
        val pretty = titleObj?.optString("pretty").orEmpty()
        val english = titleObj?.optString("english").orEmpty()
        val japanese = titleObj?.optString("japanese").orEmpty()
        val title = pretty.ifBlank { english }.ifBlank { japanese }.ifBlank { "#$id" }
        val subtitle = japanese.takeIf { it.isNotBlank() && it != title } ?: english

        val tagsArr = obj.optJSONArray("tags") ?: JSONArray()
        val tags = ArrayList<DoujinTag>(tagsArr.length())
        for (i in 0 until tagsArr.length()) {
            val t = tagsArr.optJSONObject(i) ?: continue
            val name = t.optString("name")
            if (name.isNotBlank()) {
                tags += DoujinTag(name = name, type = t.optString("type", "tag"))
            }
        }

        val pages = mutableListOf<String>()
        val pagesArr = obj.optJSONArray("pages")
        if (pagesArr != null) {
            for (i in 0 until pagesArr.length()) {
                val p = pagesArr.optJSONObject(i) ?: continue
                val path = p.optString("path", "")
                if (path.isNotBlank()) {
                    pages += if (path.startsWith("http")) path else "https://i1.nhentai.net/${path.trimStart('/')}"
                }
            }
        } else {
            val imagesPages = obj.optJSONObject("images")?.optJSONArray("pages")
            if (imagesPages != null) {
                for (i in 0 until imagesPages.length()) {
                    val p = imagesPages.optJSONObject(i) ?: continue
                    val ext = when (p.optString("t", "j")) {
                        "p" -> "png"
                        "g" -> "gif"
                        "w" -> "webp"
                        else -> "jpg"
                    }
                    pages += "https://i1.nhentai.net/galleries/$mediaId/${i + 1}.$ext"
                }
            }
        }

        val coverPath = obj.optJSONObject("cover")?.optString("path")
            ?: obj.optString("thumbnail")
        val coverUrl = when {
            coverPath.startsWith("http") -> coverPath
            coverPath.isNotBlank() -> "https://t1.nhentai.net/${coverPath.trimStart('/')}"
            mediaId.isNotBlank() -> "https://t1.nhentai.net/galleries/$mediaId/cover.jpg"
            else -> pages.firstOrNull().orEmpty()
        }

        return DoujinDetail(
            id = id,
            mediaId = mediaId,
            title = title,
            subtitle = subtitle,
            coverUrl = coverUrl,
            numPages = obj.optInt("num_pages", pages.size).coerceAtLeast(pages.size),
            favorites = obj.optInt("num_favorites", 0),
            tags = tags,
            pages = pages,
        )
    }
}
