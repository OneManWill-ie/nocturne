@file:Suppress("MatchingDeclarationName") // the row's buttons and how their arrangement is kept

package dev.nocturne.player.nowplaying

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.player.library.arrange

/** The buttons in the row under the player, in their usual order. */
enum class NowButton(val title: String) {
    Shuffle("Shuffle"),
    Repeat("Repeat"),
    Favorite("Favourite"),
    Lyrics("Lyrics"),
    Queue("Queue"),
    Sleep("Sleep timer"),
}

data class PlacedButton(val button: NowButton, val shown: Boolean)

/** The saved [order] and [hidden] buttons, comma-separated names. All of them may be hidden. */
fun arrangeButtons(
    order: String?,
    hidden: String?,
): List<PlacedButton> = arrange(NowButton.entries, order, hidden).map { (button, shown) -> PlacedButton(button, shown) }

/** Which buttons Now Playing has, and in what order. */
class NowButtonChoices(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("now_buttons", Context.MODE_PRIVATE))

    var all by mutableStateOf(
        arrangeButtons(preferences.getString(ORDER, null), preferences.getString(HIDDEN, null)),
    )
        private set

    val shown: List<NowButton> get() = all.filter { it.shown }.map { it.button }

    fun move(
        from: Int,
        to: Int,
    ) = save(all.toMutableList().apply { add(to, removeAt(from)) })

    fun setShown(
        button: NowButton,
        show: Boolean,
    ) = save(all.map { if (it.button == button) it.copy(shown = show) else it })

    private fun save(buttons: List<PlacedButton>) {
        all = buttons
        preferences.edit()
            .putString(ORDER, buttons.joinToString(",") { it.button.name })
            .putString(HIDDEN, buttons.filterNot { it.shown }.joinToString(",") { it.button.name })
            .apply()
    }

    private companion object {
        const val ORDER = "order"
        const val HIDDEN = "hidden"
    }
}
