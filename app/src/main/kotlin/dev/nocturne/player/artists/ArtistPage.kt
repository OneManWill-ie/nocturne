package dev.nocturne.player.artists

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.player.DetailKind
import dev.nocturne.player.LocalCovered
import dev.nocturne.player.art.LocalPageCover
import dev.nocturne.player.art.PageCover
import dev.nocturne.player.art.ShadeGoneAt
import dev.nocturne.player.art.ShowsCover
import dev.nocturne.player.art.shadeStrength
import dev.nocturne.player.library.BandChoices
import dev.nocturne.player.library.LibraryActions
import dev.nocturne.player.library.LibraryState
import dev.nocturne.player.library.Menus
import dev.nocturne.player.logos.ArtistTitle
import dev.nocturne.player.logos.Logo
import dev.nocturne.player.logos.LogoBacking
import dev.nocturne.player.logos.LogoImage
import dev.nocturne.player.logos.LogoLook
import dev.nocturne.player.logos.LogoMenu
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.logos.ShufflesLogo
import dev.nocturne.player.logos.UnderArrow
import dev.nocturne.player.logos.clearsArrow
import dev.nocturne.player.logos.glowing
import dev.nocturne.player.logos.needsGlow
import dev.nocturne.player.logos.rememberGlow
import dev.nocturne.player.logos.washBehind
import dev.nocturne.player.pictures.GroupArt
import dev.nocturne.player.pictures.PictureStore
import dev.nocturne.player.pictures.artistSubject
import dev.nocturne.player.ui.BackRow
import dev.nocturne.player.ui.DarkStatusIcons
import dev.nocturne.player.ui.GrippedColumn
import dev.nocturne.player.ui.LocalSelection
import dev.nocturne.player.ui.isWide

/** A name, over a picture or not, the artist's albums in a grid, then every song. */
@Composable
fun ArtistPage(
    artist: TrackGroup,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
) {
    val context = LocalContext.current
    val sort = rememberAlbumSort()
    val bandSettings = BandChoices.settings
    val bands = rememberBandParts(artist, state.catalog, bandSettings)
    val shown = rememberArtistShown(artist, state.catalog, sort.byName, sort.descending, bands.albums)
    val songs = shown.songs
    val selection = LocalSelection.current
    val rows = BandRows(state, actions, menus)
    // We have no artist pictures, so a cover of theirs stands in.
    val picture = shown.cover
    val layout = remember { ArtistLayoutStore(context).load() }
    val look = rememberArtistLook(artist, state.musicRoot, layout)
    ShowsCover(picture, look.colour)
    ShufflesLogo(artist, state.musicRoot)
    val shownAlbums = if (layout.albums) shown.albums else emptyList()
    // Twice as many covers across on its side, to keep them the size they were.
    val perRow = if (isWide()) layout.perRow * 2 else layout.perRow
    val page = LocalPageCover.current
    val goneAt = with(LocalDensity.current) { ShadeGoneAt.toPx() }
    // A pale shade behind the arrow and the clock wants them dark.
    val pale by remember(page, goneAt) { derivedStateOf { paleShadeShowing(page, goneAt) } }
    val paleColour = look.colour?.let { it.luminance() > HALF_SHADE } == true
    val onPale = (pale || paleColour) && !LocalCovered.current
    DarkStatusIcons(onPale)
    val raised = !look.picture && raisesLogo(look.logo.logo, look.tall)
    val tint = if (onPale) Color.Black else LocalContentColor.current
    val arrow: @Composable () -> Unit = { ArtistArrow(artist, state, actions, menus, tint, bands.listed != null) }
    UnderArrow(raised, arrow) { below, list ->
        val jump = jumpToActivity(list, bands.activity)
        GrippedColumn(below, list) {
            item {
                // A member with no songs of their own has nothing to count.
                val totals = if (artist.tracks.isEmpty()) artist.detail else shown.totals
                ArtistHeader(artist, totals, picture, look, raised) { menus.group(DetailKind.Artist, artist) }
            }
            val contents =
                ArtistContents(
                    albums = shownAlbums,
                    perRow = perRow,
                    own = songs,
                    // A band's albums don't stand in for a list of their own songs.
                    listSongs = layout.songsShown(if (layout.albums) shown.own else 0),
                    bands = bands,
                    jump = jump,
                )
            artistSections(contents, rows, selection) { SortButton(sort) }
        }
    }
}

/** The artist's name or logo, over their picture or on its own. */
@Suppress("LongParameterList") // what either header shows
@Composable
private fun ArtistHeader(
    artist: TrackGroup,
    totals: String,
    picture: String?,
    look: ArtistLook,
    raised: Boolean,
    onHold: () -> Unit,
) {
    if (look.picture) {
        Banner(artist, picture, totals, look.logo, onHold)
    } else {
        PlainHeader(artist, totals, look, raised, onHold)
    }
}

