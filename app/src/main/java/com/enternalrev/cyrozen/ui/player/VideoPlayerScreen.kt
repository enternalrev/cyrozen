package com.enternalrev.cyrozen.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.PlayerView
import com.enternalrev.cyrozen.core.download.VideoDownloader
import com.enternalrev.cyrozen.core.network.CyrozenHttp
import com.enternalrev.cyrozen.data.eporner.EpornerRepository
import com.enternalrev.cyrozen.data.hentaiser.HentaiserRepository
import com.enternalrev.cyrozen.data.phtv.PornhubRepository
import com.enternalrev.cyrozen.data.premium.PremiumPornRepository
import com.enternalrev.cyrozen.data.phtv.StreamSource
import com.enternalrev.cyrozen.data.phtv.VideoStreams
import com.enternalrev.cyrozen.data.prefs.DownloadedVideo
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont
import kotlinx.coroutines.launch
import java.io.File

sealed interface VideoPlayTarget {
    data class Pornhub(val viewkey: String, val title: String, val thumbUrl: String) : VideoPlayTarget
    data class Eporner(val id: String, val pageUrl: String, val title: String, val thumbUrl: String) : VideoPlayTarget
    data class Hentaiser(val gid: String, val title: String, val thumbUrl: String) : VideoPlayTarget
    data class HentaiMama(val episodeUrl: String, val title: String, val thumbUrl: String) : VideoPlayTarget
    data class Premium(val id: String, val pageUrl: String, val title: String, val thumbUrl: String) : VideoPlayTarget
    data class Local(val video: DownloadedVideo) : VideoPlayTarget
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    target: VideoPlayTarget,
    isBookmarked: Boolean,
    onToggleBookmark: (VideoStreams) -> Unit,
    onSavedToApp: (DownloadedVideo) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val c = LocalNothingColors.current
    val scope = rememberCoroutineScope()
    val phRepo = remember { PornhubRepository() }
    val epRepo = remember { EpornerRepository() }
    val htRepo = remember { HentaiserRepository() }
    val prRepo = remember { PremiumPornRepository() }

    val targetId = when (target) {
        is VideoPlayTarget.Pornhub -> target.viewkey
        is VideoPlayTarget.Eporner -> target.id
        is VideoPlayTarget.Hentaiser -> target.gid
        is VideoPlayTarget.HentaiMama -> target.episodeUrl
        is VideoPlayTarget.Premium -> target.id
        is VideoPlayTarget.Local -> target.video.id
    }
    val titleHint = when (target) {
        is VideoPlayTarget.Pornhub -> target.title
        is VideoPlayTarget.Eporner -> target.title
        is VideoPlayTarget.Hentaiser -> target.title
        is VideoPlayTarget.HentaiMama -> target.title
        is VideoPlayTarget.Premium -> target.title
        is VideoPlayTarget.Local -> target.video.title
    }
    val thumbHint = when (target) {
        is VideoPlayTarget.Pornhub -> target.thumbUrl
        is VideoPlayTarget.Eporner -> target.thumbUrl
        is VideoPlayTarget.Hentaiser -> target.thumbUrl
        is VideoPlayTarget.HentaiMama -> target.thumbUrl
        is VideoPlayTarget.Premium -> target.thumbUrl
        is VideoPlayTarget.Local -> target.video.thumbUrl
    }

