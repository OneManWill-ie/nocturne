package dev.nocturne.player.settings.places

import dev.nocturne.player.DetailKind
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.choose
import dev.nocturne.player.settings.link
import dev.nocturne.player.settings.pick
import dev.nocturne.player.settings.switch
import dev.nocturne.player.ui.FlacLine
import dev.nocturne.player.ui.LossyLine

internal fun nowPlayingSettings(): List<SettingSection> = listOf(buttons(), titles(), underPlayer(), queue())

private val look = Stores.appearance
private val held = Stores.transport

private fun buttons() =
    SettingSection(
        Place.NowPlaying,
        "Buttons",
        listOf(
            look.switch(
                "Star ratings",
                Field({ it.stars }) { s, v -> s.copy(stars = v) },
                "Off also takes the stars out of menus, and hides the rated playlists and sorting by rating.",
            ),
            link("Buttons under the player", DetailKind.ButtonRow, "Which show, and in what order"),
            held.switch(
                "Previous and next album buttons",
                Field({ it.albumButtons }) { s, v -> s.copy(albumButtons = v) },
            ),
            held.switch("Black circles behind the buttons", Field({ it.circles }) { s, v -> s.copy(circles = v) }),
        ),
    )

private fun titles() =
    SettingSection(
        Place.NowPlaying,
        "Titles",
        listOf(
            link("Translated titles", DetailKind.Titles, "Original and translated titles from the songs' tags"),
            link("Title marks", DetailKind.Marks, "E, C and I after song titles"),
            look.switch("Scroll names too long to fit", Field({ it.scrollNames }) { s, v -> s.copy(scrollNames = v) }),
        ),
    )

private fun underPlayer() =
    SettingSection(
        Place.NowPlaying,
        "The line under the player",
        listOf(
            look.choose(
                "A lossless file shows",
                Field({ it.flacLine }) { s, v -> s.copy(flacLine = v) },
                FlacLine.entries.map { it to it.label },
            ),
            look.choose(
                "A lossy file shows (Opus, MP3, AAC)",
                Field({ it.lossyLine }) { s, v -> s.copy(lossyLine = v) },
                LossyLine.entries.map { it to it.label },
            ),
        ),
    )

private fun queue() =
    SettingSection(
        Place.NowPlaying,
        "The playing song in the queue",
        listOf(
            look.switch(
                "Pin it to the edge once scrolled past",
                Field({ it.queuePin }) { s, v -> s.copy(queuePin = v) },
            ),
            look.switch("Moving bars on its cover", Field({ it.queueBars }) { s, v -> s.copy(queueBars = v) }),
            look.switch("Fill the row as it plays", Field({ it.queueFill }) { s, v -> s.copy(queueFill = v) }),
            look.pick(
                "Which way it fills",
                Field({ it.queueFillDown }) { s, v -> s.copy(queueFillDown = v) },
                listOf(false to "Left to right", true to "Top to bottom"),
                only = { it.queueFill },
            ),
        ),
    )
