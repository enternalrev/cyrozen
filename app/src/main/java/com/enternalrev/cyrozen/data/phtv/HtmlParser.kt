package com.enternalrev.cyrozen.data.phtv

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object HtmlParser {
    private val viewkeyRegex = Regex("viewkey=([a-zA-Z0-9]+)")

    fun parseVideoList(html: String): List<VideoItem> {
        return Jsoup.parse(html).select("li.pcVideoListItem").mapNotNull(::parseCard)
    }

    private fun parseCard(el: Element): VideoItem? {
        val link = el.selectFirst("a[href*=viewkey]") ?: return null
        val viewkey = viewkeyRegex.find(link.attr("href"))?.groupValues?.get(1) ?: return null

        val img = el.selectFirst("img")
        val thumb = sequenceOf("data-mediumthumb", "data-image", "src", "data-thumb_url", "data-src")
            .map { attr -> img?.attr(attr).orEmpty() }
            .firstOrNull { it.startsWith("http") }
            .orEmpty()

        val title = listOf(
            el.selectFirst(".title a")?.text().orEmpty(),
            img?.attr("alt").orEmpty(),
            img?.attr("data-title").orEmpty(),
            link.attr("title"),
        ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (title.isBlank()) return null

        val views = (el.selectFirst(".views var") ?: el.selectFirst(".views"))?.text()?.trim().orEmpty()

        return VideoItem(
            viewkey = viewkey,
            title = title,
            thumbUrl = thumb,
            previewUrl = img?.attr("data-mediabook").orEmpty(),
            durationText = el.selectFirst(".duration")?.text()?.trim().orEmpty(),
            viewsText = views,
            ratingText = el.selectFirst(".value")?.text()?.trim().orEmpty(),
            uploader = el.selectFirst(".usernameWrap a, .userInfoBlock a")?.text()?.trim().orEmpty(),
        )
    }
}
