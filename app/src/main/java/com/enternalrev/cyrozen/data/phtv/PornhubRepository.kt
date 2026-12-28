package com.enternalrev.cyrozen.data.phtv

import com.enternalrev.cyrozen.core.network.CyrozenHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

class PornhubRepository {

    suspend fun home(
        orientation: VideoOrientation = VideoOrientation.STRAIGHT,
        page: Int = 1,
        sort: VideoSort = VideoSort.HOT,
    ): List<VideoItem> = listing(orientation.homePath(sort.param, page))

    suspend fun category(
        orientation: VideoOrientation = VideoOrientation.STRAIGHT,
        id: String,
        page: Int = 1,
        sort: VideoSort = VideoSort.HOT,
    ): List<VideoItem> = listing(orientation.categoryPath(id, sort.param, page))

    suspend fun search(
        orientation: VideoOrientation = VideoOrientation.STRAIGHT,
        query: String,
        page: Int = 1,
    ): List<VideoItem> = listing(orientation.searchPath(URLEncoder.encode(query, "UTF-8"), page))

    suspend fun resolveStreams(viewkey: String): VideoStreams = withContext(Dispatchers.IO) {
        val html = CyrozenHttp.getText("${CyrozenHttp.PH_BASE}/view_video.php?viewkey=$viewkey")
        val parsed = FlashvarsParser.parse(html)
        var sources = parsed.streams.sources
        parsed.getMediaUrl?.let { url ->
            runCatching { FlashvarsParser.parseGetMedia(CyrozenHttp.getText(url, xhr = true)) }
                .onSuccess { extra ->
                    if (extra.isNotEmpty()) {
                        sources = (sources + extra).distinctBy { it.url }
                    }
                }
        }
        // Prefer progressive MP4 when available (fast seeking, no HLS segment stalls), then HLS
        sources = sources.sortedWith(
            compareBy<StreamSource> { it.isHls }.thenByDescending { it.height }
        )
        parsed.streams.copy(sources = sources)
    }

    private suspend fun listing(path: String): List<VideoItem> = withContext(Dispatchers.IO) {
        val html = CyrozenHttp.getText(CyrozenHttp.PH_BASE + path, useCache = true)
        HtmlParser.parseVideoList(html)
    }
}
