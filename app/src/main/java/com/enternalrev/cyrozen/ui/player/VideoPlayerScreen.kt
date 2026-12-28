package com.enternalrev.cyrozen.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.enternalrev.cyrozen.core.network.CyrozenHttp
import com.enternalrev.cyrozen.data.phtv.PornhubRepository
import com.enternalrev.cyrozen.data.phtv.VideoStreams
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    viewkey: String,
    titleHint: String,
    isBookmarked: Boolean,
    onToggleBookmark: (VideoStreams) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val c = LocalNothingColors.current
    val repo = remember { PornhubRepository() }

    var streams by remember { mutableStateOf<VideoStreams?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var selectedQualityIdx by remember { mutableIntStateOf(0) }
    var isFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(viewkey, reloadNonce) {
        error = null
        streams = null
        runCatching { repo.resolveStreams(viewkey) }
            .onSuccess {
                streams = it
                // Default to 720p (or highest <= 720p) for fast startup; user can switch to 1080p+ anytime.
                val fastIdx = it.sources.indexOfFirst { s -> s.height <= 720 }
                selectedQualityIdx = if (fastIdx >= 0) fastIdx else 0
                if (it.sources.isEmpty()) error = "No playable video streams found."
            }
            .onFailure { error = it.message ?: "Failed to load stream" }
    }

    val exoPlayer = remember {
        val dsFactory = OkHttpDataSource.Factory(CyrozenHttp.client)
            .setUserAgent(CyrozenHttp.USER_AGENT)
            .setDefaultRequestProperties(mapOf("Referer" to "${CyrozenHttp.PH_BASE}/"))
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 45_000, 800, 1_500)
            .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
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
                streams?.let { s ->
                    IconButton(onClick = { onToggleBookmark(s) }) {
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
                            label = "${src.qualityLabel}${if (src.isHls) " HLS" else " MP4"}",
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
