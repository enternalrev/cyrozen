package com.enternalrev.cyrozen

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.enternalrev.cyrozen.core.update.AppUpdateInfo
import com.enternalrev.cyrozen.core.update.UpdateChecker
import com.enternalrev.cyrozen.data.manga.MangaItem
import com.enternalrev.cyrozen.data.prefs.CyrozenPrefs
import com.enternalrev.cyrozen.data.prefs.DownloadedVideo
import com.enternalrev.cyrozen.data.prefs.SavedBookmark
import com.enternalrev.cyrozen.ui.components.NothingTopBar
import com.enternalrev.cyrozen.ui.player.VideoPlayTarget
import com.enternalrev.cyrozen.ui.player.VideoPlayerScreen
import com.enternalrev.cyrozen.ui.reader.ImageReaderScreen
import com.enternalrev.cyrozen.ui.screens.DoujinDetailScreen
import com.enternalrev.cyrozen.ui.screens.DoujinTab
import com.enternalrev.cyrozen.ui.screens.EpornerTab
import com.enternalrev.cyrozen.ui.screens.HentaiTab
import com.enternalrev.cyrozen.ui.screens.LibraryScreen
import com.enternalrev.cyrozen.ui.screens.MangaDetailScreen
import com.enternalrev.cyrozen.ui.screens.MangaTab
import com.enternalrev.cyrozen.ui.screens.PremiumPornTab
import com.enternalrev.cyrozen.ui.screens.VideosTab
import com.enternalrev.cyrozen.ui.theme.CyrozenTheme
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont

enum class MainTab(val label: String, val isSafe: Boolean) {
    VIDEOS("VIDEOS", false),
    PREMIUM("PREMIUM PORN", false),
    EPORNER("EPORNER", false),
    HENTAI("HENTAI", false),
    MANGA("MANGA", true),
    DOUJIN("DOUJIN", false),
}

sealed interface OverlayRoute {
    data class VideoPlayer(val target: VideoPlayTarget) : OverlayRoute
    data class MangaDetail(val manga: MangaItem) : OverlayRoute
    data class DoujinDetail(val galleryId: Int) : OverlayRoute
    data class Reader(val title: String, val pages: List<String>, val returnTo: OverlayRoute?) : OverlayRoute
    data object Library : OverlayRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = CyrozenPrefs(applicationContext)
        setContent {
            val isDark by prefs.isDark.collectAsState()
            val safeMode by prefs.safeMode.collectAsState()
            val verticalReader by prefs.verticalReader.collectAsState()
            val bookmarks by prefs.bookmarks.collectAsState()
            val downloads by prefs.downloads.collectAsState()

            CyrozenTheme(isDark = isDark) {
                CyrozenRoot(
                    isDark = isDark,
                    safeMode = safeMode,
                    verticalReader = verticalReader,
                    bookmarks = bookmarks,
                    downloads = downloads,
                    onToggleSafeMode = { prefs.toggleSafeMode() },
                    onToggleTheme = { prefs.toggleDark() },
                    onToggleVerticalReader = { prefs.setVerticalReader(it) },
                    onToggleBookmark = { prefs.toggleBookmark(it) },
                    onAddDownload = { prefs.addDownload(it) },
                    onRemoveDownload = { prefs.removeDownload(it) },
                )
            }
        }
    }
}

