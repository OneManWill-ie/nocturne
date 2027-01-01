package dev.nocturne.player.settings

import android.content.Context
import dev.nocturne.library.tags.FolderArt
import dev.nocturne.playback.wake.applyPlayButtonStart
import dev.nocturne.player.library.AlbumArtistLine
import dev.nocturne.player.library.AlbumVersions
import dev.nocturne.player.library.BandChoices
import dev.nocturne.player.library.BrowseFolders
import dev.nocturne.player.library.DiscTitles
import dev.nocturne.player.library.KeepFileDates
import dev.nocturne.player.library.OwnSaves
import dev.nocturne.player.library.SearchFilters
import dev.nocturne.player.library.SongParts
import dev.nocturne.player.library.SortWords
import dev.nocturne.player.lyrics.LyricStore
import dev.nocturne.player.ui.AppearanceStore

/**
 * Puts to use the settings that are held rather than read where they're wanted.
 * Both starting the app and importing come through here, so one can't miss what
 * the other does.
 */
internal fun applyHeldSettings(context: Context) {
    SortWords.load(context)
    BrowseFolders.load(context)
    SearchFilters.load(context)
    AlbumArtistLine.load(context)
    DiscTitles.load(context)
    KeepFileDates.load(context)
    OwnSaves.load(context)
    AlbumVersions.load(context)
    BandChoices.load(context)
    SongParts.load(context)
    LyricStore(context).readTagsUnderChosenNames()
    FolderArt.enabled = AppearanceStore(context).load().folderArt
    applyPlayButtonStart(context)
}
