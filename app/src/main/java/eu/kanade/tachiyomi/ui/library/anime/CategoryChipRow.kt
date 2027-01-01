package eu.kanade.tachiyomi.ui.library.anime

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.AuroraTheme

/** Ananda: the rounded category buttons used by All, Manga and Novels. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CategoryChipRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onLongSelect: ((Int) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val colors = AuroraTheme.colors
    val listState = rememberLazyListState()

    // Keep the selected button in view when swiping between categories.
    LaunchedEffect(selectedIndex, labels.size) {
        if (selectedIndex in labels.indices) {
            listState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(labels) { index, label ->
            val selected = index == selectedIndex
            Text(
                text = label,
                color = if (selected) Color.White else colors.textPrimary,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) colors.accent else colors.textPrimary.copy(alpha = 0.1f))
                    .combinedClickable(
                        onClick = { onSelect(index) },
                        onLongClick = onLongSelect?.let { { it(index) } },
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}
