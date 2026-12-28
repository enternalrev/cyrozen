package com.enternalrev.cyrozen.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.enternalrev.cyrozen.data.nclient.DoujinDetail
import com.enternalrev.cyrozen.data.nclient.DoujinGallery
import com.enternalrev.cyrozen.data.nclient.DoujinSort
import com.enternalrev.cyrozen.data.nclient.DoujinTags
import com.enternalrev.cyrozen.data.nclient.NhentaiRepository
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
fun DoujinTab(
    showSearch: Boolean,
    onOpenDoujin: (Int) -> Unit,
) {
    val repo = remember { NhentaiRepository() }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var sort by remember { mutableStateOf(DoujinSort.RECENT) }
    var selectedTagQuery by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<DoujinGallery>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(reset: Boolean) {
        scope.launch {
            if (reset) {
                loading = true
                error = null
                page = 1
            } else {
                if (loadingMore || loading) return@launch
                loadingMore = true
            }
            val targetPage = if (reset) 1 else page + 1
            val effectiveQuery = when {
                activeQuery.isNotBlank() -> activeQuery
                selectedTagQuery.isNotBlank() -> selectedTagQuery
                else -> ""
            }
            runCatching {
                if (effectiveQuery.isNotBlank()) repo.search(effectiveQuery, targetPage, sort)
                else repo.browse(targetPage, sort)
            }.onSuccess { list ->
                items = if (reset) list else (items + list).distinctBy { it.id }
                page = targetPage
                loading = false
                loadingMore = false
            }.onFailure {
                if (reset) error = it.message ?: "Failed to load doujin"
                loading = false
                loadingMore = false
            }
        }
    }

    LaunchedEffect(sort, selectedTagQuery, activeQuery) {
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
                placeholder = "Search doujin or #code...",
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
            DoujinSort.entries.forEach { s ->
                NothingChip(
                    label = s.label,
                    selected = sort == s,
                    onClick = { sort = s },
                    accentDot = true,
                )
            }
            NothingChip(
                label = "RANDOM",
                selected = false,
                onClick = {
                    scope.launch {
                        runCatching { repo.random() }.onSuccess { onOpenDoujin(it.id) }
                    }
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
            DoujinTags.PRESETS.forEach { (label, tagQ) ->
                NothingChip(
                    label = label,
                    selected = selectedTagQuery == tagQ && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedTagQuery = tagQ
                    },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        when {
            loading -> NothingLoadingState("LOADING DOUJIN...")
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
                    itemsIndexed(items, key = { idx, g -> "${g.id}_$idx" }) { _, gallery ->
                        NothingPosterCard(
                            title = gallery.title,
                            thumbUrl = gallery.thumbUrl,
                            topBadge = "#${gallery.id}",
                            bottomBadge = if (gallery.numPages > 0) "${gallery.numPages}P" else "",
                            onClick = { onOpenDoujin(gallery.id) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DoujinDetailScreen(
    galleryId: Int,
    isBookmarked: Boolean,
    onToggleBookmark: (DoujinDetail) -> Unit,
    onRead: (DoujinDetail) -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalNothingColors.current
    val repo = remember { NhentaiRepository() }
    var detail by remember { mutableStateOf<DoujinDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(galleryId, reloadNonce) {
        error = null
        detail = null
        runCatching { repo.detail(galleryId) }
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "Failed to load gallery #$galleryId" }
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
                text = "#$galleryId",
                fontFamily = DotoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = c.textPrimary,
                modifier = Modifier.weight(1f),
            )
            detail?.let { d ->
                IconButton(onClick = { onToggleBookmark(d) }) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (isBookmarked) c.accent else c.textPrimary,
                    )
                }
            }
        }

        when {
            error != null -> NothingErrorState(error!!) { reloadNonce++ }
            detail == null -> NothingLoadingState("LOADING DOUJIN...")
            else -> {
                val d = detail!!
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = d.coverUrl,
                            contentDescription = d.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(120.dp)
                                .aspectRatio(0.7f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, c.border, RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = d.title,
                                fontFamily = DotoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = c.textPrimary,
                            )
                            if (d.subtitle.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = d.subtitle,
                                    fontFamily = MonoFont,
                                    fontSize = 11.sp,
                                    color = c.textSecondary,
                                    maxLines = 2,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${d.numPages} PAGES · ♥ ${d.favorites}",
                                fontFamily = MonoFont,
                                fontSize = 11.sp,
                                color = c.accent,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { onRead(d) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text(
                            text = "READ NOW (${d.numPages}P)",
                            fontFamily = DotoFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            letterSpacing = 1.5.sp,
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "TAGS",
                        fontFamily = DotoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                        color = c.textSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        d.tags.forEach { t ->
                            NothingChip(
                                label = "${t.type}: ${t.name}",
                                selected = false,
                                onClick = {},
                            )
                        }
                    }
                }
            }
        }
    }
}
