@file:Suppress("MatchingDeclarationName") // the tabs and how their arrangement is kept

package dev.nocturne.player.library

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class LibraryTab(val page: LibraryPage, val shown: Boolean)

/** Pages that have to be asked for. */
private val offByDefault = setOf(LibraryPage.Years, LibraryPage.Decades)

/**
 * The saved [order] and [hidden] pages, comma-separated names. There is always
 * at least one showing.
 */
fun arrangeTabs(
    order: String?,
    hidden: String?,
): List<LibraryTab> {
    // One the saved order doesn't name has never been chosen either way.
    val chosen = order.orEmpty().split(',').toSet()
    val tabs =
        arrange(LibraryPage.entries, order, hidden).map { (page, shown) ->
            LibraryTab(page, shown && (page !in offByDefault || page.name in chosen))
        }
    return if (tabs.any { it.shown }) tabs else tabs.map { it.copy(shown = true) }
}

/**
 * [entries] in the saved [order], each with whether it is shown. One the saved
 * order predates goes in after the one it follows by default.
 */
fun <E : Enum<E>> arrange(
    entries: List<E>,
    order: String?,
    hidden: String?,
): List<Pair<E, Boolean>> {
    val saved = order.orEmpty().split(',').mapNotNull { name -> entries.firstOrNull { it.name == name } }
    val arranged = saved.distinct().toMutableList()
    for (entry in entries) {
        if (entry in arranged) continue
        val before = entries.getOrNull(entry.ordinal - 1)
        arranged.add(if (before == null) 0 else arranged.indexOf(before) + 1, entry)
    }
    val off = hidden.orEmpty().split(',').toSet()
    return arranged.map { it to (it.name !in off) }
}

/** Which library pages have a tab, and in what order. */
class TabChoices(private val preferences: SharedPreferences) {
    /** What each page is narrowed to. */
    val filters = FilterChoices(preferences)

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
