package com.enternalrev.cyrozen.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.enternalrev.cyrozen.data.prefs.DownloadedVideo
import com.enternalrev.cyrozen.data.prefs.SavedBookmark
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont

@Composable
fun LibraryScreen(
    bookmarks: List<SavedBookmark>,
    downloads: List<DownloadedVideo>,
    safeMode: Boolean,
    verticalReader: Boolean,
    onToggleSafeMode: () -> Unit,
    onToggleVerticalReader: (Boolean) -> Unit,
    onOpenBookmark: (SavedBookmark) -> Unit,
    onRemoveBookmark: (SavedBookmark) -> Unit,
    onOpenDownload: (DownloadedVideo) -> Unit,
    onRemoveDownload: (DownloadedVideo) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalNothingColors.current
    val visibleBookmarks = if (safeMode) {
        bookmarks.filter { it.kind == "movie" || it.kind == "manga" }
    } else {
        bookmarks
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.textPrimary)
            }
            Text(
                text = "DOWNLOADS & SAVED",
                fontFamily = DotoFont,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                letterSpacing = 1.5.sp,
                color = c.textPrimary,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SAFE MODE",
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = c.textPrimary,
                )
                Text(
                    text = if (safeMode) "Only Movies & Safe Manga visible" else "All sections unlocked",
                    fontFamily = MonoFont,
                    fontSize = 11.sp,
                    color = c.textSecondary,
                )
            }
            Switch(
                checked = safeMode,
                onCheckedChange = { onToggleSafeMode() },
                colors = SwitchDefaults.colors(checkedTrackColor = androidx.compose.ui.graphics.Color(0xFF22C55E)),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "WEBTOON VERTICAL READER",
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = c.textPrimary,
                )
                Text(
                    text = if (verticalReader) "Continuous vertical scroll" else "Horizontal paged mode",
                    fontFamily = MonoFont,
                    fontSize = 11.sp,
                    color = c.textSecondary,
                )
            }
            Switch(
                checked = verticalReader,
                onCheckedChange = onToggleVerticalReader,
                colors = SwitchDefaults.colors(checkedTrackColor = c.accent),
            )
        }

        if (downloads.isEmpty() && visibleBookmarks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "NO DOWNLOADS OR SAVED ITEMS",
                    fontFamily = DotoFont,
                    fontSize = 13.sp,
                    color = c.textSecondary,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (downloads.isNotEmpty()) {
                    item {
                        Text(
                            text = "OFFLINE DOWNLOADS (${downloads.size})",
                            fontFamily = DotoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.2.sp,
                            color = c.textSecondary,
                        )
                    }
                    items(downloads, key = { "dl:${it.id}" }) { dl ->
                        val mb = dl.sizeBytes / (1024.0 * 1024.0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                                .clickable { onOpenDownload(dl) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = dl.thumbUrl,
                                contentDescription = dl.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 76.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.card),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "OFFLINE · ${String.format("%.1f MB", mb)}",
                                    fontFamily = DotoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = c.accent,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = dl.title,
                                    fontFamily = MonoFont,
                                    fontSize = 12.sp,
                                    color = c.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onRemoveDownload(dl) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = c.textSecondary)
                            }
                        }
                    }
                }

                if (visibleBookmarks.isNotEmpty()) {
                    item {
                        Text(
                            text = "BOOKMARKS (${visibleBookmarks.size})",
                            fontFamily = DotoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.2.sp,
                            color = c.textSecondary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(visibleBookmarks, key = { "${it.kind}:${it.id}" }) { bm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surface)
                                .border(1.dp, c.border, RoundedCornerShape(12.dp))
                                .clickable { onOpenBookmark(bm) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = bm.thumbUrl,
                                contentDescription = bm.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 56.dp, height = 72.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bm.kind.uppercase(),
                                    fontFamily = DotoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = c.accent,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = bm.title,
                                    fontFamily = MonoFont,
                                    fontSize = 12.sp,
                                    color = c.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onRemoveBookmark(bm) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = c.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
