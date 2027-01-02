package eu.kanade.tachiyomi.ui.library.anime

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.AuroraSortItem
import eu.kanade.presentation.components.AuroraTriStateItem
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.library.novel.NovelLibraryItem
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.source.local.entries.manga.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

internal enum class ReadAllSort(val label: String) {
    Title("A\u2013Z"),
    DateAdded("Date added"),
    LastRead("Last read"),
    Unread("Unread count"),
    Chapters("Total chapters"),
}

/** The filters and sort order of "All", kept apart from Manga and Novels. */
internal data class ReadAllSettings(
    val downloaded: TriState,
    val unread: TriState,
    val started: TriState,
    val completed: TriState,
    val sort: ReadAllSort,
    val descending: Boolean,
) {
    val hasActiveFilters: Boolean
        get() = listOf(downloaded, unread, started, completed).any { it != TriState.DISABLED }
}

private object ReadAllPreferences {
    private val store by lazy { Injekt.get<PreferenceStore>() }
    val downloaded by lazy { store.getInt("ananda_all_filter_downloaded", 0) }
    val unread by lazy { store.getInt("ananda_all_filter_unread", 0) }
    val started by lazy { store.getInt("ananda_all_filter_started", 0) }
    val completed by lazy { store.getInt("ananda_all_filter_completed", 0) }
    val sort by lazy { store.getInt("ananda_all_sort", 0) }
    val descending by lazy { store.getBoolean("ananda_all_sort_descending", false) }
}

private fun triState(value: Int) = TriState.entries.getOrElse(value) { TriState.DISABLED }

@Composable
internal fun rememberReadAllSettings(): ReadAllSettings {
    val p = ReadAllPreferences
    val downloaded by remember { p.downloaded.changes() }.collectAsState(p.downloaded.get())
    val unread by remember { p.unread.changes() }.collectAsState(p.unread.get())
    val started by remember { p.started.changes() }.collectAsState(p.started.get())
    val completed by remember { p.completed.changes() }.collectAsState(p.completed.get())
    val sort by remember { p.sort.changes() }.collectAsState(p.sort.get())
    val descending by remember { p.descending.changes() }.collectAsState(p.descending.get())
    return ReadAllSettings(
        downloaded = triState(downloaded),
        unread = triState(unread),
        started = triState(started),
        completed = triState(completed),
        sort = ReadAllSort.entries.getOrElse(sort) { ReadAllSort.Title },
        descending = descending,
    )
}

private fun TriState.accepts(matches: () -> Boolean): Boolean = when (this) {
    TriState.DISABLED -> true
    TriState.ENABLED_IS -> matches()
    TriState.ENABLED_NOT -> !matches()
}

internal fun filterReadAllManga(
    items: List<MangaLibraryItem>,
    categoryIds: Set<Long>?,
    query: String?,
    settings: ReadAllSettings,
): List<MangaLibraryItem> {
    val downloadManager = Injekt.get<MangaDownloadManager>()
    // The app-wide "Downloaded only" switch still applies.
    val downloaded = if (Injekt.get<BasePreferences>().downloadedOnly().get()) {
        TriState.ENABLED_IS
    } else {
        settings.downloaded
    }
    return items.filter { item ->
        (categoryIds == null || item.category in categoryIds) &&
            (query.isNullOrBlank() || item.matches(query)) &&
            downloaded.accepts {
                val entries = when (item) {
                    is MangaLibraryItem.Single -> listOf(item.libraryManga.manga)
                    is MangaLibraryItem.Series -> item.librarySeries.entries.map { it.manga }
                }
                entries.any { it.isLocal() || downloadManager.getDownloadCount(it) > 0 }
            } &&
            settings.unread.accepts { item.unreadCount > 0 } &&
            settings.started.accepts { item.hasStarted } &&
            settings.completed.accepts {
                when (item) {
                    is MangaLibraryItem.Single -> item.libraryManga.manga.status.toInt() == SManga.COMPLETED
                    is MangaLibraryItem.Series ->
                        item.librarySeries.entries.all { it.manga.status.toInt() == SManga.COMPLETED }
                }
            }
    }.distinctBy { it.id }
}

internal fun filterReadAllNovels(
    items: List<NovelLibraryItem>,
    downloadedIds: Set<Long>,
    categoryIds: Set<Long>?,
    query: String?,
    settings: ReadAllSettings,
): List<NovelLibraryItem> {
    val downloaded = if (Injekt.get<BasePreferences>().downloadedOnly().get()) {
        TriState.ENABLED_IS
    } else {
        settings.downloaded
    }
    return items.filter { item ->
        (categoryIds == null || item.category in categoryIds) &&
            (query.isNullOrBlank() || item.title.contains(query.trim(), ignoreCase = true)) &&
            downloaded.accepts {
                when (item) {
                    is NovelLibraryItem.Single -> item.libraryNovel.novel.id in downloadedIds
                    is NovelLibraryItem.Series ->
                        item.librarySeries.entries.any { it.novel.id in downloadedIds }
                }
            } &&
            settings.unread.accepts { item.unreadCount > 0 } &&
            settings.started.accepts { item.hasStarted } &&
            settings.completed.accepts {
                when (item) {
                    is NovelLibraryItem.Single -> item.libraryNovel.novel.status.toInt() == SManga.COMPLETED
                    is NovelLibraryItem.Series ->
                        item.librarySeries.entries.all { it.novel.status.toInt() == SManga.COMPLETED }
                }
            }
    }.distinctBy { it.id }
}

/** The panel behind the filter icon while "All" is shown. */
@Composable
internal fun ReadAllSettingsDialog(onDismissRequest: () -> Unit) {
    val settings = rememberReadAllSettings()
    val p = ReadAllPreferences
    TabbedDialog(
        onDismissRequest = onDismissRequest,
        tabTitles = persistentListOf("Filter", "Sort"),
    ) { page ->
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            if (page == 0) {
                listOf(
                    Triple("Downloaded", settings.downloaded, p.downloaded),
                    Triple("Unread", settings.unread, p.unread),
                    Triple("Started", settings.started, p.started),
                    Triple("Completed", settings.completed, p.completed),
                ).forEach { (label, state, preference) ->
                    AuroraTriStateItem(
                        label = label,
                        state = state,
                        onClick = { preference.set(state.next().ordinal) },
                    )
                }
            } else {
                ReadAllSort.entries.forEach { sort ->
                    AuroraSortItem(
                        label = sort.label,
                        sortDescending = settings.descending.takeIf { settings.sort == sort },
                        onClick = {
                            val descending = if (settings.sort == sort) {
                                !settings.descending
                            } else {
                                // Newest first is the natural start for dates.
                                sort == ReadAllSort.DateAdded || sort == ReadAllSort.LastRead
                            }
                            p.sort.set(sort.ordinal)
                            p.descending.set(descending)
                        },
                    )
                }
            }
        }
    }
}
