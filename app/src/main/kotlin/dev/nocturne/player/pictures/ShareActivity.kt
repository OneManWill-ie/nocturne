package dev.nocturne.player.pictures

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.browse.ArtistSeparators
import dev.nocturne.library.browse.NameOrder
import dev.nocturne.library.browse.TrackGroup
import dev.nocturne.library.browse.buildCatalog
import dev.nocturne.library.browse.withSplitArtists
import dev.nocturne.library.db.LibraryDatabase
import dev.nocturne.player.files.LibraryKeeper
import dev.nocturne.player.files.WriteGate
import dev.nocturne.player.ui.NocturneTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.IOException

/** Where a picture shared to Nocturne lands, to be given to an artist or playlist. */
class ShareActivity : ComponentActivity() {
    private val writeGate = WriteGate(this)
    private val pictures = PictureAssigner(this, writeGate) { LibraryKeeper.folderIn(this).path }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = sharedPicture(intent)
        if (shared == null) {
            finish()
            return
        }
        pictures.onSettled = ::finish
        val search = PendingPicture(this)
        val pending = search.current()
        setContent {
            NocturneTheme {
                SharedPicture(shared, pending, ::finish) { subject, kind, bytes ->
                    search.forget()
                    pictures.assign(subject, kind, bytes)
                }
                writeGate.Prompt()
                pictures.Prompt()
            }
        }
    }
}

/** The picture another app sent. Only what it hands over, never a path into this app's own files. */
private fun sharedPicture(intent: Intent): Uri? {
    if (intent.action != Intent.ACTION_SEND) return null
    val uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    return uri?.takeIf { it.scheme == "content" }
}

private fun read(
    context: Context,
    uri: Uri,
): ByteArray? =
    try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.takeIf { it.size <= LARGEST }
    } catch (ignored: IOException) {
        null
    } catch (ignored: SecurityException) {
        null
    }

/** Asks whose the picture is, offering the one being searched for first. */
@Composable
private fun SharedPicture(
    uri: Uri,
    pending: Pair<Subject, PictureKind>?,
    onCancel: () -> Unit,
    onGive: (Subject, PictureKind, ByteArray) -> Unit,
) {
    val context = LocalContext.current
    var bytes by remember { mutableStateOf<ByteArray?>(null) }
    var other by remember { mutableStateOf(pending == null) }
    var given by remember { mutableStateOf(false) }
    LaunchedEffect(uri) {
        val read = withContext(Dispatchers.IO) { read(context, uri) }
        if (read == null || previewOf(read) == null) {
            Toast.makeText(context, "That isn't a picture Nocturne can read.", Toast.LENGTH_LONG).show()
            onCancel()
        } else {
            bytes = read
        }
    }
    val picture = bytes ?: return
    if (given) return
    val give = { subject: Subject, kind: PictureKind ->
        given = true
        onGive(subject, kind, picture)
    }
    if (pending != null && !other) {
        val (subject, kind) = pending
        AlertDialog(
            onDismissRequest = onCancel,
            title = { Text("Use as the ${kind.word} for ${subject.name}?") },
            text = { Preview(picture) },
            confirmButton = { TextButton(onClick = { give(subject, kind) }) { Text("Use it") } },
            dismissButton = { TextButton(onClick = { other = true }) { Text("Someone else") } },
        )
    } else {
        ChooseArtist(picture, onCancel, give)
    }
}

@Composable
private fun Preview(bytes: ByteArray) {
    val picture = remember(bytes) { previewOf(bytes) } ?: return
    Image(
        picture.asImageBitmap(),
        contentDescription = "The shared picture",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().height(PreviewHeight),
    )
}

@Composable
private fun ChooseArtist(
    picture: ByteArray,
    onCancel: () -> Unit,
    onPick: (Subject, PictureKind) -> Unit,
) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf(PictureKind.Logo) }
    var typed by remember { mutableStateOf("") }
    var artists by remember { mutableStateOf(emptyList<TrackGroup>()) }
    LaunchedEffect(Unit) { artists = artistsIn(context) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Whose picture is it?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
                Preview(picture)
                Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    for (each in listOf(PictureKind.Logo, PictureKind.Icon)) {
                        val label = each.word.replaceFirstChar(Char::uppercase)
                        FilterChip(selected = kind == each, onClick = { kind = each }, label = { Text(label) })
                    }
                }
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("Artist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.height(ListHeight)) {
                    items(artists.filter { it.name.contains(typed.trim(), ignoreCase = true) }, key = { it.key }) {
                        Text(
                            it.name,
                            Modifier.fillMaxWidth()
                                .clickable { onPick(artistSubject(it), kind) }
                                .padding(vertical = Gap),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/** Artists and album artists as one list, by name. */
private suspend fun artistsIn(context: Context): List<TrackGroup> =
    withContext(Dispatchers.Default) {
        val dao = LibraryDatabase.getInstance(context.applicationContext).dao()
        val tracks = combine(dao.observeAllByTitle(), ArtistSeparators(context).changes(), ::withSplitArtists).first()
        val catalog = buildCatalog(tracks, LibraryKeeper.folderIn(context).path)
        (catalog.artists + catalog.albumArtists)
            .distinctBy { it.name }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { NameOrder.filed(it.name) })
    }

private const val LARGEST = 20 * 1024 * 1024
private val PreviewHeight = 120.dp
private val ListHeight = 220.dp
private val Gap = 8.dp
