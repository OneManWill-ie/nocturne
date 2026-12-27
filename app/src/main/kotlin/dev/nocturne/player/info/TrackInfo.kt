package dev.nocturne.player.info

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.nocturne.library.db.TrackEntity

/** The info page over whatever was showing, and its analysis a step further in. */
@Composable
fun TrackInfo(
    track: TrackEntity,
    appliedDb: Double?,
    links: InfoLinks,
    onClose: () -> Unit,
) {
    key(track.path) {
        var analysing by remember { mutableStateOf(false) }
        BackHandler { if (analysing) analysing = false else onClose() }
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.systemBarsPadding()) {
                if (analysing) {
                    AnalysisPage(track) { analysing = false }
                } else {
                    InfoPage(track, appliedDb, links, onAnalyse = { analysing = true }, onClose = onClose)
                }
            }
        }
    }
}
