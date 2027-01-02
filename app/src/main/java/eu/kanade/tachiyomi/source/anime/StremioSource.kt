package eu.kanade.tachiyomi.source.anime

import android.app.Application
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.preference.EditTextPreference
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.PreferenceScreen
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.sourcePreferences
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Headers
import rx.Observable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * One built-in source holding all Stremio add-ons.
 * Titles are identified as "stremio:type:id", never by add-on, so removing an add-on keeps the library.
 */
class StremioSource : AnimeCatalogueSource, ConfigurableAnimeSource {

    override val id: Long = ID
    override val name = "Stremio add-ons"
    override val lang = "all"
    override val supportsLatest = false

    override fun toString() = name

    private val manifests = ConcurrentHashMap<String, JsonObject>()
    private val offsets = ConcurrentHashMap<String, Int>()
    private val seen: MutableSet<String> = ConcurrentHashMap.newKeySet<String>()

    private class Addon(val base: String, val manifest: JsonObject)

    private class Catalog(val addon: Addon, val type: String, val id: String, val extra: Set<String>) {
        val key = "${addon.base}|$type|$id"
    }

    private class TypeFilter : AnimeFilter.Select<String>("Type", arrayOf("All", "Movies", "Series"))

    override fun getFilterList() = AnimeFilterList(TypeFilter())

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        val context = screen.context
        EditTextPreference(context).apply {
            key = PREF_LINKS
            title = "Add-on links"
            summary = linksSummary(sourcePreferences().getString(PREF_LINKS, "").orEmpty())
            dialogTitle = title
            setOnPreferenceChangeListener { preference, newValue ->
                val text = newValue as? String ?: ""
                preference.summary = linksSummary(text)
                checkLinks(context, parseLinks(text))
                true
            }
        }.also(screen::addPreference)
    }

    private fun linksSummary(text: String): String {
        val links = parseLinks(text)
        val hint = "Paste links ending in manifest.json, with a space between links. " +
            "Cinemeta is already included."
        return if (links.isEmpty()) hint else "Saved:\n" + links.joinToString("\n") + "\n\n" + hint
    }

    private fun parseLinks(text: String): List<String> = text.split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .map { it.replaceFirst("stremio://", "https://") }

    /** Tells the user right away whether each link works and what it offers. */
    private fun checkLinks(context: Context, links: List<String>) {
        if (links.isEmpty()) return
        context.toast("Checking add-on...")
        CoroutineScope(Dispatchers.Main).launch {
            links.forEach { link ->
                val message = try {
                    if (!link.endsWith("/manifest.json")) {
                        "This link won't work: it must end in manifest.json"
                    } else {
                        val manifest = getJson(link).also { manifests[link] = it }
                        val addon = Addon(link.removeSuffix("/manifest.json"), manifest)
                        val addonName = manifest.text("name") ?: "Add-on"
                        val count = catalogs(addon).size
                        if (count > 0) {
                            "$addonName works: $count movie/series lists. Reopen the source to see them."
                        } else {
                            "$addonName works, but has no movie/series lists to browse."
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "Could not load the add-on: ${e.message}"
                }
                context.toast(message, Toast.LENGTH_LONG)
            }
        }
    }

    // region Network and add-ons

    private suspend fun getJson(url: String): JsonObject = withIOContext {
        Injekt.get<NetworkHelper>().client.newCall(GET(url)).awaitSuccess().use { response ->
            Json.parseToJsonElement(response.body.string()) as? JsonObject
                ?: throw Exception("The add-on sent an unreadable answer")
        }
    }

    private fun addonLinks(): List<String> {
        val own = parseLinks(sourcePreferences().getString(PREF_LINKS, "").orEmpty())
        return (listOf(CINEMETA) + own).distinct()
    }

    private suspend fun addons(): List<Addon> {
        var failure: Exception? = null
        val result = addonLinks().mapNotNull { link ->
            try {
                if (!link.endsWith("/manifest.json")) throw Exception("Link must end in manifest.json: $link")
                val manifest = manifests[link] ?: getJson(link).also { manifests[link] = it }
                Addon(link.removeSuffix("/manifest.json"), manifest)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
                null
            }
        }
        if (result.isEmpty()) throw failure ?: Exception("No add-on could be loaded")
        return result
    }

    private fun catalogs(addon: Addon): List<Catalog> {
        return addon.manifest.list("catalogs").filterIsInstance<JsonObject>().mapNotNull { item ->
            val type = item.text("type")?.takeIf { it in TYPES } ?: return@mapNotNull null
            val id = item.text("id") ?: return@mapNotNull null
            val extras = item.list("extra").filterIsInstance<JsonObject>()
            val required = extras.filter { it.text("isRequired") == "true" }.mapNotNull { it.text("name") } +
                item.strings("extraRequired")
            val supported = extras.mapNotNull { it.text("name") } + item.strings("extraSupported")
            // Catalogs that need a choice (for example a year) come with Discover later.
            if (required.any { it != "search" }) return@mapNotNull null
            val searchOnly = "search" in required
            Catalog(addon, type, id, supported.toSet() + if (searchOnly) setOf(SEARCH_ONLY) else emptySet())
        }
    }

    // endregion

    // region Browse and search

    override suspend fun getPopularAnime(page: Int) = load(page, "", "All")

    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage {
        val filter = filters.filterIsInstance<TypeFilter>().firstOrNull()
        return load(page, query.trim(), filter?.let { it.values[it.state] } ?: "All")
    }

    override suspend fun getLatestUpdates(page: Int) = load(page, "", "All")

    private suspend fun load(page: Int, query: String, typeChoice: String): AnimesPage {
        if (page == 1) {
            offsets.clear()
            seen.clear()
        }
        val wanted = addons().flatMap(::catalogs)
            .filter {
                when (typeChoice) {
                    "Movies" -> it.type == "movie"
                    "Series" -> it.type != "movie"
                    else -> true
                }
            }
            .filter {
                if (query.isEmpty()) {
                    SEARCH_ONLY !in it.extra && (page == 1 || "skip" in it.extra)
                } else {
                    "search" in it.extra && page == 1
                }
            }

        var failure: Exception? = null
        var moreAvailable = false
        val groups = wanted.take(MAX_CATALOGS).map { catalog ->
            try {
                val path = "${catalog.addon.base}/catalog/${Uri.encode(catalog.type)}/${Uri.encode(catalog.id)}"
                val skip = offsets[catalog.key] ?: 0
                val url = when {
                    query.isNotEmpty() -> "$path/search=${Uri.encode(query)}.json"
                    skip > 0 -> "$path/skip=$skip.json"
                    else -> "$path.json"
                }
                val metas = getJson(url).list("metas").filterIsInstance<JsonObject>()
                offsets[catalog.key] = skip + metas.size
                if (query.isEmpty() && metas.isNotEmpty() && "skip" in catalog.extra) moreAvailable = true
                metas.mapNotNull { toAnime(it, catalog.type) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
                emptyList()
            }
        }

        // Take one title from each catalog in turn, so movies and series are mixed.
        val mixed = (0 until (groups.maxOfOrNull { it.size } ?: 0))
            .flatMap { index -> groups.mapNotNull { it.getOrNull(index) } }
            .filter { seen.add(it.url) }

        if (mixed.isEmpty() && page == 1) failure?.let { throw it }
        return AnimesPage(mixed, moreAvailable && mixed.isNotEmpty())
    }

    private fun toAnime(meta: JsonObject, fallbackType: String): SAnime? {
        val metaId = meta.text("id") ?: return null
        val metaName = meta.text("name") ?: return null
        val type = meta.text("type") ?: fallbackType
        return SAnime.create().apply {
            url = "stremio:$type:$metaId"
            title = metaName
            thumbnail_url = meta.text("poster")
            fetch_type = FetchType.Episodes
        }
    }

    // endregion

    // region Title page

    private fun provides(addon: Addon, wanted: String, type: String, metaId: String): Boolean {
        val resource = addon.manifest.list("resources").firstOrNull {
            (it as? JsonPrimitive)?.content == wanted || (it as? JsonObject)?.text("name") == wanted
        } ?: return false
        val details = resource as? JsonObject
        val types = details?.strings("types")?.takeIf { it.isNotEmpty() } ?: addon.manifest.strings("types")
        val prefixes = details?.strings("idPrefixes")?.takeIf { it.isNotEmpty() }
            ?: addon.manifest.strings("idPrefixes")
        return (types.isEmpty() || type in types) && (prefixes.isEmpty() || prefixes.any(metaId::startsWith))
    }

    private suspend fun fetchMeta(url: String): JsonObject {
        val parts = url.split(":", limit = 3)
        if (parts.size < 3) throw Exception("Unknown title")
        val type = parts[1]
        val metaId = parts[2]
        var failure: Exception? = null
        for (addon in addons().filter { provides(it, "meta", type, metaId) }) {
            try {
                val answer = getJson("${addon.base}/meta/${Uri.encode(type)}/${Uri.encode(metaId, ":")}.json")
                val meta = answer["meta"] as? JsonObject
                if (meta?.text("name") != null) return meta
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
            }
        }
        throw failure ?: Exception("No add-on has information for this title")
    }

    override suspend fun getAnimeDetails(anime: SAnime): SAnime {
        val meta = fetchMeta(anime.url)
        return SAnime.create().also {
            it.url = anime.url
            it.title = meta.text("name") ?: anime.title
            it.thumbnail_url = meta.text("poster") ?: anime.thumbnail_url
            it.background_url = meta.text("background")
            it.description = meta.text("description")
            it.genre = meta.strings("genres").ifEmpty { meta.strings("genre") }.joinToString().ifEmpty { null }
            it.author = meta.strings("director").joinToString().ifEmpty { null }
            it.artist = meta.strings("cast").take(6).joinToString().ifEmpty { null }
            it.status = when (meta.text("status")?.lowercase()) {
                "continuing", "returning series" -> SAnime.ONGOING
                "ended" -> SAnime.COMPLETED
                "canceled", "cancelled" -> SAnime.CANCELLED
                else -> SAnime.UNKNOWN
            }
            it.fetch_type = FetchType.Episodes
            it.initialized = true
        }
    }

    override suspend fun getSeasonList(anime: SAnime): List<SAnime> = emptyList()

    override suspend fun getEpisodeList(anime: SAnime): List<SEpisode> {
        val type = anime.url.split(":", limit = 3).getOrNull(1) ?: throw Exception("Unknown title")
        val meta = fetchMeta(anime.url)
        val videos = meta.list("videos").filterIsInstance<JsonObject>()

        if (type == "movie" || videos.isEmpty()) {
            if (type != "movie") return emptyList()
            return listOf(
                SEpisode.create().apply {
                    url = "stremio:movie:${anime.url.split(":", limit = 3)[2]}"
                    name = "Movie"
                    episode_number = 1f
                    date_upload = parseDate(meta.text("released"))
                },
            )
        }

        val now = System.currentTimeMillis()
        val ordered = videos
            .filter { it.text("id") != null && parseDate(it.text("released")) <= now }
            .sortedWith(compareBy({ it.number("season") }, { it.number("episode") ?: it.number("number") }))

        var count = 0
        return ordered.map { video ->
            val season = video.number("season") ?: 1
            val number = video.number("episode") ?: video.number("number") ?: 0
            val videoName = video.text("name") ?: video.text("title")
            SEpisode.create().apply {
                url = "stremio:$type:${video.text("id")}"
                name = if (season == 0) "Special $number" else "S$season E$number"
                if (videoName != null) name = "$name - $videoName"
                // Season 0 holds specials; regular episodes are counted straight through.
                episode_number = if (season == 0) 0f else (++count).toFloat()
                date_upload = parseDate(video.text("released"))
                summary = video.text("overview")
                preview_url = video.text("thumbnail")
            }
        }.sortedBy { it.episode_number }.reversed()
    }

    // Returning nothing here makes the player ask getVideoList instead.
    override suspend fun getHosterList(episode: SEpisode): List<Hoster> = emptyList()

    override suspend fun getVideoList(episode: SEpisode): List<Video> {
        val parts = episode.url.split(":", limit = 3)
        if (parts.size < 3) return explain("Unknown episode")
        val type = parts[1]
        val videoId = parts[2]

        var torrents = 0
        var others = 0
        var failure: String? = null
        val sources = try {
            addons().filter { provides(it, "stream", type, videoId) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return explain("Could not load the add-ons: ${e.message}")
        }
        if (sources.isEmpty()) return explain("No added add-on offers videos for this title")

        val videos = sources.flatMap { addon ->
            val addonName = addon.manifest.text("name") ?: "Add-on"
            try {
                val url = "${addon.base}/stream/${Uri.encode(type)}/${Uri.encode(videoId, ":")}.json"
                getJson(url).list("streams").filterIsInstance<JsonObject>().mapNotNull { stream ->
                    val link = stream.text("url")
                    if (link != null && link.startsWith("http", ignoreCase = true)) {
                        toVideo(addonName, link, stream)
                    } else {
                        if (link?.startsWith("magnet:") == true || stream.text("infoHash") != null) {
                            torrents++
                        } else {
                            others++
                        }
                        null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = "$addonName failed: ${e.message}"
                emptyList()
            }
        }

        if (videos.isEmpty()) {
            return explain(
                when {
                    torrents > 0 -> "Only torrent links were found. Torrents are not supported yet"
                    others > 0 -> "Only links that open outside the app were found"
                    else -> failure ?: "The add-on has no video links for this title"
                },
            )
        }
        return videos
    }

    private fun toVideo(addonName: String, link: String, stream: JsonObject): Video {
        val label = listOfNotNull(
            stream.text("name"),
            stream.text("title") ?: stream.text("description"),
        ).joinToString(" ").replace('\n', ' ')
        val requestHeaders = ((stream["behaviorHints"] as? JsonObject)?.get("proxyHeaders") as? JsonObject)
            ?.get("request") as? JsonObject
        val headers = requestHeaders?.let { values ->
            val builder = Headers.Builder()
            values.keys.forEach { key -> values.text(key)?.let { builder.add(key, it) } }
            builder.build()
        }
        return Video(
            videoUrl = link,
            videoTitle = "$addonName - $label",
            headers = headers,
            initialized = true,
        )
    }

    private suspend fun explain(message: String): List<Video> {
        withUIContext { Injekt.get<Application>().toast(message, Toast.LENGTH_LONG) }
        return emptyList()
    }

    // endregion

    // region Small JSON helpers

    private fun JsonObject.text(key: String): String? =
        (get(key) as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.number(key: String): Int? = text(key)?.toIntOrNull()

    private fun JsonObject.list(key: String): List<JsonElement> = (get(key) as? JsonArray).orEmpty()

    private fun JsonObject.strings(key: String): List<String> =
        list(key).mapNotNull { (it as? JsonPrimitive)?.content }

    private fun parseDate(value: String?): Long {
        if (value == null) return 0L
        return runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value.take(10))?.time }
            .getOrNull() ?: 0L
    }

    // endregion

    @Deprecated("Use the non-RxJava API instead")
    override fun fetchPopularAnime(page: Int): Observable<AnimesPage> = throw UnsupportedOperationException()

    @Deprecated("Use the non-RxJava API instead")
    override fun fetchSearchAnime(page: Int, query: String, filters: AnimeFilterList): Observable<AnimesPage> =
        throw UnsupportedOperationException()

    @Deprecated("Use the non-RxJava API instead")
    override fun fetchLatestUpdates(page: Int): Observable<AnimesPage> = throw UnsupportedOperationException()

    companion object {
        const val ID = 6471923005118274561L
        private const val CINEMETA = "https://v3-cinemeta.strem.io/manifest.json"
        private const val PREF_LINKS = "stremio_addon_links"
        private const val SEARCH_ONLY = "ananda.searchOnly"
        private const val MAX_CATALOGS = 8
        private val TYPES = setOf("movie", "series", "anime")
    }
}
