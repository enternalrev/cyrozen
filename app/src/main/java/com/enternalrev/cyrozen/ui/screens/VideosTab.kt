package com.enternalrev.cyrozen.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.enternalrev.cyrozen.data.phtv.PornhubRepository
import com.enternalrev.cyrozen.data.phtv.VideoCategories
import com.enternalrev.cyrozen.data.phtv.VideoItem
import com.enternalrev.cyrozen.data.phtv.VideoOrientation
import com.enternalrev.cyrozen.data.phtv.VideoSort
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.components.NothingSearchBar
import com.enternalrev.cyrozen.ui.components.NothingVideoCard
import kotlinx.coroutines.launch

@Composable
fun VideosTab(
    showSearch: Boolean,
    onOpenVideo: (VideoItem) -> Unit,
) {
    val repo = remember { PornhubRepository() }
    val scope = rememberCoroutineScope()

    var orientation by remember { mutableStateOf(VideoOrientation.STRAIGHT) }
    var sort by remember { mutableStateOf(VideoSort.HOT) }
    var categoryId by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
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
                if (loadingMore) return@launch
                loadingMore = true
            }
            val targetPage = if (reset) 1 else page + 1
            runCatching {
                when {
                    activeQuery.isNotBlank() -> repo.search(orientation, activeQuery, targetPage)
                    categoryId.isNotBlank() -> repo.category(orientation, categoryId, targetPage, sort)
                    else -> repo.home(orientation, targetPage, sort)
                }
            }.onSuccess { list ->
                items = if (reset) list else (items + list).distinctBy { it.viewkey }
                page = targetPage
                loading = false
                loadingMore = false
            }.onFailure {
                if (reset) error = it.message ?: "Failed to load videos"
                loading = false
                loadingMore = false
            }
        }
    }

    LaunchedEffect(orientation, sort, categoryId, activeQuery) {
        load(reset = true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showSearch) {
            NothingSearchBar(
                query = query,
                placeholder = "Search PHTV videos...",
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
            VideoSort.entries.forEach { s ->
                NothingChip(
                    label = s.label,
                    selected = sort == s && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        sort = s
                    },
                    accentDot = true,
                )
            }
            VideoOrientation.entries.forEach { o ->
                NothingChip(
                    label = o.label,
                    selected = orientation == o,
                    onClick = {
                        orientation = o
                        categoryId = ""
                    },
                )
            }
        }

        if (orientation == VideoOrientation.STRAIGHT && activeQuery.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VideoCategories.POPULAR.filter { it.id != "36" }.forEach { cat ->
                    NothingChip(
                        label = cat.name,
                        selected = categoryId == cat.id,
                        onClick = { categoryId = cat.id },
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        when {
            loading -> NothingLoadingState("FETCHING PHTV...")
            error != null -> NothingErrorState(error!!) { load(reset = true) }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 170.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(items, key = { _, v -> v.viewkey }) { idx, video ->
                        if (idx >= items.size - 4 && !loadingMore) {
                            LaunchedEffect(page) { load(reset = false) }
                        }
                        NothingVideoCard(
                            title = video.title,
                            thumbUrl = video.thumbUrl,
                            badge = video.durationText,
                            meta = listOf(video.viewsText, video.ratingText).filter { it.isNotBlank() }.joinToString(" · "),
                            onClick = { onOpenVideo(video) },
                        )
                    }
                }
            }
        }
    }
}