    var streams by remember { mutableStateOf<VideoStreams?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var selectedQualityIdx by remember { mutableIntStateOf(0) }
    var isFullscreen by remember { mutableStateOf(false) }

    var showDownloadDialog by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(target, reloadNonce) {
        error = null
        streams = null
        when (target) {
            is VideoPlayTarget.Local -> {
                val uri = Uri.fromFile(File(target.video.filePath)).toString()
                streams = VideoStreams(
                    title = target.video.title,
                    durationSeconds = 0,
                    posterUrl = target.video.thumbUrl,
                    sources = listOf(StreamSource("OFFLINE", 720, uri, isHls = false)),
                )
                selectedQualityIdx = 0
            }
            is VideoPlayTarget.Pornhub -> {
                runCatching { phRepo.resolveStreams(target.viewkey) }
                    .onSuccess {
                        streams = it
                        // Prefer progressive MP4 <= 720p or HLS <= 720p for fast, stall-free playback
                        val fastIdx = it.sources.indexOfFirst { s -> !s.isHls && s.height <= 720 }
                            .takeIf { idx -> idx >= 0 }
                            ?: it.sources.indexOfFirst { s -> s.height <= 720 }.takeIf { idx -> idx >= 0 }
                            ?: 0
                        selectedQualityIdx = fastIdx
                        if (it.sources.isEmpty()) error = "No playable video streams found."
                    }
                    .onFailure { error = it.message ?: "Failed to load stream" }
            }
            is VideoPlayTarget.Eporner -> {
                runCatching { epRepo.resolveStreams(target.pageUrl, target.title) }
                    .onSuccess {
                        streams = it
                        val fastIdx = it.sources.indexOfFirst { s -> s.height <= 720 }
                        selectedQualityIdx = if (fastIdx >= 0) fastIdx else 0
                        if (it.sources.isEmpty()) error = "No playable video streams found."
                    }
                    .onFailure { error = it.message ?: "Failed to load stream" }
            }
            is VideoPlayTarget.Hentaiser -> {
                runCatching { htRepo.resolveStreams(target.gid, target.title) }
                    .onSuccess {
                        streams = it
                        val fastIdx = it.sources.indexOfFirst { s -> s.height <= 720 }
                        selectedQualityIdx = if (fastIdx >= 0) fastIdx else 0
                        if (it.sources.isEmpty()) error = "No playable hentai streams found."
                    }
                    .onFailure { error = it.message ?: "Failed to load hentai stream" }
            }
            is VideoPlayTarget.HentaiMama -> {
                runCatching { htRepo.resolveHentaiMamaStreams(target.episodeUrl, target.title) }
                    .onSuccess {
                        streams = it
                        val fastIdx = it.sources.indexOfFirst { s -> s.height <= 720 }
                        selectedQualityIdx = if (fastIdx >= 0) fastIdx else 0
                        if (it.sources.isEmpty()) error = "No playable hentai streams found."
                    }
                    .onFailure { error = it.message ?: "Failed to load hentai stream" }
            }
            is VideoPlayTarget.Premium -> {
                runCatching { prRepo.resolveStreams(target.pageUrl, target.title) }
                    .onSuccess {
                        streams = it
                        val fastIdx = it.sources.indexOfFirst { s -> s.height <= 720 }
                        selectedQualityIdx = if (fastIdx >= 0) fastIdx else 0
                        if (it.sources.isEmpty()) error = "No playable streams found."
                    }
                    .onFailure { error = it.message ?: "Failed to load stream" }
            }
        }
    }

    val exoPlayer = remember {
        val referer = when (target) {
            is VideoPlayTarget.Eporner -> "https://www.eporner.com/"
            is VideoPlayTarget.Hentaiser -> "https://www.hentaiser.app/"
            is VideoPlayTarget.HentaiMama -> "https://hentaimama.io/"
            is VideoPlayTarget.Premium -> "https://www.freepornvideos.xxx/"
            else -> "${CyrozenHttp.PH_BASE}/"
        }
        val httpFactory = OkHttpDataSource.Factory(CyrozenHttp.client)
            .setUserAgent(CyrozenHttp.USER_AGENT)
            .setDefaultRequestProperties(mapOf("Referer" to referer))
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20_000, 90_000, 500, 1_500)
            .setBackBuffer(15_000, true)
            .build()
        val trackSelector = DefaultTrackSelector(context)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { w ->
                WindowCompat.getInsetsController(w, w.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(isFullscreen) {
        activity?.let { act ->
            act.requestedOrientation = if (isFullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            if (isFullscreen) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val activeSource = streams?.sources?.getOrNull(selectedQualityIdx)
    LaunchedEffect(activeSource?.url) {
        val src = activeSource ?: return@LaunchedEffect
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val item = MediaItem.Builder()
            .setUri(src.url)
            .apply {
                if (src.isHls) setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            .build()
        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        if (pos > 0L) exoPlayer.seekTo(pos)
        exoPlayer.playWhenReady = true
    }

    if (showDownloadDialog && streams != null) {
        val downloadable = streams!!.sources.firstOrNull { !it.isHls } ?: activeSource
        Dialog(onDismissRequest = { if (!downloading) showDownloadDialog = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp))
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c.accent))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "DOWNLOAD VIDEO",
                        fontFamily = DotoFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = c.textPrimary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = downloadable?.qualityLabel?.let { "Quality: $it MP4" } ?: "No MP4 stream available",
                    fontFamily = MonoFont,
                    fontSize = 11.sp,
                    color = c.textSecondary,
                )
                if (downloading) {
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        color = c.accent,
                        trackColor = c.border,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${(downloadProgress * 100).toInt()}%",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = c.textPrimary,
                    )
                }
                downloadStatus?.let { msg ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = msg,
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = c.accent,
                    )
                }
                Spacer(Modifier.height(16.dp))
                if (downloadable != null && !downloadable.isHls) {
                    Button(
                        enabled = !downloading,
                        onClick = {
                            downloading = true
                            downloadProgress = 0f
                            downloadStatus = null
                            scope.launch {
                                runCatching {
                                    VideoDownloader.downloadToApp(
                                        context = context,
                                        id = targetId,
                                        title = streams!!.title.ifBlank { titleHint },
                                        url = downloadable.url,
                                        thumbUrl = streams!!.posterUrl.ifBlank { thumbHint },
                                        onProgress = { downloadProgress = it },
                                    )
                                }.onSuccess { saved ->
                                    onSavedToApp(saved)
                                    downloading = false
                                    downloadStatus = "Saved inside app (Downloads tab)"
                                }.onFailure {
                                    downloading = false
                                    downloadStatus = "Failed: ${it.message}"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("SAVE IN APP (OFFLINE)", fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        enabled = !downloading,
                        onClick = {
                            downloading = true
                            downloadProgress = 0f
                            downloadStatus = null
                            scope.launch {
                                runCatching {
                                    VideoDownloader.downloadToPublicFile(
                                        context = context,
                                        title = streams!!.title.ifBlank { titleHint },
                                        url = downloadable.url,
                                        onProgress = { downloadProgress = it },
                                    )
                                }.onSuccess { path ->
                                    downloading = false
                                    downloadStatus = "Saved to $path"
                                }.onFailure {
                                    downloading = false
                                    downloadStatus = "Failed: ${it.message}"
                                }
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("DOWNLOAD TO FILE", fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.textPrimary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    enabled = !downloading,
                    onClick = { showDownloadDialog = false },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("CLOSE", fontFamily = DotoFont, fontSize = 12.sp, color = c.textSecondary)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    text = (streams?.title?.ifBlank { titleHint } ?: titleHint).uppercase(),
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (target !is VideoPlayTarget.Local && streams != null) {
                    IconButton(onClick = {
                        downloadStatus = null
                        showDownloadDialog = true
                    }) {
                        Icon(Icons.Outlined.Download, contentDescription = "Download", tint = Color.White)
                    }
                    IconButton(onClick = { onToggleBookmark(streams!!) }) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) c.accent else Color.White,
                        )
                    }
                }
                IconButton(onClick = { isFullscreen = true }) {
                    Icon(Icons.Outlined.Fullscreen, contentDescription = "Fullscreen", tint = Color.White)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when {
                error != null -> NothingErrorState(error!!) { reloadNonce++ }
                streams == null -> NothingLoadingState("LOADING VIDEO...")
                else -> {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isFullscreen) {
                        IconButton(
                            onClick = { isFullscreen = false },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                        ) {
                            Icon(
                                Icons.Outlined.FullscreenExit,
                                contentDescription = "Exit Fullscreen",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
        }

        if (!isFullscreen && streams != null && streams!!.sources.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bg)
                    .padding(16.dp),
            ) {
                Text(
                    text = "QUALITY",
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    color = c.textSecondary,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    streams!!.sources.forEachIndexed { idx, src ->
                        NothingChip(
                            label = if (src.qualityLabel == "OFFLINE") "OFFLINE" else "${src.qualityLabel}${if (src.isHls) " HLS" else " MP4"}",
                            selected = idx == selectedQualityIdx,
                            onClick = { selectedQualityIdx = idx },
                            accentDot = true,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = streams!!.title,
                    fontFamily = MonoFont,
                    fontSize = 12.sp,
                    color = c.textPrimary,
                )
            }
        }
    }
}
