package dev.nocturne.player.pictures

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.nocturne.library.online.spareIcon
import dev.nocturne.library.tags.coverData
import dev.nocturne.player.art.AlbumArt
import dev.nocturne.player.art.LocalCover
import dev.nocturne.player.library.MenuChoice
import dev.nocturne.player.logos.LocalMusicRoot
import dev.nocturne.player.logos.Logo
import dev.nocturne.player.logos.LogoImage
import dev.nocturne.player.logos.LogoSet
import dev.nocturne.player.logos.LogoShelf
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.logos.readPicture
import dev.nocturne.player.ui.Glyphs
import dev.nocturne.player.ui.menu.MenuBlock
import dev.nocturne.player.ui.menu.PopupBlock
import dev.nocturne.player.ui.menu.PopupSheet
import dev.nocturne.player.ui.menu.PopupTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Paths

/** The sheet for [request] when there is one, and the file picker that can outlive it. */
@Composable
fun PictureHost(
    request: PictureRequest?,
    pictures: PictureAssigner,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Saved as words, to last through the picker being up: kind, name, playlist, then paths.
    var waiting by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            val asked = waiting
            if (uri != null && asked.size >= WORDS) {
                scope.launch {
                    val bytes = withContext(Dispatchers.IO) { read(context, uri) }
                    pictures.assign(subjectFrom(asked), PictureKind.valueOf(asked[0]), bytes)
                }
            }
        }
    if (request == null) return
    PictureSheet(request, pictures, onDismiss) {
        val subject = request.subject
        waiting =
            listOf(request.kind.name, subject.name, subject.playlist?.path.orEmpty()) + subject.paths
        onDismiss()
        picker.launch("image/*")
    }
}

private fun subjectFrom(words: List<String>): Subject =
    Subject(words[1], words.drop(WORDS), words[2].takeIf { it.isNotEmpty() }?.let(::File))

private const val WORDS = 3
private const val LARGEST = 20 * 1024 * 1024

private fun read(
    context: Context,
    uri: Uri,
): ByteArray =
    try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.takeIf { it.size <= LARGEST }
    } catch (ignored: IOException) {
        null
    } ?: ByteArray(0)

/** What there is of this picture now: what shows, and a squarer logo that could be used. */
private class Found(
    val logo: Logo? = null,
    val spare: File? = null,
    /** Every logo of an artist who has several, and which of them shows. */
    val choices: List<Pair<File, Logo>> = emptyList(),
    val showing: File? = null,
)

@Composable
private fun rememberFound(request: PictureRequest): Found {
    val context = LocalContext.current
    val root = LocalMusicRoot.current
    var found by remember(request) { mutableStateOf(Found()) }
    LaunchedEffect(request, LogoShelf.version, PictureShelf.version) {
        found = withContext(Dispatchers.IO) { look(context, request, root) }
    }
    return found
}

private fun look(
    context: Context,
    request: PictureRequest,
    root: String,
): Found {
    val subject = request.subject
    val logo = request.kind == PictureKind.Logo
    val shown =
        if (logo) {
            LogoShelf.find(context, subject.name, subject.paths, root)
        } else {
            PictureShelf.icon(context, subject, root)
        }
    val artistsIcon = !logo && subject.playlist == null
    val spare = if (artistsIcon) spareIcon(subject.paths, subject.name, root) else null
    val choices = LogoStore(context).load()
    val all = if (logo && choices.several) LogoSet.all(context, subject.name, subject.paths, root) else emptyList()
    return Found(
        logo = shown?.let { readPicture(it, choices.lighten) },
        spare = spare,
        choices = all.mapNotNull { file -> readPicture(file, choices.lighten)?.let { file to it } },
        showing = shown,
    )
}

/** The logos there are, the one showing outlined; tapping one shows it instead. */
@Composable
private fun Logos(
    name: String,
    found: Found,
    onPick: (File) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Side, vertical = Gap),
        horizontalArrangement = Arrangement.spacedBy(Gap),
    ) {
        for ((file, logo) in found.choices) {
            val chosen = file == found.showing
            val outline = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(
                modifier =
                    Modifier.size(TileWidth, TileHeight)
                        .border(if (chosen) 2.dp else 1.dp, outline, RoundedCornerShape(IconCorner))
                        .clickable { onPick(file) }
                        .padding(Gap),
                contentAlignment = Alignment.Center,
            ) {
                LogoImage(logo, name, Modifier.fillMaxSize(), Alignment.Center)
            }
        }
    }
}

