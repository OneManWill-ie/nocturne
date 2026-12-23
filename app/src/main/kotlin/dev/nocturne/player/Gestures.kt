package dev.nocturne.player

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player

private val SwipeThreshold = 56.dp

/** Swipe left for the next track, right for the previous one. */
fun Modifier.swipeTracks(player: Player): Modifier =
    pointerInput(player) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = {
                val threshold = SwipeThreshold.toPx()
                if (total < -threshold) player.seekToNextMediaItem()
                if (total > threshold) player.seekToPreviousMediaItem()
            },
        ) { _, delta -> total += delta }
    }

fun Modifier.swipeDown(onSwipe: () -> Unit): Modifier =
    pointerInput(onSwipe) {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { if (total > SwipeThreshold.toPx()) onSwipe() },
        ) { _, delta -> total += delta }
    }
