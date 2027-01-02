package eu.kanade.tachiyomi.ui.library.anime

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.components.CategoryEditorDialog
import eu.kanade.presentation.category.components.CategorySet
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.category.components.SharedCategories
import eu.kanade.presentation.entries.components.LibraryBottomActionMenu
import eu.kanade.presentation.library.DeleteLibraryEntryDialog
import eu.kanade.presentation.library.DeleteLibraryEntryType
import eu.kanade.presentation.library.novel.NovelLibraryItem
import eu.kanade.presentation.library.novel.components.AddToSeriesDialog
import eu.kanade.presentation.library.novel.components.CreateSeriesDialog
import eu.kanade.presentation.theme.AuroraTheme
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.novel.NovelLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.resolveMangaBulkUpdateSelection
import eu.kanade.tachiyomi.ui.library.resolveNovelBulkUpdateSelection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.novel.interactor.GetNovelCategories
import tachiyomi.domain.series.manga.interactor.GetLibraryMangaSeries
import tachiyomi.domain.series.manga.model.MangaSeries
import tachiyomi.domain.series.novel.interactor.GetLibraryNovelSeries
import tachiyomi.domain.series.novel.model.NovelSeries
import tachiyomi.source.local.entries.manga.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import eu.kanade.presentation.library.manga.components.AddToSeriesDialog as MangaAddToSeriesDialog

