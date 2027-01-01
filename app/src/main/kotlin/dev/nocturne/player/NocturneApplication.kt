package dev.nocturne.player

import android.app.Application
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.playback.car.CarLibraries
import dev.nocturne.playback.log.EventLog
import dev.nocturne.player.car.AppCarLibrary
import dev.nocturne.player.files.MediaWatch
import dev.nocturne.player.settings.applyHeldSettings
import dev.nocturne.player.update.UpdateJob

/** Started before anything else, so a car that starts playback cold finds its library. */
class NocturneApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        EventLog.load(this)
        EventLog.keepCrashes()
        EventLog.note("App started")
        HttpWeb.version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        applyHeldSettings(this)
        CarLibraries.create = ::AppCarLibrary
        MediaWatch.start(this)
        UpdateJob.schedule(this)
    }
}