@Composable
private fun PictureSheet(
    request: PictureRequest,
    pictures: PictureAssigner,
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var covers by remember(request) { mutableStateOf(false) }
    var online by remember(request) { mutableStateOf(false) }
    val found = rememberFound(request)
    val give: (ByteArray) -> Unit = { bytes ->
        pictures.assign(request.subject, request.kind, bytes)
        onDismiss()
    }
    val fromFile: (() -> ByteArray) -> Unit = { bytes ->
        scope.launch { give(withContext(Dispatchers.IO) { bytes() }) }
    }
    val heading = "${request.kind.word.replaceFirstChar(Char::uppercase)} for ${request.subject.name}"
    val cover = request.covers.firstOrNull() ?: LocalCover.current
    PopupSheet(cover, onDismiss, { PopupTitle(heading) }) { close ->
        Current(request, found)
        if (found.choices.size > 1) {
            PopupBlock { Logos(request.subject.name, found) { LogoSet.pick(context, request.subject.name, it) } }
        }
        if (online) {
            PopupBlock(padded = false) { FindOnline(request, request.albums, give) }
        } else if (covers) {
            PopupBlock {
                Covers(request.covers) { path -> fromFile { coverData(Paths.get(path)) ?: ByteArray(0) } }
            }
        } else {
            val ways =
                Ways(
                    pickFile = onPickFile,
                    findOnline = { online = true },
                    searchWeb = {
                        close()
                        searchTheWeb(context, request)
                    },
                    fromAlbums = { covers = true },
                    useSpare = { spare -> fromFile { spare.readBytes() } },
                    remove = {
                        pictures.remove(request.subject, request.kind)
                        close()
                    },
                )
            MenuBlock(ways.rows(request, found), 0) { it.run() }
        }
    }
}

/** What can be done from the picture popup, each offered only where it makes sense. */
private class Ways(
    val pickFile: () -> Unit,
    val findOnline: () -> Unit,
    val searchWeb: () -> Unit,
    val fromAlbums: () -> Unit,
    val useSpare: (File) -> Unit,
    val remove: () -> Unit,
) {
    fun rows(
        request: PictureRequest,
        found: Found,
    ): List<MenuChoice> =
        buildList {
            val file = if (found.choices.isNotEmpty()) "Add one from a file" else "From a file"
            add(MenuChoice(Glyphs.Folder, file, run = pickFile))
            if (request.subject.playlist == null) add(MenuChoice(Glyphs.Search, "Find online", run = findOnline))
            add(MenuChoice(Glyphs.Globe, "Search the web", run = searchWeb))
            if (request.kind == PictureKind.Icon && request.covers.isNotEmpty()) {
                add(MenuChoice(Glyphs.Album, "From these albums", run = fromAlbums))
            }
            found.spare?.let { spare ->
                add(MenuChoice(Glyphs.Picture, "Use ${spare.name}") { useSpare(spare) })
            }
            if (found.showing != null) {
                val label = if (found.choices.size > 1) "Remove the one showing" else "Remove it"
                add(MenuChoice(Glyphs.Remove, label, run = remove))
            }
        }
}

@Composable
private fun Current(
    request: PictureRequest,
    found: Found,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Side), horizontalAlignment = Alignment.CenterHorizontally) {
        val logo = found.logo
        when {
            logo == null ->
                Text(
                    "None yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            request.kind == PictureKind.Logo ->
                LogoImage(logo, request.subject.name, Modifier.padding(top = Gap).height(LogoHeight), Alignment.Center)
            // An artist's is round, as it is in their list.
            else -> {
                val corner = if (request.subject.playlist == null) IconSize / 2 else IconCorner
                IconImage(logo, corner, Modifier.padding(top = Gap).size(IconSize))
            }
        }
    }
}

@Composable
private fun Covers(
    paths: List<String>,
    onPick: (String) -> Unit,
) {
    val px = with(LocalDensity.current) { IconSize.roundToPx() }
    Column(Modifier.padding(horizontal = Side), verticalArrangement = Arrangement.spacedBy(Gap)) {
        for (row in paths.chunked(ACROSS)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                for (path in row) {
                    Box(Modifier.weight(1f).aspectRatio(1f).clickable { onPick(path) }) {
                        AlbumArt(path, px, IconCorner, Modifier.fillMaxWidth().aspectRatio(1f))
                    }
                }
                repeat(ACROSS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private const val ACROSS = 3
private val Gap = 8.dp
private val Side = 16.dp
private val IconSize = 112.dp
private val IconCorner = 12.dp
private val LogoHeight = 72.dp
private val TileWidth = 132.dp
private val TileHeight = 72.dp
