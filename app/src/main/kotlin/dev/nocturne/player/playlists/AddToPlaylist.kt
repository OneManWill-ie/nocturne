package dev.nocturne.player.playlists

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.count
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.library.playlist.PlaylistChange
import dev.nocturne.player.pictures.GroupArt
import dev.nocturne.player.pictures.playlistSubject
import dev.nocturne.player.settings.SettingNote
import dev.nocturne.player.ui.EmptyRow
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.GrippedColumn

/**
 * Tick the playlist files [tracks] should be in. A list that already holds them
 * all starts ticked; nothing is written until Done.
 */
@Composable
fun AddToPlaylistDialog(
    tracks: List<TrackEntity>,
    playlists: List<TrackGroup>?,
    shelf: PlaylistShelf,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val preferences = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    var order by remember {
        val saved = preferences.getString(ADD_ORDER, null)
        mutableStateOf(PlaylistOrder.entries.firstOrNull { it.name == saved } ?: PlaylistOrder.Name)
    }
    var naming by remember { mutableStateOf(false) }
    // What has been tapped, by playlist; the rest show what their file holds.
    val ticks = remember { mutableStateMapOf<String, Boolean>() }
    ReadPlaylists(shelf)
    val shown = remember(playlists, order) { ordered(playlists.orEmpty(), order) }

    BottomPanel(onDismiss) {
        PanelTop(order, onNew = { naming = true }) {
            order = it
            preferences.edit().putString(ADD_ORDER, it.name).apply()
        }
        GrippedColumn(Modifier.weight(1f, fill = false)) {
            if (playlists == null) item { EmptyRow("Reading playlists...") }
            items(shown, key = { it.key }) { playlist ->
                TickRow(playlist, tracks, ticks[playlist.key]) { next ->
                    if (next == null) ticks.remove(playlist.key) else ticks[playlist.key] = next
                }
            }
        }
        FilledTonalButton(
            onClick = {
                applyTicks(context, shelf, shown, tracks, ticks)
                onDismiss()
            },
            modifier = Modifier.align(Alignment.End).padding(PanelSide, PanelGap),
        ) { Text("Done") }
    }
    // The new list holds the songs, so it turns up already ticked.
    if (naming) NameDialog("New playlist", "Create", "", { naming = false }) { shelf.create(it, tracks) }
}

private fun applyTicks(
    context: Context,
    shelf: PlaylistShelf,
    playlists: List<TrackGroup>,
    tracks: List<TrackEntity>,
    ticks: Map<String, Boolean>,
) {
    for (playlist in playlists) {
        when (ticks[playlist.key]) {
            true -> shelf.add(playlist, notIn(playlist, tracks))
            false ->
                shelf.change(playlist, PlaylistChange.RemoveSeveral(placesOf(playlist, tracks))) {
                    Toast.makeText(context, "Removed from ${playlist.name}", Toast.LENGTH_LONG).show()
                }
            null -> Unit
        }
    }
}

/** A card along the bottom of the screen; tapping outside it closes it. */
@Composable
private fun BottomPanel(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tallest = (LocalConfiguration.current.screenHeightDp * PANEL_SHARE).dp
    val outside = remember { MutableInteractionSource() }
    val inside = remember { MutableInteractionSource() }
    // Not a Dialog: on Android 16 its window ran off the foot of the screen.
    BackHandler(onBack = onDismiss)
    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = DIMMED))
            .clickable(outside, indication = null, onClick = onDismiss)
            .safeDrawingPadding()
            .padding(PanelMargin),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(PanelCorner),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier =
                Modifier.widthIn(max = PanelWidest).fillMaxWidth().heightIn(max = tallest)
                    // Taps on the card's bare parts stay on it.
                    .clickable(inside, indication = null) {},
        ) { Column(content = content) }
    }
}

@Composable
private fun PanelTop(
    order: PlaylistOrder,
    onNew: () -> Unit,
    onOrder: (PlaylistOrder) -> Unit,
) {
    var sorting by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(PanelSide, PanelSide, PanelSide, PanelGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PanelGap),
    ) {
        Text("Playlists", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        OutlinedIconButton(onClick = onNew, shape = RoundedCornerShape(ButtonCorner)) {
            Icon(Glyphs.Plus, contentDescription = "New playlist")
        }
        Box {
            OutlinedIconButton(onClick = { sorting = true }, shape = RoundedCornerShape(ButtonCorner)) {
                Icon(Glyphs.Sort, contentDescription = "Sort playlists")
            }
            DropdownMenu(expanded = sorting, onDismissRequest = { sorting = false }) {
                for (choice in PlaylistOrder.entries) {
                    DropdownMenuItem(
                        text = { Text(choice.label) },
                        trailingIcon = { if (choice == order) Icon(Glyphs.Check, contentDescription = "Chosen") },
                        onClick = {
                            onOrder(choice)
                            sorting = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TickRow(
    playlist: TrackGroup,
    tracks: List<TrackEntity>,
    tick: Boolean?,
    onTick: (Boolean?) -> Unit,
) {
    val missing = remember(playlist, tracks) { notIn(playlist, tracks).size }
    val whole = missing == 0
    val ticked = tick ?: whole
    val some = tracks.size - missing
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .toggleable(ticked, role = Role.Checkbox) { onTick(tappedTick(whole, tick)) }
                .padding(PanelSide, RowGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PanelSide),
    ) {
        GroupArt(
            subject = playlistSubject(playlist),
            artPath = playlist.tracks.firstOrNull()?.path,
            sizePx = with(LocalDensity.current) { Art.roundToPx() },
            corner = ArtCorner,
            modifier = Modifier.size(Art),
        )
        Column(Modifier.weight(1f)) {
            Text(
                playlist.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (tick == null && !whole && some > 0) {
                SettingNote("Has $some of these ${count(tracks.size, "song")}", Modifier)
            }
        }
        TickCircle(ticked)
    }
}

@Composable
private fun TickCircle(ticked: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier =
            Modifier.size(Circle)
                .clip(CircleShape)
                .then(if (ticked) Modifier.background(accent) else Modifier.border(Ring, ring, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (ticked) {
            Icon(Glyphs.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

private const val ADD_ORDER = "add_to_playlist_order"
private const val PANEL_SHARE = 0.75f
private const val DIMMED = 0.6f
private val PanelMargin = 8.dp
private val PanelCorner = 20.dp
private val PanelWidest = 560.dp
private val PanelSide = 16.dp
private val PanelGap = 8.dp
private val ButtonCorner = 10.dp
private val RowGap = 8.dp
private val Art = 48.dp
private val ArtCorner = 8.dp
private val Circle = 26.dp
private val Ring = 2.dp
