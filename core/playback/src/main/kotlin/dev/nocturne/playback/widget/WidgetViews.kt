package dev.nocturne.playback.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.widget.RemoteViews
import dev.nocturne.playback.R

/** Set on the intent that opens the app from a widget: show what's playing. */
const val EXTRA_OPEN_PLAYER = "dev.nocturne.OPEN_PLAYER"

private const val SMALL_ART_PX = 192
private const val LARGEST_PX = 720f
private const val USUAL_WIDTH_DP = 360
private const val USUAL_HEIGHT_DP = 400

fun hasWidgets(context: Context): Boolean =
    ids(context, CompactWidget::class.java).isNotEmpty() ||
        ids(context, CoverWidget::class.java).isNotEmpty()

private fun ids(
    context: Context,
    provider: Class<*>,
): IntArray = AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, provider))

/** Draws [state] on every widget there is. */
fun showOnWidgets(
    context: Context,
    state: WidgetState,
    cover: Bitmap?,
) {
    val manager = AppWidgetManager.getInstance(context)
    val compact = ids(context, CompactWidget::class.java)
    if (compact.isNotEmpty()) {
        val art = cover?.let { framedCover(context, it, Frame(SMALL_ART_PX, SMALL_ART_PX)) }
        manager.updateAppWidget(compact, compactViews(context, state, art))
    }
    val look = WidgetStore(context).look()
    // Each large one is drawn to its own shape.
    for (id in ids(context, CoverWidget::class.java)) {
        val (width, height) = sizeOf(context, manager, id)
        val art = framedCover(context, cover, Frame(width, height, look.whole, look.shade))
        manager.updateAppWidget(id, coverViews(context, state, look, art))
    }
}

/** A large widget's size in pixels, scaled down to what is worth sending. */
private fun sizeOf(
    context: Context,
    manager: AppWidgetManager,
    id: Int,
): Pair<Int, Int> {
    val options = manager.getAppWidgetOptions(id)
    // Upright, a widget is its narrowest width and its greatest height.
    val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: USUAL_WIDTH_DP
    val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: USUAL_HEIGHT_DP
    val density = context.resources.displayMetrics.density
    val scale = minOf(density, LARGEST_PX / maxOf(widthDp, heightDp))
    return (widthDp * scale).toInt() to (heightDp * scale).toInt()
}

private fun compactViews(
    context: Context,
    state: WidgetState,
    art: Bitmap?,
): RemoteViews =
    common(context, R.layout.widget_compact, state).apply {
        setTextViewText(R.id.widget_artist, state.artist)
        if (art == null) {
            setImageViewResource(R.id.widget_art, R.drawable.widget_no_art)
        } else {
            setImageViewBitmap(R.id.widget_art, art)
        }
    }

private fun coverViews(
    context: Context,
    state: WidgetState,
    look: WidgetLook,
    art: Bitmap,
): RemoteViews =
    common(context, R.layout.widget_cover, state).apply {
        setImageViewBitmap(R.id.widget_art, art)
        setTextViewText(R.id.widget_artist, state.artist)
        setTextViewText(R.id.widget_place, state.place.orEmpty())
        setViewVisibility(R.id.widget_title, shown(look.title))
        setViewVisibility(R.id.widget_artist, shown(look.artist))
        setViewVisibility(R.id.widget_place, shown(look.place && state.place != null))
    }

private fun shown(yes: Boolean): Int = if (yes) View.VISIBLE else View.GONE

private fun common(
    context: Context,
    layout: Int,
    state: WidgetState,
): RemoteViews =
    RemoteViews(context.packageName, layout).apply {
        setTextViewText(R.id.widget_title, state.title)
        setImageViewResource(R.id.widget_play, if (state.playing) R.drawable.widget_pause else R.drawable.widget_play)
        setOnClickPendingIntent(R.id.widget_previous, control(context, WidgetControls.PREVIOUS))
        setOnClickPendingIntent(R.id.widget_play, control(context, WidgetControls.PLAY_PAUSE))
        setOnClickPendingIntent(R.id.widget_next, control(context, WidgetControls.NEXT))
        openApp(context)?.let { setOnClickPendingIntent(R.id.widget_root, it) }
    }

private fun control(
    context: Context,
    action: String,
): PendingIntent {
    val intent = Intent(context, WidgetControls::class.java).setAction(action)
    return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
}

private fun openApp(context: Context): PendingIntent? {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
    intent.putExtra(EXTRA_OPEN_PLAYER, true)
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    return PendingIntent.getActivity(context, 0, intent, flags)
}
