@file:Suppress("MagicNumber") // percentages

package dev.nocturne.player.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.player.files.rememberFileFacts
import dev.nocturne.player.ui.BackRow

/** Everything measured from the sound itself. */
@Composable
fun AnalysisPage(
    track: TrackEntity,
    onBack: () -> Unit,
) {
    Column {
        BackRow(onBack, "Audio analysis", track.title)
        val state = rememberAnalysis(track)
        val file = rememberFileFacts(track)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                track.path.removePrefix("/storage/emulated/0/"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (state) {
                is AnalysisState.Working -> {
                    Text("Listening to the whole song… ${(state.done * 100).toInt()}%")
                    LinearProgressIndicator(progress = { state.done }, modifier = Modifier.fillMaxWidth())
                }

                AnalysisState.Failed -> Text("This file couldn't be decoded, so it couldn't be measured.")

                is AnalysisState.Done -> {
                    FileFigures(track, state, file)
                    StereoFigures(state.analysis)
                    HorizontalDivider()
                    SilenceFigures(state.analysis)
                    HorizontalDivider()
                    SpectrogramView(state.analysis.spectrogram, state.analysis.seconds)
                    BandFigures(state.analysis)
                    HorizontalDivider()
                    LevelFigures(state.analysis)
                    LoudnessFigures(state.analysis, track.rgTrackGain)
                }
            }
        }
    }
}
