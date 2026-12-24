package dev.nocturne.player

import android.app.Application
import dev.nocturne.playback.car.CarLibraries

/** Started before anything else, so a car that starts playback cold finds its library. */
class NocturneApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CarLibraries.create = ::AppCarLibrary
    }
}
