package dev.nocturne.player

import android.app.Application
import dev.nocturne.playback.car.CarLibraries

/** Started before anything else, so a car that starts playback cold finds its library. */
class NocturneApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SortWords.load(this)
        BrowseFolders.load(this)
        CarLibraries.create = ::AppCarLibrary
    }
}
