package dev.nocturne.player.library

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.browse.LibraryFilter
import dev.nocturne.library.browse.SortOrder
import dev.nocturne.library.browse.decodeFilter

/** How one page's list is ordered and narrowed. */
data class PageView(val order: SortOrder, val filter: LibraryFilter)

/** Every page keeps its own filter, between runs too unless told not to. */
class FilterChoices(private val preferences: SharedPreferences) {
    var remember by mutableStateOf(preferences.getBoolean(REMEMBER, true))
        private set

    private var filters by mutableStateOf(load())

    fun of(page: LibraryPage): LibraryFilter = filters[page] ?: LibraryFilter()

    fun set(
        page: LibraryPage,
        filter: LibraryFilter,
    ) {
        filters = filters + (page to filter)
        save(page, filter)
    }

    fun keep(on: Boolean) {
        remember = on
        preferences.edit().putBoolean(REMEMBER, on).apply()
        for (page in LibraryPage.entries) save(page, of(page))
    }

    private fun save(
        page: LibraryPage,
        filter: LibraryFilter,
    ) {
        val editor = preferences.edit()
        if (remember && filter.isOn) editor.putString(key(page), filter.encode()) else editor.remove(key(page))
        editor.apply()
    }

    private fun load(): Map<LibraryPage, LibraryFilter> =
        LibraryPage.entries.associateWith { decodeFilter(preferences.getString(key(it), null)) }

    private fun key(page: LibraryPage) = "filter_${page.name}"

    private companion object {
        const val REMEMBER = "filters_remembered"
    }
}
