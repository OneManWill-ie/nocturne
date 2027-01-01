package dev.nocturne.player.library

import android.content.Context
import dev.nocturne.library.tags.OwnWrites

/** Holds [OwnWrites] from one run of the app to the next. */
object OwnSaves {
    fun load(context: Context) {
        val kept = context.applicationContext.getSharedPreferences("own_writes", Context.MODE_PRIVATE)
        OwnWrites.restore(kept.all.mapNotNull { (path, date) -> (date as? Long)?.let { path to it } }.toMap())
        OwnWrites.keep = { path, date -> kept.edit().putLong(path, date).apply() }
    }
}
