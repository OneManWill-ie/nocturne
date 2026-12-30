package dev.nocturne.player.ui

import android.app.Activity
import android.content.Context
import android.view.Window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

/**
 * Asks while anything is moving, and for [lingerMs] after the last of it, so a
 * run of moves doesn't have the screen changing speed between each.
 */
class RateHold(
    private val scope: CoroutineScope,
    private val lingerMs: Long,
    private val ask: (Boolean) -> Unit,
) {
    private var moving = 0
    private var letGo: Job? = null

    suspend fun <T> during(move: suspend () -> T): T {
        letGo?.cancel()
        moving++
        ask(true)
        try {
            return move()
        } finally {
            if (--moving == 0) {
                letGo =
                    scope.launch {
                        delay(lingerMs)
                        ask(false)
                    }
            }
        }
    }
}

/**
 * A screen with a variable refresh rate slows down when left untouched, and
 * what then moves by itself looks rough. This asks for its fastest meanwhile.
 */
object FullRate {
    const val KEY = "full_rate"

    private var window = WeakReference<Window>(null)
    private val hold by lazy { RateHold(MainScope(), LINGER_MS) { window.get()?.askFastest(it) } }

    suspend fun <T> during(
        context: Context,
        move: suspend () -> T,
    ): T {
        val activity = (context as? Activity)?.takeIf { wanted(it) } ?: return move()
        window = WeakReference(activity.window)
        return hold.during(move)
    }

    private fun wanted(context: Context): Boolean {
        val preferences = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        return preferences.getBoolean(KEY, true)
    }

    private fun Window.askFastest(fast: Boolean) {
        val fastest = decorView.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: return
        // 0 leaves the choice to the phone again.
        val rate = if (fast) fastest else 0f
        val changed = attributes
        if (changed.preferredRefreshRate == rate) return
        changed.preferredRefreshRate = rate
        attributes = changed
    }

    private const val LINGER_MS = 4000L
}
