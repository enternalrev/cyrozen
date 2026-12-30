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
import com.enternalrev.cyrozen.data.eporner.EpornerCategories
import com.enternalrev.cyrozen.data.eporner.EpornerOrder
import com.enternalrev.cyrozen.data.eporner.EpornerRepository
import com.enternalrev.cyrozen.data.eporner.EpornerVideo
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.components.NothingSearchBar
import com.enternalrev.cyrozen.ui.components.NothingVideoCard
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun EpornerTab(
    showSearch: Boolean,
    onOpenVideo: (EpornerVideo) -> Unit,
) {
    val repo = remember { EpornerRepository() }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var order by remember { mutableStateOf(EpornerOrder.MOST_POPULAR) }
    var selectedPreset by remember { mutableStateOf("all") }
    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<EpornerVideo>>(emptyList()) }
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
            val effectiveQuery = activeQuery.ifBlank { selectedPreset }
            runCatching { repo.search(effectiveQuery, targetPage, order) }
                .onSuccess { list ->
                    items = if (reset) list else (items + list).distinctBy { it.id }
                    page = targetPage
                    loading = false
                    loadingMore = false
                }
                .onFailure {
                    if (reset) error = it.message ?: "Failed to load videos"
                    loading = false
                    loadingMore = false
                }
        }
    }

    LaunchedEffect(order, selectedPreset, activeQuery) {
        load(reset = true)
    }

    LaunchedEffect(gridState) {
        snapshotFlow {
            Triple(
                gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0,
                items.size,
                loading || loadingMore,
            )
        }
            .distinctUntilChanged()
            .collect { (lastIdx, total, busy) ->
                if (total > 0 && lastIdx >= total - 8 && !busy) {
                    load(reset = false)
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showSearch) {
            NothingSearchBar(
                query = query,
                placeholder = "Search eporner...",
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
            EpornerOrder.entries.forEach { o ->
                NothingChip(
                    label = o.label,
                    selected = order == o,
                    onClick = { order = o },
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
            EpornerCategories.PRESETS.forEach { (label, q) ->
                NothingChip(
                    label = label,
                    selected = selectedPreset == q && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedPreset = q
                    },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        when {
            loading -> NothingLoadingState("LOADING EPORNER...")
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
                    itemsIndexed(items, key = { idx, v -> "${v.id}_$idx" }) { _, video ->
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
