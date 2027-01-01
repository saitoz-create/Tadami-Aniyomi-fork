package eu.kanade.tachiyomi.ui.library.anime

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.category.components.SharedCategories
import eu.kanade.presentation.entries.components.ItemCover
import eu.kanade.presentation.library.novel.NovelLibraryItem
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.novel.NovelLibraryScreenModel
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.entries.novel.model.asNovelCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private data class ReadAllEntry(
    val key: String,
    val title: String,
    val cover: Any?,
    val isNovel: Boolean,
    val added: Long,
    val onClick: () -> Unit,
)

/** Manga and novel categories that share a name, shown as one. */
internal data class ReadAllGroup(
    val name: String,
    val manga: List<MangaLibraryItem>,
    val novels: List<NovelLibraryItem>,
)

internal fun buildReadAllGroups(
    mangaState: MangaLibraryScreenModel.State,
    novelState: NovelLibraryScreenModel.State,
    sharedNames: Set<String>,
): List<ReadAllGroup> {
    // Only shared categories appear in "All".
    val sharedKeys = SharedCategories.keys(sharedNames)
    fun key(category: Category) = category.name.trim()

    val groups = LinkedHashMap<String, ReadAllGroup>()
    mangaState.categories.forEachIndexed { page, category ->
        val name = key(category)
        if (SharedCategories.key(name) !in sharedKeys) return@forEachIndexed
        val old = groups[name.lowercase()] ?: ReadAllGroup(name, emptyList(), emptyList())
        groups[name.lowercase()] = old.copy(manga = old.manga + mangaState.getLibraryItemsByPage(page))
    }
    novelState.categories.forEachIndexed { page, category ->
        val name = key(category)
        if (SharedCategories.key(name) !in sharedKeys) return@forEachIndexed
        val old = groups[name.lowercase()] ?: ReadAllGroup(name, emptyList(), emptyList())
        groups[name.lowercase()] = old.copy(novels = old.novels + novelState.getLibraryItemsByPage(page))
    }
    return groups.values.toList()
}

/** Ananda: manga and novels together in one grid, sorted A-Z. */
@Composable
internal fun ReadAllGrid(
    isLoading: Boolean,
    manga: List<MangaLibraryItem>,
    novels: List<NovelLibraryItem>,
    categoryNames: List<String>,
    selectedCategory: String?,
    onSelectCategory: (String?) -> Unit,
    selection: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    selectionBar: @Composable (
        List<MangaLibraryItem>,
        List<NovelLibraryItem>,
        () -> Unit,
        Modifier,
    ) -> Unit,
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

    val sortPreference = remember {
        Injekt.get<PreferenceStore>().getBoolean("ananda_all_sort_recent", false)
    }
    val sortByRecent by remember { sortPreference.changes() }.collectAsState(sortPreference.get())

    val entries = remember(manga, novels, sortByRecent) {
        val mangaEntries = manga.distinctBy { it.id }.map { item ->
            ReadAllEntry(
                key = "manga-${item.id}",
                title = item.title,
                cover = item.coverManga?.asMangaCover(),
                isNovel = false,
                added = when (item) {
                    is MangaLibraryItem.Single -> item.libraryManga.manga.dateAdded
                    is MangaLibraryItem.Series ->
                        item.librarySeries.entries.maxOfOrNull { it.manga.dateAdded } ?: 0L
                },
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
                added = when (item) {
                    is NovelLibraryItem.Single -> item.libraryNovel.novel.dateAdded
                    is NovelLibraryItem.Series ->
                        item.librarySeries.entries.maxOfOrNull { it.novel.dateAdded } ?: 0L
                },
                onClick = {
                    when (item) {
                        is NovelLibraryItem.Single -> onOpenNovel(item.libraryNovel.novel.id)
                        is NovelLibraryItem.Series -> onOpenNovelSeries(item.librarySeries.id)
                    }
                },
            )
        }
        val byTitle = (mangaEntries + novelEntries).sortedBy { it.title.lowercase() }
        if (sortByRecent) byTitle.sortedByDescending { it.added } else byTitle
    }

    val colors = AuroraTheme.colors

    if (entries.isEmpty() && categoryNames.isEmpty()) {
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

    val selectedKeys = entries.map { it.key }.filter { it in selection }.toSet()
    // A search can hide every selected title; drop the selection so the bottom bar returns.
    LaunchedEffect(selectedKeys.isEmpty()) {
        if (selectedKeys.isEmpty() && selection.isNotEmpty()) onSelectionChange(emptySet())
    }
    val toggle: (String) -> Unit = { key ->
        onSelectionChange(if (key in selection) selection - key else selection + key)
    }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "sort", span = { GridItemSpan(maxLineSpan) }) {
            CategoryChipRow(
                labels = listOf("A–Z", "Recently added"),
                selectedIndex = if (sortByRecent) 1 else 0,
                onSelect = { sortPreference.set(it == 1) },
            )
        }
        if (categoryNames.isNotEmpty()) {
            item(key = "categories", span = { GridItemSpan(maxLineSpan) }) {
                val allLabel = stringResource(MR.strings.all)
                CategoryChipRow(
                    labels = listOf(allLabel) + categoryNames,
                    selectedIndex = selectedCategory?.let { categoryNames.indexOf(it) + 1 } ?: 0,
                    onSelect = { onSelectCategory(categoryNames.getOrNull(it - 1)) },
                )
            }
        }
        items(entries, key = { it.key }) { entry ->
            Column(
                modifier = Modifier
                    .background(
                        if (entry.key in selection) colors.accent.copy(alpha = 0.35f) else Color.Transparent,
                        RoundedCornerShape(8.dp),
                    )
                    .combinedClickable(
                        onClick = { if (selectedKeys.isEmpty()) entry.onClick() else toggle(entry.key) },
                        onLongClick = { toggle(entry.key) },
                    ),
            ) {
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
    if (selectedKeys.isNotEmpty()) {
        selectionBar(
            manga.distinctBy { it.id }.filter { "manga-${it.id}" in selectedKeys },
            novels.distinctBy { it.id }.filter { "novel-${it.id}" in selectedKeys },
            { onSelectionChange(entries.map { it.key }.toSet()) },
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        )
    }
    }
}
