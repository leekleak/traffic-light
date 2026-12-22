package com.leekleak.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.leekleak.core.R
import com.leekleak.core.ui.theme.card
import com.leekleak.core.ui.theme.googleSans
import com.leekleak.core.util.enabledAlpha
import kotlinx.coroutines.launch

@Composable
fun <T> TypeSelector(
    types: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    enabled: Boolean = true,
    preview: @Composable BoxScope.(T) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val font = remember { googleSans(600f) }
    val pagerState = rememberPagerState(
        initialPage = types.indexOf(selected).coerceAtLeast(0),
        pageCount = { types.size },
    )
    var ignoreSelection by remember { mutableStateOf(false) }

    LaunchedEffect(selected) {
        val index = types.indexOf(selected)
        if (index >= 0 && index != pagerState.currentPage && !ignoreSelection) {
            pagerState.scrollToPage(index)
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val type = types.getOrNull(pagerState.settledPage) ?: return@LaunchedEffect
        if (type != selected) {
            onSelect(type)
            ignoreSelection = true
        }
    }

    Column(
        modifier = Modifier
            .card()
            .enabledAlpha(enabled)
    ) {
        HorizontalPager(
            modifier = Modifier.fillMaxWidth(),
            state = pagerState,
            pageSize = PageSize.Fill,
            userScrollEnabled = enabled,
        ) { page ->
            Box(
                modifier = Modifier.fillMaxWidth().height(92.dp + 32.dp * 2),
                contentAlignment = Alignment.Center,
            ) {
                preview(types[page])
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                },
                enabled = enabled && pagerState.currentPage != 0,
                colors = highIconButtonColors(),
            ) {
                Icon(
                    modifier = Modifier.padding(8.dp),
                    painter = painterResource(R.drawable.arrow_back),
                    contentDescription = stringResource(R.string.go_back)
                )
            }
            Text(
                modifier = Modifier.width(92.dp),
                text = label(types[pagerState.currentPage]),
                fontFamily = font,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                enabled = enabled && pagerState.currentPage != pagerState.pageCount - 1,
                colors = highIconButtonColors(),
            ) {
                Icon(painterResource(R.drawable.arrow_forward), stringResource(R.string.go_forward))
            }
        }
    }
}

@Composable
fun highIconButtonColors(): IconButtonColors {
    return IconButtonDefaults.iconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
