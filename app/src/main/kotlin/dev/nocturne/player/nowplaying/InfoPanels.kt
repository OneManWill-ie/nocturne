@file:Suppress("MatchingDeclarationName") // the line's panels and what draws them

package dev.nocturne.player.nowplaying

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.current
import dev.nocturne.player.ui.Glyphs

/** What the line under Now Playing can say, in the order a swipe goes through them. */
internal enum class InfoPanel { Format, UpNext }

/** The panel a page of the endless pager shows. */
internal fun panelAt(page: Int): InfoPanel = InfoPanel.entries[page.mod(InfoPanel.entries.size)]

/** The page to open on to show [panel], with room to swipe far either way. */
internal fun pageOf(panel: InfoPanel): Int = MIDDLE * InfoPanel.entries.size + panel.ordinal

/** Whether the line swipes, and which panel it was left on. Kept with the button row's choices. */
internal class InfoPanelStore(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.getSharedPreferences("now_buttons", Context.MODE_PRIVATE))

    var swipes: Boolean
        get() = preferences.getBoolean(SWIPES, true)
        set(value) = preferences.edit().putBoolean(SWIPES, value).apply()

    var panel: InfoPanel
        get() =
            preferences.getString(PANEL, null).let { kept -> InfoPanel.entries.find { it.name == kept } }
                ?: InfoPanel.Format
        set(value) = preferences.edit().putString(PANEL, value.name).apply()
}

/**
 * One line, swiped either way between its panels; the last one looked at stays.
 * With swiping off it is only ever the format.
 */
@Composable
internal fun InfoPager(panel: @Composable (InfoPanel) -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { InfoPanelStore(context) }
    if (!Stores.bottomLine.current()) {
        panel(InfoPanel.Format)
        return
    }
    val first = remember(store) { pageOf(store.panel) }
    val pager = rememberPagerState(initialPage = first) { pageOf(InfoPanel.Format) * 2 }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { store.panel = panelAt(it) }
    }
    HorizontalPager(pager, Modifier.fillMaxWidth()) { panel(panelAt(it)) }
}

/** The song a skip would go to, or null at the end of the queue. */
@Composable
internal fun rememberNextId(player: Player): String? {
    var next by remember(player) { mutableStateOf(nextId(player)) }
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onEvents(
                    player: Player,
                    events: Player.Events,
                ) {
                    next = nextId(player)
                }
            }
        player.addListener(listener)
        next = nextId(player)
        onDispose { player.removeListener(listener) }
    }
    return next
}

private fun nextId(player: Player): String? {
    val index = player.nextMediaItemIndex
    return if (index == C.INDEX_UNSET) null else player.getMediaItemAt(index).mediaId
}

/** A panel in the middle of the line, tapped only where it says something. */
@Composable
internal fun PanelLine(
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier.clickable(onClick = onClick).padding(vertical = PanelPad),
            horizontalArrangement = Arrangement.spacedBy(IconGap),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** "▶| Title · Artist" of the song to come. Tapping it shows the queue. */
@Composable
internal fun UpNextLine(
    next: TrackEntity?,
    onClick: () -> Unit,
) {
    PanelLine(onClick) {
        val tint = MaterialTheme.colorScheme.onSurfaceVariant
        if (next != null) {
            Icon(Glyphs.Next, contentDescription = "Next", tint = tint, modifier = Modifier.size(IconSize))
        }
        Text(
            text = next?.let { "${it.title} · ${displayArtist(it.artist)}" } ?: "Last in the queue",
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val PanelPad = 8.dp
private val IconGap = 6.dp
private val IconSize = 14.dp
private const val PANEL = "info_panel"
private const val SWIPES = "info_swipes"
private const val MIDDLE = 1000
