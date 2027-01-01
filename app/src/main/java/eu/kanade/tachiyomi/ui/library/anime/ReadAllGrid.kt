package eu.kanade.tachiyomi.ui.library.anime

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.entries.components.ItemCover
import eu.kanade.presentation.library.novel.NovelLibraryItem
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.entries.novel.model.asNovelCover
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

private data class ReadAllEntry(
    val key: String,
    val title: String,
    val cover: Any?,
    val isNovel: Boolean,
    val onClick: () -> Unit,
)

/** Ananda: manga and novels together in one grid, sorted A-Z. */
@Composable
internal fun ReadAllGrid(
    isLoading: Boolean,
    manga: List<MangaLibraryItem>,
    novels: List<NovelLibraryItem>,
    contentPadding: PaddingValues,
    onOpenManga: (Long) -> Unit,
    onOpenMangaSeries: (Long) -> Unit,
    onOpenNovel: (Long) -> Unit,
    onOpenNovelSeries: (Long) -> Unit,
) {
    if (isLoading) {
        LoadingScreen(Modifier.padding(contentPadding))
        return
    }

    val entries = remember(manga, novels) {
        val mangaEntries = manga.distinctBy { it.id }.map { item ->
            ReadAllEntry(
                key = "manga-${item.id}",
                title = item.title,
                cover = item.coverManga?.asMangaCover(),
                isNovel = false,
                onClick = {
                    when (item) {
                        is MangaLibraryItem.Single -> onOpenManga(item.libraryManga.manga.id)
                        is MangaLibraryItem.Series -> onOpenMangaSeries(item.librarySeries.id)
                    }
                },
            )
        }
        val novelEntries = novels.distinctBy { it.id }.map { item ->
            ReadAllEntry(
                key = "novel-${item.id}",
                title = item.title,
                cover = item.coverNovel?.asNovelCover(),
                isNovel = true,
                onClick = {
                    when (item) {
                        is NovelLibraryItem.Single -> onOpenNovel(item.libraryNovel.novel.id)
                        is NovelLibraryItem.Series -> onOpenNovelSeries(item.librarySeries.id)
                    }
                },
            )
        }
        (mangaEntries + novelEntries).sortedBy { it.title.lowercase() }
    }

    val colors = AuroraTheme.colors

    if (entries.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "No manga or novels to show", color = colors.textPrimary)
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(entries, key = { it.key }) { entry ->
            Column(modifier = Modifier.clickable(onClick = entry.onClick)) {
                Box {
                    ItemCover.Book(
                        data = entry.cover,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(
                            if (entry.isNovel) AYMR.strings.label_novel else AYMR.strings.label_manga,
                        ),
                        color = Color.White,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                Text(
                    text = entry.title,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
