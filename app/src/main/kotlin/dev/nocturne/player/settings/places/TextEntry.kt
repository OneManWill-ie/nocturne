package dev.nocturne.player.settings.places

import androidx.compose.ui.platform.LocalContext
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.Kept
import dev.nocturne.player.settings.SettingTextField
import dev.nocturne.player.settings.current

/** A box to type a value in, with a [note] under it. */
internal fun <S> Kept<S>.text(
    title: String,
    field: Field<S, String>,
    note: String = "",
    only: (S) -> Boolean = { true },
): Entry =
    Entry(title, note, shown = { only(current()) }) { name ->
        val value = current()
        val context = LocalContext.current.applicationContext
        SettingTextField(name, field.get(value), note) { save(context, field.set(value, it)) }
    }
