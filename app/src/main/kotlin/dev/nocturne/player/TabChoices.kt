@file:Suppress("MatchingDeclarationName") // the tabs and how their arrangement is kept

package dev.nocturne.player

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class LibraryTab(val page: LibraryPage, val shown: Boolean)

/**
 * The saved [order] and [hidden] pages, comma-separated names. A page the saved
 * order predates goes in after the one it follows by default, and there is
 * always at least one showing.
 */
fun arrangeTabs(
    order: String?,
    hidden: String?,
): List<LibraryTab> {
    val saved = order.orEmpty().split(',').mapNotNull { name -> LibraryPage.entries.firstOrNull { it.name == name } }
    val pages = saved.distinct().toMutableList()
    for (page in LibraryPage.entries) {
        if (page in pages) continue
        val before = LibraryPage.entries.getOrNull(page.ordinal - 1)
        pages.add(if (before == null) 0 else pages.indexOf(before) + 1, page)
    }
    val off = hidden.orEmpty().split(',').toSet()
    val tabs = pages.map { LibraryTab(it, it.name !in off) }
    return if (tabs.any { it.shown }) tabs else tabs.map { it.copy(shown = true) }
}

/** Which library pages have a tab, and in what order. */
class TabChoices(private val preferences: SharedPreferences) {
    var all by mutableStateOf(
        arrangeTabs(preferences.getString(ORDER, null), preferences.getString(HIDDEN, null)),
    )
        private set

    val shown: List<LibraryPage> get() = all.filter { it.shown }.map { it.page }

    fun move(
        from: Int,
        to: Int,
    ) = save(all.toMutableList().apply { add(to, removeAt(from)) })

    /** The last tab can't be taken away. */
    fun setShown(
        page: LibraryPage,
        show: Boolean,
    ) {
        if (!show && shown == listOf(page)) return
        save(all.map { if (it.page == page) it.copy(shown = show) else it })
    }

    private fun save(tabs: List<LibraryTab>) {
        all = tabs
        preferences.edit()
            .putString(ORDER, tabs.joinToString(",") { it.page.name })
            .putString(HIDDEN, tabs.filterNot { it.shown }.joinToString(",") { it.page.name })
            .apply()
    }

    private companion object {
        const val ORDER = "tab_order"
        const val HIDDEN = "tabs_hidden"
    }
}

/**
 * The pager's key for a page. Just after a tab is hidden the pager can still
 * ask about one more page than there is, which must not fail.
 */
fun pageKey(
    shown: List<LibraryPage>,
    index: Int,
): Any = shown.getOrNull(index)?.name ?: index
