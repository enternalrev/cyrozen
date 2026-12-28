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
import com.enternalrev.cyrozen.data.movies.MovieBoxRepository
import com.enternalrev.cyrozen.data.movies.MovieCategories
import com.enternalrev.cyrozen.data.movies.MovieItem
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.components.NothingPosterCard
import com.enternalrev.cyrozen.ui.components.NothingSearchBar
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MoviesTab(
    showSearch: Boolean,
    onOpenMovie: (MovieItem) -> Unit,
) {
    val repo = remember { MovieBoxRepository() }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var selectedCategory by remember { mutableStateOf("trending") }
    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<MovieItem>>(emptyList()) }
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
                else repo.browse(selectedCategory, targetPage)
            }.onSuccess { list ->
                items = if (reset) list else (items + list).distinctBy { it.subjectId }
                page = targetPage
                loading = false
                loadingMore = false
            }.onFailure {
                if (reset) error = it.message ?: "Failed to load movies"
                loading = false
                loadingMore = false
            }
        }
    }

    LaunchedEffect(selectedCategory, activeQuery) {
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
                placeholder = "Search movies & series...",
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
            MovieCategories.PRESETS.forEach { cat ->
                NothingChip(
                    label = cat.label,
                    selected = selectedCategory == cat.id && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedCategory = cat.id
                    },
                    accentDot = true,
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        when {
            loading -> NothingLoadingState("LOADING MOVIES...")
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
                    itemsIndexed(items, key = { idx, m -> "${m.subjectId}_$idx" }) { _, movie ->
                        val bottom = listOfNotNull(
                            movie.rating.takeIf { it.isNotBlank() }?.let { "★$it" },
                            movie.releaseDate.take(4).takeIf { it.length == 4 },
                        ).joinToString(" · ")
                        NothingPosterCard(
                            title = movie.title,
                            thumbUrl = movie.coverUrl,
                            topBadge = movie.typeBadge,
                            bottomBadge = bottom,
                            onClick = { onOpenMovie(movie) },
                        )
                    }
                }
            }
        }
    }
}
