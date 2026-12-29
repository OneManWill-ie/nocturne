package dev.nocturne.player.lyrics

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nocturne.library.lyrics.readLyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Paths

/**
 * Whether the song's lyrics say only that it has none to sing; false until read.
 * Read again when the lyrics button is pressed, in case a file has turned up.
 */
@Composable
fun rememberInstrumental(
    path: String?,
    settings: LyricSettings,
): Boolean {
    val context = LocalContext.current
    var instrumental by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path, settings.preference, settings.shown, LyricShelf.version) {
        val kept = LyricShelf.kept(context)
        instrumental =
            path != null &&
            withContext(Dispatchers.IO) {
                readLyrics(Paths.get(path), settings.preference, kept)?.instrumental == true
            }
    }
    return instrumental
}

/** The cover, or the lyrics over it. An instrumental keeps its cover clear and says so. */
@Composable
fun CoverOrLyrics(
    path: String?,
    settings: LyricSettings,
    modifier: Modifier,
    cover: @Composable () -> Unit,
    lyrics: @Composable () -> Unit,
) {
    // Lyrics on trial are shown whatever the song's own say.
    val onTrial = path != null && LyricDrafts.of(path) != null
    val instrumental = rememberInstrumental(path, settings) && !onTrial
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        val words = settings.shown && !instrumental
        Crossfade(targetState = words, modifier = Modifier.fillMaxSize(), label = "lyrics") {
            if (it) lyrics() else cover()
        }
        if (instrumental && (settings.shown || settings.labelInstrumentals)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                InstrumentalChip()
                if (settings.shown && path != null) RemoveFound(path)
            }
        }
    }
}

@Composable
private fun InstrumentalChip() {
    Text(
        "Instrumental",
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
        modifier =
            Modifier
                .padding(ChipInset)
                .background(Color.Black.copy(alpha = CHIP_ALPHA), CircleShape)
                .padding(ChipSide, ChipPadding),
    )
}

private const val CHIP_ALPHA = 0.6f
private val ChipInset = 12.dp
private val ChipSide = 14.dp
private val ChipPadding = 6.dp
