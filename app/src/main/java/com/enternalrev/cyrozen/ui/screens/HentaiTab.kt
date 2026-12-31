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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.enternalrev.cyrozen.data.hentaiser.HentaiChannel
import com.enternalrev.cyrozen.data.hentaiser.HentaiChannelCatalog
import com.enternalrev.cyrozen.data.hentaiser.HentaiEpisode
import com.enternalrev.cyrozen.data.hentaiser.HentaiserRepository
import com.enternalrev.cyrozen.data.hentaiser.HentaiserSort
import com.enternalrev.cyrozen.data.hentaiser.HentaiserTags
import com.enternalrev.cyrozen.data.hentaiser.HentaiserVideo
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
fun HentaiTab(
    showSearch: Boolean,
    onOpenVideo: (HentaiserVideo) -> Unit,
    onOpenEpisode: (HentaiEpisode) -> Unit,
) {
    val c = LocalNothingColors.current
    val repo = remember { HentaiserRepository() }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var sort by remember { mutableStateOf(HentaiserSort.HOT) }
    var selectedTag by remember { mutableStateOf("") }
    var selectedChannel by remember { mutableStateOf(HentaiChannelCatalog.ALL_CHANNELS.first()) }
    var allChannels by remember { mutableStateOf(HentaiChannelCatalog.ALL_CHANNELS) }
    var showChannelPicker by remember { mutableStateOf(false) }
    var channelSearch by remember { mutableStateOf("") }

    var episodePickerTitle by remember { mutableStateOf<String?>(null) }
    var episodePickerList by remember { mutableStateOf<List<HentaiEpisode>>(emptyList()) }
    var loadingEpisodes by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var activeQuery by remember { mutableStateOf("") }

    var items by remember { mutableStateOf<List<HentaiserVideo>>(emptyList()) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching { repo.fetchAllChannels() }.onSuccess { fetched ->
            if (fetched.size > 1) allChannels = fetched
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
                when {
                    activeQuery.isNotBlank() -> repo.search(activeQuery, targetPage)
                    selectedChannel.slug.isNotBlank() -> repo.browseChannel(selectedChannel.slug, targetPage)
                    else -> repo.browse(sort, selectedTag, targetPage)
                }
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

    LaunchedEffect(sort, selectedTag, selectedChannel, activeQuery) {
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

    if (showChannelPicker) {
        Dialog(onDismissRequest = { showChannelPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.78f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Text(
                    "ALL CHANNELS (${(allChannels.size - 1).coerceAtLeast(0)})",
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = c.textPrimary,
                )
                Spacer(Modifier.height(8.dp))
                NothingSearchBar(
                    query = channelSearch,
                    placeholder = "Search channel (e.g. bunnywalker)...",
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
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    items(filtered, key = { it.slug }) { ch ->
                        val isSel = ch.slug == selectedChannel.slug
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) c.textPrimary else c.card)
                                .clickable {
                                    activeQuery = ""
                                    selectedTag = ""
                                    selectedChannel = ch
                                    showChannelPicker = false
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                ch.name.uppercase(),
                                fontFamily = DotoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isSel) c.bg else c.textPrimary,
                            )
                            if (isSel) Text("ACTIVE", fontFamily = MonoFont, fontSize = 10.sp, color = c.accent)
                        }
                    }
                }
            }
        }
    }

    if (loadingEpisodes || episodePickerTitle != null) {
        Dialog(onDismissRequest = {
            loadingEpisodes = false
            episodePickerTitle = null
            episodePickerList = emptyList()
        }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.65f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.surface)
                    .border(1.dp, c.border, RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        (episodePickerTitle ?: "LOADING EPISODES").uppercase(),
                        fontFamily = DotoFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = c.textPrimary,
                        modifier = Modifier.size(18.dp).clickable {
                            loadingEpisodes = false
                            episodePickerTitle = null
                            episodePickerList = emptyList()
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (loadingEpisodes) {
                    NothingLoadingState("LOADING EPISODES...")
                } else if (episodePickerList.isEmpty()) {
                    NothingErrorState("No episodes found.") {
                        episodePickerTitle = null
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(episodePickerList, key = { it.url }) { ep ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.card)
                                    .clickable {
                                        episodePickerTitle = null
                                        episodePickerList = emptyList()
                                        onOpenEpisode(ep)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    ep.title,
                                    fontFamily = MonoFont,
                                    fontSize = 12.sp,
                                    color = c.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("PLAY", fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = c.accent)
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
                    selected = sort == s && selectedTag.isBlank() && selectedChannel.slug.isBlank() && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedTag = ""
                        selectedChannel = HentaiChannelCatalog.ALL_CHANNELS.first()
                        sort = s
                    },
                    accentDot = true,
                )
            }
            NothingChip(
                label = if (selectedChannel.slug.isBlank()) "CHANNELS" else "CH: ${selectedChannel.name}",
                selected = selectedChannel.slug.isNotBlank(),
                onClick = { showChannelPicker = true },
                accentDot = true,
            )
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
                    selected = selectedTag == slug && selectedChannel.slug.isBlank() && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedChannel = HentaiChannelCatalog.ALL_CHANNELS.first()
                        selectedTag = slug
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
            HentaiChannelCatalog.FEATURED_CHANNELS.drop(1).forEach { ch ->
                NothingChip(
                    label = ch.name,
                    selected = selectedChannel.slug == ch.slug && activeQuery.isBlank(),
                    onClick = {
                        activeQuery = ""
                        selectedTag = ""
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

        AnimatedVisibility(visible = selectedChannel.slug.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface)
                    .border(1.dp, c.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "CHANNEL: ${selectedChannel.name.uppercase()}",
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = c.accent,
                )
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Clear channel",
                    tint = c.textPrimary,
                    modifier = Modifier.size(18.dp).clickable {
                        selectedChannel = HentaiChannelCatalog.ALL_CHANNELS.first()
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
                            badge = if (video.gid.startsWith("hm:")) selectedChannel.name.uppercase().ifBlank { "SERIES" } else "HD",
                            meta = listOf(video.viewsText, rate).filter { it.isNotBlank() }.joinToString(" · "),
                            onClick = {
                                if (video.gid.startsWith("hm:")) {
                                    val seriesUrl = video.gid.removePrefix("hm:")
                                    loadingEpisodes = true
                                    episodePickerTitle = video.title
                                    episodePickerList = emptyList()
                                    scope.launch {
                                        val eps = runCatching { repo.fetchChannelSeriesEpisodes(seriesUrl) }.getOrDefault(emptyList())
                                        loadingEpisodes = false
                                        if (eps.size == 1) {
                                            episodePickerTitle = null
                                            episodePickerList = emptyList()
                                            onOpenEpisode(eps.first())
                                        } else {
                                            episodePickerList = eps
                                        }
                                    }
                                } else {
                                    onOpenVideo(video)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
