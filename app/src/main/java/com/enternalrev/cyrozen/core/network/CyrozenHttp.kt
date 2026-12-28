package com.enternalrev.cyrozen.core.network

import android.util.Log
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared OkHttp client for Cyrozen:
 * - Realistic browser User-Agent + Accept-Language
 * - Consent cookies for PornHub (PHTV)
 * - Short-lived in-memory cache + 403/429 retry with backoff
 */
object CyrozenHttp {
    const val PH_BASE = "https://www.pornhub.com"
    const val NH_BASE = "https://nhentai.net"
    const val MD_BASE = "https://api.mangadex.org"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private const val CACHE_TTL_MS = 90_000L
    private val cache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val cookieJar = CyrozenCookieJar()

    val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(Duration.ofSeconds(20))
        .readTimeout(Duration.ofSeconds(30))
        .followRedirects(true)
        .addInterceptor(HeaderInterceptor())
        .build()

    fun getText(
        url: String,
        referer: String? = null,
        useCache: Boolean = false,
        xhr: Boolean = false,
    ): String {
        if (useCache) {
            cache[url]?.let { (at, body) ->
                if (System.currentTimeMillis() - at < CACHE_TTL_MS) {
                    return body
                }
            }
        }
        var lastCode = 0
        val backoff = longArrayOf(0L, 900L, 1800L)
        for (attempt in backoff.indices) {
            if (backoff[attempt] > 0) Thread.sleep(backoff[attempt])
            val req = Request.Builder().url(url).apply {
                if (referer != null) header("Referer", referer)
                if (xhr) header("X-Requested-With", "XMLHttpRequest")
            }.build()
            client.newCall(req).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    if (useCache) cache[url] = System.currentTimeMillis() to body
                    return body
                }
                lastCode = response.code
                if (response.code != 403 && response.code != 429) {
                    throw IOException("HTTP ${response.code} for $url")
                }
                Log.w("CyrozenHttp", "HTTP ${response.code} for $url (attempt ${attempt + 1})")
            }
        }
        throw IOException("HTTP $lastCode for $url")
    }
}

private class HeaderInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val host = original.url.host
        val b = original.newBuilder()
        if (original.header("User-Agent") == null) {
            b.header("User-Agent", CyrozenHttp.USER_AGENT)
        }
        if (original.header("Accept-Language") == null) {
            b.header("Accept-Language", "en-US,en;q=0.9")
        }
        if (original.header("Referer") == null && host.contains("pornhub")) {
            b.header("Referer", "${CyrozenHttp.PH_BASE}/")
        } else if (original.header("Referer") == null && host.contains("nhentai")) {
            b.header("Referer", "${CyrozenHttp.NH_BASE}/")
        }
        return chain.proceed(b.build())
    }
}

private class CyrozenCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val list = store.getOrPut(url.host) { mutableListOf() }
        synchronized(list) {
            cookies.forEach { c ->
                list.removeAll { it.name == c.name }
                list.add(c)
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val saved = store[url.host]?.let { synchronized(it) { it.toList() } } ?: emptyList()
        if (!url.host.contains("pornhub")) return saved
        val present = saved.mapTo(HashSet()) { it.name }
        return saved + phConsentCookies(url.host).filter { it.name !in present }
    }

    private fun phConsentCookies(host: String): List<Cookie> = listOf(
        seed(host, "cookieConsent", "1"),
        seed(host, "age_verified", "1"),
        seed(host, "accessAgeDisclaimerPH", "1"),
        seed(host, "platform", "pc"),
    )

    private fun seed(host: String, name: String, value: String): Cookie =
        Cookie.Builder().name(name).value(value).domain(host).path("/").build()
}
