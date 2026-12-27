@file:Suppress("MagicNumber") // percentages and how many are kept

package dev.nocturne.player.info

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.nocturne.dsp.analysis.Analysis
import dev.nocturne.dsp.analysis.AudioAnalyzer
import dev.nocturne.library.db.TrackEntity
import dev.nocturne.playback.analysis.AudioShape
import dev.nocturne.playback.analysis.SampleSink
import dev.nocturne.playback.analysis.decodeAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** How far the measuring of a song has got. */
sealed interface AnalysisState {
    data class Working(val done: Float) : AnalysisState

    data class Done(
        val analysis: Analysis,
        val shape: AudioShape,
    ) : AnalysisState

    data object Failed : AnalysisState
}

/** The last few songs measured, so that going back to one costs nothing. */
private val kept =
    object : LinkedHashMap<String, AnalysisState.Done>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AnalysisState.Done>) = size > 3
    }

/** Decodes and measures the whole of [track], giving up if the page is left. */
@Composable
fun rememberAnalysis(track: TrackEntity): AnalysisState {
    val key = "${track.path}|${track.lastModifiedMs}"
    var state by remember(key) { mutableStateOf<AnalysisState>(kept[key] ?: AnalysisState.Working(0f)) }
    LaunchedEffect(key) {
        if (state is AnalysisState.Done) return@LaunchedEffect
        val result =
            withContext(Dispatchers.Default) {
                val sink = Measuring(track.durationMs, { isActive }) { state = AnalysisState.Working(it) }
                // Anything wrong with a file should say so on the page, not close the app.
                runCatching { if (decodeAudio(track.path, sink)) sink.result() else null }.getOrNull()
            }
        if (result != null) kept[key] = result
        state = result ?: AnalysisState.Failed
    }
    return state
}

private class Measuring(
    private val knownMs: Long?,
    private val active: () -> Boolean,
    private val progress: (Float) -> Unit,
) : SampleSink {
    private var analyzer: AudioAnalyzer? = null
    private var shape: AudioShape? = null
    private var percent = 0

    override fun begin(shape: AudioShape) {
        this.shape = shape
        analyzer = AudioAnalyzer(shape.sampleRate, shape.channels)
    }

    override fun take(
        samples: FloatArray,
        count: Int,
    ) {
        analyzer?.add(samples, count)
    }

    override fun wants(timeUs: Long): Boolean {
        val length = shape?.durationMs ?: knownMs ?: 0L
        val now = if (length > 0) (timeUs / 10 / length).toInt().coerceIn(0, 100) else 0
        if (now != percent) {
            percent = now
            progress(now / 100f)
        }
        return active()
    }

    fun result(): AnalysisState.Done? {
        val found = shape
        val analysis = analyzer?.finish()
        return if (found == null || analysis == null) null else AnalysisState.Done(analysis, found)
    }
}
