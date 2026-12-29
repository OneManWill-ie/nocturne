package dev.nocturne.player.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.player.ui.DragSpeed
import dev.nocturne.player.ui.LetterBuzz
import dev.nocturne.player.ui.SecondLetter
import dev.nocturne.player.ui.SectionTitle

/** How lists behave while something is dragged down or along them. */
@Composable
fun ScrollingChoices() {
    val context = LocalContext.current
    var speed by remember { mutableStateOf(DragSpeed.saved(context)) }
    SectionTitle("Scrolling while dragging")
    PageChoices(DragSpeed.entries, speed, { it.label }) {
        speed = it
        DragSpeed.save(context, it)
    }
    var second by remember { mutableStateOf(SecondLetter.saved(context)) }
    SettingSwitch("Pull the grip out for the second letter", second) {
        second = it
        SecondLetter.save(context, it)
    }
    SettingNote(
        "While dragging the grip, move your finger left to go through CA, CE, CO within the letter. " +
            "Move back to carry on as before.",
        Modifier.padding(SettingSide, 0.dp),
    )
    var buzz by remember { mutableStateOf(LetterBuzz.saved(context)) }
    SectionTitle("Buzz at each letter")
    SettingNote("As the grip down the side of a list reaches a new one.", Modifier.padding(SettingSide, 0.dp))
    PageChoices(LetterBuzz.entries, buzz, { it.label }) {
        buzz = it
        LetterBuzz.save(context, it)
        // So each can be felt as it is picked.
        it.play(context)
    }
}
