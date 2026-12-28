package dev.nocturne.player

import android.app.Application
import dev.nocturne.library.online.HttpWeb
import dev.nocturne.library.tags.FolderArt
import dev.nocturne.playback.car.CarLibraries
import dev.nocturne.playback.log.EventLog
import dev.nocturne.playback.wake.applyPlayButtonStart
import dev.nocturne.player.car.AppCarLibrary
import dev.nocturne.player.library.AlbumArtistLine
import dev.nocturne.player.library.AlbumVersions
import dev.nocturne.player.library.BrowseFolders
import dev.nocturne.player.library.DiscTitles
import dev.nocturne.player.library.KeepFileDates
import dev.nocturne.player.library.SearchFilters
import dev.nocturne.player.library.SongParts
import dev.nocturne.player.library.SortWords
import dev.nocturne.player.lyrics.LyricStore
import dev.nocturne.player.ui.AppearanceStore

/** Started before anything else, so a car that starts playback cold finds its library. */
class NocturneApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        EventLog.load(this)
        EventLog.keepCrashes()
        EventLog.note("App started")
        HttpWeb.version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        SortWords.load(this)
        BrowseFolders.load(this)
        SearchFilters.load(this)
        AlbumArtistLine.load(this)
        DiscTitles.load(this)
        KeepFileDates.load(this)
        AlbumVersions.load(this)
        LyricStore(this).readTagsUnderChosenNames()
        SongParts.load(this)
        FolderArt.enabled = AppearanceStore(this).load().folderArt
        applyPlayButtonStart(this)
        CarLibraries.create = ::AppCarLibrary
    }
}
