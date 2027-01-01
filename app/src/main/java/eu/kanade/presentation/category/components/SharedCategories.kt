package eu.kanade.presentation.category.components

import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Ananda: a "shared" category exists once for manga and once for novels under the same name.
 * Only the list of shared names is stored here, so the databases stay unchanged.
 */
object SharedCategories {
    val preference by lazy {
        Injekt.get<PreferenceStore>().getStringSet("ananda_shared_categories", emptySet())
    }

    fun key(name: String): String = name.trim().lowercase()

    fun keys(names: Set<String> = preference.get()): Set<String> = names.map(::key).toSet()
}
