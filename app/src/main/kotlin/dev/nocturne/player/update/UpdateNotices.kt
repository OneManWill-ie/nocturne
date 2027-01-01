package dev.nocturne.player.update

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.nocturne.library.update.Release

/** The notifications about updates: one offering it, and one once it is on. */
object UpdateNotices {
    private const val CHANNEL = "updates"
    private const val ID = 7002
    private const val OPEN = 20
    private const val UPDATE = 21
    private const val NOT_NOW = 22

    fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** False when Android won't show it. */
    fun offer(
        context: Context,
        release: Release,
    ): Boolean {
        val notNow =
            Intent(context, UpdateReceiver::class.java)
                .setAction(UpdateReceiver.NOT_NOW)
                .putExtra(UpdateReceiver.VERSION, release.version)
        val builder =
            builder(context)
                .setContentTitle("Nocturne ${release.version} is out")
                .setContentText("Tap to see what's new")
                .setContentIntent(activity(context, OPEN, UpdateActivity.intent(context)))
                .addAction(0, "Not now", PendingIntent.getBroadcast(context, NOT_NOW, notNow, FLAGS))
                .addAction(0, "Update now", activity(context, UPDATE, UpdateActivity.intent(context, now = true)))
        return post(context, builder.build())
    }

    fun installed(
        context: Context,
        version: String,
    ) {
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        val builder =
            builder(context)
                .setContentTitle("Nocturne updated to $version")
                .setContentText("Tap to open it")
                .setContentIntent(activity(context, OPEN, open))
        post(context, builder.build())
    }

    fun withdraw(context: Context) = NotificationManagerCompat.from(context).cancel(ID)

    private fun builder(context: Context): NotificationCompat.Builder {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
        NotificationManagerCompat.from(context).createNotificationChannel(channel.setName("App updates").build())
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
    }

    private fun activity(
        context: Context,
        request: Int,
        intent: Intent,
    ): PendingIntent = PendingIntent.getActivity(context, request, intent, FLAGS)

    // Checked by [allowed], which lint can't follow.
    @SuppressLint("MissingPermission")
    private fun post(
        context: Context,
        notification: Notification,
    ): Boolean {
        if (!allowed(context)) return false
        NotificationManagerCompat.from(context).notify(ID, notification)
        return true
    }

    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
}
