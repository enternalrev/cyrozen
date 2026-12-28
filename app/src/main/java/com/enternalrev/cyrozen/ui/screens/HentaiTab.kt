package com.enternalrev.cyrozen.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.enternalrev.cyrozen.data.hentaiser.HentaiserRepository
import com.enternalrev.cyrozen.data.hentaiser.HentaiserSort
import com.enternalrev.cyrozen.data.hentaiser.HentaiserTags
import com.enternalrev.cyrozen.data.hentaiser.HentaiserVideo
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.components.NothingSearchBar
import com.enternalrev.cyrozen.ui.components.NothingVideoCard
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun HentaiTab(
    showSearch: Boolean,
    onOpenVideo: (HentaiserVideo) -> Unit,
) {
    val repo = remember { HentaiserRepository() }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var sort by remember { mutableStateOf(HentaiserSort.HOT) }
    var selectedTag by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<HentaiserVideo>>(emptyList()) }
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
            runCatching {
                if (activeQuery.isNotBlank()) repo.search(activeQuery, targetPage)
                else repo.browse(sort, selectedTag, targetPage)
            }.onSuccess { list ->
                items = if (reset) list else (items + list).distinctBy { it.gid }
                page = targetPage
                loading = false
                loadingMore = false
            }.onFailure {
                if (reset) error = it.message ?: "Failed to load hentai"
                loading = false
                loadingMore = false
            }
        }
    }

    LaunchedEffect(sort, selectedTag, activeQuery) {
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
        AnimatedVisibility(
            visible = showSearch,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            NothingSearchBar(
                query = query,
                placeholder = "Search hentai...",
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
            HentaiserSort.entries.forEach { s ->
                NothingChip(
                    label = s.label,
                    selected = sort == s && selectedTag.isBlank() && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedTag = ""
                        sort = s
                    },
                    accentDot = true,
                )
            }
            NothingChip(
                label = "RANDOM",
                selected = false,
                onClick = {
                    scope.launch {
                        runCatching { repo.random() }.onSuccess { v ->
                            if (v != null) onOpenVideo(v)
                        }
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
            HentaiserTags.PRESETS.forEach { (label, slug) ->
                NothingChip(
                    label = label,
                    selected = selectedTag == slug && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedTag = slug
                    },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        when {
            loading -> NothingLoadingState("LOADING HENTAI...")
            error != null -> NothingErrorState(error!!) { load(reset = true) }
            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 170.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(items, key = { idx, v -> "${v.gid}_$idx" }) { _, video ->
                        val rate = video.rating.takeIf { it.isNotBlank() }?.let { "★$it" }.orEmpty()
                        NothingVideoCard(
                            title = video.title,
                            thumbUrl = video.coverUrl,
                            badge = "HD",
                            meta = listOf(video.viewsText, rate).filter { it.isNotBlank() }.joinToString(" · "),
                            onClick = { onOpenVideo(video) },
                        )
                    }
                }
            }
        }
    }
}
