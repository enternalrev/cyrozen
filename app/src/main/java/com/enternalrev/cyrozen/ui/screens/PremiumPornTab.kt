package com.enternalrev.cyrozen.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.enternalrev.cyrozen.data.premium.PremiumCategories
import com.enternalrev.cyrozen.data.premium.PremiumChannel
import com.enternalrev.cyrozen.data.premium.PremiumOrder
import com.enternalrev.cyrozen.data.premium.PremiumPornRepository
import com.enternalrev.cyrozen.data.premium.PremiumVideo
import com.enternalrev.cyrozen.ui.components.NothingChip
import com.enternalrev.cyrozen.ui.components.NothingErrorState
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.components.NothingSearchBar
import com.enternalrev.cyrozen.ui.components.NothingVideoCard
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun PremiumPornTab(
    showSearch: Boolean,
    onOpenVideo: (PremiumVideo) -> Unit,
) {
    val c = LocalNothingColors.current
    val repo = remember { PremiumPornRepository() }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var order by remember { mutableStateOf(PremiumOrder.LATEST) }
    var selectedCategory by remember { mutableStateOf("") }
    var selectedChannel by remember { mutableStateOf(PremiumCategories.FEATURED_CHANNELS.first()) }
    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var allChannels by remember { mutableStateOf<List<PremiumChannel>>(PremiumCategories.FEATURED_CHANNELS) }
    var showChannelPicker by remember { mutableStateOf(false) }
    var channelSearch by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<PremiumVideo>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching { repo.fetchAllChannels() }.onSuccess { fetched ->
            if (fetched.isNotEmpty()) {
                val merged = (PremiumCategories.FEATURED_CHANNELS + fetched).distinctBy { it.slug }
                allChannels = merged
            }
        }
    }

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
                if (activeQuery.isNotBlank()) repo.search(activeQuery, order, targetPage)
                else repo.browse(order, selectedCategory, selectedChannel.slug, targetPage)
            }.onSuccess { list ->
                items = if (reset) list else (items + list).distinctBy { it.id }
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

    LaunchedEffect(order, selectedCategory, selectedChannel, activeQuery) {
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

    if (showChannelPicker) {
        Dialog(onDismissRequest = { showChannelPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                Text(
                    text = "ALL CHANNELS (${allChannels.size})",
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = c.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                NothingSearchBar(
                    query = channelSearch,
                    placeholder = "Filter channels...",
                    onQueryChange = { channelSearch = it },
                    onSearch = {},
                    onClear = { channelSearch = "" },
                )
                Spacer(Modifier.height(8.dp))
                val filtered = remember(allChannels, channelSearch) {
                    val q = channelSearch.trim().lowercase()
                    if (q.isEmpty()) allChannels
                    else allChannels.filter { it.name.lowercase().contains(q) || it.slug.contains(q) }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filtered, key = { it.slug }) { ch ->
                        val isSel = ch.slug == selectedChannel.slug
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) c.textPrimary else c.card)
                                .clickable {
                                    activeQuery = ""
                                    selectedCategory = ""
                                    selectedChannel = ch
                                    showChannelPicker = false
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ch.name.uppercase(),
                                fontFamily = DotoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isSel) c.bg else c.textPrimary,
                            )
                            if (isSel) {
                                Text("ACTIVE", fontFamily = MonoFont, fontSize = 10.sp, color = c.accent)
                            }
                        }
                    }
                }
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
                onSearch = {
                    activeQuery = query.trim()
                    order = PremiumOrder.POPULAR
                },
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
                    selected = order == o,
                    onClick = { order = o },
                    accentDot = true,
                )
            }
            NothingChip(
                label = if (selectedChannel.slug.isBlank()) "CHANNELS" else "CH: ${selectedChannel.name}",
                selected = selectedChannel.slug.isNotBlank(),
                onClick = { showChannelPicker = true },
                accentDot = true,
            )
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
                    selected = selectedCategory == slug && selectedChannel.slug.isBlank() && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedChannel = PremiumCategories.FEATURED_CHANNELS.first()
                        selectedCategory = slug
                    },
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
            PremiumCategories.FEATURED_CHANNELS.drop(1).forEach { ch ->
                NothingChip(
                    label = ch.name,
                    selected = selectedChannel.slug == ch.slug && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedCategory = ""
                        selectedChannel = ch
                    },
                )
            }
            NothingChip(
                label = "+ ALL CHANNELS",
                selected = false,
                onClick = { showChannelPicker = true },
            )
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
                            meta = video.viewsText.ifBlank { "HD / 4K" },
                            onClick = { onOpenVideo(video) },
                        )
                    }
                }
            }
        }
    }
}
