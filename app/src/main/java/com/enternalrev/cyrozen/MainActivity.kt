package com.enternalrev.cyrozen

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.enternalrev.cyrozen.data.prefs.SavedBookmark
import com.enternalrev.cyrozen.ui.components.NothingTopBar
import com.enternalrev.cyrozen.ui.player.VideoPlayerScreen
import com.enternalrev.cyrozen.ui.reader.ImageReaderScreen
import com.enternalrev.cyrozen.ui.screens.DoujinDetailScreen
import com.enternalrev.cyrozen.ui.screens.DoujinTab
import com.enternalrev.cyrozen.ui.screens.HentaiTab
import com.enternalrev.cyrozen.ui.screens.LibraryScreen
import com.enternalrev.cyrozen.ui.screens.MangaDetailScreen
import com.enternalrev.cyrozen.ui.screens.MangaTab
import com.enternalrev.cyrozen.ui.screens.VideosTab
import com.enternalrev.cyrozen.ui.theme.CyrozenTheme
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont

enum class MainTab(val label: String) {
    VIDEOS("VIDEOS"),
    HENTAI("HENTAI"),
    MANGA("MANGA"),
    DOUJIN("DOUJIN"),
}

sealed interface OverlayRoute {
    data class VideoPlayer(val viewkey: String, val title: String, val thumbUrl: String) : OverlayRoute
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
            val verticalReader by prefs.verticalReader.collectAsState()
            val bookmarks by prefs.bookmarks.collectAsState()

            CyrozenTheme(isDark = isDark) {
                CyrozenRoot(
                    isDark = isDark,
                    verticalReader = verticalReader,
                    bookmarks = bookmarks,
                    onToggleTheme = { prefs.toggleDark() },
                    onToggleVerticalReader = { prefs.setVerticalReader(it) },
                    onToggleBookmark = { prefs.toggleBookmark(it) },
                )
            }
        }
    }
}

@Composable
private fun CyrozenRoot(
    isDark: Boolean,
    verticalReader: Boolean,
    bookmarks: List<SavedBookmark>,
    onToggleTheme: () -> Unit,
    onToggleVerticalReader: (Boolean) -> Unit,
    onToggleBookmark: (SavedBookmark) -> Unit,
) {
    val c = LocalNothingColors.current
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(MainTab.VIDEOS) }
    var showSearch by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf<OverlayRoute?>(null) }
    var pendingUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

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
        when (val route = overlay) {
            null -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    NothingTopBar(
                        title = "CYROZEN",
                        isDark = isDark,
                        onToggleTheme = onToggleTheme,
                        onToggleSearch = { showSearch = !showSearch },
                        onOpenLibrary = { overlay = OverlayRoute.Library },
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        when (activeTab) {
                            MainTab.VIDEOS -> VideosTab(
                                showSearch = showSearch,
                                onOpenVideo = { v ->
                                    overlay = OverlayRoute.VideoPlayer(v.viewkey, v.title, v.thumbUrl)
                                },
                            )
                            MainTab.HENTAI -> HentaiTab(
                                showSearch = showSearch,
                                onOpenVideo = { v ->
                                    overlay = OverlayRoute.VideoPlayer(v.viewkey, v.title, v.thumbUrl)
                                },
                            )
                            MainTab.MANGA -> MangaTab(
                                showSearch = showSearch,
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
                    NothingBottomNav(
                        activeTab = activeTab,
                        onSelect = { activeTab = it },
                    )
                }
            }

            is OverlayRoute.VideoPlayer -> {
                val bookmarked = bookmarks.any { it.kind == "video" && it.id == route.viewkey }
                VideoPlayerScreen(
                    viewkey = route.viewkey,
                    titleHint = route.title,
                    isBookmarked = bookmarked,
                    onToggleBookmark = { streams ->
                        onToggleBookmark(
                            SavedBookmark(
                                id = route.viewkey,
                                kind = "video",
                                title = streams.title.ifBlank { route.title },
                                thumbUrl = streams.posterUrl.ifBlank { route.thumbUrl },
                            )
                        )
                    },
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
                    verticalReader = verticalReader,
                    onToggleVerticalReader = onToggleVerticalReader,
                    onOpenBookmark = { bm ->
                        when (bm.kind) {
                            "video" -> overlay = OverlayRoute.VideoPlayer(bm.id, bm.title, bm.thumbUrl)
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
                    onBack = { overlay = null },
                )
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
    activeTab: MainTab,
    onSelect: (MainTab) -> Unit,
) {
    val c = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(50))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == activeTab
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = tab.label,
                    fontFamily = DotoFont,
                    fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    color = if (selected) c.textPrimary else c.textSecondary,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (selected) c.accent else c.surface)
                )
            }
        }
    }
}
