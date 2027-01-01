package dev.nocturne.player.pictures

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.player.files.LibraryKeeper
import dev.nocturne.player.files.WriteGate
import dev.nocturne.player.logos.Logo
import dev.nocturne.player.logos.LogoImage
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.logos.readPicture
import dev.nocturne.player.ui.NocturneTheme
import dev.nocturne.player.ui.menu.LocalBlurs
import dev.nocturne.player.ui.menu.PopAnswer
import dev.nocturne.player.ui.menu.PopupDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Where a picture shared to Nocturne lands, to be given to whoever was being searched for. */
class ShareActivity : ComponentActivity() {
    private val writeGate = WriteGate(this)
    private val pictures = PictureAssigner(this, writeGate) { LibraryKeeper.folderIn(this).path }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = sharedPicture(intent)
        val pending = PendingPicture(this).current()
        if (shared == null || pending == null) {
            if (shared != null) say(this, NOBODY)
            finish()
            return
        }
        val (subject, kind) = pending
        pictures.onSettled = ::finish
        setContent {
            NocturneTheme {
                // Another app is what shows behind, and that can't be blurred from here.
                CompositionLocalProvider(LocalBlurs provides false) {
                    SharedPicture(shared, subject, kind, ::finish) { pictures.assign(subject, kind, it) }
                    writeGate.Prompt()
                    pictures.Prompt()
                }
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

/** A picture's bytes, and how it will look. */
private class Chosen(val bytes: ByteArray, val look: Logo)

/** The picture at [uri], or null if it isn't one that can be read. */
private fun choose(
    context: Context,
    uri: Uri,
): Chosen? =
    try {
        val bytes =
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.takeIf { it.size <= LARGEST }
        bytes?.let {
            val copy = File(context.cacheDir, "shared-picture").apply { writeBytes(it) }
            val look = readPicture(copy, LogoStore(context).load().lighten)
            copy.delete()
            look?.let { read -> Chosen(it, read) }
        }
    } catch (ignored: IOException) {
        null
    } catch (ignored: SecurityException) {
        null
    }

/** Asks before [subject] is given the picture, which can be changed for another file. */
@Composable
private fun SharedPicture(
    shared: Uri,
    subject: Subject,
    kind: PictureKind,
    onCancel: () -> Unit,
    onGive: (ByteArray) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chosen by remember { mutableStateOf<Chosen?>(null) }
    var given by remember { mutableStateOf(false) }
    val show: suspend (Uri) -> Unit = { uri ->
        val read = withContext(Dispatchers.IO) { choose(context, uri) }
        if (read == null) say(context, "That isn't a picture Nocturne can read.")
        chosen = read ?: chosen
    }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) scope.launch { show(uri) }
        }
    LaunchedEffect(shared) {
        show(shared)
        if (chosen == null) onCancel()
    }
    val picture = chosen ?: return
    if (given) return
    PopupDialog(
        title = "Use as the ${kind.word} for ${subject.name}?",
        onDismiss = onCancel,
        answers =
            listOf(
                PopAnswer("Choose a different file") { picker.launch("image/*") },
                PopAnswer("Use it") {
                    given = true
                    onGive(picture.bytes)
                },
            ),
    ) { Preview(picture.look, subject, kind) }
}

/** The picture in the shape it will take: lettering for a logo, a small round or square one for an icon. */
@Composable
private fun Preview(
    look: Logo,
    subject: Subject,
    kind: PictureKind,
) {
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        if (kind == PictureKind.Logo) {
            LogoImage(look, subject.name, Modifier.height(LogoHeight), Alignment.Center)
        } else {
            val corner = if (subject.playlist == null) IconSize / 2 else SquareCorner
            IconImage(look, corner, Modifier.size(IconSize))
        }
    }
}

private fun say(
    context: Context,
    message: String,
) {
    Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show()
}

private const val NOBODY = "First hold an artist or playlist, choose a logo or icon, then Search the web."
private const val LARGEST = 20 * 1024 * 1024
private val LogoHeight = 110.dp
private val IconSize = 96.dp
private val SquareCorner = 10.dp
