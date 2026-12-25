package dev.nocturne.playback.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Set on the intent that opens the app from a widget: show what's playing. */
const val EXTRA_OPEN_PLAYER = "dev.nocturne.OPEN_PLAYER"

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

/** Opens the app on what's playing. */
internal fun openApp(context: Context): PendingIntent? {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
    intent.putExtra(EXTRA_OPEN_PLAYER, true)
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    return PendingIntent.getActivity(context, 0, intent, flags)
}