/** Ananda: the actions for titles selected in "All" (manga and novels together). */
@Composable
internal fun ReadAllSelectionBar(
    manga: List<MangaLibraryItem>,
    novels: List<NovelLibraryItem>,
    mangaModel: MangaLibraryScreenModel,
    novelModel: NovelLibraryScreenModel?,
    onSelectAll: () -> Unit,
    onDone: () -> Unit,
    onUpdateManga: (LongArray) -> Unit,
    onUpdateNovel: (LongArray) -> Unit,
    onMigrateManga: (List<Long>) -> Unit,
    onMigrateNovel: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var categoryChoices by remember { mutableStateOf<ImmutableList<CheckboxState<Category>>?>(null) }
    var showDelete by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var mangaSeries by remember { mutableStateOf<List<MangaSeries>?>(null) }
    var novelSeries by remember { mutableStateOf<List<NovelSeries>?>(null) }
    var creatingSeries by remember { mutableStateOf(false) }

    val mangaEntries = manga.flatMap { item ->
        when (item) {
            is MangaLibraryItem.Single -> listOf(item.libraryManga.manga)
            is MangaLibraryItem.Series -> item.librarySeries.entries.map { it.manga }
        }
    }
    val novelEntries = novels.flatMap { item ->
        when (item) {
            is NovelLibraryItem.Single -> listOf(item.libraryNovel.novel)
            is NovelLibraryItem.Series -> item.librarySeries.entries.map { it.novel }
        }
    }
    val onlyManga = novels.isEmpty()
    val onlyNovels = manga.isEmpty()
    val set = when {
        onlyManga -> CategorySet.Manga
        onlyNovels -> CategorySet.Novel
        else -> CategorySet.Shared
    }

    // The library screen models act on their own selection, so copy ours into them.
    fun selectInModels() {
        mangaModel.clearSelection()
        manga.forEach { mangaModel.toggleSelection(it) }
        novelModel?.clearSelection()
        novels.forEach { novelModel?.toggleSelection(it) }
    }

    fun finish() {
        mangaModel.clearSelection()
        novelModel?.clearSelection()
        onDone()
    }

    fun markRead(read: Boolean) {
        selectInModels()
        mangaModel.markReadSelection(read)
        novelModel?.markReadSelection(read)
        finish()
    }

    fun openCategories() {
        scope.launch {
            val getManga = Injekt.get<GetMangaCategories>()
            val getNovel = Injekt.get<GetNovelCategories>()
            val allManga = getManga.await().filterNot { it.isSystemCategory }
            val allNovel = getNovel.await().filter { it.id > 0L }.map {
                Category(
                    id = it.id,
                    name = it.name,
                    order = it.order,
                    flags = it.flags,
                    hidden = it.hidden,
                    hiddenFromHomeHub = it.hiddenFromHomeHub,
                )
            }
            // A mix of manga and novels can only use shared categories.
            val choices = when (set) {
                CategorySet.Manga -> allManga
                CategorySet.Novel -> allNovel
                CategorySet.Shared -> allManga.filter {
                    SharedCategories.key(it.name) in SharedCategories.keys()
                }
            }
            val perEntry = mangaEntries.map { entry ->
                getManga.await(entry.id).map { SharedCategories.key(it.name) }.toSet()
            } + novelEntries.map { entry ->
                getNovel.await(entry.id).map { SharedCategories.key(it.name) }.toSet()
            }
            categoryChoices = choices.map { category ->
                val count = perEntry.count { SharedCategories.key(category.name) in it }
                when {
                    count == 0 -> CheckboxState.State.None(category)
                    count == perEntry.size -> CheckboxState.State.Checked(category)
                    else -> CheckboxState.TriState.Exclude(category)
                }
            }.toImmutableList()
        }
    }

    fun applyCategories(add: List<Long>, remove: List<Long>) {
        val choices = categoryChoices.orEmpty().map { it.value }
        when (set) {
            CategorySet.Manga -> mangaModel.setMangaCategories(mangaEntries, add, remove)
            CategorySet.Novel -> novelModel?.updateNovelCategories(novelEntries, add, remove)
            CategorySet.Shared -> {
                // The ids offered were manga ids; find the novel ids by name.
                val addKeys = choices.filter { it.id in add }.map { SharedCategories.key(it.name) }
                val removeKeys = choices.filter { it.id in remove }.map { SharedCategories.key(it.name) }
                mangaModel.setMangaCategories(mangaEntries, add, remove)
                scope.launch {
                    val allNovel = Injekt.get<GetNovelCategories>().await()
                    novelModel?.updateNovelCategories(
                        novelEntries,
                        allNovel.filter { SharedCategories.key(it.name) in addKeys }.map { it.id },
                        allNovel.filter { SharedCategories.key(it.name) in removeKeys }.map { it.id },
                    )
                    finish()
                }
                return
            }
        }
        finish()
    }

    // Manga series and novel series are separate, so a mixed selection has no series.
    fun openSeries() {
        scope.launch {
            if (onlyManga) {
                mangaSeries = Injekt.get<GetLibraryMangaSeries>().subscribe().first()
                    .filter { it.entries.isNotEmpty() }
                    .map { it.series }
            } else {
                novelSeries = Injekt.get<GetLibraryNovelSeries>().subscribe().first()
                    .filter { it.entries.isNotEmpty() }
                    .map { it.series }
            }
        }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AuroraTheme.colors.background)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${manga.size + novels.size} selected",
                color = AuroraTheme.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onSelectAll) { Text(text = "Select all") }
            TextButton(onClick = ::finish) { Text(text = "Cancel") }
        }
        val mangaUpdate = resolveMangaBulkUpdateSelection(manga)
        val novelUpdate = resolveNovelBulkUpdateSelection(novels)
        LibraryBottomActionMenu(
            visible = true,
            onChangeCategoryClicked = ::openCategories,
            onTogglePinnedClicked = { pinned ->
                selectInModels()
                mangaModel.setPinnedSelection(pinned)
                novelModel?.setPinnedSelection(pinned)
                finish()
            },
            isPinned = manga.all { it.pinned } && novels.all { it.pinned },
            onMarkAsViewedClicked = { markRead(true) },
            onMarkAsUnviewedClicked = { markRead(false) },
            onDownloadClicked = if (onlyManga && mangaEntries.none { it.isLocal() }) {
                { action ->
                    selectInModels()
                    mangaModel.runDownloadActionSelection(action)
                    finish()
                }
            } else {
                null
            },
            onUpdateClicked = if (mangaUpdate.hasUpdatable || novelUpdate.hasUpdatable) {
                {
                    onUpdateManga(mangaUpdate.updatableIds)
                    onUpdateNovel(novelUpdate.updatableIds)
                    finish()
                }
            } else {
                null
            },
            updatableCount = mangaUpdate.updatableCount + novelUpdate.updatableCount,
            skippedLocalCount = mangaUpdate.skippedLocalCount + novelUpdate.skippedLocalCount,
            onMigrateClicked = if (onlyManga || onlyNovels) {
                {
                    if (onlyManga) {
                        onMigrateManga(mangaEntries.map { it.id }.distinct())
                    } else {
                        onMigrateNovel(novelEntries.map { it.id }.distinct())
                    }
                    finish()
                }
            } else {
                null
            },
            onSeriesClicked = if (onlyManga || onlyNovels) {
                { openSeries() }
            } else {
                null
            },
            onDeleteClicked = { showDelete = true },
            isManga = true,
            useAuroraGlass = true,
        )
    }

    categoryChoices?.let { choices ->
        ChangeCategoryDialog(
            typeLabel = when (set) {
                CategorySet.Manga -> "Manga only"
                CategorySet.Novel -> "Novels only"
                CategorySet.Shared -> "Manga and Novels"
            },
            initialSelection = choices,
            onDismissRequest = { categoryChoices = null },
            onEditCategories = { showEditor = true },
            onConfirm = { add, remove ->
                categoryChoices = choices
                applyCategories(add, remove)
                categoryChoices = null
            },
        )
    }

    if (showEditor) {
        CategoryEditorDialog(set = set, onDismissRequest = { showEditor = false })
    }

    mangaSeries?.let { series ->
        MangaAddToSeriesDialog(
            onDismissRequest = { mangaSeries = null },
            series = series,
            onSelect = { chosen ->
                selectInModels()
                mangaModel.addSelectionToSeries(chosen)
                finish()
            },
            onCreateSeries = { creatingSeries = true },
        )
    }
    novelSeries?.let { series ->
        AddToSeriesDialog(
            onDismissRequest = { novelSeries = null },
            series = series,
            onSelect = { chosen ->
                selectInModels()
                novelModel?.addSelectionToSeries(chosen)
                finish()
            },
            onCreateSeries = { creatingSeries = true },
        )
    }
    if (creatingSeries) {
        CreateSeriesDialog(
            onDismissRequest = { creatingSeries = false },
            onCreate = { name ->
                selectInModels()
                if (onlyManga) mangaModel.createSeries(name) else novelModel?.createSeries(name)
                finish()
            },
        )
    }

    if (showDelete) {
        DeleteLibraryEntryDialog(
            containsLocalEntry = mangaEntries.any { it.isLocal() },
            onDismissRequest = { showDelete = false },
            onConfirm = { fromLibrary, downloads ->
                mangaModel.removeMangas(
                    mangaEntries,
                    fromLibrary,
                    downloads,
                    manga.filterIsInstance<MangaLibraryItem.Series>().map { it.librarySeries.series.id },
                )
                novelModel?.removeNovels(
                    novelEntries,
                    fromLibrary,
                    downloads,
                    novels.filterIsInstance<NovelLibraryItem.Series>().map { it.librarySeries.id },
                )
                finish()
            },
            entryType = if (onlyNovels) DeleteLibraryEntryType.Novel else DeleteLibraryEntryType.Manga,
        )
    }
}
