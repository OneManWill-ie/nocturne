package dev.nocturne.player.settings

import android.content.Context
import android.content.SharedPreferences
import dev.nocturne.playback.log.EventLog
import dev.nocturne.player.art.forgetCovers
import java.io.File

/** Reads every setting for export, and puts imported ones in place. */
internal object SettingsBackup {
    fun export(
        context: Context,
        musicDir: String,
        withKeys: Boolean,
    ): String {
        val stored =
            SettingsFiles.associateWith { file ->
                preferences(context, file).all.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
            }
        return writeSettings(stored, musicDir, withKeys)
    }

    fun apply(
        context: Context,
        incoming: StoredSettings,
    ) {
        for ((file, wanted) in incoming) {
            val held = preferences(context, file)
            val change = changeFor(file, held.all, wanted) { File(it).exists() }
            val edit = held.edit()
            change.remove.forEach(edit::remove)
            change.put.forEach { (key, value) -> edit.put(key, value) }
            edit.apply()
        }
        // Some are held in memory; the rest is read afresh when the screen restarts.
        applyHeldSettings(context)
        EventLog.load(context)
        forgetCovers()
    }

    private fun SharedPreferences.Editor.put(
        key: String,
        value: Any,
    ) {
        when (value) {
            is Boolean -> putBoolean(key, value)
            is Int -> putInt(key, value)
            is Long -> putLong(key, value)
            is Float -> putFloat(key, value)
            is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
            else -> putString(key, value.toString())
        }
    }

    private fun preferences(
        context: Context,
        file: String,
    ) = context.getSharedPreferences(file, Context.MODE_PRIVATE)
}
