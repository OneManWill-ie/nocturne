package dev.nocturne.player.pictures

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.nocturne.library.online.Band
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.library.online.Offer
import dev.nocturne.library.online.Offers
import dev.nocturne.library.online.PictureSearch
import dev.nocturne.library.online.PictureSource
import dev.nocturne.library.online.PixelSize
import dev.nocturne.library.online.SearchKeys
import dev.nocturne.library.online.bandByAlbum
import dev.nocturne.library.online.bandsNamed
import dev.nocturne.library.online.onlyBand
import dev.nocturne.library.online.taggedArtistId
import dev.nocturne.playback.lastfm.SongTagReader
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.ui.Glyphs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** How a search stands. */
private sealed interface Search {
    data object Looking : Search

    /** Which of these is meant can't be told, or the user wants to say. */
    class Which(val bands: List<Band>) : Search

    class Found(val offers: Offers) : Search

    /** MusicBrainz couldn't be asked. */
    data object Unreachable : Search
}

/**
 * Searches the sites for [request]'s band and shows what they have. [albums]
 * settle which band is meant; picking a picture gives its bytes to [onPick].
 */
@Composable
fun FindOnline(
    request: PictureRequest,
    albums: List<String>,
    onPick: (ByteArray) -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(request.subject.name) }
    var asked by remember { mutableStateOf(request.subject.name) }
    var search by remember { mutableStateOf<Search>(Search.Looking) }
    var band by remember { mutableStateOf<String?>(null) }
    // Counted, so that searching the same again tries the sites again.
    var tries by remember { mutableIntStateOf(0) }
    val icons = request.kind == PictureKind.Icon
    // MusicBrainz is often busy, so what it has said is not asked for again.
    val heard = remember { mutableMapOf<String, List<Band>>() }
    LaunchedEffect(asked, band, tries) {
        search = Search.Looking
        val query = Query(request.subject, asked, albums, band, icons, heard)
        search = withContext(Dispatchers.IO) { lookUp(context, query) }
    }
    val go: () -> Unit = {
        band = null
        asked = name.trim()
        tries += 1
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = Side)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Band") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { go() }),
            trailingIcon = { IconButton(onClick = go) { Icon(Glyphs.Search, contentDescription = "Search") } },
        )
        Note("What you search for is sent to each of the sites.")
        when (val now = search) {
            Search.Looking ->
                Box(Modifier.fillMaxWidth().padding(Side), Alignment.Center) { CircularProgressIndicator() }
            Search.Unreachable -> Note("MusicBrainz couldn't be reached. Try again in a moment.")
            is Search.Which -> Bands(now.bands) { band = it.id }
            is Search.Found -> {
                Results(now.offers, icons, onPick)
                TextButton(onClick = { band = CHOOSE }) { Text("Not this band?") }
            }
        }
    }
}

/** What is being looked for: [name] as typed, and the [band] picked from a list, if one was. */
private class Query(
    val subject: Subject,
    val name: String,
    val albums: List<String>,
    val band: String?,
    val icons: Boolean,
    val heard: MutableMap<String, List<Band>>,
)

private suspend fun lookUp(
    context: Context,
    query: Query,
): Search {
    val name = query.name
    val band = query.band
    val choices = LogoStore(context).load()
    // The band's own tags, then an album of theirs, say which it is; only for their own name.
    val known =
        band?.takeIf { it != CHOOSE }
            ?: query.subject.takeIf { band == null && name == it.name }?.let { tagged(context, it, query.albums) }
    val bands =
        if (known != null) {
            null
        } else {
            query.heard[name] ?: bandsNamed(HttpWeb, name)?.also { query.heard[name] = it }
        }
    val id = known ?: bands?.let { found -> onlyBand(found, name)?.id.takeIf { band != CHOOSE } }
    return when {
        id != null -> {
            val keys = SearchKeys(choices.fanartKey, choices.audioDbKey)
            val sources = PictureSource.entries.filter { it.name !in choices.skipped }.toSet()
            Search.Found(PictureSearch(HttpWeb).offers(id, query.icons, keys, sources))
        }
        bands == null -> Search.Unreachable
        else -> Search.Which(bands)
    }
}

