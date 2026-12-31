package dev.nocturne.player.settings.places

import androidx.compose.ui.platform.LocalContext
import dev.nocturne.playback.lastfm.LastFmStore
import dev.nocturne.player.DetailKind
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.ExportLogs
import dev.nocturne.player.settings.KeepLog
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.link

internal fun accountSettings(): List<SettingSection> = listOf(accounts(), backup(), troubleshooting())

private fun accounts() =
    SettingSection(
        Place.Accounts,
        "Accounts",
        listOf(
            link("Last.fm", DetailKind.LastFm, "Scrobbling") {
                val context = LocalContext.current
                LastFmStore(context).load().user?.let { "Connected as $it" } ?: "Not connected"
            },
        ),
    )

private fun backup() =
    SettingSection(
        Place.Accounts,
        "Backup",
        listOf(link("Export and import", DetailKind.Backup, "Your settings, to and from a file")),
    )

private fun troubleshooting() =
    SettingSection(
        Place.Accounts,
        "Troubleshooting",
        listOf(
            Entry("Keep a log of what the player does", "troubleshooting debug") { name -> KeepLog(name) },
            Entry("Export logs", "troubleshooting debug file") { name -> ExportLogs(name) },
        ),
    )
