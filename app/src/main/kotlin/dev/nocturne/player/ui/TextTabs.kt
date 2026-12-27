package dev.nocturne.player.ui

import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** The strip of page names over [pager]: the library's, and the settings'. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextTabs(
    titles: List<String>,
    pager: PagerState,
    edge: Dp = TabStripEdge,
    /** A tap on the page already showing. */
    onAgain: (Int) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    ScrollableTabRow(
        selectedTabIndex = pager.currentPage.coerceAtMost(titles.lastIndex),
        containerColor = Color.Transparent,
        edgePadding = edge,
        divider = {},
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = pager.currentPage == index,
                onClick = {
                    if (pager.currentPage == index) {
                        onAgain(index)
                    } else {
                        scope.launch { pager.animateScrollToPage(index) }
                    }
                },
                selectedContentColor = MaterialTheme.colorScheme.onBackground,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = IDLE_ALPHA),
                text = { Text(title.uppercase(), style = MaterialTheme.typography.titleSmall) },
            )
        }
    }
}

private const val IDLE_ALPHA = 0.7f
private val TabStripEdge = 8.dp