private suspend fun tagged(
    context: Context,
    subject: Subject,
    albums: List<String>,
): String? {
    val tags = subject.paths.firstOrNull()?.let { SongTagReader(context).read(File(it).path, emptyMap()) }
    return tags?.let { taggedArtistId(subject.name, it) } ?: bandByAlbum(HttpWeb, subject.name, albums)
}

@Composable
private fun Bands(
    bands: List<Band>,
    onPick: (Band) -> Unit,
) {
    Note(if (bands.isEmpty()) "No band by that name. Try another spelling." else "Which band?")
    for (band in bands) {
        Column(Modifier.fillMaxWidth().clickable { onPick(band) }.padding(vertical = Gap)) {
            Text(band.name, style = MaterialTheme.typography.bodyLarge)
            if (band.note.isNotEmpty()) Note(band.note)
        }
    }
}

@Composable
private fun Results(
    offers: Offers,
    icons: Boolean,
    onPick: (ByteArray) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fetching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val keyless = remember { LogoStore(context).load().fanartKey.isBlank() }
    if (keyless) {
        Note("fanart.tv has the most. Add your key for it in Settings to search it.")
    }
    for (source in offers.failed) Note("Couldn't reach ${source.label}.")
    if (offers.found.isEmpty()) Note("Nothing found.")
    if (fetching) Note("Fetching…")
    if (failed) Note("That one couldn't be fetched.")
    val across = if (icons) ICONS_ACROSS else LOGOS_ACROSS
    Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
        for (row in offers.found.take(MOST).chunked(across)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                for (offer in row) {
                    Tile(offer, icons, Modifier.weight(1f)) {
                        if (!fetching) {
                            fetching = true
                            scope.launch {
                                val bytes = withContext(Dispatchers.IO) { HttpWeb.get(offer.full) }
                                fetching = false
                                failed = bytes == null
                                bytes?.let(onPick)
                            }
                        }
                    }
                }
                repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Tile(
    offer: Offer,
    icons: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    var picture by remember(offer.preview) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(offer.preview) {
        picture = withContext(Dispatchers.IO) { HttpWeb.get(offer.preview)?.let(::previewOf) }
    }
    // Of the one that would be kept, which the preview is often a smaller copy of.
    var size by remember(offer.full) { mutableStateOf<PixelSize?>(null) }
    LaunchedEffect(offer.full) {
        size = withContext(Dispatchers.IO) { HttpWeb.pictureSize(offer.full) }
    }
    Column(modifier.clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth()
                .aspectRatio(if (icons) 1f else LOGO_SHAPE)
                .clip(if (icons) CircleShape else RoundedCornerShape(Corner))
                // Mid grey, so a black logo and a white one can both be seen.
                .background(Backing),
            Alignment.Center,
        ) {
            picture?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = "Picture from ${offer.source.label}",
                    // An icon is shown cut to the circle it will sit in.
                    contentScale = if (icons) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(if (icons) 0.dp else Gap),
                )
            }
        }
        // Blank until known, so nothing moves when it is.
        Caption(size?.let { "${it.width} × ${it.height}" }.orEmpty())
        Caption(listOf(offer.source.label, offer.note).filter(String::isNotEmpty).joinToString(" · "))
    }
}

@Composable
private fun Caption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A picture small enough to show in a list; null if it can't be read. */
internal fun previewOf(bytes: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= PREVIEW_PX) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

private const val CHOOSE = "?"
private const val MOST = 24
private const val ICONS_ACROSS = 3
private const val LOGOS_ACROSS = 2
private const val LOGO_SHAPE = 2.2f
private const val PREVIEW_PX = 320
private val Backing = Color.Gray
private val Corner = 10.dp
private val Gap = 8.dp
private val Side = 16.dp
