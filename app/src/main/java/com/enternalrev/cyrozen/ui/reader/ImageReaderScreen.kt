package com.enternalrev.cyrozen.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.enternalrev.cyrozen.ui.components.NothingLoadingState
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont

@Composable
fun ImageReaderScreen(
    title: String,
    pages: List<String>,
    initialVertical: Boolean,
    onBack: () -> Unit,
) {
    val c = LocalNothingColors.current
    var isVertical by remember { mutableStateOf(initialVertical) }
    var showHud by remember { mutableStateOf(true) }

    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })

    val currentPage by remember(isVertical) {
        derivedStateOf {
            if (isVertical) (listState.firstVisibleItemIndex + 1).coerceAtMost(pages.size)
            else (pagerState.currentPage + 1).coerceAtMost(pages.size)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { showHud = !showHud },
    ) {
        if (pages.isEmpty()) {
            NothingLoadingState("LOADING PAGES...")
        } else if (isVertical) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(pages, key = { idx, url -> "$idx:$url" }) { _, url ->
                    SubcomposeAsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.FillWidth,
                        loading = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 80.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("...", fontFamily = DotoFont, color = Color.Gray)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { idx ->
                SubcomposeAsyncImage(
                    model = pages[idx],
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (showHud) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.82f))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text(
                    text = title.uppercase(),
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { isVertical = !isVertical }) {
                    Icon(
                        imageVector = if (isVertical) Icons.Outlined.SwapHoriz else Icons.Outlined.SwapVert,
                        contentDescription = "Switch reader mode",
                        tint = Color.White,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .background(Color.Black.copy(alpha = 0.82f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${currentPage.toString().padStart(2, '0')} / ${pages.size.toString().padStart(2, '0')}",
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color.White,
                )
                Text(
                    text = if (isVertical) " · WEBTOON" else " · PAGED",
                    fontFamily = DotoFont,
                    fontSize = 11.sp,
                    color = c.accent,
                )
            }
        }
    }
}
