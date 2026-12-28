package com.enternalrev.cyrozen.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.enternalrev.cyrozen.ui.theme.DotoFont
import com.enternalrev.cyrozen.ui.theme.LocalNothingColors
import com.enternalrev.cyrozen.ui.theme.MonoFont

@Composable
fun NothingTopBar(
    title: String = "CYROZEN",
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val c = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(c.accent)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                fontFamily = DotoFont,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                letterSpacing = 2.sp,
                color = c.textPrimary,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Outlined.Search, contentDescription = "Search", tint = c.textPrimary, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onOpenLibrary, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Saved", tint = c.textPrimary, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onToggleTheme, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = "Theme",
                    tint = c.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun NothingChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentDot: Boolean = false,
) {
    val c = LocalNothingColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) c.textPrimary else c.surface,
        border = BorderStroke(1.dp, if (selected) c.textPrimary else c.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (accentDot && selected) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(c.accent)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label.uppercase(),
                fontFamily = DotoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
                color = if (selected) c.bg else c.textSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun NothingSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
) {
    val c = LocalNothingColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontFamily = MonoFont,
                    fontSize = 13.sp,
                    color = c.textSecondary,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = MonoFont,
                    fontSize = 13.sp,
                    color = c.textPrimary,
                ),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Clear",
                tint = c.textSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onClear),
            )
        }
    }
}

@Composable
fun NothingVideoCard(
    title: String,
    thumbUrl: String,
    badge: String,
    meta: String,
    onClick: () -> Unit,
) {
    val c = LocalNothingColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(c.card),
        ) {
            AsyncImage(
                model = thumbUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (badge.isNotBlank()) {
                Text(
                    text = badge,
                    fontFamily = MonoFont,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                fontFamily = MonoFont,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = c.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = meta,
                    fontFamily = MonoFont,
                    fontSize = 10.sp,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun NothingPosterCard(
    title: String,
    thumbUrl: String,
    topBadge: String,
    bottomBadge: String,
    onClick: () -> Unit,
) {
    val c = LocalNothingColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface)
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.70f)
                .background(c.card),
        ) {
            AsyncImage(
                model = thumbUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (topBadge.isNotBlank()) {
                Text(
                    text = topBadge,
                    fontFamily = DotoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(c.accent)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            if (bottomBadge.isNotBlank()) {
                Text(
                    text = bottomBadge,
                    fontFamily = MonoFont,
                    fontSize = 10.sp,
                    color = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = title,
            fontFamily = MonoFont,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            color = c.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Composable
fun NothingLoadingState(label: String = "LOADING...") {
    val c = LocalNothingColors.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(12.dp))
            Text(label, fontFamily = DotoFont, fontSize = 12.sp, letterSpacing = 1.5.sp, color = c.textSecondary)
        }
    }
}

@Composable
fun NothingErrorState(message: String, onRetry: () -> Unit) {
    val c = LocalNothingColors.current
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(c.accent))
            Spacer(Modifier.height(10.dp))
            Text("CONNECTION ERROR", fontFamily = DotoFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = c.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(message, fontFamily = MonoFont, fontSize = 11.sp, color = c.textSecondary, maxLines = 3)
            Spacer(Modifier.height(14.dp))
            NothingChip(label = "RETRY", selected = true, onClick = onRetry, accentDot = true)
        }
    }
}
