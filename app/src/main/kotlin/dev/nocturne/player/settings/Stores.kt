package dev.nocturne.player.settings

import android.content.Context
import dev.nocturne.playback.PlaybackStore
import dev.nocturne.playback.ReplayGainStore
import dev.nocturne.playback.sleep.SleepStore
import dev.nocturne.player.artists.ArtistLayoutStore
import dev.nocturne.player.logos.LogoStore
import dev.nocturne.player.lyrics.LyricStore
import dev.nocturne.player.nowplaying.InfoPanelStore
import dev.nocturne.player.nowplaying.TransportStore
import dev.nocturne.player.pictures.PictureStore
import dev.nocturne.player.ui.AppearanceStore

/** Where each kind of setting is held. */
object Stores {
    val appearance = Kept("appearance", { AppearanceStore(it).load() }) { c, v -> AppearanceStore(c).save(v) }
    val artistPage = Kept("library", { ArtistLayoutStore(it).load() }) { c, v -> ArtistLayoutStore(c).save(v) }
    val logos = Kept("logos", { LogoStore(it).load() }) { c, v -> LogoStore(c).save(v) }
    val pictures = Kept("pictures", { PictureStore(it).load() }) { c, v -> PictureStore(c).save(v) }
    val lyrics = Kept("lyrics", { LyricStore(it).load() }) { c, v -> LyricStore(c).save(v) }
    val transport = Kept("holds", { TransportStore(it).load() }) { c, v -> TransportStore(c).save(v) }
    val playback = Kept("playback", { PlaybackStore(it).load() }) { c, v -> PlaybackStore(c).save(v) }
    val replayGain = Kept("replaygain", { ReplayGainStore(it).load() }) { c, v -> ReplayGainStore(c).save(v) }
    val sleep = Kept("sleep", { SleepStore(it).load() }) { c, v -> SleepStore(c).save(v) }
    val bottomLine = Kept("now_buttons", { InfoPanelStore(it).swipes }) { c, on -> InfoPanelStore(c).swipes = on }
}

/** A single switch in the library's own preferences. */
fun preference(
    key: String,
    usual: Boolean = false,
): Kept<Boolean> =
    Kept("library", { it.libraryPreferences().getBoolean(key, usual) }) { context, on ->
        context.libraryPreferences().edit().putBoolean(key, on).apply()
    }

/** The whole of a [Kept] that is nothing but one value. */
fun <V> whole(): Field<V, V> = Field({ it }) { _, value -> value }

private fun Context.libraryPreferences() = getSharedPreferences("library", Context.MODE_PRIVATE)
