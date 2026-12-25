package dev.nocturne.playback.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Set on the intent that opens the app from outside: which of these was tapped. */
const val EXTRA_OPENED_FROM = "dev.nocturne.OPENED_FROM"
const val FROM_NOTIFICATION = "notification"
const val FROM_WIDGET = "widget"

/** A press that goes to [WidgetControls]. */
internal fun control(
    context: Context,
    action: String,
): PendingIntent {
    val intent = Intent(context, WidgetControls::class.java).setAction(action)
    // Someone is waiting on it: not to be queued behind background broadcasts.
    intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
    return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
}

/**
 * Brings the app forward as its icon would, saying what was tapped so the app
 * can go to the page chosen for it.
 */
internal fun openApp(
    context: Context,
    from: String,
): PendingIntent? {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
    // A launcher names no package: with one, a second copy can open over what was there.
    intent.setPackage(null)
    intent.putExtra(EXTRA_OPENED_FROM, from)
    // Extras don't tell two intents apart, so each needs a request code of its own.
    val request = if (from == FROM_WIDGET) WIDGET_REQUEST else NOTIFICATION_REQUEST
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    return PendingIntent.getActivity(context, request, intent, flags)
}

private const val WIDGET_REQUEST = 2
private const val NOTIFICATION_REQUEST = 3
