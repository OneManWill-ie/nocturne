package dev.nocturne.player.settings.places

import dev.nocturne.dsp.ReplayGainMode
import dev.nocturne.dsp.ReplayGainSource
import dev.nocturne.playback.PlayFade
import dev.nocturne.player.DetailKind
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.Preamp
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.choose
import dev.nocturne.player.settings.link
import dev.nocturne.player.settings.pick
import dev.nocturne.player.settings.switch

internal fun soundSettings(): List<SettingSection> = listOf(replayGain(), skipping(), sleep(), engine())

private val gain = Stores.replayGain
private val playing = Stores.playback

private fun replayGain() =
    SettingSection(
        Place.Sound,
        "ReplayGain",
        listOf(
            gain.choose(
                "Loudness levelling",
                Field({ it.mode }) { s, v -> s.copy(mode = v) },
                listOf(
                    ReplayGainMode.Off to "Don't apply",
                    ReplayGainMode.Apply to "Apply gain",
                    ReplayGainMode.ApplyPreventClip to "Apply gain and prevent clipping",
                ),
            ),
            gain.choose(
                "Which gain",
                Field({ it.source }) { s, v -> s.copy(source = v) },
                listOf(
                    ReplayGainSource.Track to "Track",
                    ReplayGainSource.Album to "Album",
                    ReplayGainSource.Auto to "Auto (album while an album plays through)",
                ),
            ),
            Entry("Preamp for all songs", "volume gain loudness") {
                Preamp("Preamp, all songs", { it.preampDb }) { s, v -> s.copy(preampDb = v) }
            },
            Entry("Preamp for songs without ReplayGain", "volume gain untagged") {
                Preamp("Preamp, songs without ReplayGain", { it.untaggedPreampDb }) { s, v ->
                    s.copy(untaggedPreampDb = v)
                }
            },
        ),
    )

private fun skipping() =
    SettingSection(
        Place.Sound,
        "Skipping and fades",
        listOf(
            playing.choose(
                "Previous button",
                Field({ it.previousRestarts }) { s, v -> s.copy(previousRestarts = v) },
                listOf(false to "Goes to the previous song", true to "Restarts a song more than 5 seconds in"),
            ),
            playing.pick(
                "Fade on play and pause",
                Field({ it.fade }) { s, v -> s.copy(fade = v) },
                listOf(PlayFade.Off to "Off", PlayFade.Quick to "Quick", PlayFade.Gentle to "Gentle"),
            ),
            playing.switch("Ease the sound in after a seek", Field({ it.softSeek }) { s, v -> s.copy(softSeek = v) }),
        ),
    )

private fun sleep() =
    SettingSection(
        Place.Sound,
        "Sleep timer",
        listOf(
            Stores.sleep.pick(
                "Fade out",
                Field({ it.fadeSeconds }) { s, v -> s.copy(fadeSeconds = v) },
                FADES.map { it to if (it == 0) "Off" else "$it s" },
            ),
        ),
    )

private fun engine() =
    SettingSection(
        Place.Sound,
        "Playing",
        listOf(
            playing.switch(
                "Keep 24-bit files in full (from the next start)",
                Field({ it.fullDepth }) { s, v -> s.copy(fullDepth = v) },
            ),
            playing.switch(
                "Open the next song early (from the next start)",
                Field({ it.opensNext }) { s, v -> s.copy(opensNext = v) },
                "Skipping forward may be a touch quicker, but a song can then stick as it begins.",
            ),
            link("Play history", DetailKind.History, "Recently and most played"),
        ),
    )

@Suppress("MagicNumber") // the choices themselves
private val FADES = listOf(0, 5, 10, 30)
