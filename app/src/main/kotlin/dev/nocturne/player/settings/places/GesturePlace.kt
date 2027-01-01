package dev.nocturne.player.settings.places

import dev.nocturne.player.playlists.SWIPE_REMOVE
import dev.nocturne.player.settings.Entry
import dev.nocturne.player.settings.Field
import dev.nocturne.player.settings.Kept
import dev.nocturne.player.settings.Place
import dev.nocturne.player.settings.SettingSection
import dev.nocturne.player.settings.Stores
import dev.nocturne.player.settings.choose
import dev.nocturne.player.settings.current
import dev.nocturne.player.settings.only
import dev.nocturne.player.settings.pick
import dev.nocturne.player.settings.preference
import dev.nocturne.player.settings.switch
import dev.nocturne.player.settings.whole
import dev.nocturne.player.ui.DragSpeed
import dev.nocturne.player.ui.LetterBuzz
import dev.nocturne.player.ui.PulledBubble
import dev.nocturne.player.ui.SWIPE_BACK
import dev.nocturne.player.ui.SecondLetter

internal fun gestureSettings(): List<SettingSection> = listOf(swiping(), holding(), grip())

private val held = Stores.transport

private fun swiping() =
    SettingSection(
        Place.Gestures,
        "Swiping",
        listOf(
            preference(SWIPE_BACK).switch("Swipe right to go back from a page", whole()),
            preference(SWIPE_REMOVE).switch("Swipe a song sideways to remove it from a playlist", whole()),
            Stores.bottomLine.switch(
                "Swipe the bottom line for the next song",
                whole(),
                "On Now Playing. Off, it only ever shows the format.",
            ),
        ),
    )

private fun holding() =
    SettingSection(
        Place.Gestures,
        "Holding a button",
        listOf(
            held.switch(
                "Hold Play to stop and go back to the start",
                Field({ it.playStops }) { s, v -> s.copy(playStops = v) },
            ),
            held.switch("Hold Previous or Next to wind", Field({ it.skipWinds }) { s, v -> s.copy(skipWinds = v) }),
            held.pick(
                "Winding speed",
                Field({ it.windSpeed }) { s, v -> s.copy(windSpeed = v) },
                listOf(SLOW to "Gentle", MIDDLE to "Medium", FAST to "Fast"),
                only = { it.skipWinds },
            ),
        ),
    )

private fun grip() =
    SettingSection(
        Place.Gestures,
        "The scroll handle on lists",
        listOf(
            secondLetter.switch(
                "Pull the scroll handle out for a second letter",
                whole(),
                "While dragging the handle, move your finger left to go through CA, CE, CO within the letter. " +
                    "The further left you go, the harder it is to slip onto another first letter. " +
                    "Pulled all the way, a second bar appears down the left. Move back to carry on as before.",
            ),
            pulled.choose(
                "While pulled out, show the letters",
                whole(),
                PulledBubble.entries.map { it to it.label },
            ).only { secondLetter.current() },
            buzz(),
            dragSpeed.choose("Scrolling while dragging", whole(), DragSpeed.entries.map { it to it.label }),
        ),
    )

/** Chosen like any other, and played as it is, so each can be felt. */
private fun buzz(): Entry {
    val entry = buzzing.choose("Buzz at each letter", whole(), LetterBuzz.entries.map { it to it.label })
    return Entry(entry.title, "vibrate haptic ${entry.words}") { name -> entry.row(name) }
}

private val secondLetter = Kept("library", SecondLetter::saved, SecondLetter::save)

private val pulled = Kept("library", PulledBubble::saved, PulledBubble::save)

private val dragSpeed = Kept("library", DragSpeed::saved, DragSpeed::save)

private val buzzing =
    Kept("library", LetterBuzz::saved) { context, buzz ->
        LetterBuzz.save(context, buzz)
        buzz.play(context)
    }

private const val SLOW = 5
private const val MIDDLE = 10
private const val FAST = 25
