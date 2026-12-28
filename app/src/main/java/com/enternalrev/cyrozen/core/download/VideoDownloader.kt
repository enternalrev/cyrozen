package com.enternalrev.cyrozen.core.download

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.enternalrev.cyrozen.core.network.CyrozenHttp
import com.enternalrev.cyrozen.data.prefs.DownloadedVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

object VideoDownloader {

    private fun sanitizeName(raw: String): String =
        raw.replace(Regex("""[^a-zA-Z0-9._ -]"""), "_").trim().take(64).ifBlank { "cyrozen_video" }

    suspend fun downloadToApp(
        context: Context,
        id: String,
        title: String,
        url: String,
        thumbUrl: String,
        onProgress: (Float) -> Unit,
    ): DownloadedVideo = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "downloads").apply { mkdirs() }
        val safe = sanitizeName(id)
        val outFile = File(dir, "$safe.mp4")
        streamToOutput(url, onProgress) { FileOutputStream(outFile) }
        DownloadedVideo(
            id = id,
            title = title,
            filePath = outFile.absolutePath,
            thumbUrl = thumbUrl,
            sizeBytes = outFile.length(),
        )
    }

    suspend fun downloadToPublicFile(
        context: Context,
        title: String,
        url: String,
        onProgress: (Float) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val fileName = "${sanitizeName(title)}_${System.currentTimeMillis() % 10000}.mp4"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "video/mp4")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Cyrozen")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Could not create file in Downloads")
            try {
                streamToOutput(url, onProgress) {
                    resolver.openOutputStream(uri) ?: throw IOException("Cannot open output stream")
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            "Downloads/Cyrozen/$fileName"
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Cyrozen").apply { mkdirs() }
            val outFile = File(dir, fileName)
            streamToOutput(url, onProgress) { FileOutputStream(outFile) }
            outFile.absolutePath
        }
    }

    private fun streamToOutput(
        url: String,
        onProgress: (Float) -> Unit,
        openStream: () -> OutputStream,
    ) {
        val req = Request.Builder().url(url).build()
        CyrozenHttp.client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body ?: throw IOException("Empty response")
            val total = body.contentLength()
            var readTotal = 0L
            val buf = ByteArray(32 * 1024)
            body.byteStream().use { input ->
                openStream().use { out ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        readTotal += n
                        if (total > 0) {
                            onProgress((readTotal.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                    out.flush()
                }
            }
        }
    }
}
