package dev.nocturne.player.settings.places

import dev.nocturne.playback.widget.FROM_NOTIFICATION
import dev.nocturne.playback.widget.FROM_WIDGET
import dev.nocturne.player.Landing
import dev.nocturne.player.LandingStore
import dev.nocturne.player.settings.ConnectChoice
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.Kept
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.PlayButtonStarts
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.choose
import dev.nocturne.player.settings.switch
import dev.nocturne.player.settings.whole

internal fun carSettings(): List<SettingSection> = listOf(connecting(), buttons(), tapping())

private fun connecting() =
    SettingSection(
        Place.Car,
        "When a speaker, headphones or car connects",
        listOf(
            Entry("On connecting", "bluetooth auto play start resume show last song") { ConnectChoice() },
        ),
    )

private fun buttons() =
    SettingSection(
        Place.Car,
        "Headset and car buttons",
        listOf(
            Entry("A car's or headset's play button starts Nocturne when it is closed", "bluetooth") { name ->
                PlayButtonStarts(name)
            },
            Stores.playback.switch(
                "Headset button: twice for next, three times for previous",
                Field({ it.headsetPresses }) { s, v -> s.copy(headsetPresses = v) },
                "One press plays or pauses.",
            ),
        ),
    )

private fun tapping() =
    SettingSection(
        Place.Car,
        "Notification and widgets",
        listOf(
            landing("Tapping the notification opens", FROM_NOTIFICATION),
            landing("Tapping a widget opens", FROM_WIDGET),
        ),
    )

private fun landing(
    title: String,
    from: String,
): Entry =
    Kept("library", { LandingStore(it).load(from) }) { context, page -> LandingStore(context).save(from, page) }
        .choose(title, whole(), Landing.entries.map { it to landingName(it) })

private fun landingName(page: Landing): String =
    when (page) {
        Landing.LeftOff -> "Where you left off"
        Landing.NowPlaying -> "Now Playing"
        Landing.Queue -> "The queue"
        Landing.Library -> "The library"
    }