/** The way back, and the three dots where there are logos to step through. */
@Suppress("LongParameterList") // the page's own, passed on
@Composable
private fun ArtistArrow(
    artist: TrackGroup,
    state: LibraryState,
    actions: LibraryActions,
    menus: Menus,
    tint: Color,
    memberList: Boolean,
) = BackRow(actions.navigator::back, tint = tint) { LogoMenu(artist, state.musicRoot, menus, memberList) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Banner(
    artist: TrackGroup,
    picture: String?,
    totals: String,
    logo: LogoLook,
    onHold: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                // Shallower on its side, or it would be the whole screen.
                .aspectRatio(if (isWide()) WIDE_BANNER_SHAPE else BANNER_SHAPE)
                .combinedClickable(onClick = {}, onLongClick = onHold),
    ) {
        val context = LocalContext.current
        val wanted = remember(context) { PictureStore(context).load().onArtistPage }
        val subject = remember(artist.key, wanted) { artistSubject(artist).takeIf { wanted } }
        GroupArt(subject, picture, BANNER_PX, 0.dp, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Scrim))))
        Column(Modifier.align(Alignment.BottomStart).padding(Side)) {
            ArtistTitle(logo, artist.name, LogoHeight) {
                Text(
                    artist.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(totals, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
    }
}

/** The logo, or the name where there is none, big and centred with no picture. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlainHeader(
    artist: TrackGroup,
    totals: String,
    look: ArtistLook,
    raised: Boolean,
    onHold: () -> Unit,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = onHold).padding(bottom = CountGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val logo = look.logo.logo
        val ink = logo?.ink
        // A page colour that the logo already stands out from needs nothing more.
        val suits = look.colour?.let { colourSuitsLogo(it, logo?.light) } == true
        val wash = ink?.let { washBehind(look.backing, it, coloured = look.colour != null, suits) }?.let(::Color)
        val glow = ink?.let { !suits && needsGlow(look.backing, it) } == true
        val tall = look.tall.dp
        // The shade is drawn behind the whole screen, so it starts at the very top; it ends with this.
        val page = LocalPageCover.current
        SideEffect { page.shade = wash }
        DisposableEffect(page) {
            onDispose {
                page.shade = null
                page.shadeEnd = 0f
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { page.shadeEnd = it.positionInRoot().y + it.size.height }
                .padding(logoRoom(isWide(), raised)),
            Alignment.Center,
        ) {
            if (logo != null) {
                // As tall as the logo's shape needs, up to a limit: a wide one brings the rest up.
                val shape = Modifier.heightIn(max = tall).aspectRatio(logo.aspect)
                val halo = if (glow) rememberGlow(logo) else null
                // Whatever was chosen to set it off, or a colour that suits it, a dark logo keeps its own.
                val plain = suits || (ink != null && look.backing != LogoBacking.None)
                LogoImage(logo, artist.name, shape.glowing(logo, halo), Alignment.Center, plain)
            } else if (look.logo.coming) {
                Spacer(Modifier.height(tall))
            } else {
                Box(Modifier.height(tall), Alignment.Center) {
                    Text(
                        artist.name,
                        style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Text(
            totals,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The room round the logo: less under the arrow than beside it, and on its side none to spare. */
private fun logoRoom(
    wide: Boolean,
    raised: Boolean,
): PaddingValues {
    val above =
        if (wide) {
            WideWashEdge
        } else if (raised) {
            RaisedEdge
        } else {
            UnderArrowEdge
        }
    return PaddingValues(start = Side, top = above, end = Side, bottom = if (wide) WideWashEdge else BelowLogo)
}

/** Whether this logo goes up beside the back arrow. */
@Composable
private fun raisesLogo(
    logo: Logo?,
    tall: Float,
): Boolean {
    val context = LocalContext.current
    val wanted = remember(context) { LogoStore(context).load().raise }
    val width = LocalConfiguration.current.screenWidthDp.toFloat()
    return wanted && logo != null && clearsArrow(width, tall, logo.aspect)
}

private val UnderArrowEdge = 8.dp
private val BelowLogo = 14.dp
private val CountGap = 8.dp
private val RaisedEdge = 16.dp
private const val HALF_SHADE = 0.5f
private val WideWashEdge = 8.dp
private const val BANNER_PX = 1080
private const val BANNER_SHAPE = 1.6f
private const val WIDE_BANNER_SHAPE = 4.5f
private val Scrim = Color.Black.copy(alpha = 0.85f)
private val Side = 16.dp
private val LogoHeight = 72.dp

private fun paleShadeShowing(
    page: PageCover,
    goneAt: Float,
): Boolean = (page.shade?.luminance() ?: 0f) > HALF_SHADE && shadeStrength(page.shadeEnd, goneAt) > HALF_SHADE
