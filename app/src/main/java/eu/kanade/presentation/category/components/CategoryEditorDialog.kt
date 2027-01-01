package eu.kanade.presentation.category.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import tachiyomi.domain.category.manga.interactor.CreateMangaCategoryWithName
import tachiyomi.domain.category.manga.interactor.DeleteMangaCategory
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.RenameMangaCategory
import tachiyomi.domain.category.novel.interactor.CreateNovelCategoryWithName
import tachiyomi.domain.category.novel.interactor.DeleteNovelCategory
import tachiyomi.domain.category.novel.interactor.GetNovelCategories
import tachiyomi.domain.category.novel.interactor.RenameNovelCategory
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

enum class CategorySet { Shared, Manga, Novel }

/** Ananda: add, rename and delete the categories of one Read set. */
@Composable
fun CategoryEditorDialog(
    set: CategorySet,
    onDismissRequest: () -> Unit,
) {
    val getManga = remember { Injekt.get<GetMangaCategories>() }
    val getNovel = remember { Injekt.get<GetNovelCategories>() }
    val manga by remember { getManga.subscribe() }.collectAsState(emptyList())
    val novel by remember { getNovel.subscribe() }.collectAsState(emptyList())
    val sharedNames by remember { SharedCategories.preference.changes() }
        .collectAsState(SharedCategories.preference.get())
    val scope = rememberCoroutineScope()

    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }

    val sharedKeys = SharedCategories.keys(sharedNames)
    val mangaNames = manga.filterNot { it.isSystemCategory }.map { it.name }
    val novelNames = novel.filter { it.id > 0L }.map { it.name }
    val names = when (set) {
        CategorySet.Shared -> sharedNames.sorted()
        CategorySet.Manga -> mangaNames.filterNot { SharedCategories.key(it) in sharedKeys }
        CategorySet.Novel -> novelNames.filterNot { SharedCategories.key(it) in sharedKeys }
    }
    // Names that cannot be typed again.
    val createTaken = when (set) {
        CategorySet.Shared -> sharedNames.toList()
        CategorySet.Manga -> mangaNames
        CategorySet.Novel -> novelNames
    }.toImmutableList()
    val renameTaken = when (set) {
        CategorySet.Shared -> (sharedNames + mangaNames + novelNames).distinct()
        CategorySet.Manga -> mangaNames
        CategorySet.Novel -> novelNames
    }.toImmutableList()

    fun matches(a: String, b: String) = SharedCategories.key(a) == SharedCategories.key(b)

    fun create(name: String) {
        scope.launch {
            val addManga = set == CategorySet.Manga ||
                (set == CategorySet.Shared && mangaNames.none { matches(it, name) })
            val addNovel = set == CategorySet.Novel ||
                (set == CategorySet.Shared && novelNames.none { matches(it, name) })
            if (set == CategorySet.Shared) {
                SharedCategories.preference.set(SharedCategories.preference.get() + name.trim())
            }
            if (addManga) Injekt.get<CreateMangaCategoryWithName>().await(name)
            if (addNovel) {
                Injekt.get<CreateNovelCategoryWithName>()
                    .await(name, order = getNovel.await().size.toLong(), flags = 0L)
            }
        }
    }

    fun rename(old: String, new: String) {
        scope.launch {
            if (set != CategorySet.Novel) {
                manga.filter { !it.isSystemCategory && matches(it.name, old) }
                    .forEach { Injekt.get<RenameMangaCategory>().await(it.id, new) }
            }
            if (set != CategorySet.Manga) {
                novel.filter { it.id > 0L && matches(it.name, old) }
                    .forEach { Injekt.get<RenameNovelCategory>().await(it.id, new) }
            }
            if (set == CategorySet.Shared) {
                val kept = SharedCategories.preference.get().filterNot { matches(it, old) }.toSet()
                SharedCategories.preference.set(kept + new.trim())
            }
        }
    }

    fun delete(name: String) {
        scope.launch {
            if (set != CategorySet.Novel) {
                manga.filter { !it.isSystemCategory && matches(it.name, name) }
                    .forEach { Injekt.get<DeleteMangaCategory>().await(it.id) }
            }
            if (set != CategorySet.Manga) {
                novel.filter { it.id > 0L && matches(it.name, name) }
                    .forEach { Injekt.get<DeleteNovelCategory>().await(it.id) }
            }
            if (set == CategorySet.Shared) {
                SharedCategories.preference.set(
                    SharedCategories.preference.get().filterNot { matches(it, name) }.toSet(),
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = { creating = true }) {
                Text(text = stringResource(MR.strings.action_add))
            }
        },
        title = {
            Text(
                text = when (set) {
                    CategorySet.Shared -> "Manga and Novels categories"
                    CategorySet.Manga -> "Manga only categories"
                    CategorySet.Novel -> "Novels only categories"
                },
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (names.isEmpty()) Text(text = "None yet. Tap Add.")
                names.forEach { name ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = name, modifier = Modifier.weight(1f))
                        IconButton(onClick = { renaming = name }) {
                            Icon(Icons.Outlined.Edit, contentDescription = null)
                        }
                        IconButton(onClick = { deleting = name }) {
                            Icon(Icons.Outlined.Delete, contentDescription = null)
                        }
                    }
                }
            }
        },
    )

    if (creating) {
        CategoryCreateDialog(
            onDismissRequest = { creating = false },
            onCreate = ::create,
            categories = createTaken,
        )
    }
    renaming?.let { old ->
        CategoryRenameDialog(
            onDismissRequest = { renaming = null },
            onRename = { rename(old, it) },
            categories = renameTaken,
            category = old,
        )
    }
    deleting?.let { name ->
        CategoryDeleteDialog(
            onDismissRequest = { deleting = null },
            onDelete = { delete(name) },
            category = name,
        )
    }
}
