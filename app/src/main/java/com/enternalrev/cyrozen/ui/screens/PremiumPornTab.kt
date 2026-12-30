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
import com.enternalrev.cyrozen.data.premium.PremiumCategories
import com.enternalrev.cyrozen.data.premium.PremiumOrder
import com.enternalrev.cyrozen.data.premium.PremiumPornRepository
import com.enternalrev.cyrozen.data.premium.PremiumVideo
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.components.NothingSearchBar
import com.enternalrev.cyrozen.ui.components.NothingVideoCard
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun PremiumPornTab(
    showSearch: Boolean,
    onOpenVideo: (PremiumVideo) -> Unit,
) {
    val repo = remember { PremiumPornRepository() }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var order by remember { mutableStateOf(PremiumOrder.LATEST) }
    var selectedCategory by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<PremiumVideo>>(emptyList()) }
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
                else repo.browse(order, selectedCategory, targetPage)
            }.onSuccess { list ->
                items = if (reset) list else (items + list).distinctBy { it.id }
                page = targetPage
                loading = false
                loadingMore = false
            }.onFailure {
                if (reset) error = it.message ?: "Failed to load premium porn"
                loading = false
                loadingMore = false
            }
        }
    }

    LaunchedEffect(order, selectedCategory, activeQuery) {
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
        AnimatedVisibility(
            visible = showSearch,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            NothingSearchBar(
                query = query,
                placeholder = "Search premium porn...",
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
            PremiumOrder.entries.forEach { o ->
                NothingChip(
                    label = o.label,
                    selected = order == o && selectedCategory.isBlank() && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedCategory = ""
                        order = o
                    },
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
            PremiumCategories.PRESETS.forEach { (label, slug) ->
                NothingChip(
                    label = label,
                    selected = selectedCategory == slug && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedCategory = slug
                    },
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        when {
            loading -> NothingLoadingState("LOADING PREMIUM...")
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
                            meta = "HD / 4K",
                            onClick = { onOpenVideo(video) },
                        )
                    }
                }
            }
        }
    }
}