@Composable
private fun CyrozenRoot(
    isDark: Boolean,
    safeMode: Boolean,
    verticalReader: Boolean,
    bookmarks: List<SavedBookmark>,
    downloads: List<DownloadedVideo>,
    onToggleSafeMode: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleVerticalReader: (Boolean) -> Unit,
    onToggleBookmark: (SavedBookmark) -> Unit,
    onAddDownload: (DownloadedVideo) -> Unit,
    onRemoveDownload: (DownloadedVideo) -> Unit,
) {
    val c = LocalNothingColors.current
    val context = LocalContext.current
    val visibleTabs = remember(safeMode) {
        if (safeMode) MainTab.entries.filter { it.isSafe } else MainTab.entries.toList()
    }
    var activeTab by remember { mutableStateOf(if (safeMode) MainTab.MANGA else MainTab.VIDEOS) }
    var showSearch by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf<OverlayRoute?>(null) }
    var pendingUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

    LaunchedEffect(safeMode) {
        if (safeMode && !activeTab.isSafe) {
            activeTab = MainTab.MANGA
        }
    }

    LaunchedEffect(Unit) {
        pendingUpdate = UpdateChecker.checkForUpdate()
    }

    pendingUpdate?.let { update ->
        UpdatePopupDialog(
            info = update,
            onDismiss = { pendingUpdate = null },
            onUpdate = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                context.startActivity(intent)
                pendingUpdate = null
            },
        )
    }

    BackHandler(enabled = overlay != null) {
        overlay = when (val cur = overlay) {
            is OverlayRoute.Reader -> cur.returnTo
            else -> null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            NothingTopBar(
                title = "CYROZEN",
                isDark = isDark,
                safeMode = safeMode,
                onToggleSafeMode = onToggleSafeMode,
                onToggleTheme = onToggleTheme,
                onToggleSearch = { showSearch = !showSearch },
                onOpenLibrary = { overlay = OverlayRoute.Library },
            )
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 32 })
                            .togetherWith(fadeOut(tween(140)))
                    },
                    label = "tabTransition",
                ) { tab ->
                    when (tab) {
                        MainTab.VIDEOS -> VideosTab(
                            showSearch = showSearch,
                            onOpenVideo = { v ->
                                overlay = OverlayRoute.VideoPlayer(
                                    VideoPlayTarget.Pornhub(v.viewkey, v.title, v.thumbUrl)
                                )
                            },
                        )
                        MainTab.PREMIUM -> PremiumPornTab(
                            showSearch = showSearch,
                            onOpenVideo = { v ->
                                overlay = OverlayRoute.VideoPlayer(
                                    VideoPlayTarget.Premium(v.id, v.url, v.title, v.thumbUrl)
                                )
                            },
                        )
                        MainTab.EPORNER -> EpornerTab(
                            showSearch = showSearch,
                            onOpenVideo = { v ->
                                overlay = OverlayRoute.VideoPlayer(
                                    VideoPlayTarget.Eporner(v.id, v.url, v.title, v.thumbUrl)
                                )
                            },
                        )
                        MainTab.HENTAI -> HentaiTab(
                            showSearch = showSearch,
                            onOpenVideo = { v ->
                                overlay = OverlayRoute.VideoPlayer(
                                    VideoPlayTarget.Hentaiser(v.gid, v.title, v.coverUrl)
                                )
                            },
                            onOpenEpisode = { ep ->
                                overlay = OverlayRoute.VideoPlayer(
                                    VideoPlayTarget.HentaiMama(ep.url, ep.title, ep.thumbUrl)
                                )
                            },
                        )
                        MainTab.MANGA -> MangaTab(
                            showSearch = showSearch,
                            safeOnly = safeMode,
                            onOpenManga = { m ->
                                overlay = OverlayRoute.MangaDetail(m)
                            },
                        )
                        MainTab.DOUJIN -> DoujinTab(
                            showSearch = showSearch,
                            onOpenDoujin = { id ->
                                overlay = OverlayRoute.DoujinDetail(id)
                            },
                        )
                    }
                }
            }
            NothingBottomNav(
                tabs = visibleTabs,
                activeTab = activeTab,
                onSelect = { activeTab = it },
            )
        }

        AnimatedVisibility(
            visible = overlay != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 10 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 10 },
        ) {
            overlay?.let { route ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(c.bg),
                ) {
                    when (route) {
                        is OverlayRoute.VideoPlayer -> {
                            val (bmKind, bmId, bmSub) = when (val t = route.target) {
                                is VideoPlayTarget.Pornhub -> Triple("video", t.viewkey, "")
                                is VideoPlayTarget.Eporner -> Triple("eporner", t.id, t.pageUrl)
                                is VideoPlayTarget.Hentaiser -> Triple("hentai", t.gid, "")
                                is VideoPlayTarget.HentaiMama -> Triple("hentai_ch", t.episodeUrl, "")
                                is VideoPlayTarget.Premium -> Triple("premium", t.id, t.pageUrl)
                                is VideoPlayTarget.Local -> Triple("local", t.video.id, "")
                            }
                            val bookmarked = bookmarks.any { it.kind == bmKind && it.id == bmId }
                            VideoPlayerScreen(
                                target = route.target,
                                isBookmarked = bookmarked,
                                onToggleBookmark = { streams ->
                                    val title = when (val t = route.target) {
                                        is VideoPlayTarget.Pornhub -> streams.title.ifBlank { t.title }
                                        is VideoPlayTarget.Eporner -> streams.title.ifBlank { t.title }
                                        is VideoPlayTarget.Hentaiser -> streams.title.ifBlank { t.title }
                                        is VideoPlayTarget.HentaiMama -> streams.title.ifBlank { t.title }
                                        is VideoPlayTarget.Premium -> streams.title.ifBlank { t.title }
                                        is VideoPlayTarget.Local -> t.video.title
                                    }
                                    val thumb = when (val t = route.target) {
                                        is VideoPlayTarget.Pornhub -> streams.posterUrl.ifBlank { t.thumbUrl }
                                        is VideoPlayTarget.Eporner -> streams.posterUrl.ifBlank { t.thumbUrl }
                                        is VideoPlayTarget.Hentaiser -> streams.posterUrl.ifBlank { t.thumbUrl }
                                        is VideoPlayTarget.HentaiMama -> streams.posterUrl.ifBlank { t.thumbUrl }
                                        is VideoPlayTarget.Premium -> streams.posterUrl.ifBlank { t.thumbUrl }
                                        is VideoPlayTarget.Local -> t.video.thumbUrl
                                    }
                                    onToggleBookmark(
                                        SavedBookmark(
                                            id = bmId,
                                            kind = bmKind,
                                            title = title,
                                            thumbUrl = thumb,
                                            subtitle = bmSub,
                                        )
                                    )
                                },
                                onSavedToApp = onAddDownload,
                                onBack = { overlay = null },
                            )
                        }

                        is OverlayRoute.MangaDetail -> {
                            val bookmarked = bookmarks.any { it.kind == "manga" && it.id == route.manga.id }
                            MangaDetailScreen(
                                manga = route.manga,
                                isBookmarked = bookmarked,
                                onToggleBookmark = {
                                    onToggleBookmark(
                                        SavedBookmark(
                                            id = route.manga.id,
                                            kind = "manga",
                                            title = route.manga.title,
                                            thumbUrl = route.manga.coverUrl,
                                            subtitle = route.manga.typeLabel,
                                        )
                                    )
                                },
                                onReadChapter = { ch, pages ->
                                    overlay = OverlayRoute.Reader(
                                        title = "${route.manga.title} · ${ch.displayTitle}",
                                        pages = pages,
                                        returnTo = route,
                                    )
                                },
                                onBack = { overlay = null },
                            )
                        }

                        is OverlayRoute.DoujinDetail -> {
                            val idStr = route.galleryId.toString()
                            val bookmarked = bookmarks.any { it.kind == "doujin" && it.id == idStr }
                            DoujinDetailScreen(
                                galleryId = route.galleryId,
                                isBookmarked = bookmarked,
                                onToggleBookmark = { detail ->
                                    onToggleBookmark(
                                        SavedBookmark(
                                            id = idStr,
                                            kind = "doujin",
                                            title = detail.title,
                                            thumbUrl = detail.coverUrl,
                                            subtitle = "#$idStr",
                                        )
                                    )
                                },
                                onRead = { detail ->
                                    overlay = OverlayRoute.Reader(
                                        title = detail.title,
                                        pages = detail.pages,
                                        returnTo = route,
                                    )
                                },
                                onBack = { overlay = null },
                            )
                        }

                        is OverlayRoute.Reader -> {
                            ImageReaderScreen(
                                title = route.title,
                                pages = route.pages,
                                initialVertical = verticalReader,
                                onBack = { overlay = route.returnTo },
                            )
                        }

                        OverlayRoute.Library -> {
                            LibraryScreen(
                                bookmarks = bookmarks,
                                downloads = downloads,
                                safeMode = safeMode,
                                verticalReader = verticalReader,
                                onToggleSafeMode = onToggleSafeMode,
                                onToggleVerticalReader = onToggleVerticalReader,
                                onOpenBookmark = { bm ->
                                    when (bm.kind) {
                                        "hentai" -> overlay = OverlayRoute.VideoPlayer(
                                            VideoPlayTarget.Hentaiser(bm.id, bm.title, bm.thumbUrl)
                                        )
                                        "hentai_ch" -> overlay = OverlayRoute.VideoPlayer(
                                            VideoPlayTarget.HentaiMama(bm.id, bm.title, bm.thumbUrl)
                                        )
                                        "premium" -> overlay = OverlayRoute.VideoPlayer(
                                            VideoPlayTarget.Premium(bm.id, bm.subtitle, bm.title, bm.thumbUrl)
                                        )
                                        "video" -> overlay = OverlayRoute.VideoPlayer(
                                            VideoPlayTarget.Pornhub(bm.id, bm.title, bm.thumbUrl)
                                        )
                                        "eporner" -> overlay = OverlayRoute.VideoPlayer(
                                            VideoPlayTarget.Eporner(bm.id, bm.subtitle, bm.title, bm.thumbUrl)
                                        )
                                        "doujin" -> bm.id.toIntOrNull()?.let { overlay = OverlayRoute.DoujinDetail(it) }
                                        "manga" -> overlay = OverlayRoute.MangaDetail(
                                            MangaItem(
                                                id = bm.id,
                                                title = bm.title,
                                                description = "",
                                                coverUrl = bm.thumbUrl,
                                                status = "",
                                                originalLanguage = if (bm.subtitle == "MANHWA") "ko" else "ja",
                                                tags = emptyList(),
                                            )
                                        )
                                    }
                                },
                                onRemoveBookmark = onToggleBookmark,
                                onOpenDownload = { dl ->
                                    overlay = OverlayRoute.VideoPlayer(VideoPlayTarget.Local(dl))
                                },
                                onRemoveDownload = onRemoveDownload,
                                onBack = { overlay = null },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdatePopupDialog(
    info: AppUpdateInfo,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit,
) {
    val c = LocalNothingColors.current
    Dialog(onDismissRequest = onDismiss) {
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
                    text = "UPDATE AVAILABLE",
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    letterSpacing = 1.2.sp,
                    color = c.textPrimary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "v${BuildConfig.VERSION_NAME} → v${info.versionName}",
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = c.accent,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = info.releaseNotes,
                fontFamily = MonoFont,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = c.textSecondary,
                maxLines = 6,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("LATER", fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = c.textSecondary)
                }
                Button(
                    onClick = onUpdate,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("UPDATE", fontFamily = DotoFont, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun NothingBottomNav(
    tabs: List<MainTab>,
    activeTab: MainTab,
    onSelect: (MainTab) -> Unit,
) {
    val c = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(50))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(50))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val selected = tab == activeTab
            val textColor by animateColorAsState(if (selected) c.textPrimary else c.textSecondary, label = "navText")
            val dotWidth by animateDpAsState(if (selected) 14.dp else 4.dp, label = "navDot")
            val dotColor by animateColorAsState(if (selected) c.accent else c.surface, label = "navDotColor")

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = tab.label,
                    fontFamily = DotoFont,
                    fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    color = textColor,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .size(width = dotWidth, height = 4.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}
