package com.enternalrev.cyrozen.core.update

import com.enternalrev.cyrozen.BuildConfig
import com.enternalrev.cyrozen.core.network.CyrozenHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class AppUpdateInfo(
    val versionName: String,
    val releaseNotes: String,
    val downloadUrl: String,
)

object UpdateChecker {
    private const val LATEST_API = "https://api.github.com/repos/enternalrev/cyrozen/releases/latest"

    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val body = CyrozenHttp.getText(LATEST_API)
            val obj = JSONObject(body)
            val tag = obj.optString("tag_name").removePrefix("v").trim()
            if (tag.isBlank() || !isNewer(tag, BuildConfig.VERSION_NAME)) return@withContext null

            val assets = obj.optJSONArray("assets") ?: JSONArray()
            var apkUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val url = asset.optString("browser_download_url")
                if (url.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = url
                    break
                }
            }
            if (apkUrl.isBlank()) {
                apkUrl = obj.optString("html_url", "https://github.com/enternalrev/cyrozen/releases/latest")
            }

            AppUpdateInfo(
                versionName = tag,
                releaseNotes = obj.optString("body").trim().ifBlank { "New version available." },
                downloadUrl = apkUrl,
            )
        }.getOrNull()
    }

    private fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split(".").mapNotNull { it.toIntOrNull() }
        val l = local.split(".").mapNotNull { it.toIntOrNull() }
        val max = maxOf(r.size, l.size)
        for (i in 0 until max) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }
}
