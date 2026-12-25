package dev.nocturne.playback.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.widget.RemoteViews
import dev.nocturne.playback.R

private const val SMALL_ART_PX = 192
private const val LARGEST_PX = 720f
private const val USUAL_WIDTH_DP = 360
private const val USUAL_HEIGHT_DP = 400

fun hasWidgets(context: Context): Boolean =
    listOf(CompactWidget::class.java, CoverWidget::class.java, ArtWidget::class.java)
        .any { ids(context, it).isNotEmpty() }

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
        val size = sizeOf(context, manager, id)
        val art = framedCover(context, cover, Frame(size.width, size.height, look.whole, look.shade))
        manager.updateAppWidget(id, coverViews(context, state, look, art))
    }
    for (id in ids(context, ArtWidget::class.java)) {
        manager.updateAppWidget(id, artViews(context, state, look, cover, sizeOf(context, manager, id)))
    }
}

private fun artViews(
    context: Context,
    state: WidgetState,
    look: WidgetLook,
    cover: Bitmap?,
    size: Size,
): RemoteViews =
    RemoteViews(context.packageName, R.layout.widget_art).apply {
        val button = look.small.button
        val (across, down) = if (look.small.square) squareMargins(size.width, size.height) else 0 to 0
        // The margins shrink the whole widget to the square, so a corner button stays on the cover.
        val x = (across * size.screenPerPixel).toInt()
        val y = (down * size.screenPerPixel).toInt()
        setViewPadding(R.id.widget_root, x, y, x, y)
        val frame = Frame(size.width - 2 * across, size.height - 2 * down, look.whole)
        setImageViewBitmap(R.id.widget_art, framedCover(context, cover, frame))
        setViewVisibility(R.id.widget_play, shown(button == SmallButton.Corner))
        setViewVisibility(R.id.widget_play_middle, shown(button == SmallButton.Middle))
        for (id in listOf(R.id.widget_play, R.id.widget_play_middle)) {
            setImageViewResource(id, playIcon(state))
            setOnClickPendingIntent(id, control(context, WidgetControls.PLAY_PAUSE))
        }
        openApp(context, FROM_WIDGET)?.let { setOnClickPendingIntent(R.id.widget_root, it) }
    }

private fun playIcon(state: WidgetState): Int = if (state.playing) R.drawable.widget_pause else R.drawable.widget_play

/** The pixels to draw a widget's picture in, and how many of the screen's each one covers. */
private data class Size(val width: Int, val height: Int, val screenPerPixel: Float)

/** A resizable widget's size, scaled down to what is worth sending. */
private fun sizeOf(
    context: Context,
    manager: AppWidgetManager,
    id: Int,
): Size {
    val options = manager.getAppWidgetOptions(id)
    // Upright, a widget is its narrowest width and its greatest height.
    val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: USUAL_WIDTH_DP
    val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: USUAL_HEIGHT_DP
    val density = context.resources.displayMetrics.density
    val scale = minOf(density, LARGEST_PX / maxOf(widthDp, heightDp))
    return Size((widthDp * scale).toInt(), (heightDp * scale).toInt(), density / scale)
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
        setImageViewResource(R.id.widget_play, playIcon(state))
        setOnClickPendingIntent(R.id.widget_previous, control(context, WidgetControls.PREVIOUS))
        setOnClickPendingIntent(R.id.widget_play, control(context, WidgetControls.PLAY_PAUSE))
        setOnClickPendingIntent(R.id.widget_next, control(context, WidgetControls.NEXT))
        openApp(context, FROM_WIDGET)?.let { setOnClickPendingIntent(R.id.widget_root, it) }
    }
