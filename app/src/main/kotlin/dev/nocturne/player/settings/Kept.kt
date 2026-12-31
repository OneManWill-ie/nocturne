package dev.nocturne.player.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Settings held in the preferences named [file], and how they are read and written. */
class Kept<S>(
    val file: String,
    val load: (Context) -> S,
    val save: (Context, S) -> Unit,
)

/** One setting within them. */
class Field<S, V>(val get: (S) -> V, val set: (S, V) -> S)

/** The settings as they are now, read again whenever anything changes them. */
@Composable
fun <S> Kept<S>.current(): S {
    val context = LocalContext.current.applicationContext
    var value by remember(this) { mutableStateOf(load(context)) }
    DisposableEffect(this) {
        val preferences = context.getSharedPreferences(file, Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> value = load(context) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        // Changed between the first reading and listening.
        value = load(context)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value
}

/** Something on or off; [only] says when it has anything to do. */
fun <S> Kept<S>.switch(
    title: String,
    field: Field<S, Boolean>,
    note: String = "",
    only: (S) -> Boolean = { true },
): Entry =
    Entry(title, note, shown = { only(current()) }) { name ->
        val value = current()
        val context = LocalContext.current.applicationContext
        SettingSwitch(name, field.get(value), note = note) { save(context, field.set(value, it)) }
    }

/** One of a few short choices, side by side. */
fun <S, V> Kept<S>.pick(
    title: String,
    field: Field<S, V>,
    options: List<Pair<V, String>>,
    only: (S) -> Boolean = { true },
): Entry =
    Entry(title, options.joinToString(" ") { it.second }, shown = { only(current()) }) { name ->
        val value = current()
        val context = LocalContext.current.applicationContext
        SettingPick(name, options, field.get(value)) { save(context, field.set(value, it)) }
    }

/** One of several choices, each a line. */
fun <S, V> Kept<S>.choose(
    title: String,
    field: Field<S, V>,
    options: List<Pair<V, String>>,
    detail: (V) -> String? = { null },
    only: (S) -> Boolean = { true },
): Entry =
    Entry(title, options.joinToString(" ") { it.second }, shown = { only(current()) }) { name ->
        val value = current()
        val context = LocalContext.current.applicationContext
        Column {
            SettingHeading(name)
            PageChoices(
                options = options.map { it.first },
                selected = field.get(value),
                label = { chosen -> options.first { it.first == chosen }.second },
                detail = detail,
            ) { save(context, field.set(value, it)) }
        }
    }

/** A switch over something the app already holds live. */
fun live(
    title: String,
    on: () -> Boolean,
    set: (Context, Boolean) -> Unit,
    note: String = "",
): Entry =
    Entry(title, note) { name ->
        val context = LocalContext.current.applicationContext
        SettingSwitch(name, on(), note = note) { set(context, it) }
    }

/** Words under or between the settings of a section; [title] is only how search knows it. */
fun remark(
    title: String,
    text: String,
): Entry =
    Entry(title, text) {
        SettingNote(text, Modifier.padding(SettingSide, RemarkGap))
    }

private val RemarkGap = 6.dp

/** The same setting, shown only while [wanted] says so. */
fun Entry.only(wanted: @Composable () -> Boolean): Entry = Entry(title, words, wanted, row)
