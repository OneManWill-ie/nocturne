package dev.nocturne.playback.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Draws the widgets again from what was last shown, with the look now chosen. */
fun redrawWidgets(
    context: Context,
    state: WidgetState = WidgetStore(context).load(),
) {
    if (hasWidgets(context)) showOnWidgets(context, state, widgetCover(state.path))
}

/** Draws a newly placed or resized widget, and all of them after a restart. */
open class NocturneWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) = draw(context.applicationContext, stopped = true)

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) = draw(context.applicationContext, stopped = false)

    private fun draw(
        context: Context,
        stopped: Boolean,
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val saved = WidgetStore(context).load()
                redrawWidgets(context, if (stopped) saved.copy(playing = false) else saved)
            } finally {
                pending.finish()
            }
        }
    }
}

/** 4×1: cover, names and the three buttons in a row. */
class CompactWidget : NocturneWidget()

/** 4×4, resizable: the cover filling it, buttons and names low over it. */
class CoverWidget : NocturneWidget()

/** 2×2, resizable: the cover and nothing else, unless a play button is asked for. */
class ArtWidget : NocturneWidget()
