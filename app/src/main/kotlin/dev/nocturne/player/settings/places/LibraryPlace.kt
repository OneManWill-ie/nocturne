package dev.nocturne.player.settings.places

import android.os.Build
import dev.nocturne.player.DetailKind
import dev.nocturne.player.files.ScanChoices
import dev.nocturne.player.library.KeepFileDates
import dev.nocturne.player.settings.AllFilesRow
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Kept
import dev.nocturne.player.settings.LocalSettingsHost
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.Setting
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.link
import dev.nocturne.player.settings.live
import dev.nocturne.player.settings.switch
import dev.nocturne.player.settings.whole

internal fun librarySettings(): List<SettingSection> = listOf(music(), files(), tags())

private fun music() =
    SettingSection(
        Place.Library,
        "Your music",
        listOf(
            Entry("Music folder", "choose directory") { name ->
                val host = LocalSettingsHost.current
                Setting(name, folderName(host.state.musicRoot), !host.state.isScanning, host.actions.chooseFolder)
            },
            Entry("Full rescan", "scan read every file again") { name ->
                val host = LocalSettingsHost.current
                val detail = if (host.state.isScanning) "Scanning..." else "Read every file again"
                Setting(name, detail, !host.state.isScanning, host.actions.rescan)
            },
            findsNew.switch("Find new and removed songs automatically", whole()),
            countsChanged.switch("Count changed songs as recently added", whole(), note = CHANGED_NOTE),
            skipsMarked.switch("Skip folders with a .nomedia file (from the next scan)", whole()),
            // Older Android shows every file to anyone who can read music.
            Entry("All files access", "permission", shown = { Build.VERSION.SDK_INT >= Build.VERSION_CODES.R }) {
                AllFilesRow("Not allowed: only songs Android has listed are found, and no logo.png or folder pictures")
            },
        ),
    )

private fun files() =
    SettingSection(
        Place.Library,
        "Files",
        listOf(
            live(
                "Keep a file's old date after saving tags",
                { KeepFileDates.on },
                KeepFileDates::set,
                "A sync may then miss the change.",
            ),
        ),
    )

private fun tags() =
    SettingSection(
        Place.Library,
        "Tags and favourites",
        listOf(
            link("Favourites", DetailKind.Favorites, "Which playlist the heart button uses") {
                val key = LocalSettingsHost.current.actions.playlists.favoritesKey
                key?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Kept in Nocturne"
            },
            link("Playlist folders", DetailKind.PlaylistFolders, "Where playlists are read from and saved"),
            link("Multiple artists", DetailKind.Artists, "What separates names in an artist tag"),
            link("Album versions", DetailKind.AlbumVersions, "Show Deluxe, Instrumental and the like as one album"),
        ),
    )

private val findsNew =
    Kept("library", { ScanChoices(it).findsNew }) { context, on -> ScanChoices(context).findsNew = on }

private const val CHANGED_NOTE = "A song retagged or replaced outside Nocturne moves to the top."

private val countsChanged =
    Kept("library", { ScanChoices(it).changedCountsAsNew }) { context, on ->
        ScanChoices(context).changedCountsAsNew = on
    }

private val skipsMarked =
    Kept("library", { ScanChoices(it).skipsMarked }) { context, on -> ScanChoices(context).skipsMarked = on }

/** The path without the part every phone shares. */
internal fun folderName(path: String): String = path.removePrefix("/storage/emulated/0").trim('/').ifEmpty { "All" }
