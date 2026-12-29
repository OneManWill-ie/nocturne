package dev.nocturne.player.pictures

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.nocturne.library.online.anotherLogoTarget
import dev.nocturne.library.online.iconTarget
import dev.nocturne.library.online.imageType
import dev.nocturne.library.online.logoTarget
import dev.nocturne.library.online.playlistPictureTarget
import dev.nocturne.library.online.putPicture
import dev.nocturne.player.files.WriteGate
import dev.nocturne.player.logos.LogoSet
import dev.nocturne.player.logos.LogoShelf
import dev.nocturne.player.logos.LogoStore
import java.io.ByteArrayOutputStream
import java.io.File

/** A yes or no that has to come before a file among the music is written over or deleted. */
private class Question(
    val title: String,
    val text: String,
    val yes: String,
    val onYes: () -> Unit,
    val no: String,
    val onNo: () -> Unit = {},
)

/** A picture's bytes and the file type they are. */
private class Picture(val bytes: ByteArray, val type: String)

/** Gives an artist or playlist the picture the user picked, and takes it away again. */
class PictureAssigner(
    private val context: Context,
    private val writeGate: WriteGate,
    private val musicRoot: () -> String,
) {
    private var asking by mutableStateOf<Question?>(null)

    /** Called once a picture has been dealt with, or the question about it put away. */
    var onSettled: () -> Unit = {}

    fun assign(
        subject: Subject,
        kind: PictureKind,
        bytes: ByteArray,
    ) {
        val picture = readable(bytes)
        if (picture == null) {
            toast(context, "That isn't a picture Nocturne can read.")
            onSettled()
            return
        }
        val choices = PictureStore(context).load()
        val beside = if (subject.playlist != null) choices.playlistsBeside else choices.artistsBeside
        if (!beside) {
            keep(subject, kind, picture)
            return
        }
        writeGate.run(reason = "To save pictures beside your music,", declineLabel = "Keep in Nocturne") { allowed ->
            if (allowed) besideMusic(subject, kind, picture, choices) else keep(subject, kind, picture)
        }
    }

    /**
     * Takes away what is showing: Nocturne's own copy if there is one, else the
     * file among the music, after asking.
     */
    fun remove(
        subject: Subject,
        kind: PictureKind,
    ) {
        val own = PictureShelf.own(context, subject, kind)
        val file = PictureShelf.beside(subject, kind, musicRoot())
        when {
            several(context, kind) -> removeShowing(subject)
            own.isFile || file == null -> {
                if (kind == PictureKind.Logo) {
                    LogoShelf.remove(context, subject.name, subject.paths, musicRoot())
                } else {
                    own.delete()
                }
                changed(kind)
            }
            else -> confirmDelete(subject, kind, file)
        }
    }

    /** Where there are several, the one showing is the one that goes. */
    private fun removeShowing(subject: Subject) {
        val shown = LogoSet.current(context, subject.name, subject.paths, musicRoot()) ?: return
        if (LogoSet.isOwn(context, shown)) {
            shown.delete()
            LogoSet.removed(context, subject.name, subject.paths, musicRoot())
        } else {
            confirmDelete(subject, PictureKind.Logo, shown)
        }
    }

    private fun confirmDelete(
        subject: Subject,
        kind: PictureKind,
        file: File,
    ) {
        asking =
            Question(
                title = "Delete ${file.name}?",
                text = "It is removed from your phone, in ${file.parent}.",
                yes = "Delete",
                onYes = { delete(subject, kind, file) },
                no = "Cancel",
            )
    }

    /** Draws whatever is waiting to be asked; kept on screen for as long as the app is. */
    @Composable
    fun Prompt() {
        val question = asking ?: return
        val answer = { then: () -> Unit ->
            asking = null
            then()
        }
        AlertDialog(
            onDismissRequest = {
                asking = null
                onSettled()
            },
            title = { Text(question.title) },
            text = { Text(question.text) },
            confirmButton = { TextButton(onClick = { answer(question.onYes) }) { Text(question.yes) } },
            dismissButton = { TextButton(onClick = { answer(question.onNo) }) { Text(question.no) } },
        )
    }

    private fun besideMusic(
        subject: Subject,
        kind: PictureKind,
        picture: Picture,
        choices: PictureChoices,
    ) {
        val old = PictureShelf.beside(subject, kind, musicRoot())
        when {
            old == null || several(context, kind) -> {
                val target = target(context, subject, kind, musicRoot(), picture.type)
                write(subject, kind, picture, target, null)
            }
            !choices.askToReplace -> keep(subject, kind, picture)
            else ->
                asking =
                    Question(
                        title = "Replace ${old.name}?",
                        text = "There is already a picture in ${old.parent}.",
                        yes = "Replace",
                        // Where the old one was, or it could go on being the one found.
                        onYes = {
                            val target = File(old.parentFile, "${old.nameWithoutExtension}.${picture.type}")
                            write(subject, kind, picture, target, old)
                        },
                        no = "Keep in Nocturne",
                        onNo = { keep(subject, kind, picture) },
                    )
        }
    }

    private fun write(
        subject: Subject,
        kind: PictureKind,
        picture: Picture,
        target: File,
        old: File?,
    ) {
        if (!putPicture(target, picture.bytes, old)) {
            toast(context, "Couldn't write ${target.name} there, so Nocturne keeps it.")
            keep(subject, kind, picture)
            return
        }
        if (several(context, kind)) {
            LogoSet.pick(context, subject.name, target)
        } else {
            // One kept in the app would stand in front of it.
            PictureShelf.own(context, subject, kind).delete()
        }
        changed(kind)
    }

    private fun keep(
        subject: Subject,
        kind: PictureKind,
        picture: Picture,
    ) {
        val several = several(context, kind)
        val own =
            if (several) LogoSet.freeOwn(context, subject.name) else PictureShelf.own(context, subject, kind)
        if (!putPicture(own, picture.bytes)) toast(context, "Couldn't keep it.")
        if (several) LogoSet.pick(context, subject.name, own)
        changed(kind)
    }

    private fun delete(
        subject: Subject,
        kind: PictureKind,
        file: File,
    ) {
        writeGate.run(reason = "To delete it,", declineLabel = "Not now") { allowed ->
            if (!allowed) return@run
            if (!file.delete()) toast(context, "Couldn't delete ${file.name}.")
            // Or a fetched one would come straight back.
            if (several(context, kind)) {
                LogoSet.removed(context, subject.name, subject.paths, musicRoot())
            } else if (kind == PictureKind.Logo) {
                LogoShelf.remove(context, subject.name, subject.paths, musicRoot())
            }
            changed(kind)
        }
    }

    private fun changed(kind: PictureKind) {
        if (kind == PictureKind.Logo) LogoShelf.changed() else PictureShelf.changed()
        onSettled()
    }
}

private fun target(
    context: Context,
    subject: Subject,
    kind: PictureKind,
    musicRoot: String,
    type: String,
): File {
    val logos = LogoStore(context).load()
    return when {
        kind == PictureKind.Logo && logos.several ->
            anotherLogoTarget(subject.paths, subject.name, musicRoot, logos.more, type)
        kind == PictureKind.Logo -> logoTarget(subject.paths, subject.name, musicRoot, type)
        subject.playlist != null -> playlistPictureTarget(subject.playlist, type)
        else -> iconTarget(subject.paths, subject.name, musicRoot, type)
    }
}

/** Whether choosing adds another picture of this [kind] rather than taking the place of one. */
private fun several(
    context: Context,
    kind: PictureKind,
) = kind == PictureKind.Logo && LogoStore(context).load().several

private fun toast(
    context: Context,
    message: String,
) {
    Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show()
}

/** As it is if it is a png, jpg or webp; else made into a png, if it can be read at all. */
private fun readable(bytes: ByteArray): Picture? {
    val type = imageType(bytes)
    return if (type != null) {
        Picture(bytes, type)
    } else {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bitmap ->
            val png = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, png)
            Picture(png.toByteArray(), "png")
        }
    }
}

private const val PNG_QUALITY = 100
