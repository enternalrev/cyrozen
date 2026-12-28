package com.enternalrev.cyrozen.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.enternalrev.cyrozen.data.manga.MangaChapter
import com.enternalrev.cyrozen.data.manga.MangaDexRepository
import com.enternalrev.cyrozen.data.manga.MangaFilter
import com.enternalrev.cyrozen.data.manga.MangaGenres
import com.enternalrev.cyrozen.data.manga.MangaItem
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.components.NothingPosterCard
import com.enternalrev.cyrozen.ui.components.NothingSearchBar
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MangaTab(
    showSearch: Boolean,
    safeOnly: Boolean = false,
    onOpenManga: (MangaItem) -> Unit,
) {
    val repo = remember { MangaDexRepository() }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var filter by remember { mutableStateOf(MangaFilter.ALL) }
    var genreId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<MangaItem>>(emptyList()) }
    var offset by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(reset: Boolean) {
        scope.launch {
            if (reset) {
                loading = true
                error = null
                offset = 0
            } else {
                if (loadingMore || loading) return@launch
                loadingMore = true
            }
            val nextOffset = if (reset) 0 else offset + 24
            runCatching { repo.browse(filter, genreId, activeQuery, nextOffset, safeOnly = safeOnly) }
                .onSuccess { list ->
                    items = if (reset) list else (items + list).distinctBy { it.id }
                    offset = nextOffset
                    loading = false
                    loadingMore = false
                }
                .onFailure {
                    if (reset) error = it.message ?: "Failed to load manga"
                    loading = false
                    loadingMore = false
                }
        }
    }

    LaunchedEffect(filter, genreId, activeQuery, safeOnly) {
        load(reset = true)
    }

    LaunchedEffect(gridState, items.size, loading, loadingMore) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .distinctUntilChanged()
            .collect { lastIdx ->
                if (items.isNotEmpty() && lastIdx >= items.size - 6 && !loading && !loadingMore) {
                    load(reset = false)
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showSearch) {
            NothingSearchBar(
                query = query,
                placeholder = "Search manga & manhwa...",
                onQueryChange = { query = it },
                onSearch = { activeQuery = query.trim() },
                onClear = {
                    query = ""
                    activeQuery = ""
                },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MangaFilter.entries.forEach { f ->
                NothingChip(
                    label = f.label,
                    selected = filter == f,
                    onClick = { filter = f },
                    accentDot = true,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MangaGenres.ALL.forEach { g ->
                NothingChip(
                    label = g.label,
                    selected = genreId == g.id,
                    onClick = { genreId = g.id },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        when {
            loading -> NothingLoadingState("LOADING MANGA...")
            error != null -> NothingErrorState(error!!) { load(reset = true) }
            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(items, key = { idx, m -> "${m.id}_$idx" }) { _, manga ->
                        NothingPosterCard(
                            title = manga.title,
                            thumbUrl = manga.coverUrl,
                            topBadge = manga.typeLabel,
                            bottomBadge = manga.status,
                            onClick = { onOpenManga(manga) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MangaDetailScreen(
    manga: MangaItem,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onReadChapter: (MangaChapter, List<String>) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalNothingColors.current
    val repo = remember { MangaDexRepository() }
    val scope = rememberCoroutineScope()

    var chapters by remember { mutableStateOf<List<MangaChapter>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingChapterId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(manga.id) {
        loading = true
        error = null
        runCatching { repo.chapters(manga.id) }
            .onSuccess {
                chapters = it
                loading = false
            }
            .onFailure {
                error = it.message ?: "Failed to load chapters"
                loading = false
            }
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
                text = manga.typeLabel,
                fontFamily = DotoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 1.5.sp,
                color = c.textPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToggleBookmark) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Bookmark",
                    tint = if (isBookmarked) c.accent else c.textPrimary,
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = manga.coverUrl.replace(".256.jpg", ".512.jpg"),
                        contentDescription = manga.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(110.dp)
                            .aspectRatio(0.7f)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, c.border, RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = manga.title,
                            fontFamily = DotoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = c.textPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${manga.typeLabel} · ${manga.status}",
                            fontFamily = MonoFont,
                            fontSize = 11.sp,
                            color = c.accent,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = manga.tags.take(4).joinToString(" · "),
                            fontFamily = MonoFont,
                            fontSize = 10.sp,
                            color = c.textSecondary,
                        )
                    }
                }
                if (manga.description.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = manga.description,
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = c.textSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "CHAPTERS (${chapters.size})",
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 1.2.sp,
                    color = c.textPrimary,
                )
            }

            if (loading) {
                item { NothingLoadingState("LOADING CHAPTERS...") }
            } else if (error != null) {
                item { NothingErrorState(error!!) {} }
            } else {
                items(chapters, key = { it.id }) { ch ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp))
                            .clickable(enabled = loadingChapterId == null) {
                                loadingChapterId = ch.id
                                scope.launch {
                                    runCatching { repo.pages(ch.id) }
                                        .onSuccess { pages ->
                                            loadingChapterId = null
                                            if (pages.isNotEmpty()) onReadChapter(ch, pages)
                                        }
                                        .onFailure { loadingChapterId = null }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ch.displayTitle,
                            fontFamily = MonoFont,
                            fontSize = 12.sp,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (loadingChapterId == ch.id) "..." else "${ch.pagesCount}P",
                            fontFamily = DotoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (loadingChapterId == ch.id) c.accent else c.textSecondary,
                        )
                    }
                }
            }
        }
    }
}
